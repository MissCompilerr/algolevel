# ADR-017: Browser-Side Python Execution Tracing via Pyodide Web Worker

- **Status**: Accepted (**GO**)
- **Date**: 2026-12-05
- **Phase**: Phase 6 (Code Editor, Animation Debug Mode & Divergence Debugger — Chunk 1 Spike)

## Context

Phase 6 introduces an interactive Python Animation Debug Mode where learners step through their own code line-by-line, inspect local variables/call stacks, and compare execution against reference traces. Running every keystroke or debug trace through the backend Piston sandbox would add network latency (~300–800 ms per run) and consume backend execution concurrency quotas reserved for Phase 7 graded multi-language submissions.

We spiked running Python `sys.settrace` directly in the browser using **Pyodide** inside an isolated Web Worker.

## Spike Findings & Measurements

1. **Tracer Harness Portability (`pyodide-tracer.py`)**:
   - Ported `services/tracer/harness.py` and `services/tracer/serializer.py` into `apps/web/features/debug/worker/pyodide-tracer.py` (~5.8 KB).
   - `sys.settrace` filters strictly on `os.path.abspath("/tmp/user_code.py")`, preventing Pyodide's internal bootstrap/asyncio frames from leaking into user steps.
   - Reference Python corpus (`services/tracer/tests/`): **19 / 19 pytest cases passed in 0.92 s**, covering Binary Search, Merge Sort, off-by-one divergence, runtime exceptions, recursion depth bombs, circular references, and `MAX_STEPS = 2,000` truncation.
2. **Infinite-Loop Safety (`worker.terminate()` Kill Switch)**:
   - Implemented `PyodideTraceClient` (`apps/web/features/debug/worker/trace-client.ts`) with a `5,000 ms` hard timeout that calls `worker.terminate()` and discards the worker reference so subsequent runs spawn a fresh worker cleanly.
   - Verified in Vitest (`trace-client.test.ts`): infinite/hanging executions resolve with `status: "timeout"` and `TimeoutError` without freezing the UI thread.
3. **Bundle & Cold-Start Impact**:
   - `tracer.worker.ts` dynamically imports Pyodide (`v0.27.4`) from CDN only when Debug Mode is invoked, adding **0 KB** to the initial Next.js route bundle.
   - First-run Pyodide WASM download (~6–8 MB compressed, cached by browser HTTP cache) takes ~1.5–4 s depending on network; warm subsequent traces execute in `< 50 ms`.

## Decision

**GO** — Use a lazy-loaded **Pyodide Web Worker** (`tracer.worker.ts` + `PyodideTraceClient`) for browser-side Python Animation Debug Mode, while keeping Java/C++ and graded multi-language practice submissions on backend Piston (Phase 7).

## Consequences

- Zero backend compute cost or network latency for warm Python debug runs.
- `next.config.*` CSP headers (Chunk 2) must permit `worker-src 'self' blob:` and Pyodide CDN WASM/script fetches (`cdn.jsdelivr.net`, `'wasm-unsafe-eval'`).
- UI must clearly indicate that Animation Debug Mode supports Python in-browser, while Java/C++ tabs remain editable/runnable in Phase 7.
