import { describe, expect, it } from "vitest";
import { traceToFrames } from "../lib/trace-to-frames";
import type { TraceResult } from "../worker/tracer.worker";

describe("traceToFrames", () => {
  it("builds call stack, changed variable diff, cumulative stdout, and array pointers", () => {
    const trace: TraceResult = {
      version: 1,
      status: "ok",
      error: null,
      meta: { stepCount: 4, truncated: false },
      steps: [
        {
          i: 0,
          line: 1,
          event: "call",
          func: "binary_search",
          locals: { arr: [1, 3, 5], target: 3 },
          stdout: "",
          explain: null,
        },
        {
          i: 1,
          line: 2,
          event: "line",
          func: "binary_search",
          locals: { arr: [1, 3, 5], target: 3, lo: 0, hi: 2 },
          stdout: "init\n",
          explain: null,
        },
        {
          i: 2,
          line: 3,
          event: "line",
          func: "binary_search",
          locals: { arr: [1, 3, 5], target: 3, lo: 0, hi: 2, mid: 1 },
          stdout: "mid=1\n",
          explain: null,
        },
        {
          i: 3,
          line: 4,
          event: "return",
          func: "binary_search",
          locals: { arr: [1, 3, 5], target: 3, lo: 0, hi: 2, mid: 1 },
          stdout: "",
          explain: null,
        },
      ],
    };

    const result = traceToFrames(trace);
    expect(result.truncated).toBe(false);
    expect(result.frames).toHaveLength(4);

    // Step 0: call pushes frame
    expect(result.frames[0]?.state.callStack).toHaveLength(1);
    expect(result.frames[0]?.narration).toContain("Entered binary_search");

    // Step 2: changedKeys detects only mid; pointers extracted; stdout accumulated
    expect(result.frames[2]?.state.changedKeys).toEqual(["mid"]);
    expect(result.frames[2]?.state.arrayName).toBe("arr");
    expect(result.frames[2]?.state.pointers).toEqual({ lo: 0, hi: 2, mid: 1 });
    expect(result.frames[2]?.state.cumulativeStdout).toBe("init\nmid=1\n");

    // Step 3: return pops frame
    expect(result.frames[3]?.state.callStack).toHaveLength(0);
  });

  it("preserves error steps and 2,000-step truncation flag for failure modes", () => {
    const errTrace: TraceResult = {
      version: 1,
      status: "error",
      error: { type: "ZeroDivisionError", message: "division by zero", line: 3 },
      meta: { stepCount: 2, truncated: true },
      steps: [
        {
          i: 0,
          line: 2,
          event: "line",
          func: "<module>",
          locals: { x: 0 },
          stdout: "",
          explain: null,
        },
        {
          i: 1,
          line: 3,
          event: "exception",
          func: "<module>",
          locals: { x: 0 },
          stdout: "",
          explain: "Exception: ZeroDivisionError - division by zero",
        },
      ],
    };

    const frames = traceToFrames(errTrace);
    expect(frames.truncated).toBe(true);
    expect(frames.frames[1]?.state.isErrorStep).toBe(true);
    expect(frames.frames[1]?.narration).toContain("ZeroDivisionError");
  });
});
