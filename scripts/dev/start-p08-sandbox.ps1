# Local P08 only: start an approved, offline pinned-image metadata probe.
# Run from repository root. This script does NOT pull or approve an image for you.
[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$Image,
    [switch]$ApproveTrustedImage
)
$ErrorActionPreference = 'Stop'
if (-not $ApproveTrustedImage) {
    throw 'Explicit approval required: inspect your trusted image and pass -ApproveTrustedImage.'
}
if ($Image -notmatch '^[a-z0-9][a-z0-9._/-]{1,150}@sha256:[a-f0-9]{64}$') {
    throw 'Image must be an exact repo@sha256:<64 hex> reference (no mutable tags).'
}
if ($env:DOCKER_HOST -or $env:DOCKER_CONTEXT) {
    throw 'Unset DOCKER_HOST and DOCKER_CONTEXT: the backend fails closed for endpoint overrides.'
}
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw 'Docker CLI not found. Install/start Docker Desktop in Linux-container mode.'
}
& docker info --format '{{.OSType}}' 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw 'Docker daemon is unavailable. Start Docker Desktop.'
}
$osType = (& docker info --format '{{.OSType}}').Trim()
if ($LASTEXITCODE -ne 0 -or $osType -ne 'linux') {
    throw 'P08 requires a Linux Docker daemon.'
}
& docker image inspect $Image 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw 'Pinned image is not available locally. Image pull is intentionally disabled.'
}
# Same restrictions as the Java metadata probe; never mount any project source.
$probe = "import sys; print('ATLAS_P08_PREFLIGHT_OK')"
$result = & docker run --pull=never --rm --network=none --read-only --cap-drop=ALL `
    --security-opt=no-new-privileges --pids-limit=32 --memory=96m --cpus=0.25 `
    --user=65534:65534 --tmpfs=/tmp:rw,noexec,nosuid,size=8m `
    --entrypoint=python $Image -I -S -c $probe 2>&1
if ($LASTEXITCODE -ne 0 -or (($result | Out-String).Trim() -ne 'ATLAS_P08_PREFLIGHT_OK')) {
    throw "Restricted P08 sandbox preflight failed. Verify the approved Python image and Docker runtime."
}
Write-Host 'P08 restricted Docker probe preflight PASS (metadata only).' -ForegroundColor Green
$env:P08_SANDBOX_ENABLED = 'true'
$env:P08_SANDBOX_IMAGE = $Image
Write-Host 'Starting P08 backend with approved pinned image. No source code is sent to the sandbox.'
& (Join-Path $PSScriptRoot 'start-backend.ps1')
