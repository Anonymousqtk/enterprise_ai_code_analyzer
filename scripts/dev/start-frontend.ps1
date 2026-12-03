# P02 Vite UI, separate VS Code terminal.
$ErrorActionPreference = "Stop"
$root = (Resolve-Path (Join-Path $PSScriptRoot "../..")).Path
Set-Location $root
npm ci --prefix frontend
if ($LASTEXITCODE -ne 0) { throw "npm ci failed." }
npm run --prefix frontend dev
