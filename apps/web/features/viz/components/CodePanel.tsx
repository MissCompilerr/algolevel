"use client";

import React from "react";
import type { CodeEntryData, SupportedLanguage } from "@/features/content";

const LANG_TABS: { key: SupportedLanguage; label: string }[] = [
  { key: "python", label: "Python" },
  { key: "java", label: "Java" },
  { key: "cpp", label: "C++" },
];

const EVENT_TO_LINE_KEY: Record<string, string[]> = {
  init: ["init", "base_case"],
  compare: ["mid", "compare"],
  move_lo: ["go_right"],
  move_hi: ["go_left"],
  found: ["found"],
  not_found: ["not_found"],
  dequeue: ["dequeue"],
  visit: ["visit"],
  neighbor_check: ["neighbor"],
  enqueue: ["enqueue"],
  done: ["done", "merge"],
  call: ["split", "base_case"],
  split: ["split"],
  merge_compare: ["compare"],
  write_back: ["merge"],
  return: ["merge", "base_case"],
};

export function resolveActiveLine(
  event: string | undefined,
  fallbackLine: number | null | undefined,
  lineMap: Record<string, number> | undefined
): number | null {
  if (event && lineMap) {
    const candidates = EVENT_TO_LINE_KEY[event] ?? [event];
    for (const key of candidates) {
      if (typeof lineMap[key] === "number") {
        return lineMap[key]!;
      }
    }
  }
  return fallbackLine ?? null;
}

export interface CodePanelProps {
  code: Record<SupportedLanguage, CodeEntryData>;
  selectedLang: SupportedLanguage;
  onSelectLang: (lang: SupportedLanguage) => void;
  activeEvent?: string;
  activeCodeLine?: number | null;
}

export function CodePanel({
  code,
  selectedLang,
  onSelectLang,
  activeEvent,
  activeCodeLine,
}: CodePanelProps) {
  const entry = code[selectedLang];
  const highlightedLine = resolveActiveLine(activeEvent, activeCodeLine, entry.line_map);
  const lines = entry.source.split("\n");
  const activeExplanation =
    highlightedLine !== null ? entry.line_explanations?.[String(highlightedLine)] : undefined;

  return (
    <div className="rounded-xl border border-border bg-card/60 p-4 space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-sm font-semibold">Synchronized Code</h3>
        <div role="tablist" aria-label="Code language" className="flex gap-1.5">
          {LANG_TABS.map((tab) => (
            <button
              key={tab.key}
              type="button"
              role="tab"
              aria-selected={selectedLang === tab.key}
              onClick={() => onSelectLang(tab.key)}
              className={`px-2.5 py-1 rounded-lg text-xs font-medium border transition-colors ${
                selectedLang === tab.key
                  ? "bg-primary text-primary-foreground border-primary"
                  : "bg-secondary text-secondary-foreground border-border hover:bg-secondary/80"
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>
      </div>

      <pre
        tabIndex={0}
        aria-label="Synchronized code listing"
        className="p-3 rounded-lg bg-background/85 border border-border overflow-x-auto text-xs font-mono leading-6 max-h-80"
      >
        <code>
          {lines.map((line, idx) => {
            const lineNumber = idx + 1;
            const isActive = highlightedLine === lineNumber;
            return (
              <div
                key={lineNumber}
                data-active-line={isActive ? "true" : "false"}
                className={`flex gap-3 px-2 rounded transition-colors ${
                  isActive
                    ? "bg-amber-500/20 border-l-2 border-amber-400 text-foreground"
                    : "text-foreground/80"
                }`}
              >
                <span className="w-6 text-right select-none text-foreground/60">{lineNumber}</span>
                <span className="whitespace-pre">{line}</span>
              </div>
            );
          })}
        </code>
      </pre>

      {activeExplanation && (
        <p className="text-xs text-foreground/70 bg-background/50 border border-border/60 rounded-lg px-3 py-2">
          <span className="font-mono font-semibold text-amber-400">L{highlightedLine}:</span>{" "}
          {activeExplanation}
        </p>
      )}
    </div>
  );
}
