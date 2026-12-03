import {
  MAX_FRAMES,
  type Frame,
  type FrameHighlights,
  type FrameResult,
  type StepCounters,
  type StepEvent,
} from "../contract";

export type LineMap = Record<string, number>;

export class FrameBuilder<TState> {
  private readonly frames: Frame<TState>[] = [];
  private totalSteps = 0;
  private readonly maxFrames: number;

  constructor(maxFrames: number = MAX_FRAMES) {
    this.maxFrames = maxFrames;
  }

  push(params: {
    codeLine: number | null;
    event: StepEvent;
    state: TState;
    narration: string;
    highlights?: FrameHighlights;
    counters: StepCounters;
  }): void {
    const idx = this.totalSteps;
    this.totalSteps += 1;
    if (this.frames.length < this.maxFrames) {
      this.frames.push({
        index: idx,
        codeLine: params.codeLine,
        event: params.event,
        state: params.state,
        narration: params.narration,
        highlights: params.highlights ?? {},
        counters: { ...params.counters },
      });
    }
  }

  build(): FrameResult<TState> {
    return {
      frames: this.frames,
      truncated: this.totalSteps > this.maxFrames,
      totalSteps: this.totalSteps,
      maxFrames: this.maxFrames,
    };
  }
}

export function resolveLine(lineMap: LineMap | undefined, key: string): number | null {
  if (!lineMap) return null;
  const line = lineMap[key];
  return typeof line === "number" ? line : null;
}
