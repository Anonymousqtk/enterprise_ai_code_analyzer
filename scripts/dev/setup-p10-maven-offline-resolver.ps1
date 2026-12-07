# Explicit operator bootstrap for the offline P10 Maven dependency resolver.
[CmdletBinding()]
param(
  [string]$ProjectDir,
  [string]$ImageTag = "maven:3.9.11-eclipse-temurin-21",
  [string]$CacheDir = "C:\\SecurityData\\p10-maven-repository",
  [switch]$ApproveBuildExecution,
  [switch]$ApproveNetworkAccess,
  [switch]$ApproveImagePull
)
$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest
if (-not $ApproveBuildExecution) {
  throw "Explicit -ApproveBuildExecution is required: Maven plugins may execute untrusted code."
}
if (-not $ApproveNetworkAccess) {
  throw "Explicit -ApproveNetworkAccess is required to fetch dependency metadata and artifacts."
}
if ($CacheDir -notmatch '^(?:[A-Za-z]:[\\/]|[\\/]{2}[^\\/]+[\\/][^\\/]+(?:[\\/]|$))') {
  throw "-CacheDir must be an absolute Windows path."
}
if ([string]::IsNullOrWhiteSpace($ProjectDir)) { throw "Specify -ProjectDir for the exact project used to create the snapshot. Never prewarm a different project cache." }
$project = (Resolve-Path -LiteralPath $ProjectDir).ProviderPath
# Accept a repository root with a Maven project nested within it (e.g. backend/pom.xml).
# Avoid choosing an arbitrary project when multiple POM files exist at the same depth.
$rootPom = Join-Path $project "pom.xml"
if (Test-Path -LiteralPath $rootPom -PathType Leaf) {
  $pom = $rootPom
} else {
  $candidates = @(Get-ChildItem -LiteralPath $project -Filter "pom.xml" -File -Recurse |
    Where-Object { $_.FullName -notmatch '[\\/](target|build|\.git)[\\/]' })
  if ($candidates.Count -eq 0) {
    throw "No pom.xml found under ProjectDir: $project. Select the Maven project directory."
  }
  $ranked = @(
    foreach ($candidate in $candidates) {
      $relative = $candidate.FullName.Substring($project.Length).TrimStart([char]92, [char]47)
      $segments = @($relative -split '[\\/]')
      [pscustomobject]@{ Path = $candidate.FullName; Depth = $segments.Count }
    }
  )
  $ranked = @($ranked | Sort-Object -Property Depth, Path)
  if ($ranked.Count -gt 1 -and $ranked[0].Depth -eq $ranked[1].Depth) {
    throw "Multiple Maven projects at the same depth. Specify -ProjectDir for the intended module."
  }
  $pom = $ranked[0].Path
}
$relativePom = $pom.Substring($project.Length).TrimStart([char]92,[char]47).Replace([char]92,[char]47)
$containerPom = "/scan/" + $relativePom
Write-Host "[INFO] Using Maven project POM: $pom"
if ($ImageTag -notmatch '^(?:docker\\.io/)?(?:library/)?maven:[a-zA-Z0-9][a-zA-Z0-9._-]*$' -or $ImageTag.EndsWith(":latest")) {
  throw "Use an explicit versioned official Maven image tag."
}
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw "Docker CLI not found." }
if ($ApproveImagePull) {
  & docker pull $ImageTag
  if ($LASTEXITCODE -ne 0) { throw "Maven image pull failed." }
}
$digest = (& docker image inspect --format "{{index .RepoDigests 0}}" $ImageTag)
if ($LASTEXITCODE -ne 0 -or $digest -notmatch '^(?:docker\\.io/)?(?:library/)?maven@sha256:[a-f0-9]{64}$') {
  throw "Official Maven image digest is unavailable. Use -ApproveImagePull."
}
$digest = $digest.Trim()
New-Item -ItemType Directory -Path $CacheDir -Force | Out-Null
$cache = (Resolve-Path -LiteralPath $CacheDir).ProviderPath
# Report exact parent coordinates and cache location without leaking source or credentials.
# This diagnosis runs only on the operator-approved local project.
[xml]$pomXml = Get-Content -LiteralPath $pom -Raw
$parentNode = $pomXml.SelectSingleNode("/*[local-name()='project']/*[local-name()='parent']")
$parentPomPath = $null
if ($null -ne $parentNode) {
  $groupNode = $parentNode.SelectSingleNode("*[local-name()='groupId']")
  $artifactNode = $parentNode.SelectSingleNode("*[local-name()='artifactId']")
  $versionNode = $parentNode.SelectSingleNode("*[local-name()='version']")
  if ($null -ne $groupNode -and $null -ne $artifactNode -and $null -ne $versionNode) {
    $parentGroup = $groupNode.InnerText.Trim()
    $parentArtifact = $artifactNode.InnerText.Trim()
    $parentVersion = $versionNode.InnerText.Trim()
    $relativePathNode = $parentNode.SelectSingleNode("*[local-name()='relativePath']")
    # An explicitly empty relativePath requires resolution from a Maven repository.
    if ($null -ne $relativePathNode -and [string]::IsNullOrWhiteSpace($relativePathNode.InnerText) -and $parentGroup -notmatch '[\$\{\}]' -and $parentVersion -notmatch '[\$\{\}]') {
      $groupPath = $parentGroup.Replace('.', [System.IO.Path]::DirectorySeparatorChar)
      $parentPomPath = Join-Path $cache (Join-Path $groupPath (Join-Path $parentArtifact (Join-Path $parentVersion "$parentArtifact-$parentVersion.pom")))
      Write-Host "[INFO] Maven parent: ${parentGroup}:${parentArtifact}:${parentVersion}"
    }
  }
}
$temp = Join-Path ([System.IO.Path]::GetTempPath()) ("p10-resolve-" + [guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $temp | Out-Null
try {
  # Parent POM with <relativePath/> must be in the Maven repository. Resolve
  # it independently from the scanned project so a missing parent cannot block
  # Maven before the dependency plugin is invoked.
  if ($null -ne $parentPomPath -and -not (Test-Path -LiteralPath $parentPomPath -PathType Leaf)) {
    Write-Host "[INFO] Fetching approved Maven parent POM: ${parentGroup}:${parentArtifact}:${parentVersion}"
    $parentArgs = @("run","--rm","--pull=never","--network=bridge","--read-only",
      "--cap-drop=ALL","--security-opt=no-new-privileges","--pids-limit=128",
      "--memory=2048m","--cpus=1","--tmpfs=/tmp:rw,nosuid,size=256m",
      "--mount","type=bind,source=$cache,target=/m2",
      "--workdir","/tmp","--entrypoint","mvn",$digest,"-B","-U","-ntp",
      "-Dmaven.repo.local=/m2",
      "org.apache.maven.plugins:maven-dependency-plugin:3.9.0:get",
      "-Dartifact=${parentGroup}:${parentArtifact}:${parentVersion}:pom",
      "-Dtransitive=false")
    & docker @parentArgs
    if ($LASTEXITCODE -ne 0) {
      throw "Parent POM fetch failed. Check the approved Maven repository, artifact coordinates and network access."
    }
  }
  Write-Warning "Running reviewed Maven build metadata with network access INSIDE Docker to prewarm offline cache."
  $args = @("run","--rm","--pull=never","--network=bridge","--read-only",
    "--cap-drop=ALL","--security-opt=no-new-privileges","--pids-limit=128",
    "--memory=2048m","--cpus=1","--tmpfs=/tmp:rw,nosuid,size=256m",
    "--mount","type=bind,source=$project,target=/scan,readonly",
    "--mount","type=bind,source=$cache,target=/m2",
    "--mount","type=bind,source=$temp,target=/out",
    "--entrypoint","mvn",$digest,"-B","-U","-ntp","-Dmaven.repo.local=/m2",
    "-f",$containerPom,"org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies",
    "-DincludeScope=runtime","-DoutputDirectory=/out")
  & docker @args
  if ($LASTEXITCODE -ne 0) { throw "Maven dependency prewarm failed." }
  $count = @(Get-ChildItem -LiteralPath $temp -Filter "*.jar" -File -Recurse).Count
  if ($count -eq 0) { throw "No resolved JARs; check project dependencies and scopes." }
  if ($null -ne $parentPomPath -and -not (Test-Path -LiteralPath $parentPomPath -PathType Leaf)) {
    throw "Parent POM is still absent after online prewarm: $parentPomPath. Confirm that Maven online resolution completed and that the chosen project matches the scanned snapshot."
  }
  # Verify the exact offline execution mode used by the backend. A successful
  # online prewarm alone is not proof that Maven can resolve from this cache.
  Get-ChildItem -LiteralPath $temp -File -Recurse | Remove-Item -Force
  $offlineArgs = @("run","--rm","--pull=never","--network=none","--read-only",
    "--cap-drop=ALL","--security-opt=no-new-privileges","--pids-limit=128",
    "--memory=2048m","--cpus=1","--tmpfs=/tmp:rw,nosuid,size=256m",
    "--mount","type=bind,source=$project,target=/scan,readonly",
    "--mount","type=bind,source=$cache,target=/m2,readonly",
    "--mount","type=bind,source=$temp,target=/out",
    "--entrypoint","mvn",$digest,"-B","-o","-ntp","-Dmaven.repo.local=/m2",
    "-f",$containerPom,"org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies",
    "-DincludeScope=runtime","-DoutputDirectory=/out")
  Write-Host "Verifying offline resolve using read-only cache and no network..."
  & docker @offlineArgs
  if ($LASTEXITCODE -ne 0) {
    throw "Offline cache validation FAILED. The actual Maven error is printed above. Check permissions, parent POM, project profiles or missing transitive artifacts."
  }
  $offlineCount = @(Get-ChildItem -LiteralPath $temp -Filter "*.jar" -File -Recurse).Count
  if ($offlineCount -eq 0) { throw "Offline validation produced no JARs." }
  $env:P10_DEPENDENCY_CHECK_MAVEN_IMAGE = $digest
  $env:P10_DEPENDENCY_CHECK_MAVEN_CACHE_DIR = $cache
  Write-Host "[READY] Online resolved JARs: $count; offline validated JARs: $offlineCount"
  Write-Host "[READY] Maven image: $digest"
  Write-Host "[READY] Offline cache: $cache"
  Write-Host "Restart backend from this same PowerShell session; OWASP uses the offline cache."
} finally {
  Remove-Item -LiteralPath $temp -Recurse -Force -ErrorAction SilentlyContinue
}
