import React, { useEffect } from "react";
import type { PlayerState } from "./usePlayer";

export interface PlayerControlsProps<TState = Record<string, unknown>> {
  player: PlayerState<TState>;
  enableKeyboard?: boolean;
  onScrub?: (index: number) => void;
  className?: string;
}

function isEditableElement(target: EventTarget | null): boolean {
  if (!(target instanceof HTMLElement)) {
    return false;
  }
  const tag = target.tagName;
  if (tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT") {
    return true;
  }
  return target.isContentEditable;
}

export function PlayerControls<TState = Record<string, unknown>>({
  player,
  enableKeyboard = true,
  onScrub,
  className = "",
}: PlayerControlsProps<TState>) {
  const {
    currentIndex,
    currentFrame,
    isPlaying,
    speed,
    reducedMotion,
    truncated,
    totalSteps,
    visibleSteps,
    next,
    prev,
    togglePlay,
    jump,
    setSpeed,
    setReducedMotion,
  } = player;

  const maxIndex = Math.max(0, visibleSteps - 1);

  useEffect(() => {
    if (!enableKeyboard) return;

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.metaKey || event.ctrlKey || event.altKey) return;
      if (isEditableElement(event.target) || isEditableElement(document.activeElement)) {
        return;
      }

      switch (event.key) {
        case "ArrowLeft":
          event.preventDefault();
          prev();
          break;
        case "ArrowRight":
          event.preventDefault();
          next();
          break;
        case " ":
          event.preventDefault();
          togglePlay();
          break;
        case "Home":
          event.preventDefault();
          jump(0);
          break;
        case "End":
          event.preventDefault();
          jump(maxIndex);
          break;
      }
    };

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [enableKeyboard, prev, next, togglePlay, jump, maxIndex]);

  return (
    <div
      className={`rounded-xl border border-border bg-card/70 p-4 space-y-3 ${className}`}
      role="region"
      aria-label="Visualization playback controls"
    >
      {truncated && (
        <div
          role="status"
          className="px-3 py-2 rounded-lg bg-amber-500/10 border border-amber-500/30 text-amber-300 text-xs font-medium"
        >
          Showing first {visibleSteps.toLocaleString()} steps (of {totalSteps.toLocaleString()}{" "}
          total)
        </div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={() => jump(0)}
            disabled={visibleSteps === 0 || currentIndex === 0}
            aria-label="First step"
            className="px-2.5 py-1.5 rounded-lg border border-border bg-secondary text-secondary-foreground text-xs font-mono hover:bg-secondary/80 disabled:opacity-40"
          >
            |&lt;
          </button>
          <button
            type="button"
            onClick={prev}
            disabled={visibleSteps === 0 || currentIndex === 0}
            aria-label="Previous step"
            className="px-2.5 py-1.5 rounded-lg border border-border bg-secondary text-secondary-foreground text-xs font-mono hover:bg-secondary/80 disabled:opacity-40"
          >
            &lt;
          </button>
          <button
            type="button"
            onClick={togglePlay}
            disabled={visibleSteps <= 1}
            aria-label={isPlaying ? "Pause" : "Play"}
            className="px-3.5 py-1.5 rounded-lg bg-primary text-primary-foreground text-xs font-semibold hover:opacity-90 disabled:opacity-40"
          >
            {isPlaying ? "Pause" : "Play"}
          </button>
          <button
            type="button"
            onClick={next}
            disabled={visibleSteps === 0 || currentIndex >= maxIndex}
            aria-label="Next step"
            className="px-2.5 py-1.5 rounded-lg border border-border bg-secondary text-secondary-foreground text-xs font-mono hover:bg-secondary/80 disabled:opacity-40"
          >
            &gt;
          </button>
          <button
            type="button"
            onClick={() => jump(maxIndex)}
            disabled={visibleSteps === 0 || currentIndex >= maxIndex}
            aria-label="Last step"
            className="px-2.5 py-1.5 rounded-lg border border-border bg-secondary text-secondary-foreground text-xs font-mono hover:bg-secondary/80 disabled:opacity-40"
          >
            &gt;|
          </button>
        </div>

        <span className="text-xs font-mono text-foreground/80" data-testid="step-counter">
          Step {visibleSteps === 0 ? 0 : currentIndex + 1} of {visibleSteps}
        </span>

        <div className="flex items-center gap-3">
          <label className="flex items-center gap-2 text-xs text-foreground/75">
            <span>Speed</span>
            <input
              type="range"
              min={0.25}
              max={4}
              step={0.25}
              value={speed}
              onChange={(e) => setSpeed(Number(e.target.value))}
              aria-label="Playback speed"
              className="w-20 accent-primary"
            />
            <span className="font-mono w-10 text-right">{speed}x</span>
          </label>

          <button
            type="button"
            onClick={() => setReducedMotion(!reducedMotion)}
            aria-pressed={reducedMotion}
            aria-label="Toggle reduced motion"
            className={`px-2.5 py-1 rounded-lg border text-xs transition-colors ${
              reducedMotion
                ? "border-primary bg-primary/15 text-primary"
                : "border-border bg-secondary text-foreground/70"
            }`}
          >
            {reducedMotion ? "Motion: Off" : "Motion: On"}
          </button>
        </div>
      </div>

      <div className="flex items-center gap-3">
        <input
          type="range"
          min={0}
          max={maxIndex}
          step={1}
          value={currentIndex}
          disabled={visibleSteps <= 1}
          onChange={(e) => {
            const idx = Number(e.target.value);
            jump(idx);
            onScrub?.(idx);
          }}
          aria-label="Step scrubber"
          className="w-full accent-primary"
        />
      </div>

      <div role="status" aria-live="polite" className="sr-only">
        {currentFrame?.narration ?? ""}
      </div>
    </div>
  );
}
