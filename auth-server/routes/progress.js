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

function all(sql, params = []) {
  return new Promise((resolve, reject) => {
    db.all(sql, params, (err, rows) => {
      if (err) return reject(err);
      resolve(rows);
    });
  });
}

// Utilities
function fmt(d){ const m=String(d.getMonth()+1).padStart(2,'0'); const dd=String(d.getDate()).padStart(2,'0'); return `${d.getFullYear()}-${m}-${dd}`; }
function dateRange(days){ const out=[]; const now=new Date(); for(let i=days-1;i>=0;i--){ const d=new Date(now); d.setDate(d.getDate()-i); out.push(fmt(d)); } return out; }
function weeksBack(n){ // n weeks including current, return [ {start,end,label} ... ] oldest->newest
  const out=[]; const now=new Date(); const day=now.getDay(); // 0=Sun
  const weekEnd = new Date(now); weekEnd.setDate(now.getDate() + (6 - day));
  for(let i=n-1;i>=0;i--){ const end=new Date(weekEnd); end.setDate(weekEnd.getDate() - i*7); const start=new Date(end); start.setDate(end.getDate()-6); out.push({ start: fmt(start), end: fmt(end), label: `W${n-i}` }); }
  return out;
}

function avg(arr){ return arr.length? (arr.reduce((a,b)=> a + (Number(b)||0), 0) / arr.length) : 0; }
function sum(arr){ return arr.reduce((a,b)=> a + (Number(b)||0), 0); }

// GET /api/progress?view=weekly|daily|monthly
router.get('/progress', authMiddleware, async (req, res) => {
  try {
    const userId = req.user.id;
    const view = (req.query.view||'weekly').toLowerCase();
    const days = view === 'monthly' ? 30 : 7; // daily uses 7-day trend too
    const labels = dateRange(days); // YYYY-MM-DD strings oldest->newest
    const since = labels[0];

    // Physical data per day
    const fitness = await all(`SELECT log_date, COALESCE(steps,0) steps FROM physical_fitness WHERE user_id=? AND log_date>=? ORDER BY log_date ASC`, [userId, since]);
    const sleep = await all(`SELECT log_date, COALESCE(hours,0) hours FROM physical_sleep WHERE user_id=? AND log_date>=? ORDER BY log_date ASC`, [userId, since]);
    const hydration = await all(`SELECT log_date, COALESCE(water_ml,0) water_ml FROM physical_hydration WHERE user_id=? AND log_date>=? ORDER BY log_date ASC`, [userId, since]);
    const nutrition = await all(`SELECT log_date, COALESCE(calories,0) calories, COALESCE(protein_g,0) protein_g, COALESCE(carbs_g,0) carbs_g, COALESCE(fat_g,0) fat_g FROM physical_nutrition WHERE user_id=? AND log_date>=? ORDER BY log_date ASC`, [userId, since]);
    const mental = await all(`SELECT log_date, COALESCE(stress_level,0) stress_level, mood FROM mental_logs WHERE user_id=? AND log_date>=? ORDER BY log_date ASC`, [userId, since]);
    const vitals = await all(`SELECT log_date, COALESCE(heart_rate,0) heart_rate, COALESCE(bmi,0) bmi, COALESCE(stress_level,0) stress_level FROM health_monitoring WHERE user_id=? AND log_date>=? ORDER BY log_date ASC`, [userId, since]);

    // Build per-day arrays aligned to labels
    const mapByDate = (rows, key) => { const m={}; rows.forEach(r => m[r.log_date]=Number(r[key])||0); return labels.map(d => m[d]||0); };
    const stepsArr = mapByDate(fitness, 'steps');
    const sleepArr = mapByDate(sleep, 'hours');
    const waterArr = mapByDate(hydration, 'water_ml');
    const calMap = (r)=>{ const m={}; r.forEach(x=> m[x.log_date]=Number(x.calories)||0); return labels.map(d=> m[d]||0); };
    const caloriesArr = calMap(nutrition);

    // Nutrient distribution average
    const prot = nutrition.map(x=> Number(x.protein_g)||0);
    const carbs = nutrition.map(x=> Number(x.carbs_g)||0);
    const fat = nutrition.map(x=> Number(x.fat_g)||0);
    const protAvg = avg(prot), carbsAvg = avg(carbs), fatAvg = avg(fat);

    // Progress vs default targets
    const stepsTarget = 10000, sleepTarget = 8, waterTarget = 2000; // per day
    const totalSteps = sum(stepsArr), totalSleep = sum(sleepArr), totalWater = sum(waterArr);
    const denom = Math.max(1, days);
    const progress = {
      steps_progress: (totalSteps / (stepsTarget * denom)) * 100,
      sleep_progress: (totalSleep / (sleepTarget * denom)) * 100,
      water_progress: (totalWater / (waterTarget * denom)) * 100
    };

    // Health score (reuse logic similar to healthMonitoring insights)
    const hrAvg = avg(vitals.map(v=> v.heart_rate));
    const bmiAvg = avg(vitals.map(v=> v.bmi));
    const stressAvgHM = avg(vitals.map(v=> v.stress_level));
    const hrScore = Math.max(0, 100 - Math.abs(70 - hrAvg) * 2);
    const bmiScore = Math.max(0, 100 - Math.abs(22 - bmiAvg) * 6);
    const stressScore = Math.max(0, 100 - (stressAvgHM * 8));
    const health_score = Math.round((hrScore * .4) + (bmiScore * .4) + (stressScore * .2));

    // Insights
    const insights = [];
    const stepsAvg = avg(stepsArr);
    const sleepAvg = avg(sleepArr);
    const waterAvg = avg(waterArr);
    const stressAvgMental = avg(mental.map(m=> m.stress_level));
    if (stepsAvg < 7000) insights.push('Increase daily steps towards 7k–10k. Consider a brisk 20‑min walk.');
    if (sleepAvg < 7) insights.push('Sleep averages under 7h. Aim for 7–8h with a consistent bedtime.');
    if (waterAvg < 2000) insights.push('Hydration is low. Target ~2–2.5L water per day.');
    if (stressAvgMental >= 7) insights.push('Stress has been high; try brief mindfulness breaks.');
    if (!insights.length) insights.push('Solid consistency! Keep your routine going.');

    // Highlights & badges
    const bestSteps = fitness.slice().sort((a,b)=> (b.steps||0)-(a.steps||0))[0];
    const longestSleep = sleep.slice().sort((a,b)=> (b.hours||0)-(a.hours||0))[0];
    const topHyd = hydration.slice().sort((a,b)=> (b.water_ml||0)-(a.water_ml||0))[0];
    const moodFreq={}; mental.forEach(m=>{ if(m.mood){ moodFreq[m.mood]=(moodFreq[m.mood]||0)+1; } });
    const mostMood = Object.entries(moodFreq).sort((a,b)=> b[1]-a[1])[0]?.[0];
    const highlights = [];
    if(bestSteps) highlights.push(`Best steps day: ${bestSteps.log_date} — ${bestSteps.steps} steps`);
    if(longestSleep) highlights.push(`Longest sleep: ${longestSleep.hours} h on ${longestSleep.log_date}`);
    if(topHyd) highlights.push(`Top hydration: ${topHyd.water_ml} ml on ${topHyd.log_date}`);
    if(mostMood) highlights.push(`Most frequent mood: ${mostMood}`);

    const badges = [];
    if (progress.steps_progress >= 100) badges.push('Step Goal Achiever');
    if (progress.sleep_progress >= 100) badges.push('Sleep Champion');
    if (progress.water_progress >= 100) badges.push('Hydration Hero');

    const quote = 'Small steps daily build big results.';

    // Weekly bars: last 4 weeks (including current)
    const wk = weeksBack(4);
    const weeklyLabels = wk.map(w=> w.label);
    const weeklySteps = [];
    const weeklySleep = [];
    const weeklyWater = [];
    for(const w of wk){
      const rowsSteps = await all(`SELECT COALESCE(SUM(steps),0) s FROM physical_fitness WHERE user_id=? AND log_date BETWEEN ? AND ?`, [userId, w.start, w.end]);
      const rowsSleep = await all(`SELECT COALESCE(SUM(hours),0) s FROM physical_sleep WHERE user_id=? AND log_date BETWEEN ? AND ?`, [userId, w.start, w.end]);
      const rowsWater = await all(`SELECT COALESCE(SUM(water_ml),0) s FROM physical_hydration WHERE user_id=? AND log_date BETWEEN ? AND ?`, [userId, w.start, w.end]);
      weeklySteps.push(Number(rowsSteps[0]?.s||0));
      weeklySleep.push(Number(rowsSleep[0]?.s||0));
      weeklyWater.push(Number(rowsWater[0]?.s||0));
    }

    return res.json({
      progress,
      health_score,
      insights,
      highlights,
      badges,
      quote,
      charts: {
        steps:   { labels, data: stepsArr },
        sleep:   { labels, data: sleepArr },
        calories:{ labels, data: caloriesArr },
        water:   { labels, data: waterArr }
      },
      nutrients: {
        labels: ['Protein','Carbs','Fat'],
        data: [Number(protAvg.toFixed(2)), Number(carbsAvg.toFixed(2)), Number(fatAvg.toFixed(2))]
      },
      weeklyBars: {
        labels: weeklyLabels,
        steps: weeklySteps,
        sleep: weeklySleep,
        water: weeklyWater
      }
    });
  } catch (err) {
    console.error('progress analytics error:', err);
    return res.status(500).json({ message: 'Internal server error' });
  }
});

module.exports = router;
