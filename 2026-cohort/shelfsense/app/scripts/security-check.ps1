$ErrorActionPreference = 'Stop'
Write-Output 'Checking frontend dependency audit...'
npm audit --audit-level=high
Write-Output 'Checking backend dependency consistency...'
$python = Join-Path (Split-Path -Parent $PSScriptRoot) 'backend\.venv\Scripts\python.exe'
if (Test-Path $python) { & $python -m pip check }
if (Get-Command gitleaks -ErrorAction SilentlyContinue) { gitleaks detect --no-banner } else { Write-Warning 'gitleaks is not installed; skipping secret scan.' }
if (Get-Command tfsec -ErrorAction SilentlyContinue) { tfsec . } else { Write-Warning 'tfsec is not installed; skipping IaC scan.' }
