# Phase 8 Performance & Bottleneck Analysis

**Date**: 2026-12-07  
**Script**: `perf/content-baseline.js` (`20` VUs, `60 s`, uncached, `cache.enabled = false`)  
**Endpoints**: `GET /api/v1/worlds`, `GET /api/v1/worlds/dsa/levels`, `GET /api/v1/algorithms/binary-search`, `GET /api/v1/algorithms/binary-search/quiz`

---

## 1. Direct Render vs. Vercel Proxy (`k6` Comparison)

| Target                                               | Requests |     Req/s | Error Rate |       `min` |     `p50` (med) |        `p95` |    `max` |
| ---------------------------------------------------- | -------: | --------: | ---------: | ----------: | --------------: | -----------: | -------: |
| **Direct Render** (`https://algolevel.onrender.com`) |    `808` | `12.71/s` |    `0.00%` | `140.04 ms` |    **`1.21 s`** | **`3.26 s`** | `5.93 s` |
| **Vercel Proxy** (`https://algo-level.vercel.app`)   |  `1,192` | `18.86/s` |    `0.00%` | `491.44 ms` | **`830.24 ms`** | **`1.45 s`** | `2.36 s` |

### Key Observations

1. **Proxy Hop Overhead vs. Connection Pooling**:
   - At low concurrency (`min`), the Vercel Next.js App Router proxy (`/api/[...path]/route.ts`) adds ~`351 ms` (`491.44 ms` vs `140.04 ms`).
   - Under `20`-VU load, Vercel's serverless edge (`bom1` -> Render Singapore) pools keep-alive connections and outperforms 20 direct client TLS/HTTP connections hitting Render (`p50 = 830.24 ms` vs `1.21 s`, `p95 = 1.45 s` vs `3.26 s`).
2. **Database & Serialization Bottleneck**:
   - Even without the Vercel proxy, uncached `p50` (`1.21 s`) and `p95` (`3.26 s`) exceed the `< 250 ms` target by `5x–13x`.
   - Each iteration executes multiple PostgreSQL round-trips against Neon (`worlds`, `levels` + `level_prerequisites` + `algorithms`, `algorithm` + `algorithm_versions` + `world` + JSONB parsing) on Render's single free-tier `0.1` vCPU instance.
   - **Conclusion**: Eliminating repeated Neon PostgreSQL queries via **Redis caching** (Outcome 1) directly targets the dominant bottleneck. Edge `Cache-Control` headers (Condition C) can then be layered separately to trim the Vercel proxy hop.

---

## 2. DB Query Timer Instrumentation

Added Micrometer `Timer` (`algolevel.content.query.duration`, tag `query=worlds|levels|algorithm`, histogram enabled) around `ContentQueryService.listWorlds()`, `listWorldLevels()`, and `getPublishedAlgorithm()` so `/actuator/metrics/algolevel.content.query.duration` and `/actuator/prometheus` isolate DB + mapping latency from HTTP/proxy overhead.

---

## 3. Upstash Redis Region & Free-Tier Command Budget

- **Upstash Endpoint**: `smooth-locust-198406.upstash.io:6379` (`algolevel-redis`, **AWS `ap-south-1` / Mumbai** — cross-region relative to Render Singapore and Neon `ap-southeast-1`, which explains the `~184 ms` Redis TLS RTT).
- **Command Counter Snapshot**: `3.5K` commands recorded before the alternating `k6` re-check (`$0.00` Free Tier).
- **Monthly Free-Tier Cap**: `500,000` commands/month (`~16,600` commands/day).
- **Estimated Usage**:
  - Cache hit on a public content endpoint: `1` Redis `GET` command.
  - Cache miss (once per `30`-min TTL per key across ~6–12 keys): `1` `GET` + `1` `SETEX`.
  - At `3,000` cached content requests/day + `500` auth/practice rate-limit checks/day (`~4,000` commands/day = `~120,000` commands/month), total usage stays under **25%** of the `500,000`/month free-tier allowance.

---

## 4. Measured Caching Finding (Section H: Caffeine L1 + Redis L2)

1. **Redis-Only Bottleneck (Condition B)**:
   - Enabling Redis-only caching initially regressed median `p50` from `601.53 ms` (Condition A) to `1.21 s` (`14.04 req/s`).
   - `/actuator/prometheus` showed Upstash TLS `GET` latency averaged `~184 ms` (spiking past the `200 ms` `REDIS_TIMEOUT_MS`), while coarse `synchronized` locking on `FailOpenCache.get(key, Callable)` serialized all 20 VUs and triggered fail-open DB fallbacks _after_ waiting `200 ms`.
2. **Two-Level Cache Fix (Condition B' — Section H)**:
   - Added an in-process **Caffeine L1 cache** (`60 s` TTL, `500` max entries, invalidated on `evict`/`clear`) in front of Redis L2, replaced the coarse `synchronized` monitor with per-key miss locking, and bumped the default Redis timeout to `400 ms`.
   - Re-measuring with the identical `20`-VU `60 s` protocol improved median `p50` to **`403.32 ms`** (`-32.95%` vs Condition A), `p95` to **`923.07 ms`** (`-16.84%`), throughput to **`34.05 req/s`** (`+29.37%`), and achieved a **`99.05%`** cache hit ratio (`4,269` hits / `41` misses). Remaining latency is bounded by India→Singapore WAN RTT (`125.38 ms` min) and the intentionally uncached `/quiz` endpoint (`ADR-021`).

---

## 5. Same-Build Alternating Re-Check (`2026-12-17/18`, Commit `5eba266a`)

To eliminate time-of-day drift on Render's free instance, Conditions `B'` (`FEATURE_CACHE_ENABLED=true`) and `A` (`FEATURE_CACHE_ENABLED=false`) were alternated (`B'1 → A1 → B'2 → A2 → B'3 → A3`) on the identical deployed build (`5eba266a`), with a discarded `30 s` warm-up after every flag toggle:

- **Condition `B'` (`p50`s)**: `311.10 ms`, `922.23 ms`, `858.14 ms` (**median `858.14 ms`**, median `p95 = 2.51 s`, median `16.21 req/s`)
- **Condition `A` (`p50`s)**: `1,540 ms`, `1,130 ms`, `1,240 ms` (**median `1,240 ms`**, median `p95 = 2.86 s`, median `12.78 req/s`)
- **Overlap Check**: **Zero overlap** (`B'` max `922.23 ms` < `A` min `1,130 ms`), confirming **`-30.80%` median `p50`**, **`-12.24%` `p95`**, and **`+26.84%` throughput** (`0.00%` error rate across all 6 runs).
- **Interview Framing**: _"Redis over a ~184 ms cross-region link (`ap-south-1` ↔ Singapore) was slower than direct DB queries, so we added an in-process Caffeine L1 layer with per-key miss locking."_
