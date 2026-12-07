# Practice Mode & Judging Architecture

## 1. Overview

AlgoLevel's Practice Mode provides a GeeksforGeeks-style coding workspace per algorithm (`binary-search`, `bfs`, `merge-sort`), combining:

- A filterable problem sidebar (`easy` / `medium` / `hard`, `unsolved` / `solved`).
- Browser-first **Run Samples** execution (Pyodide Web Worker for Python; `"Run unavailable here"` for Java/C++ unless `judging.enabled` is on).
- Backend **Submit** judging over hidden tests via `ExecutionPort` (`ADR-018`).
- Graceful production fallback (`judging.enabled = false`) with `"Judging unavailable here, run samples to check your code"` and **Self-Verified** progression (`ADR-020`).

---

## 2. Hexagonal Port & Adapters (`com.algolevel.execution`)

- **Port (`com.algolevel.execution.port.ExecutionPort`)**:
  - `ExecutionResult execute(ExecutionLanguage language, String source, String stdin, ExecutionLimits limits)`
  - Domain services (`PracticeJudgeService`, `PracticeService`) depend **only** on `ExecutionPort` (enforced by `ArchitectureBoundaryTest`).
- **Adapters (`com.algolevel.execution.adapter`)**:
  - **`PistonAdapter`**: Active when `judging.enabled = true` (local dev & Docker Compose demos). Calls internal `PistonClient` (`:2000`) and maps compile/run/signal results to `ExecutionStatus`.
  - **`NoopAdapter`**: Active when `judging.enabled = false` (production default). Returns `ExecutionStatus.UNAVAILABLE` without executing or storing submissions.

---

## 3. Verdicts & Verification Levels

### Canonical Verdicts (`ADR-019`)

- `ACCEPTED`: All test cases matched expected output (trimmed whitespace or custom checker).
- `WRONG_ANSWER`: Program exited `0` within limits, but at least one test output differed.
- `TIME_LIMIT`: Execution exceeded the per-test timeout (`3,000 ms` default).
- `RUNTIME_ERROR`: Non-zero exit code or unhandled runtime exception.
- `COMPILE_ERROR`: Compilation failed; judging stops immediately without running test cases.
- `JUDGE_UNAVAILABLE`: `judging.enabled = false`, `NoopAdapter` active, or circuit breaker open.

### Verification Levels (`ADR-020` & `ADR-016`)

| Level             | How Earned                                                                      | Roadmap `Practice` Stage | XP / Leaderboard / `3`-Star Rule |
| ----------------- | ------------------------------------------------------------------------------- | ------------------------ | -------------------------------- |
| `SERVER_VERIFIED` | Hidden tests pass on server (`POST /api/v1/practice/problems/{id}/submissions`) | Completes                | **Yes**                          |
| `SELF_VERIFIED`   | Browser samples pass (`POST /api/v1/practice/problems/{id}/self-verify`)        | Completes                | **No** (`counts_for_xp = false`) |

---

## 4. Limits, Security & Anti-Abuse Rules

- **Hidden Test Secrecy**: `GET /api/v1/practice/problems/{id}` returns only `is_hidden = false` sample tests. `POST .../submissions` returns per-test pass/fail status only for hidden tests, so **hidden tests never reach the client** in any API response (verified by raw-JSON assertions in `PracticeServiceAndSecrecyTest`). _(Note: for this public portfolio repo, problem definitions live in `content/algorithms/*.json`; this design guarantees API response secrecy rather than claiming a cheat-proof judge.)_
- **Code & Language Limits**: `65,536` bytes max source size; language allowlist (`python`, `java`, `cpp`).
- **Protection Layer**:
  - **Rate Limit (`PracticeRateLimitService`)**: `10` submissions/self-verifies per minute per user/guest (`429 RATE_LIMIT_EXCEEDED`), backed by Redis with local fallback.
  - **Concurrency Semaphore (`ExecutionProtection`)**: Caps concurrent executor calls (`4` permits).
  - **Circuit Breaker (`ExecutionProtection`)**: Opens for `30 s` after `3` consecutive `UNAVAILABLE` failures.
  - **Idempotency**: Unique `(user_id, idempotency_key)` and `(anonymous_id, idempotency_key)` indexes in `V9__submissions.sql` prevent duplicate grading.
- **Staged Hint & Solution Unlocks (Server-Enforced)**:
  - Hint `1`: open immediately.
  - Hint `2`: unlocks after `2` failed attempts (or solve).
  - Hint `3`: unlocks after `4` failed attempts (or solve).
  - Solution: unlocks after solving or `5` failed attempts. Failed `self-verify` attempts count toward unlock thresholds.

---

## 5. How to Add a New Practice Problem

1. Add the problem object under `"practice"` in `content/algorithms/<slug>.json` with `slug`, `title`, `difficulty`, `prompt_md`, `input_format`, `output_format`, `constraints`, `starter_code` (`python`/`java`/`cpp`), `reference_solution` (`python`/`java`/`cpp`), `3+` `hints`, `2+` sample `test_cases` (`is_hidden: false`), and `8–12` hidden `test_cases` (`is_hidden: true`).
2. Wire its `stdin`/`stdout` harness case in `scripts/run-practice-judge.mjs`, `PracticeHarnessBuilder.java`, and `apps/web/features/practice/lib/sample-runner.ts`.
3. Validate locally and in CI:
   - `pnpm validate:content -- --require-non-empty`
   - `node scripts/run-practice-judge.mjs` (runs Python, Java, and C++ reference solutions against all sample and hidden tests).
