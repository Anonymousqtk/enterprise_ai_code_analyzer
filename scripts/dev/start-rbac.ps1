# P03 local PostgreSQL for IAM. Run in a VS Code PowerShell terminal.
$ErrorActionPreference = "Stop"
$root = (Resolve-Path (Join-Path $PSScriptRoot "../..")).Path
Set-Location $root
if (-not (Test-Path ".local/rbac/settings.json")) {
  python scripts/dev/local_rbac.py init
  if ($LASTEXITCODE -ne 0) { throw "Failed to generate P03 database credentials." }
}
docker compose --env-file .local/rbac/db.env -f compose.rbac.yml up -d --wait
if ($LASTEXITCODE -ne 0) { throw "PostgreSQL failed. Check Docker Desktop and port 5434." }
Write-Host "P03 PostgreSQL started on 127.0.0.1:5434. Start the backend next."
python scripts/dev/local_rbac.py show
