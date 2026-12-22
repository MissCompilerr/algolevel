# AlgoLevel Verified Results Summary

All metrics below are directly measured from repository test runs, `k6` benchmarks, and production operations logs (`docs/metrics-log.md`, `docs/performance-analysis.md`, `docs/incidents.md`).

## 1. Platform, Tracer & Divergence Engine (Phases 1–7)

- **Test Suites**: `61/61` Maven unit/ArchUnit tests, `61/61` Vitest frontend tests, `9/9` practice reference solutions passing in Python/Java/C++, and `0` critical/serious Axe accessibility violations (`375×812` mobile & desktop).
- **Two-Stage Divergence Corpus (`services/tracer/evaluate_corpus.py`)**: **`1.00` precision / `1.00` recall** (`0` false positives across `31` correct variants and `22` buggy variants across `binary-search`, `merge-sort`, and `bfs`).

## 2. API Caching Benchmark (Phase 8, `2026-12-17/18`, Commit `5eba266a`)

- **Protocol**: Alternating `B'1 → A1 → B'2 → A2 → B'3 → A3` (`k6`, `20` VUs × `60 s`, `30 s` discarded warm-up per flag toggle) against `https://algolevel.onrender.com`.
- **Condition A (Cache Off)**: `p50` runs `1,540 ms`, `1,130 ms`, `1,240 ms` → **median `1,240 ms`** (`p95 = 2.86 s`, `12.78 req/s`, `0.00%` err).
- **Condition B' (Caffeine L1 + Upstash Redis L2)**: `p50` runs `311.10 ms`, `922.23 ms`, `858.14 ms` → **median `858.14 ms`** (`p95 = 2.51 s`, `16.21 req/s`, `0.00%` err, `99.05%` cache hit ratio).
- **Net Improvement (`(A - B') / A`)**: **`-30.80%` median `p50`**, **`-12.24%` `p95`**, **`+26.84%` throughput** (zero `p50` overlap between conditions).
- **Architecture Finding**: Redis-only initially regressed (`1.21 s` `p50`) due to cross-region TLS RTT (`~184 ms` Render Singapore ↔ Upstash `AWS AP-SOUTH-1` Mumbai), motivating the Caffeine L1 + per-key miss-lock layer.

## 3. CI/CD, Backups & Production Reliability (Phases 9–10)

- **Pipelines & Checks**: GitHub Actions CI (`ci-api`, `ci-web`, `ci-contract`, `ci-content`, `ci-tracer`), CodeQL, Gitleaks, post-deploy smoke checks, and weekly encrypted `pg_dump` backups (`backup-neon.yml`, verified via local `pg_restore`).
- **Rollback Drill (`2026-12-17`)**: Render dashboard rollback + redeploy verified in **`2m 58s`** (`docs/incidents.md`).
- **Uptime Monitoring**: Better Stack (`5`-minute checks) active since **`2026-12-06`**: **`100.0000%` availability** (`0` incidents, `none` downtime across `2026-12-06`–`2026-12-22`, 16 days).

## 4. Pilot Study Instrument (Phase 9 — Deferred Recruitment)

- **Status**: Study instrument (`/study`, `V10__study.sql`, `/admin/analytics`, Mann-Whitney U + bootstrap CI) built and validated via live stopwatch dry run (`0.95s`–`2.26s` delta, purged `2026-12-16`). Full `n >= 10/group` participant recruitment is deferred, so no time-to-pass percentage is claimed.
