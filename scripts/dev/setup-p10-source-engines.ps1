# P10 source-only engine bootstrap. Changes ONLY current PowerShell process environment.
[CmdletBinding()]
param(
  [switch]$EnableCheckstyle,
  [switch]$EnableSemgrep,
  [string]$CheckstyleJar = "",
  [string]$CheckstyleImageTag = "eclipse-temurin:21-jre",
  [string]$SemgrepImageTag = "semgrep/semgrep:1.185.0",
  [switch]$ApproveImagePull
)
$ErrorActionPreference = "Stop"
if (-not ($EnableCheckstyle -or $EnableSemgrep)) {
  throw "Select -EnableCheckstyle, -EnableSemgrep or both."
}
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
  throw "Docker CLI not found. Start Docker Desktop Linux containers."
}
& docker info --format "{{.ServerVersion}}" | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Docker daemon is unavailable." }
function Get-ApprovedDigest([string]$tag,[string]$pattern){
  if ($ApproveImagePull) {
    & docker pull $tag | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Could not pull $tag" }
  }
  $digest = & docker image inspect --format "{{index .RepoDigests 0}}" $tag
  if ($LASTEXITCODE -ne 0 -or $digest -notmatch $pattern) {
    throw "No approved image digest for $tag. Pull it first and verify its source."
  }
  return $digest.Trim()
}
if ($EnableCheckstyle) {
  if (-not $CheckstyleJar) { throw "Provide -CheckstyleJar pointing to the verified -all.jar release." }
  $path = (Resolve-Path -LiteralPath $CheckstyleJar -ErrorAction Stop).ProviderPath
  if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { throw "Checkstyle JAR not found." }
  if ((Get-Item -LiteralPath $path).Length -gt 30000000) { throw "Unexpected Checkstyle JAR size." }
  $sha = (Get-FileHash -Algorithm SHA256 -LiteralPath $path).Hash.ToLowerInvariant()
  Write-Warning "Compare this SHA-256 to the official release before enabling: $sha"
  $image = Get-ApprovedDigest $CheckstyleImageTag "^(docker\.io/library/)?eclipse-temurin@sha256:[a-f0-9]{64}$"
  $env:P10_CHECKSTYLE_ENABLED = "true"
  $env:P10_CHECKSTYLE_IMAGE = $image
  $env:P10_CHECKSTYLE_JAR = $path
  $env:P10_CHECKSTYLE_JAR_SHA256 = $sha
  Write-Host "[READY] Checkstyle image digest + local JAR configured for this shell."
}
if ($EnableSemgrep) {
  $image = Get-ApprovedDigest $SemgrepImageTag "^(docker\.io/)?semgrep/semgrep@sha256:[a-f0-9]{64}$"
  $env:P10_SEMGREP_ENABLED = "true"
  $env:P10_SEMGREP_IMAGE = $image
  Write-Host "[READY] Semgrep pinned image + offline local rules configured for this shell."
}
Write-Host "Next: stop prior backend, then run ./scripts/dev/start-backend.ps1 in THIS PowerShell terminal."
Write-Host "Open http://127.0.0.1:5173/#java-analysis and choose an indexed Java snapshot."
Write-Warning "Source engine availability is NOT equivalent to project security or completed P10 Deep Scan."
