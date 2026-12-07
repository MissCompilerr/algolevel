"use client";

import { useState } from "react";
import { CheckCircle2, Circle, Clock, ShieldCheck } from "lucide-react";
import type { PracticeProblemSummary } from "../hooks/usePracticeApi";

export interface PracticeSidebarProps {
  problems: PracticeProblemSummary[];
  selectedId: string | null;
  onSelect: (problemId: string) => void;
}

const DIFFICULTY_STYLES: Record<string, string> = {
  easy: "bg-emerald-500/15 text-emerald-600 dark:text-emerald-300",
  medium: "bg-amber-500/15 text-amber-600 dark:text-amber-300",
  hard: "bg-rose-500/15 text-rose-600 dark:text-rose-300",
};

export function PracticeSidebar({ problems, selectedId, onSelect }: PracticeSidebarProps) {
  const [difficultyFilter, setDifficultyFilter] = useState<string>("all");
  const [statusFilter, setStatusFilter] = useState<string>("all");

  const filtered = problems.filter((p) => {
    if (difficultyFilter !== "all" && p.difficulty !== difficultyFilter) {
      return false;
    }
    if (statusFilter === "solved" && p.status !== "SOLVED" && p.status !== "SELF_VERIFIED") {
      return false;
    }
    if (statusFilter === "unsolved" && (p.status === "SOLVED" || p.status === "SELF_VERIFIED")) {
      return false;
    }
    return true;
  });

  return (
    <aside
      data-testid="practice-sidebar"
      aria-label="Practice Problems"
      className="rounded-xl border border-border bg-card/60 p-4 space-y-3"
    >
      <div className="flex items-center justify-between">
        <h3 className="text-sm font-semibold">Problems ({problems.length})</h3>
      </div>

      <div className="flex flex-wrap gap-1.5">
        {(["all", "easy", "medium", "hard"] as const).map((diff) => (
          <button
            key={diff}
            type="button"
            onClick={() => setDifficultyFilter(diff)}
            className={`px-2 py-0.5 rounded text-xs capitalize transition-colors ${
              difficultyFilter === diff
                ? "bg-primary text-primary-foreground"
                : "bg-secondary text-foreground/75 hover:bg-secondary/80"
            }`}
          >
            {diff}
          </button>
        ))}
      </div>

      <div className="flex flex-wrap gap-1.5">
        {(["all", "unsolved", "solved"] as const).map((st) => (
          <button
            key={st}
            type="button"
            onClick={() => setStatusFilter(st)}
            className={`px-2 py-0.5 rounded text-xs capitalize transition-colors ${
              statusFilter === st
                ? "bg-foreground text-background"
                : "bg-secondary/60 text-foreground/70 hover:bg-secondary"
            }`}
          >
            {st}
          </button>
        ))}
      </div>

      <ul className="space-y-1.5">
        {filtered.map((p) => {
          const active = p.id === selectedId;
          return (
            <li key={p.id}>
              <button
                type="button"
                onClick={() => onSelect(p.id)}
                aria-current={active ? "true" : undefined}
                data-testid={`practice-problem-item-${p.slug}`}
                className={`w-full text-left px-3 py-2 rounded-lg border transition-colors flex items-start gap-2 ${
                  active ? "border-primary bg-primary/10" : "border-border/60 hover:bg-secondary/50"
                }`}
              >
                <span className="mt-0.5 shrink-0" aria-label={`Status: ${p.status}`}>
                  {p.status === "SOLVED" ? (
                    <CheckCircle2 className="h-4 w-4 text-emerald-500" />
                  ) : p.status === "SELF_VERIFIED" ? (
                    <ShieldCheck className="h-4 w-4 text-sky-500" />
                  ) : p.status === "ATTEMPTED" ? (
                    <Clock className="h-4 w-4 text-amber-500" />
                  ) : (
                    <Circle className="h-4 w-4 text-foreground/40" />
                  )}
                </span>
                <span className="flex-1 min-w-0">
                  <span className="block text-sm font-medium truncate">{p.title}</span>
                  <span className="mt-1 flex items-center gap-1.5">
                    <span
                      className={`inline-block px-1.5 py-0.5 rounded text-[11px] font-medium capitalize ${
                        DIFFICULTY_STYLES[p.difficulty] ?? ""
                      }`}
                    >
                      {p.difficulty}
                    </span>
                    {p.status === "SELF_VERIFIED" && (
                      <span className="text-[11px] text-sky-600 dark:text-sky-400">
                        self-verified
                      </span>
                    )}
                  </span>
                </span>
              </button>
            </li>
          );
        })}
        {filtered.length === 0 && (
          <li className="text-xs text-foreground/60 py-2">No problems match this filter.</li>
        )}
      </ul>
    </aside>
  );
}
