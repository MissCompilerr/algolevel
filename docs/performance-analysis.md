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

- **Upstash Endpoint**: `smooth-locust-198406.upstash.io:6379` (co-located in `ap-southeast-1` / Singapore alongside Render Singapore and Neon `ap-southeast-1`).
- **Monthly Free-Tier Cap**: `500,000` commands/month (`~16,600` commands/day).
- **Estimated Usage**:
  - Cache hit on a public content endpoint: `1` Redis `GET` command.
  - Cache miss (once per `30`-min TTL per key across ~6–12 keys): `1` `GET` + `1` `SETEX`.
  - At `3,000` cached content requests/day + `500` auth/practice rate-limit checks/day (`~4,000` commands/day = `~120,000` commands/month), total usage stays under **25%** of the `500,000`/month free-tier allowance.
