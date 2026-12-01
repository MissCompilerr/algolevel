# ADR-006: D3.js as the Algorithm Visualization Render Engine

## Status

Accepted

## Context

AlgoLevel needs interactive, frame-accurate algorithm visualizations (arrays, pointer tags, swaps, comparisons, trees, and graphs) synchronized with step-by-step execution traces inside a Next.js / React frontend. Relying purely on CSS/HTML flex layouts becomes brittle for complex spatial layouts (trees, graphs, curved pointers), while letting React and D3 mutate the same DOM nodes causes reconciliation conflicts.

## Decision

We adopt **D3.js** as the dedicated rendering and transition engine housed in the shared workspace package `packages/viz` (`@algolevel/viz`):

- **DOM Isolation**: React owns the outer container and `<svg ref={svgRef}>`; D3 owns all child SVG elements inside `<g>` via `useEffect` and `enter()` / `merge()` / `transition()` / `exit()` data joins.
- **Separation of Concerns**: State playback (`useTracePlayer`) lives in React/Zustand, while visual interpolation and SVG geometry live in `@algolevel/viz`.
- **Incremental Rollout**: Phase 1 introduces `@algolevel/viz` with a minimal placeholder component; Phase 4 expands it into the full visualization engine.

## Consequences

- **Positive**: Deterministic, smooth 60fps SVG animations for arrays, trees, and graphs; zero React virtual-DOM reconciliation clashes when D3 controls the inner `<g>` layer; proven in the Phase 0 spike (`D3ArrayVisualizer`).
- **Negative**: Contributors must follow the strict `useRef` boundary rule so React JSX never renders inside D3-managed `<g>` nodes.
