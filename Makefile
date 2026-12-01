.PHONY: up down logs test lint gen-api reset-db seed-db setup clean

# Start full multi-service stack in background
up:
	docker compose up -d

# Stop all services and tear down containers
down:
	docker compose down

# Stream live container logs across all 6 services
logs:
	docker compose logs -f

# Run tests across backend (Spring Boot), frontend (Vitest), contract verification, and Python tracer
test:
	@echo "==> Running backend test suite..."
	cd apps/api && mvn test
	@echo "==> Running contract verification..."
	pnpm run check:contract
	@echo "==> Running frontend test suite..."
	pnpm --filter @algolevel/web run test
	@echo "==> Running Python tracer & schema validation test suite..."
	pytest services/tracer/tests

# Run linters and strict type checks
lint:
	pnpm -r typecheck
	pnpm --filter @algolevel/web run lint

# Regenerate TypeScript API client from live OpenAPI spec
gen-api:
	cd apps/api && mvn test -Dtest=OpenApiExportTest
	pnpm run gen:api

# Reset Postgres database volume
reset-db:
	docker compose stop postgres
	docker compose rm -f -v postgres
	docker compose up -d postgres

# Seed local development demo users (local profile only)
seed-db:
	docker compose exec -T postgres psql -U algolevel -d algolevel < scripts/seed-dev.sql

# One-step developer environment bootstrap
setup:
	./scripts/setup

# Remove build artifacts
clean:
	cd apps/api && mvn clean
	rm -rf apps/web/.next apps/web/node_modules packages/api-client/node_modules node_modules

