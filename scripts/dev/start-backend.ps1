# P02 local test only. Start from the repository root in VS Code PowerShell.
$ErrorActionPreference = "Stop"
$root = (Resolve-Path (Join-Path $PSScriptRoot "../..")).Path
$configPath = Join-Path $root ".local/keycloak/settings.json"
if (-not (Test-Path $configPath)) {
    throw "Missing local IdP config. Run: python scripts/dev/local_idp.py init"
}
$config = Get-Content $configPath -Raw | ConvertFrom-Json
$env:SPRING_PROFILES_ACTIVE = "oidc"
$rbacPath = Join-Path $root ".local/rbac/settings.json"
if (Test-Path $rbacPath) {
    $rbac = Get-Content $rbacPath -Raw | ConvertFrom-Json
    $env:RBAC_JDBC_URL = "jdbc:postgresql://127.0.0.1:5434/$($rbac.database)"
    $env:RBAC_DB_USER = $rbac.user
    $env:RBAC_DB_PASSWORD = $rbac.password
    $env:SPRING_PROFILES_ACTIVE = "oidc,rbac"
}
$env:OIDC_CLIENT_ID = $config.clientId
$env:OIDC_CLIENT_SECRET = $config.clientSecret
$env:OIDC_ISSUER_URI = $config.issuer
$env:OIDC_API_AUDIENCE = $config.apiAudience
$env:OIDC_REDIRECT_URI = $config.callback
$env:APP_POST_LOGIN_URL = "http://127.0.0.1:5173/#identity"
$env:APP_POST_LOGOUT_URL = "http://127.0.0.1:5173/#identity"
$env:SESSION_COOKIE_SECURE = "false" # HTTP loopback ONLY; production must be true with HTTPS.
Write-Host "Starting API with $env:SPRING_PROFILES_ACTIVE local profiles (secrets hidden)."
if (-not [string]::IsNullOrWhiteSpace($env:P10_DEPENDENCY_CHECK_MAVEN_CACHE_DIR)) {
    Write-Host "[P10] Maven offline cache: $env:P10_DEPENDENCY_CHECK_MAVEN_CACHE_DIR"
} else {
    Write-Warning "[P10] Maven offline cache not configured in this PowerShell session."
}
if (-not [string]::IsNullOrWhiteSpace($env:P10_DEPENDENCY_CHECK_MAVEN_IMAGE)) {
    Write-Host "[P10] Maven image digest configured."
} else {
    Write-Warning "[P10] Maven image digest not configured in this PowerShell session."
}
Set-Location $root
mvn -f backend/pom.xml spring-boot:run
