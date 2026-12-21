$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Invoke-Checked([string]$Program, [string[]]$Arguments) {
  & $Program @Arguments
  if ($LASTEXITCODE -ne 0) { throw "$Program failed ($LASTEXITCODE)." }
}
function New-LocalSecret {
  $bytes = New-Object byte[] 48
  $generator = [Security.Cryptography.RandomNumberGenerator]::Create()
  try { $generator.GetBytes($bytes) } finally { $generator.Dispose() }
  return [Convert]::ToBase64String($bytes)
}
New-Item -ItemType Directory -Force -Path '.local' | Out-Null
$testEnv = Join-Path $PSScriptRoot '.local/e2e.env'
if (-not (Test-Path -LiteralPath $testEnv)) {
  $values = [ordered]@{
    DB_PASSWORD = New-LocalSecret
    DB_ROOT_PASSWORD = New-LocalSecret
    INITIAL_PASSWORD = New-LocalSecret
    JWT_SECRET = New-LocalSecret
  }
  $values.GetEnumerator() | ForEach-Object { $_.Key + '=' + $_.Value } |
    Set-Content -LiteralPath $testEnv -Encoding ascii
}
$testConfig = @{}
foreach ($line in Get-Content -LiteralPath $testEnv) {
  $pair = $line -split '=', 2
  if ($pair.Length -eq 2) { $testConfig[$pair[0]] = $pair[1] }
}
$env:TEST_PORT = '8262'
foreach ($key in @('DB_PASSWORD', 'DB_ROOT_PASSWORD', 'INITIAL_PASSWORD', 'JWT_SECRET')) {
  if (-not $testConfig[$key]) { throw "Missing $key in .local/e2e.env" }
}
$env:TEST_BASE_URL = 'http://127.0.0.1:8262'
$env:TEST_ACCOUNT_PASSWORD = $testConfig['INITIAL_PASSWORD']
$env:APP_REVISION = (& git rev-parse HEAD).Trim()
$compose = @('compose', '--env-file', $testEnv, '-f', 'compose.test.yaml')
try {
  Invoke-Checked 'npm' @('--prefix', 'frontend', 'run', 'check:architecture')
  Invoke-Checked 'npm' @('--prefix', 'frontend', 'run', 'build')
  Invoke-Checked 'mvn' @('-B', '-ntp', '-f', 'backend/pom.xml', 'clean', 'package')
  Invoke-Checked 'docker' ($compose + @('up', '-d', '--build', '--force-recreate'))
  $ready = $false
  for ($i = 0; $i -lt 30; $i++) {
    try {
      $null = Invoke-WebRequest -Uri "$env:TEST_BASE_URL/" -UseBasicParsing -TimeoutSec 3
      $ready = $true
      break
    } catch { Start-Sleep -Seconds 2 }
  }
  if (-not $ready) { throw 'Isolated test service did not become ready.' }
  Invoke-Checked 'npm' @('--prefix', 'frontend', 'test')
} finally {
  & docker @compose down
  Remove-Item Env:TEST_ACCOUNT_PASSWORD -ErrorAction SilentlyContinue
  Remove-Item Env:APP_REVISION -ErrorAction SilentlyContinue
}
