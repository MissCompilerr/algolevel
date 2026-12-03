"use client";

import React, { useEffect, useRef, useState } from "react";
import { Activity } from "lucide-react";
import { renderComplexityChart } from "@algolevel/viz";
import {
  runComplexityBenchmark,
  type BenchmarkPoint,
  type BenchmarkResult,
  type ComplexityCase,
} from "./benchmarkEngine";

export interface ComplexityChartProps {
  slug: string;
}

const CASES: { key: ComplexityCase; label: string }[] = [
  { key: "best", label: "Best" },
  { key: "average", label: "Average" },
  { key: "worst", label: "Worst" },
];

export function ComplexityChart({ slug }: ComplexityChartProps) {
  const [caseType, setCaseType] = useState<ComplexityCase>("worst");
  const [result, setResult] = useState<BenchmarkResult | null>(null);
  const [tooltip, setTooltip] = useState<BenchmarkPoint | null>(null);
  const svgRef = useRef<SVGSVGElement | null>(null);

  useEffect(() => {
    let active = true;
    if (typeof Worker !== "undefined") {
      try {
        const worker = new Worker(new URL("./complexity.worker.ts", import.meta.url));
        worker.onmessage = (e: MessageEvent<BenchmarkResult>) => {
          if (active) setResult(e.data);
          worker.terminate();
        };
        worker.onerror = () => {
          if (active) setResult(runComplexityBenchmark(slug, caseType));
          worker.terminate();
        };
        worker.postMessage({ slug, caseType });
        return () => {
          active = false;
          worker.terminate();
        };
      } catch {
        // Fallback when Worker bundling is unavailable (e.g. unit tests)
      }
    }
    setResult(runComplexityBenchmark(slug, caseType));
    return () => {
      active = false;
    };
  }, [slug, caseType]);

  useEffect(() => {
    const svgEl = svgRef.current;
    if (!svgEl || !result) return;
    renderComplexityChart(svgEl, result.points, setTooltip);
  }, [result]);

  return (
    <div className="rounded-xl border border-border bg-card/60 p-5 space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h3 className="text-base font-semibold flex items-center gap-2">
            <Activity className="h-4 w-4 text-primary" />
            <span>Empirical Complexity Benchmark</span>
          </h3>
          <p className="text-xs text-foreground/60">
            Measured operation counts for n = 10 to 10,000 in a Web Worker (log-log scale).
          </p>
        </div>

        <div className="flex items-center gap-2">
          {result && (
            <span
              data-testid="complexity-fit-label"
              className="text-xs font-mono px-2.5 py-1 rounded-full bg-amber-500/15 text-amber-300 border border-amber-500/30"
            >
              {result.fitLabel}
            </span>
          )}
          <div
            role="group"
            aria-label="Input case"
            className="flex rounded-lg border border-border overflow-hidden"
          >
            {CASES.map((c) => (
              <button
                key={c.key}
                type="button"
                onClick={() => setCaseType(c.key)}
                aria-pressed={caseType === c.key}
                className={`px-2.5 py-1 text-xs font-medium transition-colors ${
                  caseType === c.key
                    ? "bg-primary text-primary-foreground"
                    : "bg-secondary text-secondary-foreground hover:bg-secondary/80"
                }`}
              >
                {c.label}
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="relative">
        <svg
          ref={svgRef}
          role="img"
          aria-label="Empirical Complexity Chart"
          className="w-full h-auto block"
        >
          <title>Empirical Complexity Benchmark</title>
          <desc>Log-scale comparison of measured algorithm operations against Big-O curves.</desc>
        </svg>

        {tooltip && (
          <div className="mt-2 text-xs font-mono text-foreground/80 bg-background/80 border border-border rounded px-3 py-1.5 inline-block">
            n = {tooltip.n.toLocaleString()} | ops = {tooltip.ops.toLocaleString()} |{" "}
            {tooltip.elapsedMs} ms
          </div>
        )}
      </div>
    </div>
  );
}
