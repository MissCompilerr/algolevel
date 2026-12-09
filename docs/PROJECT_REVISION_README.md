# AlgoLevel — Project Revision & Architecture Guide

A concise, interview-ready reference covering **what AlgoLevel does**, **every technology used and why**, **how the pieces connect**, and **verified engineering numbers from Phases 0–1**.

---

## 1. What AlgoLevel Is (30-Second Pitch)

AlgoLevel is an interactive algorithm learning platform where students write code (starting with Python), execute it safely in a sandbox, and step through **line-by-line animated visualizations** (arrays, pointers, variables, stdout).  
Its signature feature is the **Divergence Debugger**: it runs the student's code alongside a reference solution and pinpoints the **exact first step and variable** (`lo`, `mid`, `hi`) where their logic diverges (_"Expected `mid = 3`, got `4`"_).

---

## 2. Tech Stack & Why Each Tool Is Used

| Layer                     | Technology                                                                                               | Why We Chose It                                                                                                                                                                                     |
| ------------------------- | -------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Frontend**              | **Next.js 15** (App Router, TypeScript strict) + **Tailwind CSS**                                        | SSR + App Router structure, strict type safety, dark-first UI tokens.                                                                                                                               |
| **Code Editor**           | **Monaco Editor** (`@monaco-editor/react`)                                                               | VS Code-grade editor supporting green active-line and red error/divergence line highlights.                                                                                                         |
| **Visualizations**        | **D3.js** (`packages/viz`, `@algolevel/viz`) + **Framer Motion**                                         | D3 owns inner `<g>` SVG data joins (`enter`/`merge`/`transition`/`exit`) via `useRef` for smooth 60fps array/tree/graph animations without React DOM clashes.                                       |
| **Frontend State & Data** | **TanStack Query** + **Zustand** + **Zod**                                                               | Server state caching (`/api/v1/ping`, `/api/v1/features`), playback state (`useTracePlayer`), and fail-fast env validation.                                                                         |
| **API Contract**          | **SpringDoc OpenAPI 3.0** + `openapi-typescript` + `openapi-fetch` (`packages/api-client`)               | Backend exports `openapi.json`; frontend consumes generated `@algolevel/api-client`. CI (`ci-contract`) fails if client & spec drift.                                                               |
| **Backend**               | **Spring Boot 3.3.4 (Java 21)** Modular Monolith                                                         | Single deployable unit split into 12 strict domain packages (`auth`, `user`, `content`, `progress`, `execution`, `practice`, `quiz`, `analytics`, `engagement`, `notification`, `admin`, `common`). |
| **Boundary Enforcement**  | **ArchUnit** (`ArchitectureBoundaryTest`)                                                                | Fails the build if controllers touch repositories directly or modules make illegal cross-module imports.                                                                                            |
| **Database & Migrations** | **PostgreSQL 16** + **Flyway**                                                                           | Relational persistence with versioned SQL migrations (`V1__baseline.sql`).                                                                                                                          |
| **Cache & Rate Limiting** | **Redis 7**                                                                                              | Fast rate-limiting counters before brokering Piston runs + TTL caching for curriculum metadata.                                                                                                     |
| **Sandboxed Execution**   | **Piston** (`ghcr.io/engineer-man/piston`)                                                               | Runs untrusted user code (Python 3.10.0, Java 15.0.2, GCC 10.2.0) in isolated chroot/cgroups with **network disabled**.                                                                             |
| **Tracing & Divergence**  | **Python `sys.settrace`** (`services/tracer/`)                                                           | Records line-by-line locals/stdout into **Trace Schema v1** (`docs/schemas/trace.v1.json`) and diffs student vs reference states (`divergence.py`).                                                 |
| **Observability**         | **Micrometer + Prometheus** (`/actuator/prometheus`), `X-Request-Id` MDC filter, **Sentry** placeholders | Request tracing across frontend/backend and JVM/HTTP metrics for load testing.                                                                                                                      |
| **Email (Local Dev)**     | **Mailpit**                                                                                              | Catches transactional emails locally on SMTP `:1025` with a web inbox on `:8025`.                                                                                                                   |
| **Load Testing**          | **k6** (`perf/ping.js`)                                                                                  | Measures p95 latency and throughput against `/api/v1/ping` and `/actuator/health`.                                                                                                                  |
| **Uptime Monitoring**     | **Better Stack Uptime**                                                                                  | External synthetic checks every 3 minutes (free tier) to track uptime SLA and alert on outages.                                                                                                     |
| **CI/CD & Security**      | **GitHub Actions** + **Spotless** + **ESLint/Prettier** + **Husky/Commitlint**                           | Enforces formatting, tests, OpenAPI sync, Docker builds, **CodeQL**, **Gitleaks** (secrets), **Dependency Review**, and **Trivy** (container CVEs) on protected `main`.                             |

---

## 3. System Architecture & Security Boundaries

```text
Browser ──► Next.js (:3000) ──► Spring Boot API (:8080) ──► PostgreSQL (:5432) / Redis (:6379)
                                        │
                          (internal Docker network: piston-network)
                                        ▼
                                  Piston (:2000) ──► Python Tracer (sys.settrace)
```

**Three Cardinal Rules**:

1. **Never expose Piston to the browser**: All execution requests go through Spring Boot (which validates payload size, language allowlist, and rate limits).
2. **No business logic in controllers**: Controllers only handle HTTP mapping/validation; logic lives in domain services (enforced by ArchUnit).
3. **RFC 7807 Errors**: All API errors return standard `ProblemDetail` JSON with an `X-Request-Id` header for debugging.

---

## 4. Safety Caps & Security Protections (Tracer + Sandbox)

- **Step cap**: `2,000` steps max (`status: "step_limit"` prevents infinite loops).
- **Payload cap**: `1 MB` max trace size; collections capped at `50` items, depth `3`, strings `200` chars, circular refs marked `<circular_ref>`.
- **Anti-spoofing**: Each run uses a random delimiter token (`__TRACE_START_<UUID>__`) so `print()` cannot fake trace JSON.
- **Sandbox isolation**: Piston runs with `disable_network: true`, ephemeral `/tmp` chroot, and `privileged: true` for inner cgroup/PID limits.

---

## 5. Key Empirical Numbers (Phases 0 & 1)

- **End-to-End Latency (Binary Search)**: **129 ms** (target SLA: `< 2,000 ms`).
- **Tracer Overhead**: `0.16 ms` plain Python vs `12.50 ms` traced (~`3.2 KB` payload).
- **Merge Sort Benchmark**:
  - `N = 50`: `30.58 ms`, `1,897` steps, `446.8 KB` (`status: ok`).
  - `N = 100` & `N = 1,000`: `34.7–47.4 ms`, hits `2,000` step cap (`step_limit`). _Takeaway: use `sys.settrace` for small inputs (`N ≤ 50`), and structured algorithmic events for larger inputs in Phase 6._
- **Divergence Debugger Stress Test** (12 correct + 10 buggy binary searches):
  - **9 / 10** buggy variants caught; **6 / 12** correct variants passed (`6` false positives due to alternative loop bounds/variable names like `left`/`right`). _Takeaway: verify final answer correctness before running step-by-step diffing in Phase 6._

---

## 6. Phase 2 Additions (Database & Authentication)

- **Database Schema & Versioning**: Full ERD (`docs/database/erd.md`), `ADR-008` (UUIDv7, `TIMESTAMPTZ`, soft-delete policy, immutable `algorithm_versions`), Flyway `V2__users_and_auth.sql`, `V3__analytics_events.sql`, `V4__seed_roles.sql`.
- **Backend Auth & Security**: BCrypt (cost 12) + password/username policies, 15-min HS256 JWTs, `HttpOnly`/`Secure`/`SameSite` refresh cookies with SHA-256 hash rotation & family reuse revocation, Redis per-IP/per-account rate limiting (`429`), brute-force lockout, Google OAuth2 account linking, guest `algolevel_anon_id` session attribution, Micrometer auth counters, and `AUTH_AUDIT` logs (`docs/auth.md`).
- **Frontend Auth**: `/signup`, `/login`, `/forgot-password`, `/reset-password`, `/verify-email`, `/settings`, `/auth/callback/google`, in-memory access token with silent refresh + 401 retry, `AuthProvider`, and Next.js `middleware.ts`.
- **Staging Infra**: `ADR-009`, `infra/staging/` (Caddy automatic HTTPS + Docker Compose + daily `pg_dump` backup script), and `deploy-staging.yml`.

---

## 7. Phase 3 Additions (Content Engine & 3 Algorithms)

- **Design & Schema (`ADR-010`–`ADR-012`)**: Client-side deterministic visualization frames (`packages/viz`), immutable `algorithm_versions` rows (`uq_algorithm_versions_one_published` + `trg_algorithm_versions_immutable`), Git-backed `content/algorithms/*.json` validated against `docs/schemas/algorithm.v1.json` (`pnpm validate:content`) and typed via `@algolevel/content-types`.
- **Database & Backend (`V6__content.sql`, `V7__quiz_and_practice.sql`, `com.algolevel.content`)**: Worlds (`dsa`, `daa`), levels with prerequisites, SHA-256 content-hashed version sync (`ContentSyncService`, `ContentSeeder` for `local` profile), public read-only endpoints (`/api/v1/worlds`, `/api/v1/worlds/{slug}/levels`, `/api/v1/algorithms/{slug}`, `/quiz`, `/practice`) with quiz answer stripping and `ETag` headers, plus `CONTENT_EDITOR`/`ADMIN` sync endpoints and ArchUnit module boundary enforcement.
- **3 Core Algorithms**: `binary-search.json` (`dsa`, `array`), `bfs.json` (`dsa`, `graph`), `merge-sort.json` (`daa`, `recursion-tree`), each with Python/Java/C++ implementations, line maps, Python reference solution + 5 test inputs, 8 quiz questions, and 3 practice problems.
- **Frontend & CI Gates**: Read-only `/map` and `/algorithms/[slug]` pages via `@algolevel/api-client`, Vitest + Playwright smoke tests, `.github/workflows/ci-content.yml` (`validate:content` + `scripts/run-reference-tracer.py`), and `docs/content-guide.md`.

---

## 8. Phase 4 Additions (D3.js Visualization Engine)

- **Architecture & Contract (`ADR-013`, `ADR-014`, `frame.v1.json`)**: Pure TypeScript step generators (`generate(input) -> FrameResult` capped at `2,000` frames) decoupled from D3 SVG renderers (`render(container, frame, prevFrame, options)` + `destroy()`).
- **Step Player & Generators (`packages/viz`)**: `usePlayer` (`requestAnimationFrame`, `0.25x`–`4x`, `prefers-reduced-motion`, keyboard shortcuts), `<PlayerControls />` (scrubber, `"Showing first N steps"`, `aria-live`), and `binarySearch`, `bfs`, `mergeSort` generators verified with `fast-check` property tests.
- **D3 Renderers & Shell**: `ArrayRenderer`, `GraphRenderer` (`d3-force` frozen layout + drag + zoom), `RecursionTreeRenderer` (`d3.hierarchy` + `d3.tree` + per-level cost), shared `dark`/`light`/`high-contrast` theme, per-renderer input panels with `"Sort for me"` & `?input=` URL sharing, synchronized code highlighting, and Web Worker Empirical Complexity Chart (`O(log n)`, `O(V + E)`, `O(n log n)`).
- **Integration & Quality**: Dynamically loaded `<Visualizer />` in `/algorithms/[slug]` (`5.17 kB` route), `docs/visualization-engine.md`, Playwright E2E + `@axe-core/playwright` (`0` critical/serious violations at `375px`).

---

## 9. Phase 5 Additions (Level Map, Roadmap, Quizzes & Grading)

- **Design & Database (`ADR-015`, `ADR-016`, `V8__progress.sql`)**: `user_level_progress`, `quiz_attempts`, `quiz_attempt_answers`, `missed_questions`, partial unique active-attempt & progress indexes, `stars BETWEEN 0 AND 3`, and `merge_guest_progress` PostgreSQL function.
- **Backend (`com.algolevel.progress`, `com.algolevel.quiz`)**: Server-shuffled quiz attempts with zero answer leakage, 20-minute TTL, idempotent submit grading, monotonic stars (`1` >= 70%, `2` >= 85%, `3` = 100% + practice), prerequisite unlock recomputation, guest-to-user merge on auth (`GuestMergedEvent`), ArchUnit boundaries, and synced OpenAPI client.
- **Frontend**: SVG winding-road `/map` with Framer Motion animations, accessible list view toggle, level popover, `"Continue where you left off"` banner, guest sign-up prompt, 5-stage `RoadmapStepper`, and `QuizRunner` (keyboard `1`–`4`/`Enter`, timer, retry-safe submit, results review).

---

## 10. Phase 6 Additions (Code Editor, Animation Debug Mode & Divergence Debugger)

- **Pyodide Web Worker Tracer (`ADR-017`)**: Lazy-loaded browser Pyodide `v0.27.4` worker (`sys.settrace` scoped to `/tmp/user_code.py`), `"ready"` handshake separating cold load (`7,608 ms` cold / `2,025 ms` cached) from the `5,000 ms` `worker.terminate()` kill switch (`5,018 ms` verified in Chromium), and 3-program exact parity with `services/tracer/harness.py`.
- **Monaco Playground & Debug UI**: `next/dynamic` Monaco editor (`Python`/`Java`/`C++` tabs, `localStorage` autosave, `#snippet=` URL sharing), `useTraceRunner` sandbox hook, CSP headers (`docs/security-notes.md`), active/error/changed Monaco line decorations, D3 `ArrayRenderer`, scalar chips, `dict` tables, call stack, cumulative `stdout`, and failure-mode playback.
- **Two-Stage Divergence Engine & 53-Case Corpus**: Stage 1 output gate + Stage 2 variable-normalized semantic checkpoint alignment (`two_stage_divergence.py` & `divergence-engine.ts`), `DivergenceBanner` (`"Jump to step"` + side-by-side `"Yours vs Reference"`), and CI corpus evaluation (`31` correct, `22` buggy → **1.00 precision / 1.00 recall**).
- **Dry-Run Table & Analytics (`docs/debug-mode.md`)**: Per-step variable table with Markdown/CSV/Print export plus `debug_run`, `debug_error`, and `divergence_shown` analytics ingestion.

---

## 11. Phase 7 Additions (Practice Problems & Judging)

- **Chunk 1 — Design ADRs & Feature Flag (`ADR-018`–`020`, `ADR-016`)**:
  - `ADR-018`: Browser-only sample `Run` (Pyodide for Python) + backend `Submit` via `ExecutionPort` (`PistonAdapter` local/demo, `NoopAdapter` production default).
  - `ADR-019`: Canonical verdicts (`ACCEPTED`, `WRONG_ANSWER`, `TIME_LIMIT`, `RUNTIME_ERROR`, `COMPILE_ERROR`, `JUDGE_UNAVAILABLE`) with zero hidden test leakage.
  - `ADR-020` & `ADR-016` update: `SERVER_VERIFIED` (hidden tests passed; counts for XP, leaderboard, and 3-star mastery) vs `SELF_VERIFIED` (browser sample tests passed; completes roadmap `Practice` stage only, zero XP/3-star).
  - `judging.enabled` feature flag exposed via `/api/v1/features` (`false` in `prod`, `true` in default/local config).
- **Chunk 2 — Database Migration (`V9__submissions.sql`)**:
  - Added `submissions` (64 KB code size `CHECK`, history indexes, unique `(user_id, idempotency_key)` / `(anonymous_id, idempotency_key)`), `submission_test_results`, `hint_unlocks`, and `problem_status`, plus PostgreSQL 16 Testcontainers constraint tests in `FlywayMigrationTest`.
- **Chunk 3 — Content Schema, 9 Practice Problems & 3-Language CI Judge**:
  - Extended `algorithm.v1.json`, `@algolevel/content-types`, and `validate-content.mjs` with `input_format`, `output_format`, `constraints`, `reference_solution` (`python`/`java`/`cpp`), `3+` hints, `2+` sample tests, and `8–12` hidden tests (`is_hidden: true`).
  - Expanded all 9 practice problems (`binary-search`, `bfs`, `merge-sort`) and added `scripts/run-practice-judge.mjs` to `.github/workflows/ci-content.yml` to compile and verify all 9 reference solutions in Python, Java, and C++.
- **Chunk 4 — Execution Port, Adapters & Judge Service (`com.algolevel.execution`)**:
  - Defined `ExecutionPort` (`port/`) with `PistonAdapter` (`judging.enabled=true`) and `NoopAdapter` (`judging.enabled=false`) in `adapter/`, `PracticeHarnessBuilder` (Python/Java/C++), `PracticeJudgeService` (64 KB cap, allowlist, compile-error fast fail, sample failure detail), `ExecutionProtection` (concurrency semaphore + 3-failure circuit breaker), and ArchUnit boundary enforcement.
- **Chunk 5 — Practice API, Hints, Progress & Secrecy (`com.algolevel.practice`)**:
  - Added `/api/v1/practice/problems` (`GET` list/detail/history/hints/solution, `POST .../submissions`, `POST .../self-verify`), Redis rate limit (`429`), idempotency, server-enforced hint (`0`/`2`/`4`) & solution (`solved`/`5`) unlock rules, `SERVER_VERIFIED` 3-star rule (`PracticeVerificationService`), analytics (`problem_opened`, `problem_run`, `problem_submitted`, `problem_solved`, `hint_unlocked`), raw-JSON hidden-test secrecy tests (`45/45` Maven tests), and synced `@algolevel/api-client`.
- **Chunk 6 — Frontend Practice UI (`features/practice/`)**:
  - Built `PracticeSidebar` (difficulty & status filters, status icons, `"Next problem"` CTA), `PracticeWorkspace` (responsive split layout, Monaco editor with Python/Java/C++ tabs + `localStorage` autosave + `Ctrl+Enter`, Pyodide sample runner, `"Judging unavailable here, run samples to check your code"` fallback, `"Mark as solved (self-verified)"` vs `Submit` verdict breakdown, Description/Hints/Solution/Submissions tabs), and wired into `RoadmapStepper` + `/algorithms/[slug]`.
- **Chunk 7 — Tests, Docs & Release (`docs/practice-and-judging.md`)**:
  - Added `PracticeWorkspace.test.tsx` (`57/57` Vitest), `e2e/practice-mode.spec.ts` (`375px` `@axe-core/playwright` with `0` critical/serious violations), `docs/practice-and-judging.md`, and `docs/metrics-log.md` Phase 7 evidence.

---

## 12. Phase 8 Additions (Redis Caching & k6 Benchmarks)

- **Chunk 1 — Bottleneck Analysis & `ADR-021` (`docs/performance-analysis.md`)**:
  - Measured `20`-VU `60s` `k6` baselines: Direct Render (`p50 = 1.21 s`, `p95 = 3.26 s`, `12.71 req/s`) vs. Vercel proxy (`p50 = 830.24 ms`, `p95 = 1.45 s`, `18.86 req/s`, `min` `+351 ms` proxy hop), confirming uncached Neon DB round-trips on `0.1` vCPU dominate latency.
  - Added Micrometer `algolevel.content.query.duration` timer (`worlds`, `levels`, `algorithm`) in `ContentQueryService` and wrote `ADR-021` (versioned JSON Redis cache, `cache.enabled` toggle, fail-open + stampede protection, 500K/month Upstash budget).
- **Chunk 2 — JSON `RedisCacheManager`, Fail-Open & Versioned Keys**:
  - Added `cache.enabled` feature flag, `app.cache` TTLs (`15–30` min) & `dev:`/`prod:` key prefix, `200 ms` Redis timeout, `ResilientCacheManager` (fail-open circuit breaker, `sync = true` stampede protection, Micrometer hit/miss/error/eviction/ratio/latency metrics), typed JSON serializers (`ContentCacheConfig`), and versioned keys on public `worlds`, `levels`, `algorithm`, and `PracticeProblemPublicSummary` (never caching user state, quiz attempts, hints, or hidden tests).
- **Chunk 3 — Cache Invalidation & Admin Flush**:
  - Wired `ContentCacheInvalidator` into `ContentSyncService` (evicts `worlds`, `levels`, `algorithm`, and `practice` caches whenever content versions change on sync/seed) and added audited `POST /api/v1/admin/cache/flush` (`ADMIN`-only, `@PreAuthorize("hasRole('ADMIN')")`).
- **Chunk 4 & 5 — Edge `Cache-Control` & Redis Test Suite**:
  - Added feature-flagged `edge-headers-enabled` (`Cache-Control: public, s-maxage=300, stale-while-revalidate=60` + `ETag`) on public `worlds`, `levels`, and `algorithms/{slug}` endpoints (`ContentPublicController`).
  - Added `ResilientCacheManagerTest` (`4/4`), `RedisContentCacheIntegrationTest` (Testcontainers Redis miss/hit, JSON payload secrecy, eviction, and stopped-Redis fail-open), and `ArchitectureBoundaryTest` (`14/14`) cache module isolation (`50/50` Maven tests passed).
- **Chunk 6 — Section H Caffeine L1 + Controlled `k6` Benchmarks**:
  - Fixed Redis-only regression (`p50 = 1.21 s`) by adding an in-process Caffeine L1 cache (`60 s` TTL, `500` max entries) + per-key miss locking + `400 ms` Redis timeout in `ResilientCacheManager`.
  - Re-ran controlled `20`-VU `60 s` `k6` benchmarks (`perf/results/cond-{a,b,b-l1}-run{1..3}.{json,txt}`): median `p50` improved from `601.53 ms` (Condition A) to **`403.32 ms`** (`-32.95%`), `p95` from `1.11 s` to **`923.07 ms`** (`-16.84%`), throughput from `26.32/s` to **`34.05/s`** (`+29.37%`), with a **`99.05%`** cache hit ratio (`algolevel_cache_hit_ratio`).

---

## 13. Phase 9 Additions (Learning Analytics & Study Instrument)

- **Design & Migration (`ADR-022`–`024`, `V10__study.sql`)**:
  - Formalized event taxonomy (`viz_*`, `quiz_*`, `debug_*`, `problem_*`, `study_*`), controlled study design (`binary-search`, `merge-sort`, stratified randomization, `>= 70%` server-timed pass), and privacy/180-day retention rules.
  - Added `event_id`, `session_id`, `schema_version`, `client_occurred_at` to `analytics_events`, created `study_invites`, `study_participants`, `study_sessions`, `study_responses`, and 5 SQL views (`v_analytics_funnel`, `v_analytics_debug_usage`, `v_analytics_practice_summary`, `v_analytics_dropoff`, `v_study_participant_summary`).
- **Backend Hardening, Study APIs & Admin Analytics**:
  - Hardened `POST /api/v1/analytics/events` & `/events/batch` (allowlist, `4 KB` cap, `25`/batch cap, PII/code rejection, `event_id` idempotency, Redis rate limiting, `180`-day `@Scheduled` purge).
  - Implemented `com.algolevel.study` (admin single-use invite generation, consent, pre-quiz, stratified group assignment, server-clock timing, `60`-min idle abandonment, max `3` attempts, confidence responses) and `com.algolevel.admin` (`ADMIN`-only dashboard + median/IQR/bootstrap CI/Mann-Whitney U + `n < 10` notice + pseudonymous CSV export).
- **Web Consent, Event Queue, `/study` & `/admin/analytics`**:
  - Added batched `analytics-queue.ts` (`30`-min idle session rotation, capped offline buffer, `sendBeacon` unload flush, `Decline` silence), `<AnalyticsConsentBanner />`, `/study`, and `/admin/analytics` (`61/61` Maven + `61/61` Vitest + `next build` `19/19` routes).

---

## 14. Phase 10 Additions (Production Hardening, Backups & Uptime)

- **Uptime, Budget & Operations Docs (`ADR-025`)**:
  - Added `docs/uptime-method.md`, `docs/incidents.md`, `docs/free-tier-budget.md`, `docs/release-process.md`, `docs/operations.md`, and enriched `/api/v1/ping` with `appVersion` + `commitSha` (DB-free).
- **Security Headers, Backups & Smoke CI**:
  - Added `CSP`, `HSTS`, `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, and immutable static asset caching in `next.config.mjs` and `SecurityConfig.java`.
  - Added `.github/workflows/backup-neon.yml` (daily encrypted `pg_dump` via read-only role), `.github/workflows/post-deploy-smoke.yml`, PR deploy checklist, and `/privacy`, `/terms`, `/about` pages.

---

## 13. Monorepo Map (`algolevel/`)

- `apps/web/` — Next.js 15 frontend (`/`, `/status`, `/signup`, `/login`, `/settings`, auth flows)
- `apps/api/` — Spring Boot 3 modular monolith + ArchUnit tests
- `packages/api-client/` — Generated TypeScript API client (`pnpm gen:api`, `pnpm check:contract`)
- `packages/viz/` — `@algolevel/viz` D3.js visualization package
- `services/tracer/` — Python `sys.settrace` harness, serializer, and `divergence.py`
- `infra/` — `Dockerfile.api`, `Dockerfile.web`, `piston/` runtime scripts, and `staging/` (Caddy + backup)
- `perf/` — k6 load test scripts (`ping.js`, `auth-rate-limit.js`)
- `docs/` — ADRs (`001`–`009`), `database/erd.md`, `auth.md`, `trace.v1.json`, `openapi.json`, `architecture.md`, `metrics-log.md`, `uptime-monitoring.md`
