"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { PyodideTraceClient } from "../worker/trace-client";
import type { TraceResult } from "../worker/tracer.worker";

export type TraceRunnerStatus =
  "idle" | "running" | "ok" | "syntax_error" | "error" | "timeout" | "step_limit";

export interface UseTraceRunnerOptions {
  timeoutMs?: number;
  maxSteps?: number;
  maxStdinChars?: number;
  clientFactory?: () => PyodideTraceClient;
}

const DEFAULT_MAX_STEPS = 2000;
const DEFAULT_TIMEOUT_MS = 5000;
const DEFAULT_MAX_STDIN_CHARS = 16384;

export function useTraceRunner(options: UseTraceRunnerOptions = {}) {
  const timeoutMs = options.timeoutMs ?? DEFAULT_TIMEOUT_MS;
  const maxSteps = options.maxSteps ?? DEFAULT_MAX_STEPS;
  const maxStdinChars = options.maxStdinChars ?? DEFAULT_MAX_STDIN_CHARS;

  const clientRef = useRef<PyodideTraceClient | null>(null);
  const runCounterRef = useRef(0);
  const [status, setStatus] = useState<TraceRunnerStatus>("idle");
  const [result, setResult] = useState<TraceResult | null>(null);

  const getClient = useCallback(() => {
    if (!clientRef.current) {
      clientRef.current = options.clientFactory
        ? options.clientFactory()
        : new PyodideTraceClient();
    }
    return clientRef.current;
  }, [options.clientFactory]);

  useEffect(() => {
    return () => {
      clientRef.current?.dispose();
      clientRef.current = null;
    };
  }, []);

  const run = useCallback(
    async (code: string, stdin = ""): Promise<TraceResult> => {
      const runId = ++runCounterRef.current;
      const boundedStdin = stdin.length > maxStdinChars ? stdin.slice(0, maxStdinChars) : stdin;

      setStatus("running");
      const traceResult = await getClient().runTrace({
        code,
        stdin: boundedStdin,
        maxSteps,
        timeoutMs,
      });

      // Ignore stale completion if user cancelled or started a newer run
      if (runCounterRef.current !== runId) {
        return traceResult;
      }

      setResult(traceResult);
      setStatus(traceResult.status);
      return traceResult;
    },
    [getClient, maxStdinChars, maxSteps, timeoutMs]
  );

  const runSilent = useCallback(
    async (code: string, stdin = ""): Promise<TraceResult> => {
      const boundedStdin = stdin.length > maxStdinChars ? stdin.slice(0, maxStdinChars) : stdin;
      return getClient().runTrace({
        code,
        stdin: boundedStdin,
        maxSteps,
        timeoutMs,
      });
    },
    [getClient, maxStdinChars, maxSteps, timeoutMs]
  );

  const cancel = useCallback(() => {
    runCounterRef.current += 1;
    clientRef.current?.dispose();
    clientRef.current = null;
    setStatus("idle");
  }, []);

  const reset = useCallback(() => {
    setResult(null);
    setStatus("idle");
  }, []);

  return {
    run,
    runSilent,
    cancel,
    reset,
    status,
    isRunning: status === "running",
    result,
    error: result?.error ?? null,
  };
}
