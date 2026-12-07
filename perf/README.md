# AlgoLevel Load Testing & Benchmark Protocol (`k6`)

## 1. Fixed Test Design

- **Script**: `perf/content-baseline.js` (`GET /api/v1/worlds`, `GET /api/v1/worlds/dsa/levels`, `GET /api/v1/algorithms/binary-search`, `GET /api/v1/algorithms/binary-search/quiz`)
- **Load Profile**: `20` Virtual Users (`--vus 20`) for `60` seconds (`--duration 60s`)
- **Warm-Up Rule**: Run **1 discarded warm-up** (`20` VUs, `30–60 s`) before each condition so Render/JVM/JIT/Neon cold starts do not skew results.
- **Repetitions**: Run **3 measured runs** per condition and report the **median** (`p50`, `p95`, `req/s`, `error rate`).
- **Isolation Rule**: Only `FEATURE_CACHE_ENABLED` (Condition B) or `CACHE_EDGE_HEADERS_ENABLED` (Condition C) changes between conditions — zero code edits or other config changes.

---

## 2. Conditions

| Condition            | Flag State                                                        | Target                                                                    |
| -------------------- | ----------------------------------------------------------------- | ------------------------------------------------------------------------- |
| **A (Control)**      | `FEATURE_CACHE_ENABLED=false`, `CACHE_EDGE_HEADERS_ENABLED=false` | `https://algolevel.onrender.com` (and/or `https://algo-level.vercel.app`) |
| **B (Redis Cache)**  | `FEATURE_CACHE_ENABLED=true`, `CACHE_EDGE_HEADERS_ENABLED=false`  | `https://algolevel.onrender.com`                                          |
| **C (Redis + Edge)** | `FEATURE_CACHE_ENABLED=true`, `CACHE_EDGE_HEADERS_ENABLED=true`   | `https://algo-level.vercel.app`                                           |

---

## 3. Running & Saving Raw Results (`perf/results/`)

```powershell
# Warm-up (discarded)
k6 run -e BASE_URL=https://algolevel.onrender.com --vus 20 --duration 30s perf/content-baseline.js

# Condition A (3 runs)
1..3 | ForEach-Object {
  k6 run -e BASE_URL=https://algolevel.onrender.com --vus 20 --duration 60s --summary-export "perf/results/cond-a-run$_.json" perf/content-baseline.js | Tee-Object -FilePath "perf/results/cond-a-run$_.txt"
}

# Condition B (after setting FEATURE_CACHE_ENABLED=true on Render)
1..3 | ForEach-Object {
  k6 run -e BASE_URL=https://algolevel.onrender.com --vus 20 --duration 60s --summary-export "perf/results/cond-b-run$_.json" perf/content-baseline.js | Tee-Object -FilePath "perf/results/cond-b-run$_.txt"
}

# Condition C (after setting CACHE_EDGE_HEADERS_ENABLED=true on Render, targeting Vercel proxy)
1..3 | ForEach-Object {
  k6 run -e BASE_URL=https://algo-level.vercel.app --vus 20 --duration 60s --summary-export "perf/results/cond-c-run$_.json" perf/content-baseline.js | Tee-Object -FilePath "perf/results/cond-c-run$_.txt"
}
```

Relative improvement is computed as `(A - B) / A`.
