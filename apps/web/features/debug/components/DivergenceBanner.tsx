"use client";

import { useState } from "react";
import { AlertTriangle, CheckCircle2, Columns, Crosshair } from "lucide-react";
import type { DivergenceReport } from "../lib/divergence-engine";

export interface DivergenceBannerProps {
  report: DivergenceReport;
  onJumpToStep?: (stepIndex: number) => void;
}

function formatVal(val: unknown): string {
  if (val === undefined) return "—";
  try {
    return JSON.stringify(val);
  } catch {
    return String(val);
  }
}

export function DivergenceBanner({ report, onJumpToStep }: DivergenceBannerProps) {
  const [showCompare, setShowCompare] = useState(false);

  if (!report.hasDivergence) {
    return (
      <div
        data-testid="divergence-banner-ok"
        className="p-3 rounded-lg border border-emerald-500/40 bg-emerald-500/10 text-xs text-emerald-300 flex items-center gap-2"
      >
        <CheckCircle2 className="h-4 w-4 shrink-0" />
        <span>{report.explanation}</span>
      </div>
    );
  }

  return (
    <div
      role="alert"
      data-testid="divergence-banner"
      className="p-4 rounded-xl border border-red-500/40 bg-red-500/10 text-xs space-y-3"
    >
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="space-y-1 text-red-200">
          <p className="font-semibold flex items-center gap-2 text-red-300">
            <AlertTriangle className="h-4 w-4 shrink-0" />
            <span>
              Divergence at line {report.line ?? 1}
              {report.checkpoint !== null ? ` (Checkpoint #${report.checkpoint})` : ""}
            </span>
          </p>
          <p>{report.explanation}</p>
          <p className="font-mono text-[11px] text-red-200/80">
            Expected: {formatVal(report.expected)} | Actual: {formatVal(report.actual)}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {report.stepIndex !== null && onJumpToStep && (
            <button
              type="button"
              onClick={() => onJumpToStep(report.stepIndex!)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-red-500/25 border border-red-400/50 text-red-100 font-medium hover:bg-red-500/35"
            >
              <Crosshair className="h-3.5 w-3.5" />
              <span>Jump to step</span>
            </button>
          )}
          {(report.studentState || report.referenceState) && (
            <button
              type="button"
              onClick={() => setShowCompare((s) => !s)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-border bg-background/60 text-foreground/90 font-medium hover:bg-background/80"
            >
              <Columns className="h-3.5 w-3.5" />
              <span>{showCompare ? "Hide Yours vs Reference" : "Yours vs Reference"}</span>
            </button>
          )}
        </div>
      </div>

      {showCompare && (
        <div
          data-testid="divergence-side-by-side"
          className="grid grid-cols-1 md:grid-cols-2 gap-3 pt-2 border-t border-red-500/30"
        >
          <div className="p-3 rounded-lg bg-background/70 border border-border space-y-1">
            <h4 className="font-semibold text-red-300">Yours (Checkpoint #{report.checkpoint})</h4>
            <pre className="font-mono text-[11px] overflow-x-auto whitespace-pre-wrap">
              {JSON.stringify(report.studentState ?? {}, null, 2)}
            </pre>
          </div>
          <div className="p-3 rounded-lg bg-background/70 border border-border space-y-1">
            <h4 className="font-semibold text-emerald-300">
              Reference (Checkpoint #{report.checkpoint})
            </h4>
            <pre className="font-mono text-[11px] overflow-x-auto whitespace-pre-wrap">
              {JSON.stringify(report.referenceState ?? {}, null, 2)}
            </pre>
          </div>
        </div>
      )}
    </div>
  );
}
