const express = require('express');
const jwt = require('jsonwebtoken');
const { getDb } = require('../db');

const router = express.Router();
const db = getDb();
const JWT_SECRET = process.env.JWT_SECRET || 'mywellness_secret';

function authMiddleware(req, res, next) {
  const authHeader = req.headers.authorization || '';
  const token = authHeader.startsWith('Bearer ') ? authHeader.slice(7) : null;
  if (!token) return res.status(401).json({ message: 'Missing token' });
  try {
    const decoded = jwt.verify(token, JWT_SECRET);
    req.user = decoded;
    next();
  } catch (e) {
    return res.status(403).json({ message: 'Invalid or expired token' });
  }
}

function run(sql, params = []) {
  return new Promise((resolve, reject) => {
    db.run(sql, params, function (err) {
      if (err) return reject(err);
      resolve({ id: this.lastID, changes: this.changes });
    });
  });
}
function all(sql, params = []) {
  return new Promise((resolve, reject) => {
    db.all(sql, params, (err, rows) => {
      if (err) return reject(err);
      resolve(rows);
    });
  });
}

// POST /api/mood/log (upsert by date)
router.post('/mood/log', authMiddleware, async (req, res) => {
  try {
    const userId = req.user.id;
    const { date, mood, stressLevel, notes } = req.body || {};
    if (!date || !mood) return res.status(400).json({ message: 'Missing date or mood' });

    const sql = `INSERT INTO mental_logs (user_id, log_date, mood, stress_level, notes)
                 VALUES (?, ?, ?, ?, ?)
                 ON CONFLICT(user_id, log_date) DO UPDATE SET
                   mood=excluded.mood,
                   stress_level=excluded.stress_level,
                   notes=excluded.notes`;
    await run(sql, [userId, date, strOrNull(mood), toInt(stressLevel), strOrNull(notes)]);
    return res.json({ success: true, message: 'Saved' });
  } catch (err) {
    console.error('mood/log error:', err);
    return res.status(500).json({ message: 'Internal server error' });
  }
});

// GET /api/mood/get?days=30
router.get('/mood/get', authMiddleware, async (req, res) => {
  try {
    const userId = req.user.id;
    const days = Math.max(1, Math.min(parseInt(req.query.days || '30', 10), 180));
    const since = new Date();
    since.setDate(since.getDate() - (days - 1));
    const sinceStr = since.toISOString().slice(0, 10);

    const rows = await all(
      `SELECT log_date AS date, mood, stress_level AS stressLevel, COALESCE(notes, '') AS notes
       FROM mental_logs
       WHERE user_id=? AND log_date>=?
       ORDER BY log_date DESC`,
      [userId, sinceStr]
    );
    return res.json(rows);
  } catch (err) {
    console.error('mood/get error:', err);
    return res.status(500).json({ message: 'Internal server error' });
  }
});

// POST /api/ai/insights { last7?: [...]} -> { message }
router.post('/ai/insights', authMiddleware, async (req, res) => {
  try {
    const userId = req.user.id;
    // Prefer server-side data: last 7 days
    const since = new Date();
    since.setDate(since.getDate() - 6);
    const sinceStr = since.toISOString().slice(0, 10);
    const rows = await all(
      `SELECT log_date, mood, COALESCE(stress_level, 0) AS stress_level, COALESCE(notes, '') AS notes
       FROM mental_logs WHERE user_id=? AND log_date>=? ORDER BY log_date ASC`,
      [userId, sinceStr]
    );
    const logs = rows;

    // If no server data, optionally use client-provided last7
    const clientLast7 = Array.isArray(req.body?.last7) ? req.body.last7 : [];
    const data = logs.length ? logs : clientLast7.map(x => ({
      log_date: x.log_date || x.date,
      mood: typeof x.mood === 'number' ? numMoodToLabel(x.mood) : (x.mood || null),
      stress_level: toInt(x.stress_level || x.stressLevel),
      notes: x.notes || ''
    }));

    if (!data.length) {
      return res.json({ message: 'Keep logging consistently—insights get better with more data!' });
    }

    // Compute simple insights
    const moodScore = { 'Stressed':1, 'Sad':2, 'Calm':3, 'Happy':4, 'Excited':5 };
    const scores = data.map(d => moodScore[d.mood] || 0).filter(n => n>0);
    const stress = data.map(d => toInt(d.stress_level)).filter(n => Number.isFinite(n));
    const avg = arr => arr.length ? arr.reduce((a,b)=>a+b,0) / arr.length : 0;
    const avgMood = avg(scores);
    const avgStress = avg(stress);

    // Trend: compare last 3 vs previous 3 (if enough days)
    let trend = 0; // >0 up, <0 down
    if (scores.length >= 6) {
      const last3 = avg(scores.slice(-3));
      const prev3 = avg(scores.slice(-6, -3));
      trend = last3 - prev3;
    }

    // Most frequent mood
    const freq = {};
    data.forEach(d => { if (!d.mood) return; freq[d.mood] = (freq[d.mood]||0) + 1; });
    const most = Object.entries(freq).sort((a,b)=> b[1]-a[1])[0]?.[0];

    const parts = [];
    if (trend > 0.25) parts.push('Mood is trending up — nice progress.');
    else if (trend < -0.25) parts.push('Mood dipped recently — that’s okay, focus on small wins.');

    if (avgStress >= 7) parts.push('Stress has been high; try a 1‑minute breathing session and a short walk.');
    if (avgMood && avgMood < 3) parts.push('Consider journaling a few lines each evening to process emotions.');

    if (most) parts.push(`Most frequent emotion: ${most}.`);

    if (!parts.length) parts.push('You’re maintaining good balance — keep the routine going.');

    return res.json({ message: parts.join(' ') });
  } catch (err) {
    console.error('ai/insights error:', err);
    return res.status(500).json({ message: 'Internal server error' });
  }
});

function toInt(v){ const n = parseInt(v, 10); return Number.isFinite(n) ? n : null; }
function strOrNull(v){ return (v!=null && String(v).length) ? String(v) : null; }
function numMoodToLabel(n){
  const map = {1:'Stressed',2:'Sad',3:'Calm',4:'Happy',5:'Excited'};
  return map[Number(n)] || null;
}

module.exports = router;
