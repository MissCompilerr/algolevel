"use client";

import React, { useState } from "react";
import Link from "next/link";
import { motion, useReducedMotion } from "framer-motion";
import { Lock, Star, CheckCircle2, Play, List, Map as MapIcon, Sparkles } from "lucide-react";
import type { ContinueResponse, MapLevelDto } from "../hooks/useProgressApi";

export interface LevelMapViewProps {
  worldSlug: "dsa" | "daa";
  onChangeWorld: (world: "dsa" | "daa") => void;
  levels: MapLevelDto[];
  continueInfo?: ContinueResponse;
  isGuest?: boolean;
}

function formatAccessibleSummary(level: MapLevelDto): string {
  const statusText = level.comingSoon
    ? "coming soon"
    : (level.status ?? "LOCKED").toLowerCase().replace("_", " ");
  const stars = level.stars ?? 0;
  return `${level.title}, level ${level.sortOrder}, ${stars} ${stars === 1 ? "star" : "stars"}, ${statusText}`;
}

export function LevelMapView({
  worldSlug,
  onChangeWorld,
  levels,
  continueInfo,
  isGuest = true,
}: LevelMapViewProps) {
  const [viewMode, setViewMode] = useState<"map" | "list">("map");
  const [selectedLevel, setSelectedLevel] = useState<MapLevelDto | null>(null);
  const prefersReducedMotion = useReducedMotion();

  const hasCompletedLevel = levels.some((l) => l.status === "COMPLETED");

  // Compute winding SVG node coordinates
  const svgWidth = 420;
  const stepY = 128;
  const svgHeight = Math.max(240, levels.length * stepY + 60);
  const points = levels.map((_, idx) => {
    const x = idx % 2 === 0 ? 115 : 305;
    const y = 70 + idx * stepY;
    return { x, y };
  });

  const roadPath = points
    .map((pt, idx) => {
      if (idx === 0) return `M ${pt.x} ${pt.y}`;
      const prev = points[idx - 1]!;
      const midY = (prev.y + pt.y) / 2;
      return `C ${prev.x} ${midY}, ${pt.x} ${midY}, ${pt.x} ${pt.y}`;
    })
    .join(" ");

  return (
    <div className="space-y-6">
      {/* Continue Where You Left Off Banner */}
      {continueInfo?.algorithmSlug && (
        <div className="p-4 rounded-xl border border-primary/40 bg-primary/10 flex flex-wrap items-center justify-between gap-4">
          <div className="space-y-0.5">
            <span className="text-xs font-mono uppercase tracking-wider text-blue-700 dark:text-blue-300 font-semibold">
              Continue Where You Left Off
            </span>
            <p className="text-sm font-semibold">
              {continueInfo.title} — Next: {continueInfo.nextStage}
            </p>
          </div>
          <Link
            href={`/algorithms/${continueInfo.algorithmSlug}`}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-primary text-primary-foreground text-xs font-semibold hover:opacity-90"
          >
            <Play className="h-3.5 w-3.5" />
            <span>Resume</span>
          </Link>
        </div>
      )}

      {/* Guest Sign-Up Prompt after first completed level */}
      {isGuest && hasCompletedLevel && (
        <div
          role="status"
          className="p-4 rounded-xl border border-emerald-500/30 bg-emerald-500/10 flex flex-wrap items-center justify-between gap-4"
        >
          <div className="flex items-center gap-2.5 text-sm text-emerald-200">
            <Sparkles className="h-4 w-4 text-emerald-400 shrink-0" />
            <span>
              Nice work completing your first level! Sign up to keep your stars across devices.
            </span>
          </div>
          <Link
            href="/signup"
            className="px-3.5 py-1.5 rounded-lg bg-emerald-500 text-slate-950 text-xs font-semibold hover:opacity-90"
          >
            Save Progress
          </Link>
        </div>
      )}

      {/* World Switcher + Map/List Toggle */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div role="tablist" aria-label="Learning Worlds" className="flex gap-2">
          {(
            [
              { key: "dsa", label: "DSA World" },
              { key: "daa", label: "DAA World" },
            ] as const
          ).map((w) => (
            <button
              key={w.key}
              type="button"
              role="tab"
              aria-selected={worldSlug === w.key}
              onClick={() => {
                setSelectedLevel(null);
                onChangeWorld(w.key);
              }}
              className={`px-4 py-2 rounded-lg text-sm font-medium border transition-colors ${
                worldSlug === w.key
                  ? "bg-primary text-primary-foreground border-primary"
                  : "bg-secondary text-secondary-foreground border-border hover:bg-secondary/80"
              }`}
            >
              {w.label}
            </button>
          ))}
        </div>

        <button
          type="button"
          onClick={() => setViewMode((m) => (m === "map" ? "list" : "map"))}
          aria-label={viewMode === "map" ? "Switch to list view" : "Switch to visual map"}
          className="inline-flex items-center gap-2 px-3 py-1.5 rounded-lg border border-border bg-secondary text-xs font-medium hover:bg-secondary/80"
        >
          {viewMode === "map" ? (
            <>
              <List className="h-3.5 w-3.5" />
              <span>List View</span>
            </>
          ) : (
            <>
              <MapIcon className="h-3.5 w-3.5" />
              <span>Visual Map</span>
            </>
          )}
        </button>
      </div>

      {viewMode === "list" ? (
        <ul className="space-y-3" aria-label={`${worldSlug.toUpperCase()} level list`}>
          {levels.map((level) => {
            const locked = level.status === "LOCKED" || level.comingSoon;
            return (
              <li
                key={level.levelSlug}
                aria-label={formatAccessibleSummary(level)}
                className="p-4 rounded-xl border border-border bg-card/60 flex flex-wrap items-center justify-between gap-4"
              >
                <div className="space-y-1">
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-mono text-foreground/60">
                      Level {level.sortOrder}
                    </span>
                    <span className="font-semibold">{level.title}</span>
                    {level.comingSoon && (
                      <span className="text-xs px-2 py-0.5 rounded bg-secondary text-foreground/70">
                        Coming soon
                      </span>
                    )}
                  </div>
                  <div className="flex items-center gap-3 text-xs text-foreground/70">
                    <span>{level.category}</span>
                    <span className="capitalize">{level.difficulty}</span>
                    <span className="font-mono">{level.stars ?? 0}/3 stars</span>
                  </div>
                </div>

                {!locked ? (
                  <Link
                    href={`/algorithms/${level.algorithmSlug}`}
                    className="px-3.5 py-1.5 rounded-lg bg-primary text-primary-foreground text-xs font-semibold"
                  >
                    {level.status === "IN_PROGRESS" ? "Continue" : "Start"}
                  </Link>
                ) : (
                  <span className="inline-flex items-center gap-1 text-xs text-foreground/50">
                    <Lock className="h-3.5 w-3.5" />
                    <span>{level.comingSoon ? "Coming soon" : "Locked"}</span>
                  </span>
                )}
              </li>
            );
          })}
        </ul>
      ) : (
        <div className="relative rounded-xl border border-border bg-card/50 p-4 overflow-x-auto">
          <div
            className="relative mx-auto"
            style={{ width: `${svgWidth}px`, height: `${svgHeight}px` }}
          >
            {/* Winding Road SVG */}
            <svg
              width={svgWidth}
              height={svgHeight}
              viewBox={`0 0 ${svgWidth} ${svgHeight}`}
              className="absolute inset-0 pointer-events-none"
              aria-hidden="true"
            >
              <path
                d={roadPath}
                fill="none"
                stroke="currentColor"
                strokeWidth={14}
                strokeLinecap="round"
                className="text-secondary/70"
              />
              <path
                d={roadPath}
                fill="none"
                stroke="currentColor"
                strokeWidth={2}
                strokeDasharray="8 8"
                className="text-primary/50"
              />
            </svg>

            {/* Level Nodes */}
            {levels.map((level, idx) => {
              const pt = points[idx]!;
              const isCompleted = level.status === "COMPLETED";
              const isLocked = level.status === "LOCKED" || level.comingSoon;
              const isCurrent = !isLocked && !isCompleted;
              const stars = level.stars ?? 0;

              return (
                <div
                  key={level.levelSlug}
                  style={{ left: `${pt.x - 42}px`, top: `${pt.y - 42}px` }}
                  className="absolute w-24 flex flex-col items-center gap-1.5"
                >
                  <motion.button
                    type="button"
                    aria-label={formatAccessibleSummary(level)}
                    onClick={() => setSelectedLevel(level)}
                    animate={
                      isCurrent && !prefersReducedMotion ? { scale: [1, 1.06, 1] } : { scale: 1 }
                    }
                    transition={
                      isCurrent && !prefersReducedMotion
                        ? { repeat: Infinity, duration: 2 }
                        : { duration: 0 }
                    }
                    className={`w-16 h-16 rounded-full border-2 flex items-center justify-center shadow-lg transition-colors ${
                      level.comingSoon
                        ? "border-dashed border-border bg-secondary/50 text-foreground/50"
                        : isCompleted
                          ? "border-emerald-400 bg-emerald-500/20 text-emerald-300"
                          : isLocked
                            ? "border-border bg-secondary text-foreground/45"
                            : "border-primary bg-primary/20 text-primary"
                    }`}
                  >
                    {isCompleted ? (
                      <CheckCircle2 className="h-6 w-6" />
                    ) : isLocked ? (
                      <Lock className="h-5 w-5" />
                    ) : (
                      <Play className="h-6 w-6" />
                    )}
                  </motion.button>

                  {/* Stars */}
                  <div className="flex items-center gap-0.5" aria-hidden="true">
                    {[1, 2, 3].map((s) => (
                      <Star
                        key={s}
                        className={`h-3.5 w-3.5 ${
                          s <= stars ? "fill-amber-400 text-amber-400" : "text-foreground/25"
                        }`}
                      />
                    ))}
                  </div>

                  <span className="text-xs font-semibold text-center leading-tight">
                    {level.title}
                  </span>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Level Detail Popover */}
      {selectedLevel && (
        <div
          className="fixed inset-0 z-40 flex items-center justify-center bg-black/60 backdrop-blur-sm p-4"
          onClick={() => setSelectedLevel(null)}
        >
          <div
            role="dialog"
            aria-label={`${selectedLevel.title} details`}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md p-5 rounded-xl border border-primary/40 bg-card shadow-2xl space-y-3"
          >
          <div className="flex items-start justify-between gap-4">
            <div>
              <span className="text-xs font-mono text-foreground/60">
                Level {selectedLevel.sortOrder} • {selectedLevel.category}
              </span>
              <h3 className="text-lg font-bold">{selectedLevel.title}</h3>
              <p className="text-xs text-foreground/70 capitalize">
                Difficulty: {selectedLevel.difficulty} • {selectedLevel.stars ?? 0}/3 stars
              </p>
            </div>
            <button
              type="button"
              onClick={() => setSelectedLevel(null)}
              className="text-xs px-2 py-1 rounded border border-border bg-secondary"
            >
              Close
            </button>
          </div>

          {selectedLevel.contentUpdated && (
            <p className="text-xs text-amber-300 font-mono">
              Content updated since your last completion (your stars remain valid).
            </p>
          )}

          {selectedLevel.comingSoon ? (
            <p className="text-xs text-foreground/70">
              Coming soon in an upcoming content release.
            </p>
          ) : selectedLevel.status === "LOCKED" ? (
            <p className="text-xs text-foreground/70">
              Earn at least 1 star on prerequisite(s):{" "}
              {selectedLevel.prerequisites?.join(", ") || "previous level"}.
            </p>
          ) : (
            <Link
              href={`/algorithms/${selectedLevel.algorithmSlug}`}
              className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-primary text-primary-foreground text-xs font-semibold"
            >
              <span>{selectedLevel.status === "IN_PROGRESS" ? "Continue" : "Start"}</span>
            </Link>
          )}
          </div>
        </div>
      )}
    </div>
  );
}
