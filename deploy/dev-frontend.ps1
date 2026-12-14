# Start the Vite dev server for the frontend.
# Used by the IDEA run configuration "Frontend (Vite)" and by dev-up.ps1.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

Set-Location (Join-Path $root 'frontend')
if (-not (Test-Path 'node_modules')) {
    Write-Host '[dev-frontend] node_modules missing, running npm install ...'
    npm install
    if ($LASTEXITCODE -ne 0) { throw 'npm install failed' }
}

Write-Host '[dev-frontend] starting Vite on http://localhost:5173 ...'
npm run dev
exit $LASTEXITCODE
