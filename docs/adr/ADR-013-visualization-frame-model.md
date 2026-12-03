# ADR-013: Visualization Frame Model

- **Status**: Accepted
- **Date**: 2026-12-03
- **Phase**: Phase 4 (D3.js Visualization Engine)

## Context

AlgoLevel needs instant, scrubbable, deterministic algorithm visualizations for custom user inputs without round-tripping to the backend sandbox on every keystroke (`ADR-010`).

## Decision

1. **Pure Step Generators**: Each algorithm provides a pure TypeScript generator `generate(input, options?) -> FrameResult` with zero DOM or network side effects.
2. **Canonical Frame Shape (`docs/schemas/frame.v1.json`)**:
   Every frame contains:
   - `index`: 0-based sequential step index
   - `codeLine`: 1-based line number mapped via the algorithm's `line_map` (or `null` if unmapped)
   - `event`: semantic event string (e.g., `init`, `compare`, `move_lo`, `enqueue`, `split`, `merge_compare`, `write_back`, `done`)
   - `state`: immutable snapshot of algorithm variables/data structures for that step (e.g., `nums`, `lo`, `hi`, `mid`, `queue`, `visited`, `tree`)
   - `narration`: single-sentence human-readable explanation (also announced via `aria-live`)
   - `highlights`: renderer highlight targets (indices, edges, nodes, tree node IDs)
   - `counters`: cumulative operation counters (`comparisons`, `writes`, `queueOps`, `recursiveCalls`) that also power the empirical complexity chart
3. **Frame Cap (`MAX_FRAMES = 2000`)**:
   Generators enforce a hard cap of `2,000` frames and return `{ frames, truncated, totalSteps, maxFrames }` so large inputs never freeze the browser tab and the UI explicitly displays `"Showing first N steps"`.

## Consequences

- Generators are trivial to unit-test and property-test (`fast-check`).
- Stepping forward, backward, or scrubbing to any index is an `O(1)` array lookup.
