param(
  [string]$WebappPath = $env:TOMCAT_WEBAPP
)

if (-not $WebappPath -or -not (Test-Path $WebappPath)) {
  Write-Host "Usage: .\scripts\deploy-static.ps1 -WebappPath 'C:\\Path\\To\\Tomcat\\webapps\\MyWellness'" -ForegroundColor Yellow
  exit 1
}

$files = @(
  @{ src = "webapp/goal-setting.html";  dst = Join-Path $WebappPath "goal-setting.html" },
  @{ src = "webapp/access-24x7.html";   dst = Join-Path $WebappPath "access-24x7.html" },
  @{ src = "webapp/services.html";      dst = Join-Path $WebappPath "services.html" }
)

foreach ($f in $files) {
  if (-not (Test-Path $f.src)) { Write-Host "Missing $($f.src). Run from project root." -ForegroundColor Red; exit 1 }
}

foreach ($f in $files) {
  Copy-Item -Force $f.src $f.dst
  Write-Host ("Copied {0} -> {1}" -f $f.src, $f.dst)
}

Write-Host "Done. No restart required for static files." -ForegroundColor Green
Write-Host "Try: http://localhost:8080/$(Split-Path -Leaf $WebappPath)/goal-setting.html"
Write-Host "     http://localhost:8080/$(Split-Path -Leaf $WebappPath)/access-24x7.html"