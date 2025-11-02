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
function get(sql, params = []) {
  return new Promise((resolve, reject) => {
    db.get(sql, params, (err, row) => {
      if (err) return reject(err);
      resolve(row);
    });
  });
}

// POST /api/health-monitoring (action=log)
router.post('/health-monitoring', authMiddleware, async (req, res) => {
  try {
    const { action } = req.body || {};
    if (action !== 'log') return res.status(400).json({ success: false, message: 'Invalid action' });
    const userId = req.user.id;
    const {
      log_date,
      heart_rate,
      weight,
      height,
      stress_level,
      blood_pressure,
      body_temp
    } = req.body;

    // Compute BMI if possible
    let bmi = null;
    const w = parseFloat(weight);
    const h = parseFloat(height);
    if (w > 0 && h > 0) {
      const m = h / 100;
      bmi = w / (m * m);
    }

    // Upsert by (user_id, log_date)
    const sql = `INSERT INTO health_monitoring (user_id, log_date, heart_rate, weight_kg, height_cm, bmi, stress_level, blood_pressure, body_temp)
                 VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                 ON CONFLICT(user_id, log_date) DO UPDATE SET
                   heart_rate=excluded.heart_rate,
                   weight_kg=excluded.weight_kg,
                   height_cm=excluded.height_cm,
                   bmi=excluded.bmi,
                   stress_level=excluded.stress_level,
                   blood_pressure=excluded.blood_pressure,
                   body_temp=excluded.body_temp`;
    await run(sql, [userId, log_date, toInt(heart_rate), toNum(weight), toNum(height), toNum(bmi), toInt(stress_level), strOrNull(blood_pressure), toNum(body_temp)]);

    return res.json({ success: true });
  } catch (err) {
    console.error('health-monitoring log error:', err);
    return res.status(500).json({ success: false, message: 'Internal server error' });
  }
});

// GET /api/health-monitoring?action=latest
// GET /api/health-monitoring?action=analytics&days=7
// GET /api/health-monitoring?action=insights&days=7
// GET /api/health-monitoring?action=alerts&days=7
router.get('/health-monitoring', authMiddleware, async (req, res) => {
  try {
    const action = req.query.action || 'analytics';
    const days = Math.max(1, Math.min(parseInt(req.query.days || '7', 10), 60));
    const userId = req.user.id;

    if (action === 'latest') {
      const row = await get(`SELECT log_date, heart_rate, weight_kg, height_cm, bmi, stress_level, blood_pressure, body_temp
                             FROM health_monitoring
                             WHERE user_id=?
                             ORDER BY log_date DESC, id DESC
                             LIMIT 1`, [userId]);
      return res.json({ success: true, latest: row || null });
    }

    // Helper to compute since date string
    const since = new Date();
    since.setDate(since.getDate() - (days - 1));
    const sinceStr = since.toISOString().slice(0, 10);
    const rows = await all(`SELECT log_date, heart_rate, weight_kg, height_cm, bmi, stress_level, blood_pressure, body_temp
                             FROM health_monitoring
                             WHERE user_id=? AND log_date>=?
                             ORDER BY log_date ASC`, [userId, sinceStr]);

    if (action === 'analytics') {
      const labels = rows.map(r => r.log_date);
      const heart_rate = rows.map(r => toInt(r.heart_rate));
      const weight_kg = rows.map(r => toNum(r.weight_kg));
      const bmi = rows.map(r => toNum(r.bmi));
      const stress_level = rows.map(r => toInt(r.stress_level));
      return res.json({ success: true, labels, heart_rate, weight_kg, bmi, stress_level });
    }

    if (action === 'insights') {
      // Simple score: higher is better. Normalize to ~0-100.
      const avg = (arr) => arr.length ? arr.reduce((a,b)=>a+(Number(b)||0),0)/arr.length : 0;
      const hrs = rows.map(r => Number(r.heart_rate)||0);
      const wts = rows.map(r => Number(r.weight_kg)||0);
      const bmis = rows.map(r => Number(r.bmi)||0);
      const strs = rows.map(r => Number(r.stress_level)||0);
      const hrScore = Math.max(0, 100 - Math.abs(70 - avg(hrs)) * 2); // best near 70 bpm
      const bmiScore = Math.max(0, 100 - Math.abs(22 - avg(bmis)) * 6); // best near BMI 22
      const stressScore = Math.max(0, 100 - (avg(strs) * 8)); // stress lower is better
      const health_score = Math.round((hrScore * .4) + (bmiScore * .4) + (stressScore * .2));
      let score_text = 'Good';
      if (health_score >= 80) score_text = 'Excellent';
      else if (health_score < 60) score_text = 'Needs Attention';

      const insights = [];
      if (avg(hrs) > 85) insights.push('Your average heart rate is elevated. Consider light cardio and hydration.');
      if (avg(bmis) >= 25 && avg(bmis) < 30) insights.push('BMI indicates overweight. Small dietary adjustments may help.');
      if (avg(bmis) >= 30) insights.push('BMI indicates obesity. Consider speaking with a healthcare professional.');
      if (avg(strs) >= 7) insights.push('High stress levels detected. Try mindfulness or breathing exercises.');
      if (!insights.length) insights.push('Stable vitals. Keep maintaining your routine.');

      return res.json({ success: true, health_score, score_text, insights });
    }

    if (action === 'alerts') {
      const alerts = [];
      rows.forEach(r => {
        const d = r.log_date;
        const hr = Number(r.heart_rate)||0;
        const bmi = Number(r.bmi)||0;
        const stress = Number(r.stress_level)||0;
        const temp = Number(r.body_temp)||0;
        if (hr && (hr < 50 || hr > 100)) alerts.push({ type: 'Heart Rate', message: `${d}: out of normal range (${hr} bpm)` });
        if (bmi && (bmi < 18.5 || bmi >= 30)) alerts.push({ type: 'BMI', message: `${d}: ${bmi.toFixed(1)} indicates ${(bmi<18.5?'underweight':(bmi>=30?'obesity':'-'))}` });
        if (stress >= 8) alerts.push({ type: 'Stress', message: `${d}: high stress (${stress}/10)` });
        if (temp && (temp < 35.5 || temp > 37.8)) alerts.push({ type: 'Body Temp', message: `${d}: abnormal temperature (${temp}°C)` });
      });
      return res.json({ success: true, alerts });
    }

    return res.status(400).json({ success: false, message: 'Unknown action' });
  } catch (err) {
    console.error('health-monitoring get error:', err);
    return res.status(500).json({ success: false, message: 'Internal server error' });
  }
});

function toInt(v){ const n = parseInt(v, 10); return Number.isFinite(n) ? n : null; }
function toNum(v){ const n = parseFloat(v); return Number.isFinite(n) ? n : null; }
function strOrNull(v){ return (v!=null && String(v).length) ? String(v) : null; }

module.exports = router;
