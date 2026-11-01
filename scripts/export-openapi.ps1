Write-Host "==> Exporting OpenAPI 3.0 specification from apps/api..."
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location "$scriptDir/../apps/api"
& "C:\Program Files\Apache Maven\apache-maven-3.9.12\bin\mvn.cmd" test -Dtest=OpenApiExportTest
Write-Host "==> OpenAPI specification successfully exported to packages/api-client/openapi.json and docs/schemas/openapi.json"

