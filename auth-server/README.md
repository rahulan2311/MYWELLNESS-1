# MyWellness Auth Server

JWT auth backend for the MyWellness app using Node.js, Express, SQLite, bcrypt, and CORS.

## Endpoints

- `GET /api/health` → `{ ok: true }`
- `POST /api/signup` → create user `{ name, email, password }`
- `POST /api/login` → returns `{ token }` for valid credentials
- `GET /api/userdata` → requires `Authorization: Bearer <token>`
- `POST /api/logout` → no-op on server; client should discard token

## Quick start (Windows PowerShell)

```powershell
# From the auth-server folder
Set-Location "c:/Users/rrahu/OneDrive/Desktop/mywellness/MyWellness-1/auth-server"

npm install
npm start
# Expected: ✅ Auth backend running on http://localhost:3000
```

SQLite database file is created at `auth-server/auth.sqlite` on first run with the `users` table:

```
users(id INTEGER PK, email TEXT UNIQUE, passwordHash TEXT, name TEXT, created_at DATETIME)
```

## Test with curl

```powershell
# Health
curl http://localhost:3000/api/health

# Signup (example)
$body = @{ name = "Alice"; email = "alice@example.com"; password = "Passw0rd!" } | ConvertTo-Json
curl -X POST http://localhost:3000/api/signup -H "Content-Type: application/json" -d $body

# Login
$body = @{ email = "alice@example.com"; password = "Passw0rd!" } | ConvertTo-Json
$login = curl -s -X POST http://localhost:3000/api/login -H "Content-Type: application/json" -d $body
$token = ($login.Content | ConvertFrom-Json).token

# User data
curl http://localhost:3000/api/userdata -H "Authorization: Bearer $token"
```

## CORS

Origins allowed:
- `http://localhost:8080`
- `http://127.0.0.1:8080`

These cover the Tomcat-served frontend (e.g., `/MyWellness-1/*`).

## Environment

- `PORT` (default `3000`)
- `JWT_SECRET` (default `mywellness_secret`) — set a strong value in production.

## Notes

- Passwords are hashed with `bcryptjs` (10 rounds).
- Email is unique; duplicate signup returns `400 { message: "Email already exists" }`.
- Frontend pages `signup.html`, `login.html`, and `dashboard.html` are already wired to these endpoints.