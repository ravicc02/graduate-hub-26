$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Invoke-Checked([string]$Program, [string[]]$Arguments) {
  & $Program @Arguments
  if ($LASTEXITCODE -ne 0) { throw "$Program failed ($LASTEXITCODE)." }
}
if ((& git branch --show-current).Trim() -ne 'main') { throw 'Local service must be deployed from main.' }
$dirty = & git status --porcelain --untracked-files=all -- . ':!daliy hw'
if ($dirty) { throw 'Commit and push tracked changes before starting the local service.' }
Invoke-Checked 'git' @('fetch', 'origin', 'main')
Invoke-Checked 'git' @('merge', '--ff-only', 'origin/main')
$revision = (& git rev-parse HEAD).Trim()
if ($revision -ne (& git rev-parse origin/main).Trim()) { throw 'Push local commits before deployment.' }
Invoke-Checked 'npm' @('--prefix', 'frontend', 'ci')
Invoke-Checked 'npm' @('--prefix', 'frontend', 'run', 'check:architecture')
Invoke-Checked 'npm' @('--prefix', 'frontend', 'run', 'build')
Invoke-Checked 'mvn' @('-B', '-ntp', '-f', 'backend/pom.xml', 'clean', 'package')
Invoke-Checked 'git' @('fetch', 'origin', 'main')
if ($revision -ne (& git rev-parse origin/main).Trim()) { throw 'Remote main advanced during build. Run deploy.ps1 again.' }
$env:APP_REVISION = $revision
$env:APP_DOCKERFILE = 'Dockerfile.runtime'
$env:PORT = '8260'
$jarHash = (Get-FileHash -Algorithm SHA256 -LiteralPath 'backend/target/graduate.jar').Hash.ToLowerInvariant()
try {
  $stale = & docker ps -a --format '{{.Names}}'
  foreach ($name in $stale) {
    if ($name -match '^yanzhou-' -and $name -notin @('yanzhou-app-1', 'yanzhou-db-1')) {
      Invoke-Checked 'docker' @('rm', '-f', $name)
    }
  }
  Invoke-Checked 'docker' @('compose', 'up', '-d', '--build', '--force-recreate', 'app')
  $ready = $false
  for ($i = 0; $i -lt 30; $i++) {
    try {
      $null = Invoke-WebRequest -Uri 'http://127.0.0.1:8260/' -UseBasicParsing -TimeoutSec 3
      $ready = $true
      break
    } catch { Start-Sleep -Seconds 2 }
  }
  if (-not $ready) { throw 'Latest local application did not become ready.' }
  $runningRevision = (& docker inspect yanzhou-app-1 --format '{{index .Config.Labels "org.opencontainers.image.revision"}}').Trim()
  if ($LASTEXITCODE -ne 0) { throw 'Cannot inspect running application revision.' }
  $containerHash = ((& docker exec yanzhou-app-1 sha256sum /app/graduate.jar) -split '\s+')[0]
  if ($LASTEXITCODE -ne 0) { throw 'Cannot verify running application checksum.' }
  if ($runningRevision -ne $revision -or $containerHash -ne $jarHash) {
    throw 'Running container revision or JAR checksum differs from the latest build.'
  }
  Invoke-Checked 'git' @('fetch', 'origin', 'main')
  if ($revision -ne (& git rev-parse origin/main).Trim()) {
    throw 'Remote main advanced during deployment. Run deploy.ps1 again.'
  }
  Write-Host "Running latest origin/main $revision at http://127.0.0.1:8260"
  Write-Host "Verified container JAR SHA256 $jarHash"
} catch {
  & docker compose stop app
  throw
} finally {
  Remove-Item Env:APP_REVISION -ErrorAction SilentlyContinue
  Remove-Item Env:APP_DOCKERFILE -ErrorAction SilentlyContinue
}
