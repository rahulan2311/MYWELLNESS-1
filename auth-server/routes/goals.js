const express = require('express');
const jwt = require('jsonwebtoken');
const { getDb } = require('../db');

const router = express.Router();
const db = getDb();
const JWT_SECRET = process.env.JWT_SECRET || 'mywellness_secret';

function auth(req, res, next){
  const h = req.headers.authorization || '';
  const t = h.startsWith('Bearer ') ? h.slice(7) : null;
  if(!t) return res.status(401).json({ message: 'Missing token' });
  try{
    const d = jwt.verify(t, JWT_SECRET);
    req.user = d; next();
  }catch(e){ return res.status(403).json({ message: 'Invalid or expired token' }); }
}

// Helpers to get latest values for progress computation
function getLatestSingle(db, sql, params){
  return new Promise((resolve)=>{
    db.get(sql, params, (err, row)=>{ if(err){ resolve(null); } else { resolve(row||null); } });
  });
}
function all(db, sql, params){
  return new Promise((resolve)=>{ db.all(sql, params, (err, rows)=> resolve(err? [] : (rows||[]))); });
}
function run(db, sql, params){
  return new Promise((resolve, reject)=>{ db.run(sql, params, function(err){ if(err) reject(err); else resolve(this); }); });
}

async function computeProgressForGoal(userId, g){
  const name = (g.goal_name||'').toLowerCase();
  let progress = Number(g.progress||0);
  try{
    if(name==='steps'){
      const row = await getLatestSingle(db, `SELECT steps FROM physical_fitness WHERE user_id=? ORDER BY log_date DESC LIMIT 1`, [userId]);
      if(row && row.steps!=null) progress = Number(row.steps);
    }else if(name==='sleep'){
      const row = await getLatestSingle(db, `SELECT hours FROM physical_sleep WHERE user_id=? ORDER BY log_date DESC LIMIT 1`, [userId]);
      if(row && row.hours!=null) progress = Number(row.hours);
    }else if(name==='calories'){
      const row = await getLatestSingle(db, `SELECT calories FROM physical_nutrition WHERE user_id=? ORDER BY log_date DESC LIMIT 1`, [userId]);
      if(row && row.calories!=null) progress = Number(row.calories);
    }else if(name==='water'){
      const row = await getLatestSingle(db, `SELECT water_ml FROM physical_hydration WHERE user_id=? ORDER BY log_date DESC LIMIT 1`, [userId]);
      if(row && row.water_ml!=null) progress = Number(row.water_ml)/1000.0; // liters
    }
  }catch{}
  const target = Number(g.target_value||0) || 0;
  const percent = target>0 ? (progress/target)*100 : 0;
  let status = 'active';
  if(name==='calories' && target>0){
    const diff = Math.abs(progress-target)/target;
    status = diff<=0.1 ? 'on track' : (progress<target? 'below' : 'above');
  }else if(target>0){
    status = percent>=100 ? 'completed' : 'in progress';
  }
  let message = '';
  if(name==='steps') message = percent>=100? 'Great job hitting your step goal!' : 'Aim for steady walking breaks through the day.';
  if(name==='sleep') message = percent>=100? 'Solid sleep—keep your wind-down routine.' : 'Prioritize 7–8 hours of sleep for recovery.';
  if(name==='water') message = percent>=100? 'Hydration on point—sip steadily.' : 'Carry a bottle; sip every hour.';
  if(name==='calories') message = status==='on track'? 'Calorie intake looks balanced.' : (progress<target? 'Consider nutrient-dense snacks if needed.' : 'Stay mindful—avoid overshooting late in the day.');

  return {
    goal_id: g.goal_id,
    goal_name: g.goal_name,
    target_value: target,
    progress,
    percent,
    status,
    message
  };
}

// GET /api/goals (list) or suggestions
router.get('/goals', auth, async (req, res) => {
  try{
    const userId = req.user.id;
    const action = (req.query.action||'').toLowerCase();
    if(action==='suggest'){
      // Build suggestions based on recent averages
      const days = Number(req.query.days||7) || 7;
      const since = new Date(); since.setDate(since.getDate()-days);
      const sinceStr = since.toISOString().slice(0,10);
      const [fit, slp, nut, hyd] = await Promise.all([
        all(db, `SELECT steps FROM physical_fitness WHERE user_id=? AND log_date>=?`, [userId, sinceStr]),
        all(db, `SELECT hours FROM physical_sleep WHERE user_id=? AND log_date>=?`, [userId, sinceStr]),
        all(db, `SELECT calories FROM physical_nutrition WHERE user_id=? AND log_date>=?`, [userId, sinceStr]),
        all(db, `SELECT water_ml FROM physical_hydration WHERE user_id=? AND log_date>=?`, [userId, sinceStr])
      ]);
      const avg = (arr, key)=> arr.length? (arr.reduce((a,b)=> a+Number(b[key]||0),0)/arr.length) : 0;
      const avgSteps = avg(fit,'steps');
      const avgSleep = avg(slp,'hours');
      const avgCal = avg(nut,'calories');
      const avgWaterL = avg(hyd,'water_ml')/1000.0;
      const roundTo = (n, m)=> Math.round(n/m)*m;
      const suggestions = [];
      if(avgSteps>0) suggestions.push({ goal_name:'steps', label:'Steps', suggested_value: Math.min(12000, Math.max(6000, roundTo(avgSteps*1.1, 500))) });
      else suggestions.push({ goal_name:'steps', label:'Steps', suggested_value: 8000 });
      suggestions.push({ goal_name:'sleep', label:'Sleep', suggested_value: Math.min(8, Math.max(7, avgSleep||7.5)) });
      suggestions.push({ goal_name:'water', label:'Hydration', suggested_value: Math.min(3.5, Math.max(2.0, avgWaterL||2.5)) });
      if(avgCal>0) suggestions.push({ goal_name:'calories', label:'Calories', suggested_value: roundTo(avgCal, 50) });
      else suggestions.push({ goal_name:'calories', label:'Calories', suggested_value: 2000 });
      return res.json({ success:true, suggestions });
    }

    db.all(`SELECT * FROM goals WHERE user_id=? ORDER BY created_at DESC`, [userId], async (err, rows)=>{
      if(err) return res.status(500).json({ message:'DB error' });
      const results = [];
      for(const g of rows){ results.push(await computeProgressForGoal(userId, g)); }
      // Build AI-style motivation nudges
      const days = Number(req.query.days||7) || 7;
      const since = new Date(); since.setDate(since.getDate()-days);
      const sinceStr = since.toISOString().slice(0,10);
      const [fit, slp, nut, hyd, hm] = await Promise.all([
        all(db, `SELECT log_date,steps FROM physical_fitness WHERE user_id=? AND log_date>=? ORDER BY log_date DESC`, [userId, sinceStr]),
        all(db, `SELECT log_date,hours FROM physical_sleep WHERE user_id=? AND log_date>=? ORDER BY log_date DESC`, [userId, sinceStr]),
        all(db, `SELECT log_date,calories FROM physical_nutrition WHERE user_id=? AND log_date>=? ORDER BY log_date DESC`, [userId, sinceStr]),
        all(db, `SELECT log_date,water_ml FROM physical_hydration WHERE user_id=? AND log_date>=? ORDER BY log_date DESC`, [userId, sinceStr]),
        all(db, `SELECT log_date,stress_level FROM health_monitoring WHERE user_id=? AND log_date>=? ORDER BY log_date DESC`, [userId, sinceStr])
      ]);
      const avg = (arr, key)=> arr.length? (arr.reduce((a,b)=> a+Number(b[key]||0),0)/arr.length) : 0;
      const avgSteps = avg(fit,'steps');
      const avgSleep = avg(slp,'hours');
      const avgCal = avg(nut,'calories');
      const avgWaterL = avg(hyd,'water_ml')/1000.0;
      const avgStress = avg(hm,'stress_level');
      const motivation = [];
      // From goals progress
      for(const gr of results){
        const n = (gr.goal_name||'').toLowerCase();
        const pct = Math.round(gr.percent||0);
        if(n==='steps'){
          if(pct>=100) motivation.push('You hit your steps goal—awesome momentum. Consider a gentle 5–10% increase next week.');
          else if(pct>=60) motivation.push('You are '+pct+'% to your steps goal—an easy 10–15 minute walk can close the gap.');
          else motivation.push('Your steps are warming up. Try brief walking breaks after meals to build to your goal.');
        }
        if(n==='sleep'){
          if(pct>=100) motivation.push('Sleep goal met—keep your wind‑down routine consistent.');
          else motivation.push('Sleep is under target; a 30‑minute earlier wind‑down can help you reach your goal.');
        }
        if(n==='water'){
          if(pct>=100) motivation.push('Hydration on point—carry that momentum through the day.');
          else motivation.push('Keep a bottle within reach; small, frequent sips will help you reach your hydration goal.');
        }
        if(n==='calories'){
          if(gr.status==='on track') motivation.push('Calories look balanced—nice pacing today.');
          else if(gr.progress>gr.target_value) motivation.push('Calorie intake is above target—plan a lighter dinner or a mindful snack.');
          else motivation.push('You are below calorie target—consider a nutrient‑dense snack if needed.');
        }
      }
      // From recent averages (progress analytics vibe)
      if(avgSleep && avgSleep<7) motivation.push('Your average sleep is under 7h—aim for a consistent bedtime to boost recovery.');
      if(avgWaterL && avgWaterL<2.0) motivation.push('Hydration is low—set a simple reminder to sip every hour.');
      if(avgSteps && avgSteps<6000) motivation.push('Daily steps are trending low—try a short post‑meal walk to lift your baseline.');
      if(avgStress && avgStress>=7) motivation.push('Stress has been elevated—try a 1‑minute breathing break to reset.');
      // Keep list concise & unique-ish
      const seen = new Set();
      const uniqueMotivation = motivation.filter(m=>{ if(seen.has(m)) return false; seen.add(m); return true; }).slice(0,6);

      const quotes = [
        'Small steps make big changes.',
        'Progress, not perfection.',
        'Consistency beats intensity.',
        'You\'re stronger than you think.'
      ];
      res.json({ success:true, goals: results, motivation: uniqueMotivation, quotes });
    });
  }catch(e){
    console.error('GET /goals error', e);
    res.status(500).json({ message:'Internal server error' });
  }
});

// POST /api/goals (create)
router.post('/goals', auth, async (req, res) => {
  try{
    const userId = req.user.id;
    // Support x-www-form-urlencoded and JSON
    const body = req.body || {};
    const goal_name = (body.goal_name || '').toLowerCase();
    const target_value = Number(body.target_value);
    if(!goal_name || !Number.isFinite(target_value) || target_value<=0){
      return res.status(400).json({ message:'Invalid goal_name or target_value' });
    }
    await run(db, `INSERT INTO goals (user_id, goal_name, target_value) VALUES (?,?,?)`, [userId, goal_name, target_value]);
    res.json({ success:true, message:'Goal created' });
  }catch(e){
    console.error('POST /goals error', e); res.status(500).json({ message:'Internal server error' });
  }
});

// PUT /api/goals?goal_id=...&progress=...
router.put('/goals', auth, async (req, res) => {
  try{
    const userId = req.user.id;
    const goal_id = Number(req.query.goal_id || req.body.goal_id);
    const progress = Number(req.query.progress || req.body.progress);
    if(!Number.isFinite(goal_id)) return res.status(400).json({ message:'Missing goal_id' });
    if(!Number.isFinite(progress) || progress<0) return res.status(400).json({ message:'Invalid progress' });
    await run(db, `UPDATE goals SET progress=?, updated_at=CURRENT_TIMESTAMP WHERE goal_id=? AND user_id=?`, [progress, goal_id, userId]);
    res.json({ success:true, message:'Updated' });
  }catch(e){ console.error('PUT /goals error', e); res.status(500).json({ message:'Internal server error' }); }
});

// DELETE /api/goals?goal_id=...
router.delete('/goals', auth, async (req, res) => {
  try{
    const userId = req.user.id;
    const goal_id = Number(req.query.goal_id || req.body.goal_id);
    if(!Number.isFinite(goal_id)) return res.status(400).json({ message:'Missing goal_id' });
    await run(db, `DELETE FROM goals WHERE goal_id=? AND user_id=?`, [goal_id, userId]);
    res.json({ success:true, message:'Deleted' });
  }catch(e){ console.error('DELETE /goals error', e); res.status(500).json({ message:'Internal server error' }); }
});

module.exports = router;
