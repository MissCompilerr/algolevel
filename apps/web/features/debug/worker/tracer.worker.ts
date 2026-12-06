/// <reference lib="webworker" />
import { PYODIDE_TRACER_SOURCE } from "./pyodide-tracer-source";

const PYODIDE_INDEX_URL = "https://cdn.jsdelivr.net/pyodide/v0.27.4/full/";

export interface TraceWorkerRequest {
  id: string;
  code: string;
  stdin?: string;
  maxSteps?: number;
}

export interface TraceStep {
  i: number;
  line: number;
  event: "line" | "call" | "return" | "exception";
  func: string;
  locals: Record<string, unknown>;
  stdout: string;
  explain: string | null;
}

export interface TraceResult {
  version: number;
  status: "ok" | "syntax_error" | "error" | "step_limit" | "timeout";
  steps: TraceStep[];
  error: {
    type: string;
    message: string;
    line: number;
  } | null;
  meta: {
    stepCount: number;
    truncated: boolean;
    pyodideLoadMs?: number;
    traceMs?: number;
  };
}

export type TraceWorkerResponse =
  | {
      id: string;
      type: "ready";
      pyodideLoadMs: number;
    }
  | {
      id: string;
      type: "result";
      ok: boolean;
      result?: TraceResult;
      errorMessage?: string;
    };

interface PyodideRuntime {
  FS: {
    writeFile: (path: string, content: string) => void;
  };
  globals: {
    set: (name: string, value: unknown) => void;
  };
  runPythonAsync: (code: string) => Promise<unknown>;
}

let pyodidePromise: Promise<PyodideRuntime> | null = null;
let lastLoadMs = 0;

async function ensurePyodide(): Promise<{ runtime: PyodideRuntime; loadMs: number }> {
  if (!pyodidePromise) {
    const start = performance.now();
    pyodidePromise = (async () => {
      const mod = (await import(/* webpackIgnore: true */ `${PYODIDE_INDEX_URL}pyodide.mjs`)) as {
        loadPyodide: (opts: { indexURL: string }) => Promise<PyodideRuntime>;
      };
      const runtime = await mod.loadPyodide({ indexURL: PYODIDE_INDEX_URL });
      runtime.FS.writeFile("/tmp/pyodide_tracer.py", PYODIDE_TRACER_SOURCE);
      await runtime.runPythonAsync(
        "import sys\nif '/tmp' not in sys.path:\n    sys.path.insert(0, '/tmp')\nimport pyodide_tracer"
      );
      lastLoadMs = Math.round(performance.now() - start);
      return runtime;
    })();
  }
  const runtime = await pyodidePromise;
  return { runtime, loadMs: lastLoadMs };
}

self.onmessage = async (event: MessageEvent<TraceWorkerRequest>) => {
  const { id, code, stdin = "", maxSteps = 2000 } = event.data;
  try {
    const { runtime, loadMs } = await ensurePyodide();
    self.postMessage({ id, type: "ready", pyodideLoadMs: loadMs } satisfies TraceWorkerResponse);
    const traceStart = performance.now();
    runtime.globals.set("__algolevel_code__", code);
    runtime.globals.set("__algolevel_stdin__", stdin);
    runtime.globals.set("__algolevel_max_steps__", maxSteps);

    const rawJson = (await runtime.runPythonAsync(
      "pyodide_tracer.run_traced_code(__algolevel_code__, max_steps=__algolevel_max_steps__, stdin_content=__algolevel_stdin__)"
    )) as string;
    const traceMs = Math.round(performance.now() - traceStart);
    const parsed = JSON.parse(rawJson) as TraceResult;
    parsed.meta = {
      ...parsed.meta,
      pyodideLoadMs: loadMs,
      traceMs,
    };

    const response: TraceWorkerResponse = { id, type: "result", ok: true, result: parsed };
    self.postMessage(response);
  } catch (err) {
    const response: TraceWorkerResponse = {
      id,
      type: "result",
      ok: false,
      errorMessage: err instanceof Error ? err.message : "Pyodide trace execution failed",
    };
    self.postMessage(response);
  }
};
