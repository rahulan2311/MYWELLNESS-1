# E2E test: signup, login, log a mood, fetch logs and AI insights
$e = 'mw' + (Get-Random -Minimum 10000 -Maximum 99999) + '@example.com'
$signup = @{ email=$e; password='P@ssw0rd!'; name='MW User' } | ConvertTo-Json -Compress
$login = @{ email=$e; password='P@ssw0rd!' } | ConvertTo-Json -Compress
$null = Invoke-RestMethod -Uri http://localhost:3000/api/signup -Method Post -ContentType 'application/json' -Body $signup
$lr = Invoke-RestMethod -Uri http://localhost:3000/api/login -Method Post -ContentType 'application/json' -Body $login
$t = $lr.token
if (-not $t) { Write-Error 'Token missing'; exit 1 }
$headers = @{ Authorization = ('Bearer ' + $t) }
$today = Get-Date -Format 'yyyy-MM-dd'
$payload = @{ date=$today; mood='Happy'; stressLevel=6; notes='Felt a bit tense before exam, better after walk' } | ConvertTo-Json -Compress
$save = Invoke-RestMethod -Uri http://localhost:3000/api/mood/log -Method Post -Headers $headers -ContentType 'application/json' -Body $payload
$get = Invoke-RestMethod -Uri http://localhost:3000/api/mood/get?days=7 -Headers $headers
$ai = Invoke-RestMethod -Uri http://localhost:3000/api/ai/insights -Method Post -Headers $headers -ContentType 'application/json' -Body (@{} | ConvertTo-Json -Compress)
Write-Host "EMAIL=$e"
$save | ConvertTo-Json -Compress
if ($get -is [array]) { $get[0] | ConvertTo-Json -Compress } else { $get | ConvertTo-Json -Compress }
$ai | ConvertTo-Json -Compress
