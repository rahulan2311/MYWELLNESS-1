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

// Helpers
function run(db, sql, params = []) {
  return new Promise((resolve, reject) => {
    db.run(sql, params, function (err) {
      if (err) return reject(err);
      resolve({ id: this.lastID, changes: this.changes });
    });
  });
}
function all(db, sql, params = []) {
  return new Promise((resolve, reject) => {
    db.all(sql, params, (err, rows) => {
      if (err) return reject(err);
      resolve(rows);
    });
  });
}

// POST /api/physical (action=log, type={fitness|nutrition|sleep|hydration})
router.post('/physical', authMiddleware, async (req, res) => {
  try {
    const { action, type } = req.body || {};
    if (action !== 'log' || !type) {
      return res.status(400).json({ success: false, message: 'Invalid action or type' });
    }
    const userId = req.user.id;

    if (type === 'fitness') {
      const { log_date, steps, workout_minutes, calories_burned } = req.body;
      await run(db, `INSERT INTO physical_fitness (user_id, log_date, steps, workout_minutes, calories_burned)
                     VALUES (?, ?, ?, ?, ?)`, [userId, log_date, steps || null, workout_minutes || null, calories_burned || null]);
    } else if (type === 'nutrition') {
      const { log_date, calories, protein_g, carbs_g, fat_g } = req.body;
      await run(db, `INSERT INTO physical_nutrition (user_id, log_date, calories, protein_g, carbs_g, fat_g)
                     VALUES (?, ?, ?, ?, ?, ?)`, [userId, log_date, calories || null, protein_g || null, carbs_g || null, fat_g || null]);
    } else if (type === 'sleep') {
      const { log_date, hours, quality } = req.body;
      await run(db, `INSERT INTO physical_sleep (user_id, log_date, hours, quality)
                     VALUES (?, ?, ?, ?)`, [userId, log_date, hours || null, quality || null]);
    } else if (type === 'hydration') {
      const { log_date, water_ml } = req.body;
      await run(db, `INSERT INTO physical_hydration (user_id, log_date, water_ml)
                     VALUES (?, ?, ?)`, [userId, log_date, water_ml || null]);
    } else {
      return res.status(400).json({ success: false, message: 'Unknown type' });
    }

    return res.json({ success: true });
  } catch (err) {
    console.error('physical log error:', err);
    return res.status(500).json({ success: false, message: 'Internal server error' });
  }
});

// GET /api/physical?action=analytics&days=14
// GET /api/physical?action=insights&days=14
router.get('/physical', authMiddleware, async (req, res) => {
  try {
    const action = req.query.action || 'analytics';
    const days = Math.max(1, Math.min(parseInt(req.query.days || '14', 10), 60));
    const userId = req.user.id;

    const since = new Date();
    since.setDate(since.getDate() - (days - 1));
    const sinceStr = since.toISOString().slice(0, 10);

    if (action === 'analytics') {
      const fitness = await all(db, `SELECT log_date, steps, workout_minutes, calories_burned
                                     FROM physical_fitness
                                     WHERE user_id=? AND log_date>=?
                                     ORDER BY log_date ASC`, [userId, sinceStr]);
      const nutrition = await all(db, `SELECT log_date, calories, protein_g, carbs_g, fat_g
                                       FROM physical_nutrition
                                       WHERE user_id=? AND log_date>=?
                                       ORDER BY log_date ASC`, [userId, sinceStr]);
      const sleep = await all(db, `SELECT log_date, hours, quality
                                   FROM physical_sleep
                                   WHERE user_id=? AND log_date>=?
                                   ORDER BY log_date ASC`, [userId, sinceStr]);
      const hydration = await all(db, `SELECT log_date, water_ml
                                       FROM physical_hydration
                                       WHERE user_id=? AND log_date>=?
                                       ORDER BY log_date ASC`, [userId, sinceStr]);
      return res.json({ success: true, fitness, nutrition, sleep, hydration });
    }

    if (action === 'insights') {
      // Simple insight heuristics based on recent data
      const fit = await all(db, `SELECT log_date, steps, calories_burned FROM physical_fitness WHERE user_id=? AND log_date>=? ORDER BY log_date ASC`, [userId, sinceStr]);
      const slp = await all(db, `SELECT log_date, hours FROM physical_sleep WHERE user_id=? AND log_date>=? ORDER BY log_date ASC`, [userId, sinceStr]);
      const hyd = await all(db, `SELECT log_date, water_ml FROM physical_hydration WHERE user_id=? AND log_date>=? ORDER BY log_date ASC`, [userId, sinceStr]);
      const insights = [];
      const avg = (arr) => arr.length ? (arr.reduce((a,b)=>a+b,0)/arr.length) : 0;
      const stepsArr = fit.map(x=> x.steps || 0);
      const sleepArr = slp.map(x=> x.hours || 0);
      const waterArr = hyd.map(x=> x.water_ml || 0);
      if (avg(stepsArr) < 7000) insights.push('Increase daily steps to reach at least 7,000–10,000. Consider a 20-min walk.');
      if (avg(sleepArr) < 7) insights.push('Aim for 7–8 hours of sleep. Try a consistent bedtime routine.');
      if (avg(waterArr) < 2000) insights.push('Hydration looks low. Target ~2–2.5L water daily.');
      if (!insights.length) insights.push('Great consistency! Keep up your current routine.');
      return res.json({ success: true, insights });
    }

    return res.status(400).json({ success: false, message: 'Unknown action' });
  } catch (err) {
    console.error('physical analytics/insights error:', err);
    return res.status(500).json({ success: false, message: 'Internal server error' });
  }
});

module.exports = router;
