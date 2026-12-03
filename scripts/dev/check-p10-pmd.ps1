# Read-only PMD readiness checks on Windows; never changes local Docker configuration.
[CmdletBinding()]
param()
$ErrorActionPreference = "Stop"
function Show-Status([string]$label,[bool]$success,[string]$hint) {
    $status = if ($success) { "PASS" } else { "BLOCKED" }
    Write-Host ("[{0}] {1}" -f $status,$label)
    if (-not $success) { Write-Host ("       " + $hint) }
}
$docker = Get-Command docker -ErrorAction SilentlyContinue
Show-Status "Docker CLI" ($null -ne $docker) "Install or open Docker Desktop and restart PowerShell."
if (-not $docker) { exit 1 }
$daemon = $false
try {
    & docker info --format "{{.ServerVersion}}" *> $null
    $daemon = ($LASTEXITCODE -eq 0)
} catch { $daemon = $false }
Show-Status "Docker daemon" $daemon "Start Docker Desktop, select Linux containers, then retry."
if (-not $daemon) { exit 1 }
$enabled = $env:P10_PMD_ENABLED -eq "true"
Show-Status "PMD enabled in this terminal" $enabled
    "Set P10_PMD_ENABLED=true in the SAME terminal that starts the backend."
$image = $env:P10_PMD_IMAGE
$valid = $image -match "^(docker\.io/)?pmdcode/pmd@sha256:[a-f0-9]{64}$"
Show-Status "Pinned PMD image digest" $valid
    "Pull pmdcode/pmd:7.29.0 and assign RepoDigests[0] to P10_PMD_IMAGE."
if ($valid) {
    & docker image inspect $image *> $null
    $available = $LASTEXITCODE -eq 0
    Show-Status "PMD image available locally" $available
        "The pinned digest is not found locally: docker pull pmdcode/pmd:7.29.0"
}
Write-Host "Readiness here does not confirm backend environment. Restart backend in this terminal."
Write-Host "UI: http://127.0.0.1:5173/#java-analysis"
Write-Host "Choose a P07-indexed snapshot containing .java files, not a C#-only ZIP."
