import type { Frame, FrameResult } from "@algolevel/viz";
import type { TraceResult, TraceStep } from "../worker/tracer.worker";

export interface CallStackFrame {
  func: string;
  line: number;
  locals: Record<string, unknown>;
}

export interface DebugFrameState extends Record<string, unknown> {
  locals: Record<string, unknown>;
  changedKeys: string[];
  callStack: CallStackFrame[];
  cumulativeStdout: string;
  arrayName: string | null;
  arrayValues: number[] | null;
  pointers: Record<string, number>;
  isErrorStep: boolean;
}

const POINTER_KEYS = new Set(["lo", "hi", "left", "right", "mid", "i", "j", "idx", "index"]);

function serializeComparable(value: unknown): string {
  try {
    return JSON.stringify(value);
  } catch {
    return String(value);
  }
}

function buildAutoExplanation(step: TraceStep, changedKeys: string[]): string {
  if (step.explain) {
    return step.explain;
  }
  if (step.event === "call") {
    return `Entered ${step.func}() at line ${step.line}.`;
  }
  if (step.event === "return") {
    return `Returning from ${step.func}() at line ${step.line}.`;
  }
  if (step.event === "exception") {
    return `Exception raised in ${step.func}() at line ${step.line}.`;
  }
  if (changedKeys.length > 0) {
    const preview = changedKeys
      .slice(0, 3)
      .map((k) => `${k} = ${serializeComparable(step.locals[k])}`)
      .join(", ");
    return `Line ${step.line} (${step.func}): updated ${preview}.`;
  }
  return `Executed line ${step.line} in ${step.func}().`;
}

function extractPrimaryArray(locals: Record<string, unknown>): {
  arrayName: string | null;
  arrayValues: number[] | null;
  pointers: Record<string, number>;
} {
  let arrayName: string | null = null;
  let arrayValues: number[] | null = null;

  for (const [key, val] of Object.entries(locals)) {
    if (
      Array.isArray(val) &&
      val.length > 0 &&
      val.length <= 32 &&
      val.every((item) => typeof item === "number")
    ) {
      arrayName = key;
      arrayValues = val as number[];
      break;
    }
  }

  const pointers: Record<string, number> = {};
  if (arrayValues) {
    for (const [key, val] of Object.entries(locals)) {
      if (
        POINTER_KEYS.has(key) &&
        typeof val === "number" &&
        Number.isInteger(val) &&
        val >= 0 &&
        val < arrayValues.length
      ) {
        pointers[key] = val;
      }
    }
  }

  return { arrayName, arrayValues, pointers };
}

export function traceToFrames(result: TraceResult): FrameResult<DebugFrameState> {
  const stack: CallStackFrame[] = [];
  let prevLocals: Record<string, unknown> = {};
  let prevFunc = "";
  let cumulativeStdout = "";

  const frames: Frame<DebugFrameState>[] = result.steps.map((step, idx) => {
    cumulativeStdout += step.stdout || "";

    if (step.event === "call") {
      stack.push({ func: step.func, line: step.line, locals: step.locals });
    } else if (step.event === "return") {
      if (stack.length > 0) {
        stack.pop();
      }
    } else if (stack.length > 0) {
      stack[stack.length - 1] = { func: step.func, line: step.line, locals: step.locals };
    } else {
      stack.push({ func: step.func, line: step.line, locals: step.locals });
    }

    const changedKeys: string[] = [];
    if (step.func === prevFunc) {
      for (const [key, val] of Object.entries(step.locals)) {
        if (
          !(key in prevLocals) ||
          serializeComparable(prevLocals[key]) !== serializeComparable(val)
        ) {
          changedKeys.push(key);
        }
      }
    } else {
      changedKeys.push(...Object.keys(step.locals));
    }

    prevLocals = step.locals;
    prevFunc = step.func;

    const { arrayName, arrayValues, pointers } = extractPrimaryArray(step.locals);
    const isErrorStep = step.event === "exception";

    return {
      index: idx,
      codeLine: step.line,
      event: step.event,
      narration: buildAutoExplanation(step, changedKeys),
      highlights: {
        indices: Object.values(pointers),
        pointers,
      },
      counters: {
        comparisons: 0,
        writes: changedKeys.length,
        queueOps: 0,
        recursiveCalls: step.event === "call" ? 1 : 0,
      },
      state: {
        locals: step.locals,
        changedKeys,
        callStack: stack.map((f) => ({ ...f })),
        cumulativeStdout,
        arrayName,
        arrayValues,
        pointers,
        isErrorStep,
      },
    };
  });

  return {
    frames,
    truncated: result.meta.truncated,
    totalSteps: result.meta.stepCount,
    maxFrames: 2000,
  };
}
