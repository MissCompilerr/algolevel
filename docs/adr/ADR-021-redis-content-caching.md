# ADR-021: Versioned Redis Content Caching (`cache.enabled` & Fail-Open)

- **Status**: Accepted
- **Date**: 2026-12-07
- **Phase**: Phase 8 (Redis Caching & `k6` Benchmarks)

## Context

Uncached `20`-VU `k6` baselines against Render (`p50 = 1.21 s`, `p95 = 3.26 s`) and Vercel (`p50 = 830.24 ms`, `p95 = 1.45 s`) show that repeated PostgreSQL queries to Neon on every public curriculum read dominate request latency (`docs/performance-analysis.md`).

## Decision

1. **What the Cache Stores (Public, User-Independent Responses Only)**:
   - `GET /api/v1/worlds` (`worlds`)
   - `GET /api/v1/worlds/{slug}/levels` (`levels:{worldSlug}`)
   - `GET /api/v1/algorithms/{slug}` (`content:algorithm:{slug}:v{versionId}`)
   - Public problem metadata/samples for `GET /api/v1/practice/problems` (merged dynamically with per-user status from DB, never caching user status).
2. **What the Cache NEVER Stores**:
   - Per-user progress, `/map` user state, quiz attempts, quiz questions/answers for an attempt, practice submissions, hints, or unlocked solutions.
   - Hidden test inputs or expected outputs (`is_hidden = true`).
3. **Versioned Keys & Invalidation**:
   - Keys include the published version ID/number (and an environment prefix such as `prod:` / `dev:`) so publishing a new content version never serves stale bodies.
   - `POST /api/v1/admin/content/sync` and startup seeding evict/replace affected algorithm, worlds, and levels cache entries; `POST /api/v1/admin/cache/flush` provides an audited admin flush.
4. **Serialization, Feature Flag, Fail-Open & Stampede Protection**:
   - Use Spring Cache with `RedisCacheManager` and JSON serialization (`GenericJackson2JsonRedisSerializer`), never Java serialization.
   - Gate caching behind `cache.enabled` (exposed via `/api/v1/features`) for clean Condition A (`false`) vs Condition B (`true`) A/B benchmarking.
   - Configure `100–200 ms` Redis command timeout + fail-open `CacheErrorHandler` and circuit breaker so Redis slowdowns/outages fall back cleanly to PostgreSQL.
   - Enable `sync = true` / single-flight stampede protection on cache rebuilds.

## Consequences

- Public content reads drop from multiple Neon PostgreSQL queries to a single Singapore-local Redis read on cache hit.
- Production remains resilient if Upstash Redis is unreachable or exceeds latency bounds (fail-open).
- Edge `Cache-Control` headers (`s-maxage`, `stale-while-revalidate`) are measured separately as Condition C so Redis gains are isolated cleanly.
