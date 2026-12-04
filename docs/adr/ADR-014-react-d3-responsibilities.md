# ADR-014: React vs D3 Responsibilities

- **Status**: Accepted
- **Date**: 2026-12-03
- **Phase**: Phase 4 (D3.js Visualization Engine)

## Context

Mixing React virtual DOM reconciliation with D3 imperative DOM mutations inside the same subtree causes stale nodes, broken transitions, and race conditions during rapid scrubbing.

## Decision

1. **Strict Ownership Boundary**:
   - **React owns**: outer layout, playback controls (`<PlayerControls />`), keyboard/reduced-motion handling, `aria-live` narration, custom input panels, code/state inspector panels, and the `<svg ref={svgRef}>` mount element.
   - **D3 owns**: everything inside `<svg ref={svgRef}>` (scales, `d3-force` / `d3.hierarchy` + `d3.tree` layouts, zoom/pan transforms, and `enter`/`update`/`exit` data joins).
2. **Renderer Contract (`@algolevel/viz`)**:
   Every renderer implements:
   ```ts
   export interface VizRenderer<TState = Record<string, unknown>> {
     render(
       container: SVGSVGElement,
       frame: Frame<TState>,
       prevFrame: Frame<TState> | null,
       options: VizOptions
     ): void;
     destroy(): void;
   }
   ```
3. **Join-Only Updates & Reduced Motion**:
   - Renderers reuse existing SVG groups and update changed elements via D3's `.join()` pattern rather than clearing and rebuilding the SVG on every step.
   - When `options.reducedMotion` is `true`, D3 transition durations are `0ms`.

## Consequences

- React never touches D3-managed `<g>` nodes, and D3 never touches React-owned controls.
- New algorithm renderers (DP table, heap, etc.) plug into `<Visualizer />` without changing player or shell code.
