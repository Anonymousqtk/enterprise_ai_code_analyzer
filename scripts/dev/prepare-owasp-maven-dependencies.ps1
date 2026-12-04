[CmdletBinding()]
param(
  [string]$ProjectDir = ".",
  [string]$OutputZip = ".\owasp-dependencies.zip",
  [string]$Maven = "mvn"
)
$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest
$project = (Resolve-Path -LiteralPath $ProjectDir).Path
$pom = Join-Path $project "pom.xml"
if (-not (Test-Path -LiteralPath $pom -PathType Leaf)) {
  throw "pom.xml not found in ProjectDir. This helper currently supports Maven projects."
}
if (-not (Get-Command $Maven -ErrorAction SilentlyContinue)) {
  throw "Maven executable not found: $Maven"
}
Write-Warning "Only run Maven on source/POM files you trust. Maven plugins execute code on your machine."
Write-Host "Resolving runtime dependencies from the reviewed pom.xml..."
Push-Location $project
try {
  & $Maven -B -f $pom -DincludeScope=runtime dependency:copy-dependencies "-DoutputDirectory=target/dependency"
  if ($LASTEXITCODE -ne 0) { throw "Maven dependency resolution failed with exit code $LASTEXITCODE" }
} finally { Pop-Location }

$dependencyDir = Join-Path $project "target/dependency"
$jars = @(Get-ChildItem -LiteralPath $dependencyDir -Filter *.jar -File -Recurse -ErrorAction SilentlyContinue)
if ($jars.Count -eq 0) { throw "Maven resolved zero JAR files. Check scopes, profiles and Maven output." }

$out = [System.IO.Path]::GetFullPath($OutputZip)
$outDir = Split-Path -Parent $out
if (-not (Test-Path $outDir)) { New-Item -ItemType Directory -Path $outDir -Force | Out-Null }
if (Test-Path $out) { Remove-Item -LiteralPath $out -Force }

# Keep archive entries under one deterministic root. No source/build scripts are included.
$temp = Join-Path ([System.IO.Path]::GetTempPath()) ("p15-deps-" + [guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $temp | Out-Null
try {
  $bundle = Join-Path $temp "dependencies"
  New-Item -ItemType Directory -Path $bundle | Out-Null
  foreach ($jar in $jars) {
    $relative = $jar.FullName.Substring($dependencyDir.Length).TrimStart('\','/')
    $target = Join-Path $bundle $relative
    $targetParent = Split-Path -Parent $target
    if (-not (Test-Path $targetParent)) { New-Item -ItemType Directory -Path $targetParent -Force | Out-Null }
    Copy-Item -LiteralPath $jar.FullName -Destination $target
  }
  Compress-Archive -Path (Join-Path $bundle "*") -DestinationPath $out -CompressionLevel Optimal
} finally {
  Remove-Item -LiteralPath $temp -Recurse -Force -ErrorAction SilentlyContinue
}

$zipInfo = Get-Item -LiteralPath $out
if ($zipInfo.Length -gt 20MB) {
  Remove-Item -LiteralPath $out -Force
  throw "Dependency ZIP is $([math]::Round($zipInfo.Length/1MB,2)) MB; upload limit is 20 MB. Reduce dependency scope or use a larger approved artifact-ingestion limit."
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::OpenRead($out)
try {
  $expanded = ($archive.Entries | Measure-Object -Property Length -Sum).Sum
  $jarEntries = @($archive.Entries | Where-Object { $_.FullName.EndsWith(".jar",[StringComparison]::OrdinalIgnoreCase) })
  if ($expanded -gt 80MB) { throw "Expanded archive exceeds the 80 MB extraction limit." }
  if ($jarEntries.Count -eq 0) { throw "ZIP contains no JAR entries." }
  Write-Host "[READY] ZIP: $out"
  Write-Host "[READY] JAR count: $($jarEntries.Count)"
  Write-Host "[READY] Compressed: $([math]::Round($zipInfo.Length/1MB,2)) MB; expanded: $([math]::Round($expanded/1MB,2)) MB"
} finally { $archive.Dispose() }
Write-Host "Upload this exact ZIP as a NEW snapshot, wait for P07 indexing, then run OWASP on that snapshot."
