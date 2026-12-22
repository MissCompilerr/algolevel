"use client";

import React from "react";
import type { Frame } from "@algolevel/viz";

export interface StateInspectorProps {
  frame: Frame<Record<string, unknown>> | null;
}

export function StateInspector({ frame }: StateInspectorProps) {
  if (!frame) return null;

  const { state, counters, narration, event } = frame;
  const entries = Object.entries(state).filter(
    ([k]) => k !== "adj" && k !== "treeNodes" && k !== "nums"
  );

  return (
    <div className="space-y-3">
      {/* Narration Box */}
      <div className="rounded-xl border border-border bg-card/60 p-4 space-y-1.5">
        <div className="flex items-center justify-between gap-2">
          <span className="text-xs font-semibold uppercase tracking-wider text-foreground/50">
            Step Explanation
          </span>
          <span className="text-xs font-mono px-2 py-0.5 rounded bg-sky-500/15 text-sky-300 border border-sky-500/30">
            {event}
          </span>
        </div>
        <p className="text-sm text-foreground/90" data-testid="frame-narration">
          {narration}
        </p>
      </div>

      {/* State & Counters */}
      <div className="rounded-xl border border-border bg-card/60 p-4 space-y-3">
        <h3 className="text-xs font-semibold uppercase tracking-wider text-foreground/50">
          State Inspector
        </h3>
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-2 text-xs font-mono">
          {entries.map(([key, val]) => (
            <div key={key} className="p-2 rounded-lg bg-background/60 border border-border/50">
              <span className="text-foreground/50 block">{key}</span>
              <span className="text-foreground font-semibold break-all">
                {Array.isArray(val) ? `[${val.join(", ")}]` : String(val ?? "null")}
              </span>
            </div>
          ))}
        </div>
        <div className="flex flex-wrap gap-3 pt-2 border-t border-border/40 text-xs font-mono text-foreground/65">
          <span>Comparisons: {counters.comparisons}</span>
          <span>Writes: {counters.writes}</span>
          <span>Queue Ops: {counters.queueOps}</span>
          <span>Calls: {counters.recursiveCalls}</span>
        </div>
      </div>
    </div>
  );
}
