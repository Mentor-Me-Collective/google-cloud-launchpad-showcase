$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$backend = Join-Path $root 'backend'
$python = Join-Path $backend '.venv\Scripts\python.exe'
$env:SHELF_SENSE_LOCAL_AUTH = 'true'
$proc = Start-Process -FilePath $python -ArgumentList '-m','uvicorn','app.main:app','--host','127.0.0.1','--port','8000' -WorkingDirectory $backend -WindowStyle Hidden -PassThru
try {
  Start-Sleep -Seconds 2
  $health = Invoke-RestMethod 'http://127.0.0.1:8000/health'
  $login = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8000/auth/local' -ContentType 'application/json' -Body (@{ email = 'owner@example.com' } | ConvertTo-Json)
  $headers = @{ Authorization = "Bearer $($login.token)" }
  $products = Invoke-RestMethod 'http://127.0.0.1:8000/products' -Headers $headers
  if ($health.status -ne 'ok' -or $products.Count -ne 5) { throw 'Local backend smoke test failed.' }
  Write-Output "PASS health=$($health.status) shop=$($login.user.shopId) products=$($products.Count)"
} finally { Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue }
