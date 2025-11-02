# E2E test: signup, login, log fitness, fetch analytics
$e = 'phys' + (Get-Random -Minimum 10000 -Maximum 99999) + '@example.com'
$signup = @{ email=$e; password='P@ssw0rd!'; name='Phys User' } | ConvertTo-Json -Compress
$login = @{ email=$e; password='P@ssw0rd!' } | ConvertTo-Json -Compress
$null = Invoke-RestMethod -Uri http://localhost:3000/api/signup -Method Post -ContentType 'application/json' -Body $signup
$lr = Invoke-RestMethod -Uri http://localhost:3000/api/login -Method Post -ContentType 'application/json' -Body $login
$t = $lr.token
if (-not $t) { Write-Error 'Token missing'; exit 1 }
$headers = @{ Authorization = ('Bearer ' + $t) }
$today = Get-Date -Format 'yyyy-MM-dd'
$body = "action=log&type=fitness&log_date=$today&steps=6500&workout_minutes=30&calories_burned=220"
$save = Invoke-RestMethod -Uri http://localhost:3000/api/physical -Method Post -Headers $headers -ContentType 'application/x-www-form-urlencoded' -Body $body
$analytics = Invoke-RestMethod -Uri "http://localhost:3000/api/physical?action=analytics&days=14" -Headers $headers

Write-Host "EMAIL=$e"
$save | ConvertTo-Json -Compress
$analytics.fitness | Select-Object -Last 1 | ConvertTo-Json -Compress
