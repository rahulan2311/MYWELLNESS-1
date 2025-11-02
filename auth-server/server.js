const express = require('express');
const cors = require('cors');
const authRoutes = require('./routes/auth');
const physicalRoutes = require('./routes/physical');
const healthMonitoringRoutes = require('./routes/healthMonitoring');
const mentalRoutes = require('./routes/mental');
const progressRoutes = require('./routes/progress');
const goalsRoutes = require('./routes/goals');

const PORT = process.env.PORT || 3000;

const app = express();
app.use(express.json());
app.use(express.urlencoded({ extended: true }));

// Allow browser pages from configured origins
const defaultOrigins = [
  'http://localhost:8080',
  'http://127.0.0.1:8080'
];
const envOrigins = (process.env.FRONTEND_ORIGINS || '')
  .split(',')
  .map(s => s.trim())
  .filter(Boolean);
const allowedOrigins = [...new Set([...defaultOrigins, ...envOrigins])];
app.use(cors({ origin: allowedOrigins, methods: ['GET', 'POST', 'PUT', 'DELETE', 'OPTIONS'] }));

app.get('/api/health', (_, res) => res.json({ ok: true }));

app.use('/api', authRoutes);
app.use('/api', physicalRoutes);
app.use('/api', healthMonitoringRoutes);
app.use('/api', mentalRoutes);
app.use('/api', progressRoutes);
app.use('/api', goalsRoutes);

app.listen(PORT, () => {
  console.log(`✅ Auth backend running on http://localhost:${PORT}`);
});
