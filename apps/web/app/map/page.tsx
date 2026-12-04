"use client";

import { useState } from "react";
import Link from "next/link";
import { ArrowLeft, Compass, RefreshCw, AlertTriangle } from "lucide-react";
import { useContinueProgress, useProgressMap } from "@/features/progress/hooks/useProgressApi";
import { LevelMapView } from "@/features/progress/components/LevelMapView";

export default function MapPage() {
  const [worldSlug, setWorldSlug] = useState<"dsa" | "daa">("dsa");
  const { data, error, isLoading, isError, refetch, isFetching } = useProgressMap(worldSlug);
  const continueQuery = useContinueProgress();

  return (
    <div className="flex flex-col min-h-screen">
      <header className="border-b border-border/40 px-6 py-4 flex items-center justify-between">
        <Link
          href="/"
          className="inline-flex items-center gap-2 text-sm text-foreground/70 hover:text-foreground transition-colors"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Home</span>
        </Link>
        <span className="text-xs font-mono text-foreground/60">Learning Worlds</span>
      </header>

      <main className="flex-1 max-w-5xl w-full mx-auto px-6 py-10 space-y-8">
        <div className="flex items-center justify-between gap-4">
          <div>
            <h1 className="text-3xl font-bold tracking-tight flex items-center gap-2.5">
              <Compass className="h-7 w-7 text-primary" />
              <span>Algorithm Map</span>
            </h1>
            <p className="text-sm text-foreground/60 mt-1">
              Progress along DSA and DAA worlds, earn 1–3 stars, and unlock new algorithms.
            </p>
          </div>
          <button
            type="button"
            onClick={() => refetch()}
            disabled={isFetching}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg bg-secondary text-secondary-foreground text-sm font-medium hover:bg-secondary/80 transition-colors border border-border disabled:opacity-50"
          >
            <RefreshCw className={`h-4 w-4 ${isFetching ? "animate-spin" : ""}`} />
            <span>Refresh</span>
          </button>
        </div>

        {isLoading && (
          <div
            role="status"
            className="h-80 rounded-xl border border-border bg-card/50 animate-pulse"
          >
            <span className="sr-only">Loading level map...</span>
          </div>
        )}

        {isError && (
          <div
            role="alert"
            className="p-6 rounded-xl border border-red-500/30 bg-red-500/10 text-red-300 space-y-3"
          >
            <div className="flex items-center gap-2 font-semibold">
              <AlertTriangle className="h-5 w-5" />
              <span>Could not load learning worlds</span>
            </div>
            <p className="text-sm font-mono">{error?.message}</p>
            <button
              type="button"
              onClick={() => refetch()}
              className="px-3 py-1.5 rounded-lg bg-red-500/20 hover:bg-red-500/30 text-xs font-medium"
            >
              Try again
            </button>
          </div>
        )}

        {!isLoading && !isError && data && (
          <LevelMapView
            worldSlug={worldSlug}
            onChangeWorld={setWorldSlug}
            levels={data}
            continueInfo={continueQuery.data}
          />
        )}
      </main>
    </div>
  );
}
