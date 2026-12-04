# AlgoLevel Visualization Engine (`@algolevel/viz`)

The visualization engine pairs **pure TypeScript step generators** (`ADR-013`) with **D3.js SVG renderers** (`ADR-014`) inside a strict React/D3 boundary.

## 1. Frame Model (`docs/schemas/frame.v1.json`)

Every generator is a pure function `generateXFrames(input, { lineMap, maxFrames }) -> FrameResult`:

```ts
interface Frame<TState> {
  index: number;
  codeLine: number | null;
  event: StepEvent;
  state: TState;
  narration: string;
  highlights: FrameHighlights;
  counters: {
    comparisons: number;
    writes: number;
    queueOps: number;
    recursiveCalls: number;
  };
}
```

- Generators enforce `MAX_FRAMES = 2000`. If exceeded, `truncated = true` and `<PlayerControls />` displays `"Showing first 2,000 steps"`.
- Counters feed both the State Inspector and the Web Worker Empirical Complexity Chart (`n = 10, 100, 1,000, 10,000`).

## 2. Adding a New Algorithm

1. Add `content/algorithms/<slug>.json` with `visualization.renderer`, `default_input`, `legend`, and `code.{python,java,cpp}.line_map`.
2. Implement `packages/viz/src/generators/<slug>Generator.ts` using `FrameBuilder` plus a counter-only `count<Slug>Ops` helper.
3. Reuse an existing renderer (`ArrayRenderer`, `GraphRenderer`, `RecursionTreeRenderer`) or implement `VizRenderer<TState>` (`render(container, frame, prevFrame, options)` + `destroy()`).
4. Add unit, edge-case, and `fast-check` property tests in `apps/web/features/viz/__tests__/Generators.test.tsx`.

## 3. Testing Checklist

- [ ] Generator property tests (`fast-check`) match reference behavior across random inputs.
- [ ] `MAX_FRAMES = 2000` cap sets `truncated: true` on large inputs without freezing the tab.
- [ ] Keyboard shortcuts (`ArrowLeft`, `ArrowRight`, `Space`, `Home`, `End`) do not fire when an input is focused.
- [ ] `prefers-reduced-motion` skips D3 transition durations (`0ms`).
- [ ] Playwright + `@axe-core/playwright` passes with zero critical/serious violations at desktop and `375px` mobile widths.
