# ADR-017: Browser-Side Python Execution Tracing via Pyodide Web Worker

- **Status**: Accepted (**GO**)
- **Date**: 2026-12-06
- **Phase**: Phase 6 (Code Editor, Animation Debug Mode & Divergence Debugger — Chunk 1 Spike)

## Context

Phase 6 introduces an interactive Python Animation Debug Mode where learners step through their own code line-by-line, inspect local variables/call stacks, and compare execution against reference traces. Running every keystroke or debug trace through the backend Piston sandbox would add network latency (~300–800 ms per run) and consume backend execution concurrency quotas reserved for Phase 7 graded multi-language submissions.

We spiked running Python `sys.settrace` directly in the browser using **Pyodide (`v0.27.4`)** inside an isolated Web Worker.

## Spike Findings & Real-Browser Measurements (`e2e/pyodide-spike.spec.ts` on Chromium)

1. **Download Size & Load Time (Cold vs. Cached)**:
   - **CDN Assets**: `15` requests, **`16 MB`** transferred from `cdn.jsdelivr.net/pyodide/v0.27.4/full/`.
   - **Cold First-Load**: **`7,608 ms`** (`7,642 ms` wall time).
   - **Cached Reload**: **`2,025 ms`** (`2,048 ms` wall time).
   - **Initial Route Bundle Impact**: `0 KB` (worker + Pyodide load lazily when Debug Mode runs).
2. **In-Browser Trace Latency**:
   - **Binary Search** (`23` steps): **`5 ms`**.
   - **20-Element Merge Sort** (`505` steps): **`28 ms`**.
   - **Factorial** (`6!` loop): **`3 ms`**.
3. **Native Tracer Parity (3 Programs)**:
   - Browser `pyodide-tracer.py` produced **100% identical** normalized step sequences (`i`, `line`, `event`, `func`, `locals`, `stdout`) compared to native `services/tracer/harness.py` across Binary Search, 20-element Merge Sort, and Factorial.
   - Reference Python corpus (`services/tracer/tests/`): **19 / 19 pytest cases passed in `0.92 s`**.
4. **Infinite-Loop Kill Switch & Main-Thread Responsiveness**:
   - Separating `initTimeoutMs` (`45,000 ms` for cold WASM download) from `timeoutMs` (`5,000 ms` started on worker `"ready"` handshake) prevents false timeouts on slow cold loads while strictly bounding Python execution.
   - `while True: pass` was terminated by the main thread via `worker.terminate()` in **`5,018 ms`** (`TimeoutError`), the UI button remained immediately responsive (`UI Responsive (1)`), and the next run recovered cleanly with a freshly spawned worker.

## Decision

**GO** — Use a lazy-loaded **Pyodide Web Worker** (`tracer.worker.ts` + `PyodideTraceClient`) with a `"ready"` handshake and `5,000 ms` `worker.terminate()` kill switch for browser-side Python Animation Debug Mode, while keeping Java/C++ and graded multi-language practice submissions on backend Piston (Phase 7).

## Consequences

- Zero backend compute cost or network latency for warm Python debug runs (`5–28 ms`).
- First-time debug users see a one-time ~2–8 s Pyodide runtime initialization banner before execution begins.
- `next.config.mjs` CSP headers (Chunk 2) must permit `worker-src 'self' blob:` and Pyodide CDN WASM/script fetches (`cdn.jsdelivr.net`, `'wasm-unsafe-eval'`).
- UI must clearly indicate that Animation Debug Mode supports Python in-browser, while Java/C++ tabs remain editable/runnable in Phase 7.
