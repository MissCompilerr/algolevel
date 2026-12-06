"use client";

import { useMemo } from "react";
import {
  ArrayRenderer,
  PlayerControls,
  VizCanvas,
  type BinarySearchState,
  type Frame,
  type PlayerState,
} from "@algolevel/viz";
import { AlertCircle, Layers, Terminal, Variable } from "lucide-react";
import type { DebugFrameState } from "../lib/trace-to-frames";
import type { TraceResult } from "../worker/tracer.worker";

export interface DebugInspectorPanelsProps {
  result: TraceResult;
  player: PlayerState<DebugFrameState>;
  themeMode?: "dark" | "light" | "high-contrast";
}

function isPlainObject(val: unknown): val is Record<string, unknown> {
  return typeof val === "object" && val !== null && !Array.isArray(val);
}

function formatScalar(val: unknown): string {
  if (val === null) return "None";
  if (typeof val === "boolean") return val ? "True" : "False";
  if (typeof val === "string") return JSON.stringify(val);
  if (Array.isArray(val)) return `[${val.map(formatScalar).join(", ")}]`;
  return String(val);
}

export function DebugInspectorPanels({
  result,
  player,
  themeMode = "dark",
}: DebugInspectorPanelsProps) {
  const frame = player.currentFrame;
  const state = frame?.state;

  const { scalars, dicts } = useMemo(() => {
    const locals = state?.locals ?? {};
    const scalarEntries: Array<[string, unknown]> = [];
    const dictEntries: Array<[string, Record<string, unknown>]> = [];

    for (const [k, v] of Object.entries(locals)) {
      if (isPlainObject(v)) {
        dictEntries.push([k, v]);
      } else {
        scalarEntries.push([k, v]);
      }
    }
    return { scalars: scalarEntries, dicts: dictEntries };
  }, [state?.locals]);

  const changedSet = useMemo(() => new Set(state?.changedKeys ?? []), [state?.changedKeys]);
  const arrayRenderer = useMemo(() => new ArrayRenderer(), []);

  const arrayFrame = useMemo<Frame<BinarySearchState> | null>(() => {
    if (!state?.arrayValues || !frame) return null;
    const ptrs = state.pointers ?? {};
    return {
      index: frame.index,
      codeLine: frame.codeLine,
      event: frame.event,
      narration: frame.narration,
      highlights: frame.highlights,
      counters: frame.counters,
      state: {
        nums: state.arrayValues,
        target: typeof state.locals.target === "number" ? state.locals.target : 0,
        lo: ptrs.lo ?? ptrs.left ?? 0,
        hi: ptrs.hi ?? ptrs.right ?? state.arrayValues.length - 1,
        mid: ptrs.mid ?? ptrs.i ?? null,
        result: typeof state.locals.ans === "number" ? state.locals.ans : null,
      },
    };
  }, [frame, state]);

  return (
    <div className="space-y-4" data-testid="debug-inspector-panels">
      {result.error && (
        <div
          role="alert"
          className="p-3 rounded-lg border border-red-500/40 bg-red-500/10 text-xs text-red-300 flex flex-wrap items-center justify-between gap-2"
        >
          <span className="flex items-center gap-2">
            <AlertCircle className="h-4 w-4 shrink-0" />
            <span>
              <strong>{result.error.type}</strong> (line {result.error.line}):{" "}
              {result.error.message}
            </span>
          </span>
          {player.visibleSteps > 0 && (
            <button
              type="button"
              onClick={() => player.jump(player.visibleSteps - 1)}
              className="px-2.5 py-1 rounded bg-red-500/20 border border-red-500/40 hover:bg-red-500/30 font-medium"
            >
              Jump to failing step
            </button>
          )}
        </div>
      )}

      {player.visibleSteps > 0 && (
        <>
          <PlayerControls player={player} enableKeyboard={false} />

          <div
            data-testid="debug-line-explanation"
            className="p-3 rounded-lg border border-primary/30 bg-primary/5 text-xs text-foreground/90"
          >
            {frame?.narration}
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            {/* Variables & Array Renderer */}
            <div className="p-4 rounded-xl border border-border bg-background/50 space-y-3">
              <h3 className="text-xs font-semibold uppercase tracking-wider text-foreground/70 flex items-center gap-1.5">
                <Variable className="h-3.5 w-3.5 text-primary" />
                <span>Variables</span>
              </h3>

              {arrayFrame && state?.arrayName && (
                <div className="space-y-1">
                  <p className="text-[11px] font-mono text-foreground/60">{state.arrayName}</p>
                  <VizCanvas<BinarySearchState>
                    renderer={arrayRenderer}
                    frame={arrayFrame}
                    prevFrame={null}
                    theme={themeMode}
                    reducedMotion={player.reducedMotion}
                    title={`${state.arrayName} live array state`}
                  />
                </div>
              )}

              {scalars.length === 0 && dicts.length === 0 ? (
                <p className="text-xs text-foreground/50 italic">No local variables in scope.</p>
              ) : (
                <div className="flex flex-wrap gap-2">
                  {scalars.map(([name, val]) => {
                    const isChanged = changedSet.has(name);
                    return (
                      <div
                        key={name}
                        data-testid={`var-chip-${name}`}
                        className={`px-2.5 py-1 rounded-md border text-xs font-mono flex items-center gap-1.5 ${
                          isChanged
                            ? "border-amber-400/60 bg-amber-500/15 text-amber-200"
                            : "border-border bg-card/60 text-foreground/85"
                        }`}
                      >
                        <span className="text-foreground/60">{name}:</span>
                        <span className="font-semibold break-all">{formatScalar(val)}</span>
                      </div>
                    );
                  })}
                </div>
              )}

              {dicts.map(([name, entries]) => (
                <div key={name} className="overflow-x-auto">
                  <p className="text-[11px] font-mono text-foreground/60 mb-1">{name} (dict)</p>
                  <table className="w-full text-xs font-mono border-collapse border border-border">
                    <thead>
                      <tr className="bg-secondary/40 text-left">
                        <th className="px-2 py-1 border-b border-border">Key</th>
                        <th className="px-2 py-1 border-b border-border">Value</th>
                      </tr>
                    </thead>
                    <tbody>
                      {Object.entries(entries).map(([dk, dv]) => (
                        <tr key={dk} className="border-b border-border/50">
                          <td className="px-2 py-1 text-foreground/70">{dk}</td>
                          <td className="px-2 py-1">{formatScalar(dv)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ))}
            </div>

            {/* Call Stack + Stdout Console */}
            <div className="space-y-4">
              <div className="p-4 rounded-xl border border-border bg-background/50 space-y-2">
                <h3 className="text-xs font-semibold uppercase tracking-wider text-foreground/70 flex items-center gap-1.5">
                  <Layers className="h-3.5 w-3.5 text-primary" />
                  <span>Call Stack</span>
                </h3>
                <ul className="space-y-1 text-xs font-mono" data-testid="debug-call-stack">
                  {(state?.callStack ?? []).map((sf, idx) => (
                    <li
                      key={`${sf.func}-${idx}`}
                      className={`px-2.5 py-1 rounded border flex items-center justify-between ${
                        idx === (state?.callStack.length ?? 0) - 1
                          ? "border-primary/50 bg-primary/10 text-foreground"
                          : "border-border/60 bg-card/40 text-foreground/70"
                      }`}
                    >
                      <span>{sf.func}()</span>
                      <span>line {sf.line}</span>
                    </li>
                  ))}
                </ul>
              </div>

              <div className="p-4 rounded-xl border border-border bg-background/50 space-y-2">
                <h3 className="text-xs font-semibold uppercase tracking-wider text-foreground/70 flex items-center gap-1.5">
                  <Terminal className="h-3.5 w-3.5 text-primary" />
                  <span>Console Output (stdout)</span>
                </h3>
                <pre
                  data-testid="debug-stdout"
                  className="p-2.5 rounded-lg bg-background border border-border text-xs font-mono min-h-[3rem] max-h-40 overflow-auto whitespace-pre-wrap"
                >
                  {state?.cumulativeStdout ? state.cumulativeStdout : "(no output yet)"}
                </pre>
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
