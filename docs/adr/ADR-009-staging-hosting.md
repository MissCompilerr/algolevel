# ADR-009: Staging Hosting, Reverse Proxy, Backups, and Email Provider

## Status

Accepted

## Context

Phase 2 requires a live staging URL so:

1. End-to-end authentication (`HttpOnly`, `Secure`, `SameSite` cookies, CORS, email verification, and OAuth callbacks) can be verified over HTTPS.
2. External uptime monitoring (Better Stack monitor `t645896`) can begin recording SLA telemetry against `/actuator/health`.

We want minimal operational overhead, predictable cost, full Docker Compose parity with local development (including the isolated `piston-network`), and automated TLS.

## Decision

1. **Compute**: A single Linux VPS (e.g., Hetzner Cloud CX22 or equivalent 2 vCPU / 4 GB RAM Ubuntu host) running Docker Engine + Docker Compose.
2. **Reverse Proxy & TLS**: **Caddy 2** in front of `web` (`:3000`) and `api` (`:8080`), providing automatic Let's Encrypt HTTPS certificates, HTTP->HTTPS redirects, and clean `/api/*` + `/actuator/*` routing on a staging subdomain (e.g., `staging.algolevel.dev` or `api.staging.algolevel.dev`).
3. **Container Registry & CD**: GitHub Actions (`deploy-staging.yml`) builds and pushes `algolevel-api` and `algolevel-web` images to **GHCR** on merge to `main`, then rolls out via SSH (`docker compose pull && docker compose up -d`) using GitHub `staging` Environment secrets.
4. **Database Backups**: Containerized PostgreSQL 16 with a daily cron job running `infra/staging/backup-postgres.sh` (`pg_dump -Fc` compressed backups retained for 14 days, with documented restore drill).
5. **Transactional Email**: **Resend** (or AWS SES) SMTP/API with SPF and DKIM DNS records configured on the sending domain so verification and password-reset emails do not land in spam.

## Consequences

- **Positive**: Low fixed monthly cost, zero vendor lock-in, automatic HTTPS via Caddy, and identical `piston-network` isolation as local dev.
- **Negative**: Single-node staging (acceptable for staging/pre-launch); OS security patches and backup monitoring remain the operator's responsibility.
