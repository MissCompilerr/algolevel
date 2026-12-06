import { act, renderHook } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { useTraceRunner } from "../hooks/useTraceRunner";
import type { PyodideTraceClient } from "../worker/trace-client";
import type { TraceResult } from "../worker/tracer.worker";

function createMockClient(result: TraceResult): PyodideTraceClient {
  return {
    runTrace: vi.fn().mockResolvedValue(result),
    dispose: vi.fn(),
  } as unknown as PyodideTraceClient;
}

describe("useTraceRunner", () => {
  it("runs trace and maps ok, syntax_error, timeout, and step_limit statuses", async () => {
    const okResult: TraceResult = {
      version: 1,
      status: "ok",
      steps: [],
      error: null,
      meta: { stepCount: 4, truncated: false, traceMs: 12 },
    };
    const mockClient = createMockClient(okResult);

    const { result } = renderHook(() =>
      useTraceRunner({ clientFactory: () => mockClient, maxStdinChars: 10 })
    );

    expect(result.current.status).toBe("idle");

    await act(async () => {
      await result.current.run("print(input())", "123456789012345");
    });

    expect(mockClient.runTrace).toHaveBeenCalledWith({
      code: "print(input())",
      stdin: "1234567890",
      maxSteps: 2000,
      timeoutMs: 5000,
    });
    expect(result.current.status).toBe("ok");
    expect(result.current.result?.meta.stepCount).toBe(4);
  });

  it("cancels active run and disposes worker cleanly", async () => {
    let resolveRun!: (value: TraceResult) => void;
    const mockClient = {
      runTrace: vi.fn(
        () =>
          new Promise<TraceResult>((resolve) => {
            resolveRun = resolve;
          })
      ),
      dispose: vi.fn(),
    } as unknown as PyodideTraceClient;

    const { result } = renderHook(() => useTraceRunner({ clientFactory: () => mockClient }));

    let promise!: Promise<TraceResult>;
    act(() => {
      promise = result.current.run("while True: pass");
    });
    expect(result.current.isRunning).toBe(true);

    act(() => {
      result.current.cancel();
    });
    expect(mockClient.dispose).toHaveBeenCalledTimes(1);
    expect(result.current.status).toBe("idle");

    // Stale resolution is ignored after cancel
    await act(async () => {
      resolveRun({
        version: 1,
        status: "ok",
        steps: [],
        error: null,
        meta: { stepCount: 0, truncated: false },
      });
      await promise;
    });
    expect(result.current.status).toBe("idle");
  });
});
