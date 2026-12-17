# AlgoLevel Metrics & Evidence Log

This document records empirical benchmarks, divergence debugger reliability evaluations, user study metrics, and uptime SLA logs across phases.

---

## 1. Execution & Tracer Benchmarks

### 1.1 Merge Sort Workload Benchmark (Phase 0 → Phase 1 Carry-Over)

**Date**: 2026-11-30  
**Environment**: Windows 11, Python 3.13.15 (`services/tracer/harness.py`, `MAX_STEPS = 2000`, `MAX_TRACE_SIZE_BYTES = 1 MB`)  
**Workload**: Recursive Merge Sort on `N` random integers (`random.seed(42)`).

| Input Size (`N`) | Plain Execution (ms) | Traced Execution (ms) | Status       | Steps Recorded | Truncated | Payload Size |
| ---------------: | -------------------: | --------------------: | ------------ | -------------: | :-------: | -----------: |
|           **50** |              7.69 ms |              30.58 ms | `ok`         |          1,897 |  `false`  |     446.8 KB |
|          **100** |              0.63 ms |              34.70 ms | `step_limit` |          2,000 |  `true`   |     462.3 KB |
|        **1,000** |              3.00 ms |              47.41 ms | `step_limit` |          2,000 |  `true`   |     305.8 KB |

**Key Findings**:

- **Latency**: Even at `N = 1,000`, traced execution terminates cleanly in **47.41 ms** (well under the 2,000 ms end-to-end SLA).
- **Step Cap Behavior**: Because `sys.settrace` captures every Python line/call/return event, recursive Merge Sort exceeds the `2,000`-step safety cap around `N ≈ 55–100`.
- **Action for Phase 6**: Keep `N ≤ 50` for full `sys.settrace` step-by-step replay, and emit coarse-grained structured algorithmic events (e.g. `compare`, `merge`, `split`) for larger educational datasets (`N = 100–1,000`).

---

## 2. Divergence Debugger Stress Test (Binary Search)

**Date**: 2026-11-30  
**Comparator**: `services/tracer/divergence.py` (`compare_traces` / `run_divergence_spike`)  
**Reference Implementation**: Canonical iterative binary search (`lo = 0`, `hi = len(arr) - 1`, `while lo <= hi`, `mid = (lo + hi) // 2`) on `[1, 3, 5, 7, 9, 11, 13, 15]`.

### 2.1 Correct Implementations (12 Variants — Target: `hasDivergence = false`)

**Result**: **6 / 12 passed** (`6` false positives).

|   # | Variant                                                  | Expected     | Actual Result                      |                                               Notes / Root Cause |
| --: | -------------------------------------------------------- | ------------ | ---------------------------------- | ---------------------------------------------------------------: |
|   1 | Canonical `lo <= hi`                                     | `equivalent` | `equivalent`                       |                                                      Exact match |
|   2 | Overflow-safe `mid = lo + (hi - lo) // 2`                | `equivalent` | `equivalent`                       |                                                           Passed |
|   3 | Swapped `if/elif` branch order (`<`, `>`, `==`)          | `equivalent` | `equivalent`                       |                                                           Passed |
|   4 | Bitwise `mid = (lo + hi) >> 1`                           | `equivalent` | `equivalent`                       |                                                           Passed |
|   5 | Temp variable `val = arr[mid]`                           | `equivalent` | `equivalent`                       |                                                           Passed |
|   6 | Helper counter `steps += 1`                              | `equivalent` | `equivalent`                       |                                                           Passed |
|   7 | `while lo < hi` closed interval + post-check             | `equivalent` | **False Positive** (`extra_steps`) |                Extra final snapshot `{'ans': 6}` after loop exit |
|   8 | Half-open interval `[lo, hi)` (`hi = len(arr)`)          | `equivalent` | **False Positive** (`hi: 7 vs 8`)  |   Valid invariant uses `hi = len(arr)` instead of `len(arr) - 1` |
|   9 | Two-pointer `lo = -1, hi = len(arr), lo + 1 < hi`        | `equivalent` | **False Positive** (`lo: 0 vs -1`) |                    Valid invariant uses different initial bounds |
|  10 | Recursive binary search (`lo, hi` params)                | `equivalent` | **False Positive** (`lo: 0 vs 4`)  |  Recursive frame return snapshots differ from iterative sequence |
|  11 | Renamed pointers (`left`, `right` instead of `lo`, `hi`) | `equivalent` | **False Positive** (`mid: 3 vs 6`) | `DEFAULT_KEY_VARS` only tracks `lo`/`hi`, missing `left`/`right` |
|  12 | Tuple unpacking `lo, hi = 0, len(arr) - 1`               | `equivalent` | **False Positive** (`lo: 0 vs 4`)  |                Simultaneous assignment changes snapshot grouping |

### 2.2 Buggy Implementations (10 Variants — Target: `hasDivergence = true`)

**Result**: **9 / 10 detected** (`1` false negative on lucky input).

|   # | Bug Pattern                                                | Detected? | Reported Divergence                                                                                 |
| --: | ---------------------------------------------------------- | :-------: | --------------------------------------------------------------------------------------------------- |
|   1 | Off-by-one `mid = (lo + hi + 2) // 2`                      |  **YES**  | `mid`: expected `3`, got `4`                                                                        |
|   2 | Forgot `+1` (`lo = mid`)                                   |  **YES**  | `lo`: expected `4`, got `3`                                                                         |
|   3 | Forgot `-1` (`hi = mid`, target `4`)                       |  **YES**  | `hi`: expected `2`, got `3`                                                                         |
|   4 | `while lo < hi` without post-check (target `13`)           |  **NO**   | Returned `equivalent` because `13` was hit at `mid=6` before `lo == hi` (fails on edge target `15`) |
|   5 | Inverted comparison (`arr[mid] > target` → `lo = mid + 1`) |  **YES**  | `lo`: expected `4`, got `0`                                                                         |
|   6 | `hi = len(arr)` with `lo <= hi` (target `99`)              |  **YES**  | `hi`: expected `7`, got `8`                                                                         |
|   7 | Operator precedence bug `mid = lo + hi // 2`               |  **YES**  | `mid`: expected `5`, got `7`                                                                        |
|   8 | Returns `arr[mid]` instead of index `mid`                  |  **YES**  | `ans`: expected `6`, got `13`                                                                       |
|   9 | `lo` initialized to `1` instead of `0`                     |  **YES**  | `lo`: expected `0`, got `1`                                                                         |
|  10 | `hi` initialized to `len(arr) - 2`                         |  **YES**  | `hi`: expected `7`, got `6`                                                                         |

**Actionable Takeaways for Phase 6 Divergence Engine**:

1. **Check Final Output First**: Only run step-by-step divergence when the student's final answer (`ans`) actually fails the test case. That immediately eliminates all 6 false positives for correct implementations!
2. **Track Variable Roles, Not Hardcoded Names**: Normalize `left`/`right` ↔ `lo`/`hi` or compare array-access indices (`arr[mid]`) rather than raw `lo`/`hi` bounds.
3. **Multi-Input Test Suite**: Bug #4 (`lo < hi` without post-check) proves divergence checks must run across edge targets (first element, last element, missing element).

### 2.3 Phase 6 Two-Stage Divergence Corpus Evaluation (`services/tracer/evaluate_corpus.py`)

**Date**: 2026-12-06  
**Engine**: `services/tracer/two_stage_divergence.py` (Stage 1 output comparison on `reference.test_inputs` -> Stage 2 semantic-checkpoint alignment with variable normalization)  
**CI Gate**: `.github/workflows/ci-content.yml` (`python3 -m pytest services/tracer -v`)

| Algorithm       | Correct Variants | Buggy Variants |     TP |    FP |     TN |    FN | Precision |   Recall |
| --------------- | ---------------: | -------------: | -----: | ----: | -----: | ----: | --------: | -------: |
| `binary-search` |               15 |             10 |     10 |     0 |     15 |     0 |  **1.00** | **1.00** |
| `merge-sort`    |                8 |              6 |      6 |     0 |      8 |     0 |  **1.00** | **1.00** |
| `bfs`           |                8 |              6 |      6 |     0 |      8 |     0 |  **1.00** | **1.00** |
| **Total**       |           **31** |         **22** | **22** | **0** | **31** | **0** |  **1.00** | **1.00** |

---

## 3. Uptime Monitoring Log

- **Provider**: Better Stack Uptime (`t645896`, **5-minute** check interval)
- **Monitors Started**: `2026-12-06T13:34:00Z` (`2026-12-06T19:04+05:30` IST)
- **First-Deploy Date**: `2026-12-05` (UTC) / `2026-12-06` (IST)
- **Production Stack**:
  - **API (Render)**: `https://algolevel.onrender.com` (`GET /api/v1/ping` → `200 OK`, `status: "UP"`, `GET /api/v1/worlds` → `200 OK`)
  - **Database (Neon PostgreSQL)**: `ap-southeast-1` (`Flyway V1–V8` applied)
  - **Cache / Rate Limit (Upstash Redis)**: `smooth-locust-198406.upstash.io:6379` (TLS `PING` → `PONG`)
  - **Web (Vercel)**: `https://algo-level.vercel.app` (`GET /status` → `200 OK`)
- **Target Endpoints**: `GET https://algolevel.onrender.com/api/v1/ping` (keyword `"UP"`) and `GET https://algo-level.vercel.app/status`
- **Details**: See [`docs/uptime-monitoring.md`](./uptime-monitoring.md).

---

## 4. User Study / Comprehension Log

- **Status**: Scheduled for later phases.

---

## 5. Content Endpoint Latency Baseline (Phase 3 — Uncached, Pre-Redis)

- **Date**: 2026-12-02
- **Note**: Recorded prior to Phase 8 Redis caching (`@Cacheable` / TTL invalidation).
- **Local H2 Integration Run (`ContentPipelineIntegrationTest`)**: `0.462 s` total for full `ContentSyncService` seeding (3 algorithms: `binary-search`, `bfs`, `merge-sort`), duplicate-sync idempotency check, version increment check, immutability rejection, and `GET /api/v1/algorithms/{slug}/quiz` answer-stripping check.
- **Local Docker PostgreSQL Uncached Baseline (`GET /api/v1/worlds`, `GET /api/v1/worlds/dsa/levels`, `GET /api/v1/algorithms/binary-search`, `GET /api/v1/algorithms/binary-search/quiz`)**:
  - **Date**: 2026-12-05 (`k6 run perf/content-baseline.js`, `5` VUs for `20s`, `175` iterations, `700` HTTP requests).
  - **Checks**: `875 / 875` (`100.00%` passed), `0.00%` error rate (`0 / 700`).
  - **Latency (`http_req_duration`)**: `avg = 18.82 ms`, `min = 4.93 ms`, **`p50 (med) = 12.61 ms`**, `p90 = 26.03 ms`, **`p95 = 29.25 ms`**, `max = 331.85 ms` (`34.48 req/s`).
- **Deployed Render + Neon Uncached Baseline (`https://algolevel.onrender.com`, 2026-12-06)**:
  - **Config**: `k6 run -e BASE_URL=https://algolevel.onrender.com --vus 20 --duration 60s perf/content-baseline.js` (`249` iterations, `996` requests).
  - **Latency (`http_req_duration`)**: `avg = 1.09 s`, `min = 117.96 ms`, **`p50 (med) = 995.54 ms`**, `p90 = 1.80 s`, **`p95 = 2.11 s`**, `max = 5.22 s` (`15.99 req/s`).
  - **Notes**: `worlds` and `dsa levels` returned `200` (`100%`), while `binary-search` and `quiz` returned `404` (`50%` error rate) because `Dockerfile.api` did not yet copy `./content` for startup sync (fixed in `Dockerfile.api` alongside same-origin `/api/*` rewrite in `next.config.mjs` and `auto-verify-when-mail-disabled` in `prod` profile). Re-run `20`-VU baseline after merging to `main`.
  - **Live Auth Rate-Limit Check (`2026-12-06`)**: `POST https://algolevel.onrender.com/api/v1/auth/login` returned `401 INVALID_CREDENTIALS` on attempts `1–10` and `429 RATE_LIMIT_EXCEEDED` on attempts `11–12`.
- **Phase 3 Gap Closure Checks (2026-12-03 / 2026-12-04)**:
  - `ci-content.yml` on `main` (`174bbc6`, run `47097711809`) **passed** (`Validate algorithm JSON schemas & rules: success`, `Run Python reference solutions & trace semantic state vars: success`).
  - `ci-api.yml` on `main` (`174bbc6`, run `47097711708`) **passed** (`Backend Test, Lint & Coverage: success`).
  - Playwright Chromium installed and `e2e/content.spec.ts` + `e2e/visualizer.spec.ts` passed (`7/7` tests).
  - Docker Desktop is not running locally (`//./pipe/dockerDesktopLinuxEngine` unavailable), so running the 7 Testcontainers tests locally still requires starting Docker Desktop.
  - `content/algorithms/*.json` currently carry `"reviewed_by": "Shivani (self-reviewed; pending peer review)"` pending classmate review of the 24 quiz questions and 3 complexity tables.

---

## 6. Phase 4 Visualization Engine & Complexity Benchmark

- **Date**: 2026-12-03
- **Frame Generation & Cap**: `binarySearch`, `bfs`, and `mergeSort` default frame generation completes in `< 100 ms` (`Generators.test.ts`); 1,000-element Merge Sort caps cleanly at `MAX_FRAMES = 2,000` with `truncated: true`.
- **Bundle Size (`next build`)**: `/algorithms/[slug]` route is `5.17 kB` (`135 kB` First Load JS) with `<Visualizer />` loaded via `next/dynamic(..., { ssr: false })`.
- **E2E & Accessibility (`Playwright` + `@axe-core/playwright`)**: `7/7` tests passed (`e2e/content.spec.ts` + `e2e/visualizer.spec.ts`), including dark/light screenshots, `375px` mobile layout, and `0` critical/serious WCAG 2.0 A/AA violations.

---

## 7. Phase 7 Practice Mode & Judging Verification

- **Date**: 2026-12-07
- **Reference Judge Harness (`scripts/run-practice-judge.mjs`)**: `9/9` Java reference solutions compiled and passed all `10–11` sample + hidden tests locally; Python, Java, and C++ all wired into `.github/workflows/ci-content.yml`.
- **Backend Unit, ArchUnit & Secrecy Suite**: `45/45` Maven tests passed (`PracticeJudgeServiceTest` `4/4`, `PracticeServiceAndSecrecyTest` `4/4` including raw-JSON zero hidden-test leakage, `JUDGE_UNAVAILABLE`, `429` rate limit, idempotency, hint/solution locks, and `SERVER_VERIFIED` 3-star rule, `ArchitectureBoundaryTest` `13/13`).
- **Frontend Unit & E2E (`@algolevel/web`)**:
  - Vitest: `19/19` test files, `57/57` tests passed (`PracticeWorkspace.test.tsx` covering `judging.enabled=false` self-verify and `judging.enabled=true` `WRONG_ANSWER` -> `ACCEPTED`).
  - Playwright + Axe (`e2e/practice-mode.spec.ts`): passed in `2.8 s` (`0` critical/serious accessibility violations at `375x812` mobile viewport).
  - `next build`: `/algorithms/[slug]` `8.92 kB` (`177 kB` First Load JS) with `PracticeWorkspace` loaded via `next/dynamic(..., { ssr: false })`.

---

## 8. Phase 8 Controlled `k6` Benchmark & Cache Metrics (2026-12-09)

- **Design**: `perf/content-baseline.js` against `https://algolevel.onrender.com`, `20` VUs for `60 s`, `1` discarded `30 s` warm-up + `3` measured runs per condition, reporting the **median** (`p50`, `p95`, `req/s`, error rate). Only `FEATURE_CACHE_ENABLED` (and the Section H Caffeine L1 fix) changed between conditions.
- **Command**:
  ```powershell
  k6 run -e BASE_URL=https://algolevel.onrender.com --vus 20 --duration 60s --summary-export perf/results/<run>.json perf/content-baseline.js
  ```

| Condition                                                     | Run 1 `p50` / `p95` / RPS  | Run 2 `p50` / `p95` / RPS     | Run 3 `p50` / `p95` / RPS     | **Median `p50`** | **Median `p95`** | **Median RPS** | Error Rate |
| ------------------------------------------------------------- | -------------------------- | ----------------------------- | ----------------------------- | ---------------: | ---------------: | -------------: | ---------: |
| **A: Cache Off** (`FEATURE_CACHE_ENABLED=false`)              | 737.64ms / 1.66s / 20.32/s | 601.53ms / 1.11s / 26.32/s    | 522.17ms / 1.02s / 27.93/s    |    **601.53 ms** |       **1.11 s** |    **26.32/s** |    `0.00%` |
| **B: Redis-Only** (`FEATURE_CACHE_ENABLED=true`, pre-L1)      | 1.88s / 3.39s / 9.42/s     | 1.21s / 2.15s / 14.04/s       | 921.54ms / 1.83s / 17.48/s    |       **1.21 s** |       **2.15 s** |    **14.04/s** |    `0.00%` |
| **B': L1 Caffeine + L2 Redis** (`FEATURE_CACHE_ENABLED=true`) | 504.80ms / 1.51s / 24.90/s | 349.17ms / 920.92ms / 34.91/s | 403.32ms / 923.07ms / 34.05/s |    **403.32 ms** |    **923.07 ms** |    **34.05/s** |    `0.00%` |

- **Relative Change (`(A - B') / A`)**:
  - **`p50` latency**: **`-32.95%`** (`601.53 ms` → `403.32 ms`)
  - **`p95` latency**: **`-16.84%`** (`1,110 ms` → `923.07 ms`)
  - **Throughput**: **`+29.37%`** (`26.32 req/s` → `34.05 req/s`)
- **Prometheus Telemetry (`/actuator/prometheus` after Condition B')**:
  - `algolevel_cache_hit_ratio`: **`0.9905` (`99.05%`)** (`4,269` hits vs `41` misses across `content:worlds`, `content:levels`, `content:algorithm`).
  - **Why Redis-only (Condition B) regressed & why `p50` floors at `~403 ms`**: Upstash TLS RTT (`~184 ms` avg) plus coarse `synchronized` locking in `FailOpenCache` caused threads to queue and trip the `200 ms` timeout. Adding Caffeine L1 (`60 s` TTL) + per-key miss locking + `400 ms` timeout eliminated Redis RTT from repeated reads; remaining latency is bounded by India→Singapore WAN RTT (`min = 125.38 ms`) and the intentionally uncached `/quiz` endpoint (`ADR-021`).
- **Raw `k6` outputs**: `perf/results/cond-a-run{1..3}.{json,txt}`, `perf/results/cond-b-run{1..3}.{json,txt}`, and `perf/results/cond-b-l1-run{1..3}.{json,txt}`.

### Same-Build Alternating Re-Check (`2026-12-17/18`, Commit `5eba266a`)

- **Order**: `B'1 → A1 → B'2 → A2 → B'3 → A3` (30 s discarded warm-up after each `FEATURE_CACHE_ENABLED` toggle; Upstash `algolevel-redis` confirmed in `AWS AP-SOUTH-1` / Mumbai, starting counter `3.5K` commands).
- **Results (`perf/results/recheck-{a,b}{1..3}.{json,txt}`)**:
  - **`B'` (Caffeine L1 + Redis L2)**: `p50` = `311.10 ms`, `922.23 ms`, `858.14 ms` (**median `858.14 ms`**, median `p95 = 2.51 s`, median `16.21 req/s`, `0.00%` err)
  - **`A` (Cache Off)**: `p50` = `1,540 ms`, `1,130 ms`, `1,240 ms` (**median `1,240 ms`**, median `p95 = 2.86 s`, median `12.78 req/s`, `0.00%` err)
  - **Overlap Check**: Zero `p50` overlap (`B'` max `922.23 ms` < `A` min `1,130 ms`).
  - **Relative Change `(A - B') / A`**: **`p50 = -30.80%`**, **`p95 = -12.24%`**, **throughput `+26.84%`**.

---

## 9. Phase 9 & 10 Verification & Instrument Freeze (`2026-12-09`)

- **Instrument Freeze Date**: `2026-12-09` (pre-quiz, `binary-search` & `merge-sort` study quizzes, `70%` pass threshold, and server `started_at → passed_at` timing logic frozen per `ADR-023` and `docs/study-protocol.md`).
- **Backend Unit, Hardening & ArchUnit Suite**: `61/61` Maven tests passed (`AnalyticsHardeningTest` `5/5`, `StudyServiceTest` `3/3`, `StudyStatisticsServiceTest` `2/2`, `ArchitectureBoundaryTest` `15/15`).
- **Frontend Unit & Build (`@algolevel/web`)**: `21/21` Vitest files, `61/61` tests passed (`analytics-queue.test.ts`, `AnalyticsConsentBanner.test.tsx`), and `next build` compiled `19/19` routes including `/study`, `/admin/analytics`, `/privacy`, `/terms`, and `/about`.
- **Contract Sync (`check:contract`)**: Passed (`packages/api-client/src/schema.d.ts` regenerated and verified against `openapi.json`).

### Phase 9 Live Dry-Run & Stopwatch Check (`2026-12-16`)

- **Target**: `https://algo-level.vercel.app/api/v1/study/**` (after fixing `/api/[...path]` proxy header forwarding for `X-Study-Participant` in `832c5f2`).
- **Stopwatch vs. Server `timeToPassSeconds`**:

| Invite Code       | Pseudonymous ID | Group | Algorithm       |  Score | Status   | Stopwatch (`s`) | Server `timeToPassSeconds` | Delta (`s`) |
| ----------------- | --------------- | :---: | --------------- | -----: | -------- | --------------: | -------------------------: | ----------: |
| `STUDY-DRY1-0001` | `P-7J6NXM`      |  `A`  | `binary-search` | `100%` | `PASSED` |         `14.95` |                       `14` |      `0.95` |
| `STUDY-DRY2-0002` | `P-NEXRT6`      |  `B`  | `binary-search` | `100%` | `PASSED` |         `17.18` |                       `16` |      `1.18` |
| `STUDY-DRY3-0003` | `P-7FMQEA`      |  `A`  | `merge-sort`    | `100%` | `PASSED` |         `13.26` |                       `11` |      `2.26` |

- **Cleanup**: Dry-run rows (`P-7J6NXM`, `P-NEXRT6`, `P-7FMQEA`, `STUDY-DRY%`, and associated `study_*` analytics events) purged from Neon prior to Phase 11 recruitment.
