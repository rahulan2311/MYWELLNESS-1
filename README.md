# MyWellness

MyWellness is a full‑stack personal wellness platform that unifies physical and mental tracking with goal setting and AI‑style insights. It helps users log daily health signals (steps, sleep, hydration, nutrition, vitals, stress, mood), view progress analytics, set goals, and get contextual motivation nudges to build consistent habits.

The active backend is a Node.js/Express API with SQLite and JWT auth. A static frontend (HTML/CSS/JS + Chart.js) consumes these APIs. The repository also contains an earlier Java Servlets + MySQL implementation kept for reference (see Appendix).

## Features
- Account and security
  - Signup, login (JWT), logout; bcrypt‑secured passwords; CORS and health checks
- Physical wellness
  - Fitness: steps, workout minutes, calories burned
  - Nutrition: calories, macros (protein/carbs/fat)
  - Sleep: hours, quality; Hydration: water intake (ml)
  - Health monitoring: heart rate, weight/height, BMI, stress, blood pressure, temperature
- Mental wellness
  - Daily mood, stress level, notes; 7‑day insights with friendly guidance
- Progress analytics
  - Multi‑domain trend charts, highlights/badges, simple health score, weekly summaries
- Goals engine
  - CRUD for goals (steps, sleep, calories, water) with live progress from latest logs
  - Suggestions based on recent averages; motivation nudges blended with analytics
- Frontend experience
  - Responsive UI, dynamic auth header, per‑page guards, persistent token

## Repository structure
```
auth-server/                 # Node.js/Express backend (active)
  server.js                  # App entry (port 3000), CORS, routes
  db.js                      # SQLite schema (file: auth-server/auth.sqlite)
  routes/                    # REST endpoints (auth, physical, mental, health-monitoring, progress, goals)
  models/userModel.js        # User model helpers

webapp/                      # Static frontend (served locally with http-server)
  index.html, *.html         # Pages (login, signup, dashboard, physical, mental, goals, analytics,...)
  js/config.js               # window.API_BASE (defaults to http://localhost:3000/api)
  js/auth-header.js          # Shared header (user name, logout), token handling
  css/                       # Styles; Chart.js via CDN

scripts/
  dev.ps1                    # Start backend (3000) + frontend (8080) in separate PowerShell windows
  test-*.ps1                 # Smoke/E2E tests for auth, mental, physical, health-monitoring

# Legacy Java backend (kept for reference)
backend/, src/, pom.xml, target/, db/  # See Appendix for Tomcat/MySQL path
```

## Quickstart (Windows/PowerShell)
1) Start both servers (opens two windows):
```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\dev.ps1
```
2) Open the app: http://localhost:8080/

3) Health check: http://localhost:3000/api/health → `{ "ok": true }`

Notes
- The frontend talks to the backend via `window.API_BASE` in `webapp/js/config.js` (defaults to `http://localhost:3000/api`). This prevents 405 errors that happen if requests accidentally hit the static server.
- Keep both PowerShell windows open; closing them stops ports 3000/8080.

## Frontend pages (webapp/)
- `index.html` — landing; header shows auth state
- `login.html`, `signup.html` — authentication; token saved in localStorage
- `dashboard.html` — overview of recent logs and charts
- `physical.html` — forms to log steps, nutrition, sleep, hydration
- `health-monitoring.html` — vitals (heart rate, BMI, stress, etc.) with analytics/insights
- `mental_wellness.html` — log mood/stress/notes; get AI‑style insights
- `mental_wellness_breakdown.html` — detail trends
- `progress-analytics.html` — unified progress, weekly bars, health score, highlights/badges
- `goal-setting.html` — create/manage goals; see suggestions and motivation

Auth header (`js/auth-header.js`) renders the user name and logout; pages that require auth guard redirect to `login.html` if no token exists.

## Backend (Node/Express) API
Base URL: `http://localhost:3000/api`

Auth
- POST `/signup` { email, password, name }
- POST `/login` { email, password } → { token }
- GET `/userdata` (Bearer token) → { id, email, name }
- POST `/logout` → instructs client to discard token

Mental wellness
- POST `/mood/log` (Bearer) { date: YYYY‑MM‑DD, mood: Stressed|Sad|Calm|Happy|Excited, stressLevel?, notes? } (upsert by date)
- GET `/mood/get?days=30` (Bearer) → [{ date, mood, stressLevel, notes }]
- POST `/ai/insights` (Bearer) → { message } (uses last 7 days server data)

Physical tracking
- POST `/physical` (Bearer + x‑www‑form‑urlencoded)
  - `action=log&type=fitness|nutrition|sleep|hydration&log_date=YYYY-MM-DD&...`
- GET `/physical?action=analytics&days=14` (Bearer) → { fitness, nutrition, sleep, hydration }
- GET `/physical?action=insights&days=14` (Bearer) → { insights }

Health monitoring
- POST `/health-monitoring` (Bearer + x‑www‑form‑urlencoded)
  - `action=log&log_date=YYYY-MM-DD&heart_rate&weight&height&stress_level&blood_pressure&body_temp`
- GET `/health-monitoring?action=latest` (Bearer)
- GET `/health-monitoring?action=analytics&days=7` (Bearer)
- GET `/health-monitoring?action=insights&days=7` (Bearer)
- GET `/health-monitoring?action=alerts&days=7` (Bearer)

Progress analytics
- GET `/progress?view=weekly|daily|monthly` (Bearer) → progress %, health_score, insights, charts, nutrients, weeklyBars, highlights, badges

Goals
- GET `/goals` (Bearer) → { goals:[{ goal_id, goal_name, target_value, progress, percent, status, message }], motivation:[...], quotes:[...] }
- GET `/goals?action=suggest&days=7` (Bearer) → suggested targets from recent averages
- POST `/goals` (Bearer) { goal_name: steps|sleep|calories|water, target_value: number }
- PUT `/goals?goal_id=..&progress=..` (Bearer) → update progress
- DELETE `/goals?goal_id=..` (Bearer) → delete goal

## Data model (SQLite)
- `users` (id, email UNIQUE, passwordHash, name, created_at)
- `mental_logs` (user_id, log_date UNIQUE per user, mood, stress_level, notes)
- `health_monitoring` (user_id, log_date UNIQUE per user, heart_rate, weight_kg, height_cm, bmi, stress_level, blood_pressure, body_temp)
- `physical_fitness` (user_id, log_date, steps, workout_minutes, calories_burned)
- `physical_nutrition` (user_id, log_date, calories, protein_g, carbs_g, fat_g)
- `physical_sleep` (user_id, log_date, hours, quality)
- `physical_hydration` (user_id, log_date, water_ml)
- `goals` (goal_id, user_id, goal_name, target_value, progress, status, created_at, updated_at)

## Scripts
- Start dev (Node + static site): `scripts/dev.ps1`
- Smoke tests (PowerShell):
  - `scripts/test-auth.ps1` — signup/login/userdata
  - `scripts/test-mental.ps1` — mood log + AI insights
  - `scripts/test-physical.ps1` — fitness log + analytics
  - `scripts/test-health-monitoring.ps1` — vitals + latest/analytics

## Configuration
- `JWT_SECRET` — override default in production
- `FRONTEND_ORIGINS` — comma‑separated extra origins for CORS (in addition to http://localhost:8080)
- Frontend API base — set `window.API_BASE` (see `webapp/js/config.js`)

## Troubleshooting
- 405 Method Not Allowed on login/logging
  - Requests are likely going to the static server (8080) instead of the API (3000). Ensure `window.API_BASE` is `http://localhost:3000/api`.
- ERR_CONNECTION_REFUSED
  - Keep both backend and frontend PowerShell windows open
  - Check ports: `netstat -ano | findstr ":3000"` and `:8080` and kill conflicting PIDs
  - Allow Node.js and http-server through Windows Firewall
- CORS errors
  - Make sure you access the frontend via http://localhost:8080 (matches allowed origins), or add your origin to `FRONTEND_ORIGINS`

## Deployment notes
- Backend can be containerized or hosted on managed Node platforms; SQLite can be swapped for a managed DB (PostgreSQL/MySQL) with minimal changes
- Frontend is static; host on any static server or CDN; set `window.API_BASE` to your public API URL

---

## Appendix: Legacy Java Servlets + MySQL (Tomcat)
This repository retains an earlier implementation using Java Servlets/JSP + MySQL. If you need to run it, use the outline below (details kept from the original README):

### Tech Stack (legacy)
- Frontend: HTML5, CSS3, vanilla JS
- Backend: Java Servlets (javax.servlet / jakarta.servlet)
- Database: MySQL (`db/schema.sql`)
- Server: Apache Tomcat 9/10/10.1

### Structure (legacy)
```
webapp/                      # Static site + WEB-INF/web.xml
backend/src/com/mywellness/  # Java sources (servlets, DAO)
db/schema.sql                # MySQL schema
```

### Setup (legacy, abbreviated)
1) Install JDK, MySQL, Tomcat; place MySQL Connector/J in `%CATALINA_HOME%/lib`
2) Compile sources into `webapp/WEB-INF/classes` with servlet + mysql jars on classpath
3) Deploy `webapp` to Tomcat (`webapps/MyWellness`) and open `http://localhost:8080/MyWellness/`

Passwords in the legacy branch used SHA‑256+salt; for production prefer BCrypt/Argon2.
