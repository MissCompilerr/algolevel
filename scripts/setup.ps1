$ErrorActionPreference = "Stop"

Write-Host "========================================================" -ForegroundColor Cyan
Write-Host "          AlgoLevel Local Environment Setup             " -ForegroundColor Cyan
Write-Host "========================================================" -ForegroundColor Cyan

# 1. Check prerequisites
Write-Host "==> Verifying system prerequisites..." -ForegroundColor Yellow
$docker = Get-Command docker -ErrorAction SilentlyContinue
$node = Get-Command node -ErrorAction SilentlyContinue
$pnpm = Get-Command pnpm -ErrorAction SilentlyContinue
$java = Get-Command java -ErrorAction SilentlyContinue

if (-not $docker) { Write-Error "Docker is required but not found in PATH." }
if (-not $node)   { Write-Error "Node.js is required but not found in PATH." }
if (-not $java)   { Write-Error "Java 21+ is required but not found in PATH." }

Write-Host "✅ Prerequisites verified." -ForegroundColor Green

# 2. Setup .env files
Write-Host "==> Configuring environment files..." -ForegroundColor Yellow
if (-not (Test-Path .env)) {
    Copy-Item .env.example .env
    Write-Host "   - Created .env from .env.example"
}

if (-not (Test-Path apps/api/.env)) {
    Copy-Item apps/api/.env.example apps/api/.env
    Write-Host "   - Created apps/api/.env"
}

if (-not (Test-Path apps/web/.env.local)) {
    Copy-Item apps/web/.env.example apps/web/.env.local
    Write-Host "   - Created apps/web/.env.local"
}

# 3. Export OpenAPI spec & generate typed client
Write-Host "==> Exporting OpenAPI spec & generating client..." -ForegroundColor Yellow
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location "$scriptDir/../apps/api"
& "C:\Program Files\Apache Maven\apache-maven-3.9.12\bin\mvn.cmd" test -Dtest=OpenApiExportTest
Set-Location "$scriptDir/.."
& "$env:USERPROFILE\AppData\Roaming\npm\pnpm.cmd" run gen:api

Write-Host "`nSetup complete! You can now run 'docker compose up' or 'make up'." -ForegroundColor Green

