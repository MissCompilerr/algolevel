# ADR-009: Free-Tier Hosting (Vercel, Render, Neon, Upstash) and Cookie Routing

## Status

Accepted (Updated for Free-Tier Managed Stack)

## Context

AlgoLevel needs a zero-cost, TLS-enabled staging/demo deployment integrated with GitHub so end-to-end authentication (`HttpOnly`, `Secure`, `SameSite` cookies) and Better Stack uptime monitoring (`/actuator/health`) can run continuously without manual VPS maintenance.

## Decision

We adopt a managed free-tier stack:

1. **Frontend (`apps/web`)**: **Vercel**, using `apps/web/vercel.json` to rewrite `/api/:path*` to the Render API origin. The frontend uses relative `/api/v1/*` paths (`NEXT_PUBLIC_API_URL=""`), keeping auth cookies **same-site** (`SameSite=Lax; HttpOnly; Secure`).
2. **Backend (`apps/api`)**: **Render** Docker web service (`render.yaml`, free plan) running the `prod` Spring profile (`JAVA_TOOL_OPTIONS=-Xmx300m`, `lazy-initialization: true`, Hikari `maximum-pool-size: 5`).
3. **Database**: **Neon** serverless PostgreSQL (`sslmode=require`).
4. **Rate-Limiting Store**: **Upstash** serverless Redis (`rediss://` TLS, bounded to rate-limiting keys with TTLs to stay well within the 500K commands/month free quota).
5. **CD & Secrets**: `.github/workflows/deploy.yml` triggers Render & Vercel on merge to `main`, with secrets loaded from local `.env.deploy` via `scripts/deploy-secrets.sh`.
6. **Self-Hosted Alternative**: `infra/staging/docker-compose.staging.yml` + `Caddyfile` + `backup-postgres.sh` remain available for VPS deployments.

## Consequences

- **Positive**: Zero hosting cost, automatic HTTPS, managed Postgres/Redis, and same-site cookies via Vercel rewrites.
- **Negative**: Render free instances spin down after 15 minutes of inactivity (30–50s cold start); documented in `docs/deployment.md` alongside 5-minute Better Stack health checks.
