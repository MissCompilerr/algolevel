export const MAX_FRAMES = 2000;

export type StepEvent =
  | "init"
  | "compare"
  | "move_lo"
  | "move_hi"
  | "found"
  | "not_found"
  | "enqueue"
  | "dequeue"
  | "visit"
  | "neighbor_check"
  | "split"
  | "call"
  | "merge_compare"
  | "write_back"
  | "return"
  | "done"
  | (string & {});

export interface StepCounters {
  comparisons: number;
  writes: number;
  queueOps: number;
  recursiveCalls: number;
}

export interface FrameHighlights {
  indices?: number[];
  pointers?: Record<string, number>;
  discardedRanges?: Array<[number, number]>;
  activeNodes?: Array<string | number>;
  activeEdges?: Array<[string | number, string | number]>;
  activeTreeNodeId?: string | null;
  [key: string]: unknown;
}

export interface Frame<TState = Record<string, unknown>> {
  index: number;
  codeLine: number | null;
  event: StepEvent;
  state: TState;
  narration: string;
  highlights: FrameHighlights;
  counters: StepCounters;
}

export interface FrameResult<TState = Record<string, unknown>> {
  frames: Frame<TState>[];
  truncated: boolean;
  totalSteps: number;
  maxFrames: number;
}

export type VizThemeMode = "dark" | "light" | "high-contrast";

export interface LegendItem {
  key: string;
  label: string;
  color: string;
}

export interface VizOptions {
  width: number;
  height: number;
  theme: VizThemeMode;
  reducedMotion: boolean;
  transitionMs?: number;
  legend?: LegendItem[];
  title?: string;
  description?: string;
}

export interface VizRenderer<TState = Record<string, unknown>> {
  render(
    container: SVGSVGElement,
    frame: Frame<TState>,
    prevFrame: Frame<TState> | null,
    options: VizOptions
  ): void;
  destroy(): void;
}
