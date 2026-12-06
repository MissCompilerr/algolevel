# AlgoLevel Debug Mode & Divergence Debugger (`Phase 6`)

This document describes how browser-side Python tracing, Monaco Debug UI, the Two-Stage Divergence Engine, and the Dry-Run Table work together.

---

## 1. Architecture Overview

1. **Code Editor (`CodeEditorPanel.tsx`)**:
   - Lazy-loaded `@monaco-editor/react` (`ssr: false`) with Python/Java/C++ tabs, theme sync (`vs-dark` / `light`), `localStorage` autosave per user/algorithm/language, Reset to starter code, `stdin` input, and `#snippet=` URL-hash sharing.
   - Displays an explicit notice on Java/C++ tabs that Animation Debug Mode runs Python in-browser (while Java/C++ execution arrives in Phase 7).
2. **Pyodide Web Worker (`tracer.worker.ts` + `pyodide-tracer.py` + `trace-client.ts`)**:
   - Lazy-loads Pyodide `v0.27.4` from CDN (`16 MB`, `0 KB` initial route bundle impact) and posts a `"ready"` handshake before execution starts.
   - `sys.settrace` is scoped strictly to `/tmp/user_code.py` with `MAX_STEPS = 2,000`, `1 MB` payload cap, `64 KB` stdout cap, and a `5,000 ms` `worker.terminate()` kill switch (`ADR-017`).
3. **Debug Inspector Panels (`DebugInspectorPanels.tsx` + `trace-to-frames.ts`)**:
   - Reuses `@algolevel/viz` `usePlayer` + `<PlayerControls />` (including the `"Showing first ... (of 2,000 total)"` cap banner).
   - Renders Monaco active/error/changed-variable line decorations, D3 `<ArrayRenderer />` for numeric arrays, scalar chips, `dict` tables, Call Stack frames, cumulative `stdout`, and `"Jump to failing step"` on runtime/syntax errors.
4. **Two-Stage Divergence Debugger (`divergence-engine.ts` + `two_stage_divergence.py`)**:
   - **Stage 1 (Output Gate)**: Checks all test outputs first; if every test passes, returns zero red markers (`hasDivergence = false`).
   - **Stage 2 (Semantic Checkpoints)**: On the first failing test case, normalizes variable aliases (`left`/`right` → `lo`/`hi`, etc.) and aligns semantic checkpoints to report `{ checkpoint, stepIndex, line, expected, actual }` with a `"Jump to step"` button and side-by-side `"Yours vs Reference"` diff (`DivergenceBanner.tsx`).
   - Evaluated against the **53-program corpus** (`services/tracer/corpus/`) in CI (`.github/workflows/ci-content.yml`) with **1.00 precision / 1.00 recall** (`docs/metrics-log.md`).
5. **Dry-Run Table & Analytics (`DryRunTable.tsx` + `debug-analytics.ts`)**:
   - Generates a per-step variable table (including `Expected` / `Actual` columns during divergence) with **Copy as Markdown**, **Copy as CSV**, and **Print** support.
   - Emits `debug_run`, `debug_error`, and `divergence_shown` to `POST /api/v1/analytics/events`.
