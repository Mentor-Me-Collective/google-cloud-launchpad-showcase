$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$backend = Join-Path $root 'backend'
$python = Join-Path $backend '.venv\Scripts\python.exe'
if (-not (Test-Path $python)) { throw "Backend venv not found. Create backend\.venv first." }
$env:SHELF_SENSE_LOCAL_AUTH = 'true'
Push-Location $backend
try {
  & $python -m app.cli allowlist add --email owner@example.com --shop-id shop-1 --shop-name 'My Shop'
  & $python -m uvicorn app.main:app --reload --host 127.0.0.1 --port 8000
} finally { Pop-Location }
