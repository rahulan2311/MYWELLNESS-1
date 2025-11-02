# Smoke test: signup, login, and fetch userdata
$e = 'test' + (Get-Random -Minimum 10000 -Maximum 99999) + '@example.com'
$signupObj = @{ email=$e; password='P@ssw0rd!'; name='Test User' }
$loginObj = @{ email=$e; password='P@ssw0rd!' }
$signupJson = $signupObj | ConvertTo-Json -Compress
$loginJson = $loginObj | ConvertTo-Json -Compress

$sr = Invoke-RestMethod -Uri http://localhost:3000/api/signup -Method Post -ContentType 'application/json' -Body $signupJson
$lr = Invoke-RestMethod -Uri http://localhost:3000/api/login -Method Post -ContentType 'application/json' -Body $loginJson
$t = $lr.token
if (-not $t) {
  Write-Output 'TOKEN_MISSING'
  $lr | ConvertTo-Json -Compress
  exit 1
}
$headers = @{ Authorization = ('Bearer {0}' -f $t) }
$ur = Invoke-RestMethod -Uri http://localhost:3000/api/userdata -Headers $headers

Write-Output ("EMAIL=" + $e)
Write-Output ("TOKEN_LEN=" + $t.Length)
$ur | ConvertTo-Json -Compress
