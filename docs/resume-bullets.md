# Resume Bullets & Evidence Mapping (Phase 11 Template)

This file tracks what is already proven vs. what awaits post-deploy/Phase 11 measurement, ensuring zero overclaiming.

| Draft Bullet | What Current Evidence Supports | Rule for Final Resume Wording |
| --- | --- | --- |
| **Full-stack Java, Spring Boot, D3.js, learning time** | Full build + `/study` instrument + frozen `binary-search` / `merge-sort` quizzes (`2026-12-09`) | Keep build wording; insert **measured** median difference + `"pilot study (n=…)"` from Phase 11 (`>= 10` per group) |
| **API faster with caching** | Caffeine L1 + Upstash Redis L2: `32.95%` faster `p50` (`601.53 ms → 403.32 ms`), `16.84%` faster `p95`, `+29.37%` RPS, `99.05%` hit ratio; Redis-only regressed (`1.21 s`) | Credit the **two-level cache (Caffeine L1 + Redis L2)**; re-run Condition A (`cache.enabled=false`) on the exact same merged build to confirm; keep the "Redis alone was slower" finding in `docs/performance-analysis.md` |
| **CI/CD & Uptime** | CI/CD (`ci-api`, `ci-web`, `ci-contract`, `ci-content`, `ci-tracer`, `codeql`, `trivy`, `post-deploy-smoke`, weekly `backup-neon`); Better Stack `t645896` running since `2026-12-06` | State **measured Better Stack uptime %** and **exact number of weeks** (export after `>= 4` weeks) |

## Remaining Post-Merge Verification Steps
1. Merge `feat/phases-9-10` into `main` so Render & Vercel deploy the final build.
2. Re-run Condition A (`FEATURE_CACHE_ENABLED=false`, `3` runs) and Condition B' (`FEATURE_CACHE_ENABLED=true`, `3` runs) on that **same build** and check the Upstash command counter (`<= 500K`/month).
3. Run the live debug E2E (`e2e/debug-mode.spec.ts`) against `https://algo-level.vercel.app` to confirm the new CSP headers do not block Pyodide or Monaco.
4. Practise one Render rollback + one local `pg_restore` from `backup-neon.yml`.
5. Run the Phase 9 dry run (`2–3` volunteers + stopwatch check, then delete dry-run rows) before starting Phase 11 (`n >= 10` per group).
