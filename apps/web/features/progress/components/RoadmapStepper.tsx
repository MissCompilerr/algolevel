"use client";

import React from "react";
import { CheckCircle2, Circle, Lock, Star } from "lucide-react";
import type { RoadmapResponse } from "../hooks/useProgressApi";

export interface RoadmapStepperProps {
  roadmap?: RoadmapResponse;
  isLoading?: boolean;
  activeStage?: "concept" | "visualize" | "code" | "practice" | "quiz";
  onSelectStage?: (stage: "concept" | "visualize" | "code" | "practice" | "quiz") => void;
  onCompleteStage: (stage: "concept" | "visualize" | "code" | "practice") => void;
  onStartQuiz: () => void;
  onOpenPractice?: () => void;
}

export function RoadmapStepper({
  roadmap,
  isLoading = false,
  activeStage,
  onSelectStage,
  onCompleteStage,
  onStartQuiz,
  onOpenPractice,
}: RoadmapStepperProps) {
  if (isLoading) {
    return <div className="h-24 rounded-xl border border-border bg-card/40 animate-pulse" />;
  }

  const stages = roadmap?.stages ?? {
    conceptDone: false,
    visualizeDone: false,
    codeDone: false,
    practiceDone: false,
    quizDone: false,
  };

  const items: Array<{
    key: "concept" | "visualize" | "code" | "practice" | "quiz";
    label: string;
    done: boolean;
    locked: boolean;
  }> = [
    { key: "concept", label: "Concept", done: Boolean(stages.conceptDone), locked: false },
    { key: "visualize", label: "Visualize", done: Boolean(stages.visualizeDone), locked: false },
    { key: "code", label: "Code", done: Boolean(stages.codeDone), locked: false },
    { key: "practice", label: "Practice", done: Boolean(stages.practiceDone), locked: false },
    {
      key: "quiz",
      label: "Quiz",
      done: Boolean(stages.quizDone),
      locked: !stages.visualizeDone,
    },
  ];

  const completedCount = items.filter((i) => i.done).length;
  const pct = Math.round((completedCount / items.length) * 100);
  const stars = roadmap?.stars ?? 0;

  return (
    <section
      aria-label="Algorithm Learning Roadmap"
      className="rounded-xl border border-border bg-card/60 p-5 space-y-4"
    >
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-base font-semibold">Learning Roadmap</h2>
          <p className="text-xs text-foreground/70">
            Complete Visualize to unlock the graded Quiz ({completedCount}/5 stages done).
          </p>
        </div>
        <div
          role="img"
          className="flex items-center gap-1"
          aria-label={`${stars} of 3 stars earned`}
        >
          {[1, 2, 3].map((s) => (
            <Star
              key={s}
              className={`h-4 w-4 ${
                s <= stars ? "fill-amber-400 text-amber-400" : "text-foreground/30"
              }`}
            />
          ))}
        </div>
      </div>

      {roadmap?.contentUpdated && (
        <div
          role="status"
          className="px-3 py-2 rounded-lg bg-amber-500/10 border border-amber-500/30 text-amber-300 text-xs"
        >
          Content updated since your last completion. Your earned stars remain valid.
        </div>
      )}

      {/* Progress Bar */}
      <div
        role="progressbar"
        aria-valuenow={pct}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-label="Roadmap completion"
        className="w-full h-2 rounded-full bg-secondary overflow-hidden"
      >
        <div className="h-full bg-primary transition-all" style={{ width: `${pct}%` }} />
      </div>

      {/* 5 Stages */}
      <div className="grid grid-cols-2 sm:grid-cols-5 gap-2.5">
        {items.map((item) => {
          const isActive = activeStage === item.key;
          return (
            <div
              key={item.key}
              className={`p-3 rounded-lg border flex flex-col justify-between gap-2 transition-all ${
                isActive ? "ring-2 ring-primary/70 border-primary " : ""
              }${
                item.done
                  ? "border-emerald-500/40 bg-emerald-500/10"
                  : item.locked
                    ? "border-border bg-secondary/40 opacity-70"
                    : "border-primary/40 bg-background/60"
              }`}
            >
              <button
                type="button"
                onClick={() => onSelectStage?.(item.key)}
                className="flex items-center gap-1.5 text-xs font-semibold text-left hover:text-primary transition-colors"
              >
                {item.done ? (
                  <CheckCircle2 className="h-4 w-4 text-emerald-400 shrink-0" />
                ) : item.locked ? (
                  <Lock className="h-4 w-4 text-foreground/50 shrink-0" />
                ) : (
                  <Circle className="h-4 w-4 text-primary shrink-0" />
                )}
                <span>{item.label}</span>
              </button>

              {item.key === "quiz" ? (
                <button
                  type="button"
                  disabled={item.locked}
                  onClick={onStartQuiz}
                  className="w-full px-2 py-1 rounded bg-primary text-primary-foreground text-xs font-semibold disabled:opacity-40"
                >
                  {item.locked ? "Finish Visualize" : item.done ? "Retake Quiz" : "Start Quiz"}
                </button>
              ) : item.key === "practice" && onOpenPractice ? (
                <button
                  type="button"
                  onClick={onOpenPractice}
                  className="w-full px-2 py-1 rounded border border-border text-xs font-medium hover:bg-secondary"
                >
                  {item.done ? "Solved (Review)" : "Open Practice"}
                </button>
              ) : (
                <button
                  type="button"
                  disabled={item.done}
                  onClick={() =>
                    onCompleteStage(item.key as "concept" | "visualize" | "code" | "practice")
                  }
                  className="w-full px-2 py-1 rounded border border-border bg-secondary text-xs font-medium hover:bg-secondary/80 disabled:opacity-50"
                >
                  {item.done ? "Done" : "Mark Done"}
                </button>
              )}
            </div>
          );
        })}
      </div>
    </section>
  );
}
