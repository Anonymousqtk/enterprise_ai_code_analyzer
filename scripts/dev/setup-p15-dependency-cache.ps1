# P15 operator-only NVD database bootstrap. Never run NVD updates inside scan API.
[CmdletBinding()]
param(
  [string]$ImageTag = "owasp/dependency-check:13.0.0",
  [string]$DataDir = "C:\SecurityData\owasp-dependency-check-v13",
  [switch]$UpdateDatabase,
  [switch]$ApproveNetworkUpdate,
  [switch]$ApproveImagePull
)
$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest

# CVE-2026-6785/6786 Mozilla URLs exceed the old reference.url(1000) schema.
# The upstream fix was released in 12.2.2. Never initialize/update with older images.
if ($ImageTag -notmatch '^(?:docker\\.io/)?owasp/dependency-check:(\\d+\\.\\d+\\.\\d+) -ErrorAction SilentlyContinue)) {
  throw "Docker CLI not found. Start Docker Desktop in Linux containers mode."
}
& docker info --format "{{.ServerVersion}}" | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Docker daemon is unavailable." }
if ($ApproveImagePull) {
  & docker pull $ImageTag
  if ($LASTEXITCODE -ne 0) { throw "Could not pull approved OWASP image." }
}
$digest = & docker image inspect --format "{{index .RepoDigests 0}}" $ImageTag
if ($LASTEXITCODE -ne 0 -or
    $digest -notmatch '^(docker\.io/)?owasp/dependency-check@sha256:[a-f0-9]{64}$') {
  throw "Approved digest-pinned OWASP image not found. Use -ApproveImagePull."
}
$digest = $digest.Trim()
if (-not (Test-Path -LiteralPath $DataDir -PathType Container)) {
  New-Item -ItemType Directory -Path $DataDir -Force | Out-Null
}
$directory = (Resolve-Path -LiteralPath $DataDir).ProviderPath
$database = Join-Path $directory "odc.mv.db"

if ($UpdateDatabase) {
  if (-not $ApproveNetworkUpdate) {
    throw "NVD update needs an explicit -ApproveNetworkUpdate (network access and data download)."
  }
  Write-Host "Updating the NVD cache with a separately approved, network-enabled Docker process."
  Write-Host "Dependency-Check uses the image version's H2 schema; do not mix versions."
  $args = @("run","--rm","--pull=never","--network=bridge",
    "--memory=4096m","--cpus=2",
    "--mount","type=bind,source=$directory,target=/data",
    $digest,"--updateonly","--data","/data",
    "--disableCentral","--disableOssIndex","--disableHostedSuppressions")
  & docker @args
  if ($LASTEXITCODE -ne 0) {
    throw "NVD update failed. Verify Internet/NVD rate limits and cache permissions."
  }
}

if (-not (Test-Path -LiteralPath $database -PathType Leaf)) {
  Write-Warning "Cache is not initialized: $database"
  throw "Run again with -UpdateDatabase -ApproveNetworkUpdate (and -ApproveImagePull if necessary)."
}
if ((Get-Item -LiteralPath $database).Length -eq 0) {
  throw "NVD database is empty; update did not complete successfully."
}
$env:P10_DEPENDENCY_CHECK_ENABLED = "true"
$env:P10_DEPENDENCY_CHECK_IMAGE = $digest
$env:P10_DEPENDENCY_CHECK_DATA_DIR = $directory
Write-Host "[READY] OWASP NVD cache present: $database"
Write-Host "[READY] Worker configured for this PowerShell process (digest-pinned image)."
Write-Host "Next: stop old backend, run .\\scripts\\dev\\start-backend.ps1 in THIS shell."
Write-Warning "Cache presence is not freshness or complete dependency coverage attestation."
) {
  throw "Use a reviewed official version tag (at least 12.2.2), not 'latest' or a custom tag."
}
$version = [version]$Matches[1]
if ($version -lt [version]"12.2.2") {
  throw "Dependency-Check $version cannot process long Mozilla CVE references (#8466). Use 12.2.2+."
}
if ($version.Major -ne 13 -and $DataDir -eq "C:\\SecurityData\\owasp-dependency-check-v13") {
  throw "For non-v13 images, provide a separate version-specific -DataDir. Do not reuse v13 cache."
}
if (-not [System.IO.Path]::IsPathFullyQualified($DataDir)) {
  throw "Use an absolute -DataDir. Do not share caches between incompatible versions."
}

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
  throw "Docker CLI not found. Start Docker Desktop in Linux containers mode."
}
& docker info --format "{{.ServerVersion}}" | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Docker daemon is unavailable." }
if ($ApproveImagePull) {
  & docker pull $ImageTag
  if ($LASTEXITCODE -ne 0) { throw "Could not pull approved OWASP image." }
}
$digest = & docker image inspect --format "{{index .RepoDigests 0}}" $ImageTag
if ($LASTEXITCODE -ne 0 -or
    $digest -notmatch '^(docker\.io/)?owasp/dependency-check@sha256:[a-f0-9]{64}$') {
  throw "Approved digest-pinned OWASP image not found. Use -ApproveImagePull."
}
$digest = $digest.Trim()
if (-not (Test-Path -LiteralPath $DataDir -PathType Container)) {
  New-Item -ItemType Directory -Path $DataDir -Force | Out-Null
}
$directory = (Resolve-Path -LiteralPath $DataDir).ProviderPath
$database = Join-Path $directory "odc.mv.db"

if ($UpdateDatabase) {
  if (-not $ApproveNetworkUpdate) {
    throw "NVD update needs an explicit -ApproveNetworkUpdate (network access and data download)."
  }
  Write-Host "Updating the NVD cache with a separately approved, network-enabled Docker process."
  Write-Host "Dependency-Check uses the image version's H2 schema; do not mix versions."
  $args = @("run","--rm","--pull=never","--network=bridge",
    "--memory=4096m","--cpus=2",
    "--mount","type=bind,source=$directory,target=/data",
    $digest,"--updateonly","--data","/data",
    "--disableCentral","--disableOssIndex","--disableHostedSuppressions")
  & docker @args
  if ($LASTEXITCODE -ne 0) {
    throw "NVD update failed. Verify Internet/NVD rate limits and cache permissions."
  }
}

if (-not (Test-Path -LiteralPath $database -PathType Leaf)) {
  Write-Warning "Cache is not initialized: $database"
  throw "Run again with -UpdateDatabase -ApproveNetworkUpdate (and -ApproveImagePull if necessary)."
}
if ((Get-Item -LiteralPath $database).Length -eq 0) {
  throw "NVD database is empty; update did not complete successfully."
}
$env:P10_DEPENDENCY_CHECK_ENABLED = "true"
$env:P10_DEPENDENCY_CHECK_IMAGE = $digest
$env:P10_DEPENDENCY_CHECK_DATA_DIR = $directory
Write-Host "[READY] OWASP NVD cache present: $database"
Write-Host "[READY] Worker configured for this PowerShell process (digest-pinned image)."
Write-Host "Next: stop old backend, run .\\scripts\\dev\\start-backend.ps1 in THIS shell."
Write-Warning "Cache presence is not freshness or complete dependency coverage attestation."
