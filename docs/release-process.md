# Safe Release & Rollback Process

1. **Ordered Pipeline**:
   - PR checks (`ci-api`, `ci-web`, `ci-contract`, `ci-content`, `ci-tracer`, `trivy`, `codeql`) must pass before merge.
   - Merge to `main` triggers Render + Vercel deploys.
   - `post-deploy-smoke.yml` verifies `/api/v1/ping`, `/api/v1/worlds`, `/api/v1/algorithms/binary-search`, `/status`, `/privacy`, and `/study`.
2. **Backward-Compatible Migrations**:
   - Never drop or rename live columns in the same release that removes code references. Add columns first, migrate/read in release N+1, and drop in N+2.
   - Never edit an already-applied Flyway migration (`V1`–`V10`); always add a forward-fixing migration.
3. **Rollback Runbook**:
   - **Render API**: Render Dashboard → Events → **Rollback to previous deploy** (`~2–3` min).
   - **Vercel Web**: Vercel Dashboard → Deployments → **Promote previous deployment** (`~30` sec).
   - **Database**: Roll back app binary (compatible with additive `V10__study.sql`) and apply a forward-fixing `V11__...sql` if needed.
