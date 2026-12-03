# Create local-only IdP credentials and start Keycloak with Docker Desktop.
$ErrorActionPreference = "Stop"
$root = (Resolve-Path (Join-Path $PSScriptRoot "../..")).Path
Set-Location $root
if (-not (Test-Path ".local/keycloak/settings.json")) {
    python scripts/dev/local_idp.py init
    if ($LASTEXITCODE -ne 0) { throw "Local realm generation failed." }
}
python scripts/dev/local_idp.py check
if ($LASTEXITCODE -ne 0) { throw "Invalid local realm." }
docker compose --env-file .local/keycloak/admin.env -f compose.keycloak.yml up -d
if ($LASTEXITCODE -ne 0) { throw "Docker failed. Start Docker Desktop and retry." }
Write-Host "Keycloak is starting on http://127.0.0.1:8180"
Write-Host "Use python scripts/dev/local_idp.py show to see the random test credentials."
