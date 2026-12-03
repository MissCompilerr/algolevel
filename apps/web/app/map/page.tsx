"use client";

import Link from "next/link";
import { ArrowLeft, Compass, Layers, RefreshCw, AlertTriangle } from "lucide-react";
import { useWorldsWithLevels } from "@/features/content";

const DIFFICULTY_STYLES: Record<string, string> = {
  beginner: "bg-emerald-500/10 text-emerald-400 border-emerald-500/20",
  intermediate: "bg-amber-500/10 text-amber-400 border-amber-500/20",
  advanced: "bg-rose-500/10 text-rose-400 border-rose-500/20",
};

export default function MapPage() {
  const { data, error, isLoading, isError, refetch, isFetching } = useWorldsWithLevels();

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
        <span className="text-xs font-mono text-foreground/40">Learning Worlds</span>
      </header>

      <main className="flex-1 max-w-5xl w-full mx-auto px-6 py-10 space-y-8">
        <div className="flex items-center justify-between gap-4">
          <div>
            <h1 className="text-3xl font-bold tracking-tight flex items-center gap-2.5">
              <Compass className="h-7 w-7 text-primary" />
              <span>Algorithm Map</span>
            </h1>
            <p className="text-sm text-foreground/60 mt-1">
              Explore structured DSA and DAA worlds and open each algorithm lesson.
            </p>
          </div>
          <button
            onClick={() => refetch()}
            disabled={isFetching}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg bg-secondary text-secondary-foreground text-sm font-medium hover:bg-secondary/80 transition-colors border border-border disabled:opacity-50"
          >
            <RefreshCw className={`h-4 w-4 ${isFetching ? "animate-spin" : ""}`} />
            <span>Refresh</span>
          </button>
        </div>

        {isLoading && (
          <div role="status" className="grid grid-cols-1 md:grid-cols-2 gap-6">
            {[0, 1].map((idx) => (
              <div
                key={idx}
                className="p-6 rounded-xl border border-border bg-card/50 animate-pulse space-y-4"
              >
                <div className="h-6 w-40 bg-secondary rounded" />
                <div className="h-4 w-full bg-secondary/70 rounded" />
                <div className="h-20 w-full bg-secondary/40 rounded" />
              </div>
            ))}
            <span className="sr-only">Loading worlds...</span>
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
              onClick={() => refetch()}
              className="px-3 py-1.5 rounded-lg bg-red-500/20 hover:bg-red-500/30 text-xs font-medium transition-colors"
            >
              Try again
            </button>
          </div>
        )}

        {!isLoading && !isError && data && (
          <div className="space-y-8">
            {data.map(({ world, levels }) => (
              <section
                key={world.slug}
                aria-labelledby={`world-${world.slug}`}
                className="p-6 rounded-xl border border-border bg-card/60 backdrop-blur-sm space-y-5"
              >
                <div className="flex flex-wrap items-start justify-between gap-4 border-b border-border/40 pb-4">
                  <div>
                    <div className="flex items-center gap-2">
                      <Layers className="h-5 w-5 text-primary" />
                      <h2 id={`world-${world.slug}`} className="text-xl font-semibold">
                        {world.title}
                      </h2>
                      <span className="text-xs font-mono uppercase px-2 py-0.5 rounded bg-secondary text-foreground/70">
                        {world.slug}
                      </span>
                    </div>
                    {world.description && (
                      <p className="text-sm text-foreground/60 mt-1">{world.description}</p>
                    )}
                  </div>
                  <span className="text-xs font-mono text-foreground/50">
                    {levels.length} {levels.length === 1 ? "level" : "levels"}
                  </span>
                </div>

                {levels.length === 0 ? (
                  <p className="text-sm text-foreground/50">
                    No levels published in this world yet.
                  </p>
                ) : (
                  <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                    {levels.map((level) => {
                      const diffClass =
                        DIFFICULTY_STYLES[level.difficulty ?? "beginner"] ??
                        DIFFICULTY_STYLES.beginner;
                      return (
                        <Link
                          key={level.slug}
                          href={`/algorithms/${level.algorithmSlug}`}
                          className="group p-4 rounded-lg border border-border bg-background/50 hover:border-primary/60 hover:bg-background/80 transition-all flex flex-col justify-between gap-3"
                        >
                          <div className="space-y-2">
                            <div className="flex items-center justify-between gap-2">
                              <span className="text-xs font-mono text-foreground/50">
                                Level {level.sortOrder}
                              </span>
                              <span
                                className={`text-xs font-medium px-2 py-0.5 rounded-full border capitalize ${diffClass}`}
                              >
                                {level.difficulty}
                              </span>
                            </div>
                            <h3 className="font-semibold group-hover:text-primary transition-colors">
                              {level.title}
                            </h3>
                            <p className="text-xs text-foreground/60">{level.category}</p>
                          </div>

                          {level.prerequisites && level.prerequisites.length > 0 && (
                            <p className="text-xs font-mono text-foreground/50 pt-2 border-t border-border/30">
                              Prereqs: {level.prerequisites.join(", ")}
                            </p>
                          )}
                        </Link>
                      );
                    })}
                  </div>
                )}
              </section>
            ))}
          </div>
        )}
      </main>
    </div>
  );
}
