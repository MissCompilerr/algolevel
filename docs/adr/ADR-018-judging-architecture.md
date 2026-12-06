# ADR-018: Practice Judging Architecture (`ExecutionPort` & Feature-Flagged Executors)

- **Status**: Accepted
- **Date**: 2026-12-06
- **Phase**: Phase 7 (Practice Problems & Judging)

## Context

Phase 7 adds a GeeksforGeeks-style Practice experience with a **Run** button (sample tests) and a **Submit** button (hidden tests). While local development and Docker Compose demos run a self-hosted **Piston** container (`piston-network`, internal only), the free production deployment (Vercel + Render) has no server-side code execution runtime.

We need an architecture that:

1. Keeps sample `Run` fast and free in the browser for Python without hitting any backend executor.
2. Keeps domain judging logic decoupled from any specific executor implementation so local Piston, disabled production, or a future hosted adapter (e.g., Judge0) can be swapped behind one port.
3. Never leaks hidden test cases to the browser.

## Decision

1. **Sample `Run` (Browser-First)**:
   - `Run` executes **sample tests only** in the browser.
   - Python uses the Phase 6 **Pyodide Web Worker** (`tracer.worker.ts` / `PyodideTraceClient`).
   - Java and C++ show `"Run unavailable here"` unless `judging.enabled` is `true` on the backend.
2. **Hidden-Test `Submit` (`ExecutionPort` Hexagonal Port)**:
   - Define `ExecutionPort` (`execute(language, source, stdin, limits) -> ExecutionResult`) in `com.algolevel.execution.port`.
   - Domain services (`PracticeJudgeService`) depend **only** on `ExecutionPort` (enforced by ArchUnit).
   - **Adapters**:
     - `PistonAdapter`: calls internal Piston (`:2000`) for local development and demos (`judging.enabled = true`).
     - `NoopAdapter`: production default (`judging.enabled = false`), returning `JUDGE_UNAVAILABLE` without storing a submission.
     - Future hosted adapters (e.g., Judge0) can be plugged in behind `ExecutionPort` without changing domain code.
3. **Feature Flag (`judging.enabled`)**:
   - Exposed via `GET /api/v1/features` (`false` in `prod` profile, `true` in local/demo environments).
   - When `judging.enabled` is `false`, the UI displays `"Judging unavailable here, run samples to check your code"` and switches `Submit` to `"Mark as solved (self-verified)"` (enabled only after all sample tests pass in Pyodide).

## Consequences

- Production never depends on a third-party free-tier judging API and degrades gracefully to browser-verified practice.
- Local and demo environments support full multi-language (`python`, `java`, `cpp`) hidden-test judging via Piston.
- ArchUnit guarantees zero coupling between practice/execution domain code and HTTP/Piston adapters.
