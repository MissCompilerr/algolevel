# AlgoLevel Task Runner (Just)

# Start entire stack in containers
up:
    docker compose up -d

# Stop all services and tear down containers
down:
    docker compose down

# Stream live container logs
logs:
    docker compose logs -f

# Run all test suites
test:
    cd apps/api && mvn test
    pnpm run check:contract
    pnpm --filter @algolevel/web run test
    pytest services/tracer/tests

# Run type checks and linters
lint:
    pnpm -r typecheck
    pnpm --filter @algolevel/web run lint

# Regenerate API client from OpenAPI spec
gen-api:
    cd apps/api && mvn test -Dtest=OpenApiExportTest
    pnpm run gen:api

# Reset PostgreSQL database volume
reset-db:
    docker compose stop postgres
    docker compose rm -f -v postgres
    docker compose up -d postgres

