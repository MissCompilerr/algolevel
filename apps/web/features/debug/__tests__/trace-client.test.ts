import { describe, expect, it, vi } from "vitest";
import { PyodideTraceClient, type WorkerLike } from "../worker/trace-client";
import type { TraceWorkerRequest, TraceWorkerResponse } from "../worker/tracer.worker";

function createMockWorker() {
  const terminate = vi.fn();
  const postMessage = vi.fn();
  const worker: WorkerLike = {
    onmessage: null,
    onerror: null,
    postMessage,
    terminate,
  };
  return { worker, terminate, postMessage };
}

describe("PyodideTraceClient (Phase 6 Chunk 1 Spike)", () => {
  it("resolves structured trace result from worker", async () => {
    const { worker, terminate } = createMockWorker();
    worker.postMessage = (req: TraceWorkerRequest) => {
      const response: TraceWorkerResponse = {
        id: req.id,
        type: "result",
        ok: true,
        result: {
          version: 1,
          status: "ok",
          steps: [
            {
              i: 0,
              line: 1,
              event: "line",
              func: "<module>",
              locals: { x: 42 },
              stdout: "",
              explain: null,
            },
          ],
          error: null,
          meta: { stepCount: 1, truncated: false, pyodideLoadMs: 1200, traceMs: 14 },
        },
      };
      queueMicrotask(() => {
        worker.onmessage?.({
          data: { id: req.id, type: "ready", pyodideLoadMs: 1200 },
        } as unknown as MessageEvent<TraceWorkerResponse>);
        worker.onmessage?.({ data: response } as MessageEvent<TraceWorkerResponse>);
      });
    };

    const client = new PyodideTraceClient(() => worker);
    const res = await client.runTrace({ code: "x = 42" });

    expect(res.status).toBe("ok");
    expect(res.steps).toHaveLength(1);
    expect(res.steps[0]?.locals.x).toBe(42);
    expect(terminate).not.toHaveBeenCalled();
  });

  it("terminates runaway worker on timeout and spawns a fresh worker on next run", async () => {
    const first = createMockWorker();
    first.worker.postMessage = (req: TraceWorkerRequest) => {
      queueMicrotask(() =>
        first.worker.onmessage?.({
          data: { id: req.id, type: "ready", pyodideLoadMs: 10 },
        } as unknown as MessageEvent<TraceWorkerResponse>)
      );
    };
    const second = createMockWorker();
    second.worker.postMessage = (req: TraceWorkerRequest) => {
      queueMicrotask(() => {
        second.worker.onmessage?.({
          data: { id: req.id, type: "ready", pyodideLoadMs: 10 },
        } as unknown as MessageEvent<TraceWorkerResponse>);
        second.worker.onmessage?.({
          data: {
            id: req.id,
            type: "result",
            ok: true,
            result: {
              version: 1,
              status: "ok",
              steps: [],
              error: null,
              meta: { stepCount: 0, truncated: false },
            },
          },
        } as unknown as MessageEvent<TraceWorkerResponse>);
      });
    };

    const factory = vi
      .fn<() => WorkerLike>()
      .mockReturnValueOnce(first.worker)
      .mockReturnValueOnce(second.worker);
    const client = new PyodideTraceClient(factory);

    // First run hangs -> kill switch terminates worker
    const timedOut = await client.runTrace({
      code: "while True: pass",
      timeoutMs: 25,
    });
    expect(timedOut.status).toBe("timeout");
    expect(timedOut.error?.type).toBe("TimeoutError");
    expect(first.terminate).toHaveBeenCalledTimes(1);

    // Second run recovers cleanly with a new worker
    const recovered = await client.runTrace({ code: "x = 1" });
    expect(recovered.status).toBe("ok");
    expect(factory).toHaveBeenCalledTimes(2);
  });
});
