# E2E test: signup, login, save daily vitals, fetch latest + analytics
$e = 'hm' + (Get-Random -Minimum 10000 -Maximum 99999) + '@example.com'
$signup = @{ email=$e; password='P@ssw0rd!'; name='Health User' } | ConvertTo-Json -Compress
$login = @{ email=$e; password='P@ssw0rd!' } | ConvertTo-Json -Compress
$null = Invoke-RestMethod -Uri http://localhost:3000/api/signup -Method Post -ContentType 'application/json' -Body $signup
$lr = Invoke-RestMethod -Uri http://localhost:3000/api/login -Method Post -ContentType 'application/json' -Body $login
$t = $lr.token
if (-not $t) { Write-Error 'Token missing'; exit 1 }
$headers = @{ Authorization = ('Bearer ' + $t) }
$today = Get-Date -Format 'yyyy-MM-dd'
$body = "action=log&log_date=$today&heart_rate=76&weight=56&height=172&stress_level=2&blood_pressure=120/80&body_temp=36.7"
$save = Invoke-RestMethod -Uri http://localhost:3000/api/health-monitoring -Method Post -Headers $headers -ContentType 'application/x-www-form-urlencoded' -Body $body
$latest = Invoke-RestMethod -Uri "http://localhost:3000/api/health-monitoring?action=latest" -Headers $headers
$analytics = Invoke-RestMethod -Uri "http://localhost:3000/api/health-monitoring?action=analytics&days=7" -Headers $headers
Write-Host "EMAIL=$e"
$save | ConvertTo-Json -Compress
$latest.latest | ConvertTo-Json -Compress
$analytics.labels | ConvertTo-Json -Compress
$analytics.heart_rate | ConvertTo-Json -Compress
