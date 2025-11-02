# Dev helper: starts backend (Node) and frontend (static server) in separate PowerShell windows
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$repo = Split-Path -Parent $root

# Start backend
$backend = Join-Path $repo 'auth-server'
Start-Process powershell.exe -ArgumentList "-NoProfile -ExecutionPolicy Bypass -Command cd '$backend'; npm.cmd start" -WindowStyle Normal -WorkingDirectory $backend

# Start frontend
$frontend = Join-Path $repo 'webapp'
Start-Process powershell.exe -ArgumentList "-NoProfile -ExecutionPolicy Bypass -Command cd '$frontend'; npx.cmd http-server -p 8080 -c-1" -WindowStyle Normal -WorkingDirectory $frontend

Write-Host "Launched backend at http://localhost:3000 and frontend at http://localhost:8080 in separate windows."
