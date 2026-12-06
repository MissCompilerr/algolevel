"use client";

import { useRef, useState } from "react";
import { PyodideTraceClient } from "@/features/debug/worker/trace-client";
import type { TraceResult } from "@/features/debug/worker/tracer.worker";

declare global {
  interface Window {
    __runPyodideSpike?: (
      code: string,
      timeoutMs?: number,
      maxSteps?: number
    ) => Promise<TraceResult>;
  }
}

export default function PyodideSpikePage() {
  const clientRef = useRef<PyodideTraceClient | null>(null);
  const [clicks, setClicks] = useState(0);
  const [status, setStatus] = useState("idle");

  if (typeof window !== "undefined") {
    if (!clientRef.current) {
      clientRef.current = new PyodideTraceClient();
    }
    window.__runPyodideSpike = async (code: string, timeoutMs = 5000, maxSteps = 2000) => {
      setStatus("running");
      const res = await clientRef.current!.runTrace({ code, timeoutMs, maxSteps });
      setStatus(res.status);
      return res;
    };
  }

  return (
    <main className="p-6 max-w-2xl mx-auto space-y-4">
      <h1 className="text-xl font-bold">Pyodide Browser Tracer Spike</h1>
      <p data-testid="spike-status">Status: {status}</p>
      <button
        type="button"
        onClick={() => setClicks((c) => c + 1)}
        className="px-3 py-1.5 rounded bg-primary text-primary-foreground text-sm"
      >
        UI Responsive ({clicks})
      </button>
    </main>
  );
}
