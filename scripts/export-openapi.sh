#!/usr/bin/env bash
set -euo pipefail

echo "==> Exporting OpenAPI 3.0 specification from apps/api..."
cd "$(dirname "$0")/../apps/api"
mvn test -Dtest=OpenApiExportTest
echo "==> OpenAPI specification successfully exported to packages/api-client/openapi.json and docs/schemas/openapi.json"

