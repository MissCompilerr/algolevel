import type { TraceResult, TraceStep } from "../worker/tracer.worker";

export interface SemanticCheckpoint {
  checkpoint: number;
  stepIndex: number;
  line: number;
  func: string;
  state: Record<string, unknown>;
}

export interface DivergenceReport {
  hasDivergence: boolean;
  stage: 1 | 2;
  checkpoint: number | null;
  stepIndex: number | null;
  line: number | null;
  variable: string | null;
  expected: unknown;
  actual: unknown;
  explanation: string;
  studentState: Record<string, unknown> | null;
  referenceState: Record<string, unknown> | null;
}

const VAR_ALIASES: Record<string, string> = {
  left: "lo",
  low: "lo",
  l: "lo",
  right: "hi",
  high: "hi",
  r: "hi",
  m: "mid",
  middle: "mid",
  res: "merged",
  result: "merged",
  out: "merged",
  q: "queue",
  seen: "visited",
  vis: "visited",
  traversal: "order",
};

const DEFAULT_SEMANTIC_VARS = [
  "lo",
  "hi",
  "mid",
  "left",
  "right",
  "merged",
  "i",
  "j",
  "queue",
  "visited",
  "order",
];

function stableStringify(val: unknown): string {
  try {
    return JSON.stringify(val);
  } catch {
    return String(val);
  }
}

export function normalizeLocals(
  locals: Record<string, unknown>,
  semanticVars: string[]
): Record<string, unknown> {
  const semanticSet = new Set(semanticVars);
  const out: Record<string, unknown> = {};
  for (const [k, v] of Object.entries(locals)) {
    if (semanticSet.has(k)) {
      out[k] = v;
    } else if (k in VAR_ALIASES && semanticSet.has(VAR_ALIASES[k]!)) {
      const target = VAR_ALIASES[k]!;
      if (!(target in out)) {
        out[target] = v;
      }
    }
  }
  return out;
}

export function extractSemanticCheckpoints(
  steps: TraceStep[],
  semanticVars: string[]
): SemanticCheckpoint[] {
  const checkpoints: SemanticCheckpoint[] = [];
  let prevSerialized = "";

  for (const step of steps) {
    const state = normalizeLocals(step.locals, semanticVars);
    if (Object.keys(state).length === 0) continue;

    const serialized = stableStringify(state);
    if (serialized !== prevSerialized) {
      checkpoints.push({
        checkpoint: checkpoints.length,
        stepIndex: step.i,
        line: step.line,
        func: step.func,
        state,
      });
      prevSerialized = serialized;
    }
  }
  return checkpoints;
}

export function compareTracesTwoStage(
  studentTrace: TraceResult,
  referenceTrace: TraceResult,
  options: {
    semanticVars?: string[];
    stage1Passed?: boolean;
  } = {}
): DivergenceReport {
  const semanticVars = options.semanticVars?.length ? options.semanticVars : DEFAULT_SEMANTIC_VARS;

  if (options.stage1Passed && studentTrace.status === "ok") {
    return {
      hasDivergence: false,
      stage: 1,
      checkpoint: null,
      stepIndex: null,
      line: null,
      variable: null,
      expected: null,
      actual: null,
      explanation: "Stage 1 passed: all test outputs matched reference results (zero divergence).",
      studentState: null,
      referenceState: null,
    };
  }

  if (
    studentTrace.status === "syntax_error" ||
    studentTrace.status === "error" ||
    studentTrace.status === "timeout"
  ) {
    const err = studentTrace.error;
    return {
      hasDivergence: true,
      stage: 2,
      checkpoint: studentTrace.steps.length,
      stepIndex: Math.max(0, studentTrace.steps.length - 1),
      line: err?.line ?? 1,
      variable: err?.type ?? "Error",
      expected: "Clean execution",
      actual: err?.message ?? "Execution failed",
      explanation: `${err?.type ?? "Error"} at line ${err?.line ?? 1}: ${err?.message ?? "Execution stopped"}`,
      studentState: null,
      referenceState: null,
    };
  }

  if (studentTrace.status === "step_limit") {
    const last = studentTrace.steps[studentTrace.steps.length - 1];
    return {
      hasDivergence: true,
      stage: 2,
      checkpoint: studentTrace.steps.length,
      stepIndex: last?.i ?? Math.max(0, studentTrace.steps.length - 1),
      line: last?.line ?? 1,
      variable: "iteration",
      expected: "Loop termination within 2,000 steps",
      actual: `Reached ${studentTrace.steps.length} steps`,
      explanation: `Step limit exceeded near line ${last?.line ?? 1}. Check loop termination conditions.`,
      studentState: last?.locals ?? null,
      referenceState: null,
    };
  }

  const refCp = extractSemanticCheckpoints(referenceTrace.steps, semanticVars);
  const studCp = extractSemanticCheckpoints(studentTrace.steps, semanticVars);
  const minLen = Math.min(refCp.length, studCp.length);

  for (let i = 0; i < minLen; i++) {
    const r = refCp[i]!;
    const s = studCp[i]!;
    for (const key of semanticVars) {
      if (
        key in r.state &&
        key in s.state &&
        stableStringify(r.state[key]) !== stableStringify(s.state[key])
      ) {
        return {
          hasDivergence: true,
          stage: 2,
          checkpoint: i,
          stepIndex: s.stepIndex,
          line: s.line,
          variable: key,
          expected: r.state[key],
          actual: s.state[key],
          explanation: `Checkpoint #${i} at line ${s.line} diverged on '${key}': expected ${stableStringify(r.state[key])}, got ${stableStringify(s.state[key])}.`,
          studentState: s.state,
          referenceState: r.state,
        };
      }
    }
  }

  if (studCp.length !== refCp.length) {
    const idx = Math.min(studCp.length, refCp.length);
    const lastStud = studCp[studCp.length - 1];
    const nextRef = refCp[Math.min(idx, refCp.length - 1)];
    return {
      hasDivergence: true,
      stage: 2,
      checkpoint: idx,
      stepIndex: lastStud?.stepIndex ?? 0,
      line: lastStud?.line ?? 1,
      variable: "control_flow",
      expected: nextRef?.state ?? "Matching execution length",
      actual: lastStud?.state ?? "Terminated early",
      explanation: `Execution length diverged at checkpoint #${idx} (line ${lastStud?.line ?? 1}).`,
      studentState: lastStud?.state ?? null,
      referenceState: nextRef?.state ?? null,
    };
  }

  return {
    hasDivergence: false,
    stage: 2,
    checkpoint: null,
    stepIndex: null,
    line: null,
    variable: null,
    expected: null,
    actual: null,
    explanation: "Semantic checkpoints matched reference execution.",
    studentState: null,
    referenceState: null,
  };
}
