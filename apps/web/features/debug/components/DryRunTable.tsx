"use client";

import { useMemo, useState } from "react";
import { Check, Copy, Printer, Table2 } from "lucide-react";
import type { DivergenceReport } from "../lib/divergence-engine";
import { buildDryRunTable, dryRunToCsv, dryRunToMarkdown } from "../lib/dry-run-table";
import type { TraceResult } from "../worker/tracer.worker";

export interface DryRunTableProps {
  result: TraceResult;
  divergence?: DivergenceReport | null;
  currentStepIndex?: number;
  onJumpToStep?: (stepIndex: number) => void;
}

export function DryRunTable({
  result,
  divergence,
  currentStepIndex,
  onJumpToStep,
}: DryRunTableProps) {
  const [copiedType, setCopiedType] = useState<"md" | "csv" | null>(null);
  const [isOpen, setIsOpen] = useState(true);

  const table = useMemo(() => buildDryRunTable(result, divergence), [divergence, result]);

  if (table.rows.length === 0) {
    return null;
  }

  const handleCopy = async (kind: "md" | "csv") => {
    const text = kind === "md" ? dryRunToMarkdown(table) : dryRunToCsv(table);
    try {
      await navigator.clipboard.writeText(text);
      setCopiedType(kind);
      setTimeout(() => setCopiedType(null), 1800);
    } catch {
      // Ignore clipboard permission errors
    }
  };

  return (
    <div
      data-testid="dry-run-table-panel"
      className="p-4 rounded-xl border border-border bg-background/50 space-y-3 print:border-0 print:bg-white print:text-black"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <button
          type="button"
          onClick={() => setIsOpen((v) => !v)}
          className="text-xs font-semibold uppercase tracking-wider text-foreground/80 flex items-center gap-1.5"
        >
          <Table2 className="h-3.5 w-3.5 text-primary" />
          <span>Dry-Run Table ({table.rows.length} steps)</span>
        </button>

        <div className="flex flex-wrap items-center gap-2 print:hidden">
          <button
            type="button"
            onClick={() => void handleCopy("md")}
            className="inline-flex items-center gap-1 px-2.5 py-1 rounded border border-border bg-secondary text-secondary-foreground text-xs hover:bg-secondary/80"
          >
            {copiedType === "md" ? <Check className="h-3 w-3" /> : <Copy className="h-3 w-3" />}
            <span>{copiedType === "md" ? "Copied Markdown" : "Copy as Markdown"}</span>
          </button>

          <button
            type="button"
            onClick={() => void handleCopy("csv")}
            className="inline-flex items-center gap-1 px-2.5 py-1 rounded border border-border bg-secondary text-secondary-foreground text-xs hover:bg-secondary/80"
          >
            {copiedType === "csv" ? <Check className="h-3 w-3" /> : <Copy className="h-3 w-3" />}
            <span>{copiedType === "csv" ? "Copied CSV" : "Copy as CSV"}</span>
          </button>

          <button
            type="button"
            onClick={() => window.print()}
            className="inline-flex items-center gap-1 px-2.5 py-1 rounded border border-border bg-secondary text-secondary-foreground text-xs hover:bg-secondary/80"
          >
            <Printer className="h-3 w-3" />
            <span>Print</span>
          </button>
        </div>
      </div>

      {isOpen && (
        <div className="overflow-x-auto max-h-72 overflow-y-auto border border-border rounded-lg">
          <table className="w-full text-xs font-mono border-collapse text-left">
            <thead className="sticky top-0 bg-secondary/90 text-foreground/80">
              <tr>
                <th className="px-2.5 py-1.5 border-b border-border">Step</th>
                <th className="px-2.5 py-1.5 border-b border-border">Line</th>
                <th className="px-2.5 py-1.5 border-b border-border">Func</th>
                {table.columns.map((col) => (
                  <th key={col} className="px-2.5 py-1.5 border-b border-border">
                    {col}
                  </th>
                ))}
                {table.hasDivergenceColumns && (
                  <>
                    <th className="px-2.5 py-1.5 border-b border-border text-emerald-300">
                      Expected
                    </th>
                    <th className="px-2.5 py-1.5 border-b border-border text-red-300">Actual</th>
                  </>
                )}
              </tr>
            </thead>
            <tbody>
              {table.rows.map((row) => {
                const isActive = currentStepIndex === row.stepIndex;
                return (
                  <tr
                    key={row.stepIndex}
                    onClick={() => onJumpToStep?.(row.stepIndex)}
                    className={`border-b border-border/50 cursor-pointer hover:bg-secondary/40 ${
                      row.isDivergedStep ? "bg-red-500/15" : isActive ? "bg-primary/15" : ""
                    }`}
                  >
                    <td className="px-2.5 py-1">{row.stepIndex + 1}</td>
                    <td className="px-2.5 py-1">{row.line}</td>
                    <td className="px-2.5 py-1">{row.func}</td>
                    {table.columns.map((col) => (
                      <td key={col} className="px-2.5 py-1 max-w-[10rem] truncate">
                        {row.vars[col]}
                      </td>
                    ))}
                    {table.hasDivergenceColumns && (
                      <>
                        <td className="px-2.5 py-1 text-emerald-300">{row.expected ?? ""}</td>
                        <td className="px-2.5 py-1 text-red-300">{row.actual ?? ""}</td>
                      </>
                    )}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
