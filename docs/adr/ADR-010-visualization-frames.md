# ADR-010: Deterministic TypeScript Visualization Frame Generators

## Status

Accepted

## Context

AlgoLevel's learning mode lets students tweak algorithm inputs (array elements, target value, graph edges/start node) and step through animations. Calling the backend Piston sandbox on every custom-input tweak would add ~130 ms+ network/container latency and consume sandbox concurrency slots unnecessarily for deterministic reference algorithms.

## Decision

- Each algorithm's **learning-mode visualization frames** are produced by a deterministic TypeScript step generator in `packages/viz` (`@algolevel/viz`).
- The generator takes a validated input payload and returns an ordered array of frames (`frameType`, `state`, `pointers`, `highlights`, `explanation`), executing instantaneously in the browser with zero server round-trips.
- The algorithm JSON (`content/algorithms/*.json`) stores the renderer type (`array`, `graph`, `recursion-tree`), default input, input constraints, legend, and a `line_map` mapping each `frameType` to source line numbers in Python, Java, and C++.
- Backend Piston + `sys.settrace` execution is reserved for **student-written code** and **Divergence Debugger** runs.

## Consequences

- **Positive**: 0 ms latency for custom-input visualization playback, zero sandbox load during passive learning, and offline-friendly frontend rendering.
- **Negative**: Each new algorithm added to the catalog needs a corresponding TypeScript frame generator in `packages/viz` (or reuses a parameterized renderer family).
