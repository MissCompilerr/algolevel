import type { TraceResult, TraceWorkerRequest, TraceWorkerResponse } from "./tracer.worker";

export interface TraceRunOptions {
  code: string;
  stdin?: string;
  maxSteps?: number;
  timeoutMs?: number;
  initTimeoutMs?: number;
}

export interface WorkerLike {
  onmessage: ((event: MessageEvent<TraceWorkerResponse>) => void) | null;
  onerror: ((event: ErrorEvent) => void) | null;
  postMessage: (message: TraceWorkerRequest) => void;
  terminate: () => void;
}

export type WorkerFactory = () => WorkerLike;

const DEFAULT_TIMEOUT_MS = 5000;
const DEFAULT_INIT_TIMEOUT_MS = 45000;

function defaultWorkerFactory(): WorkerLike {
  return new Worker(new URL("./tracer.worker.ts", import.meta.url), {
    type: "module",
  });
}

/**
 * Runs Python trace execution inside an isolated Web Worker with a hard
 * worker.terminate() kill switch so infinite loops cannot freeze the UI thread.
 */
export class PyodideTraceClient {
  private worker: WorkerLike | null = null;
  private counter = 0;

  constructor(private readonly createWorker: WorkerFactory = defaultWorkerFactory) {}

  private getOrCreateWorker(): WorkerLike {
    if (!this.worker) {
      this.worker = this.createWorker();
    }
    return this.worker;
  }

  public dispose(): void {
    if (this.worker) {
      this.worker.terminate();
      this.worker = null;
    }
  }

  public async runTrace(options: TraceRunOptions): Promise<TraceResult> {
    const timeoutMs = options.timeoutMs ?? DEFAULT_TIMEOUT_MS;
    const initTimeoutMs = options.initTimeoutMs ?? DEFAULT_INIT_TIMEOUT_MS;
    const maxSteps = options.maxSteps ?? 2000;
    const id = `trace-${++this.counter}`;
    const worker = this.getOrCreateWorker();

    return new Promise<TraceResult>((resolve) => {
      let settled = false;
      let execTimer: ReturnType<typeof setTimeout> | null = null;

      const clearAllTimers = () => {
        clearTimeout(initTimer);
        if (execTimer) {
          clearTimeout(execTimer);
          execTimer = null;
        }
      };

      const startExecTimer = () => {
        if (execTimer || settled) return;
        execTimer = setTimeout(() => {
          if (settled) return;
          settled = true;
          clearAllTimers();
          // Hard kill switch: terminate runaway worker and drop reference so next run spawns fresh.
          this.dispose();
          resolve({
            version: 1,
            status: "timeout",
            steps: [],
            error: {
              type: "TimeoutError",
              message: `Execution exceeded ${timeoutMs} ms limit and the Python worker was terminated.`,
              line: 1,
            },
            meta: {
              stepCount: 0,
              truncated: true,
            },
          });
        }, timeoutMs);
      };

      const initTimer = setTimeout(() => {
        if (settled) return;
        settled = true;
        clearAllTimers();
        this.dispose();
        resolve({
          version: 1,
          status: "timeout",
          steps: [],
          error: {
            type: "TimeoutError",
            message: `Pyodide runtime failed to initialize within ${initTimeoutMs} ms.`,
            line: 1,
          },
          meta: {
            stepCount: 0,
            truncated: false,
          },
        });
      }, initTimeoutMs);

      worker.onmessage = (event: MessageEvent<TraceWorkerResponse>) => {
        if (settled || event.data?.id !== id) return;
        if (event.data.type === "ready") {
          clearTimeout(initTimer);
          startExecTimer();
          return;
        }
        settled = true;
        clearAllTimers();
        if (event.data.ok && event.data.result) {
          resolve(event.data.result);
          return;
        }
        resolve({
          version: 1,
          status: "error",
          steps: [],
          error: {
            type: "WorkerError",
            message: event.data.errorMessage ?? "Worker execution failed",
            line: 1,
          },
          meta: {
            stepCount: 0,
            truncated: false,
          },
        });
      };

      worker.onerror = (err: ErrorEvent) => {
        if (settled) return;
        settled = true;
        clearAllTimers();
        this.dispose();
        resolve({
          version: 1,
          status: "error",
          steps: [],
          error: {
            type: "WorkerError",
            message: err.message || "Unexpected Python worker crash",
            line: 1,
          },
          meta: {
            stepCount: 0,
            truncated: false,
          },
        });
      };

      worker.postMessage({
        id,
        code: options.code,
        stdin: options.stdin ?? "",
        maxSteps,
      });
    });
  }
}
