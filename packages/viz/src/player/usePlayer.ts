import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { MAX_FRAMES, type Frame, type FrameResult } from "../contract";

export const DEFAULT_STEP_INTERVAL_MS = 650;

export interface UsePlayerOptions {
  initialSpeed?: number;
  maxFrames?: number;
  onComplete?: () => void;
}

export interface PlayerState<TState = Record<string, unknown>> {
  frames: Frame<TState>[];
  currentIndex: number;
  currentFrame: Frame<TState> | null;
  prevFrame: Frame<TState> | null;
  isPlaying: boolean;
  speed: number;
  reducedMotion: boolean;
  truncated: boolean;
  totalSteps: number;
  visibleSteps: number;
  next: () => void;
  prev: () => void;
  play: () => void;
  pause: () => void;
  togglePlay: () => void;
  reset: () => void;
  jump: (index: number) => void;
  setSpeed: (speed: number) => void;
  setReducedMotion: (value: boolean) => void;
}

function normalizeInput<TState>(
  input: Frame<TState>[] | FrameResult<TState>,
  cap: number
): {
  frames: Frame<TState>[];
  truncated: boolean;
  totalSteps: number;
} {
  if (Array.isArray(input)) {
    const truncated = input.length > cap;
    return {
      frames: truncated ? input.slice(0, cap) : input,
      truncated,
      totalSteps: input.length,
    };
  }
  const truncated = input.truncated || input.frames.length > cap;
  return {
    frames: input.frames.length > cap ? input.frames.slice(0, cap) : input.frames,
    truncated,
    totalSteps: input.totalSteps,
  };
}

function getSystemReducedMotion(): boolean {
  if (typeof window === "undefined" || typeof window.matchMedia !== "function") {
    return false;
  }
  return window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}

export function usePlayer<TState = Record<string, unknown>>(
  input: Frame<TState>[] | FrameResult<TState>,
  options: UsePlayerOptions = {}
): PlayerState<TState> {
  const cap = options.maxFrames ?? MAX_FRAMES;
  const { frames, truncated, totalSteps } = useMemo(() => normalizeInput(input, cap), [input, cap]);

  const [currentIndex, setCurrentIndex] = useState(0);
  const [isPlaying, setIsPlaying] = useState(false);
  const [speed, setSpeedState] = useState(options.initialSpeed ?? 1);
  const [manualReducedMotion, setManualReducedMotion] = useState<boolean | null>(null);
  const [systemReducedMotion, setSystemReducedMotion] = useState<boolean>(getSystemReducedMotion);

  const onCompleteRef = useRef(options.onComplete);
  onCompleteRef.current = options.onComplete;

  useEffect(() => {
    setCurrentIndex(0);
    setIsPlaying(false);
  }, [frames]);

  useEffect(() => {
    if (typeof window === "undefined" || typeof window.matchMedia !== "function") {
      return;
    }
    const mq = window.matchMedia("(prefers-reduced-motion: reduce)");
    setSystemReducedMotion(mq.matches);
    const handler = (event: MediaQueryListEvent) => setSystemReducedMotion(event.matches);
    if (typeof mq.addEventListener === "function") {
      mq.addEventListener("change", handler);
      return () => mq.removeEventListener("change", handler);
    }
    return undefined;
  }, []);

  const reducedMotion = manualReducedMotion ?? systemReducedMotion;
  const maxIndex = Math.max(0, frames.length - 1);

  const jump = useCallback(
    (index: number) => {
      if (frames.length === 0) {
        setCurrentIndex(0);
        return;
      }
      const clamped = Math.max(0, Math.min(maxIndex, Math.trunc(index)));
      setCurrentIndex(clamped);
    },
    [frames.length, maxIndex]
  );

  const next = useCallback(() => {
    setCurrentIndex((prevIdx) => {
      if (prevIdx >= maxIndex) {
        setIsPlaying(false);
        return prevIdx;
      }
      const nextIdx = prevIdx + 1;
      if (nextIdx >= maxIndex) {
        setIsPlaying(false);
        onCompleteRef.current?.();
      }
      return nextIdx;
    });
  }, [maxIndex]);

  const prev = useCallback(() => {
    setIsPlaying(false);
    setCurrentIndex((prevIdx) => Math.max(0, prevIdx - 1));
  }, []);

  const play = useCallback(() => {
    if (frames.length <= 1) return;
    setCurrentIndex((prevIdx) => (prevIdx >= maxIndex ? 0 : prevIdx));
    setIsPlaying(true);
  }, [frames.length, maxIndex]);

  const pause = useCallback(() => {
    setIsPlaying(false);
  }, []);

  const togglePlay = useCallback(() => {
    if (isPlaying) {
      pause();
    } else {
      play();
    }
  }, [isPlaying, pause, play]);

  const reset = useCallback(() => {
    setIsPlaying(false);
    setCurrentIndex(0);
  }, []);

  const setSpeed = useCallback((nextSpeed: number) => {
    const clamped = Math.max(0.25, Math.min(4, nextSpeed));
    setSpeedState(clamped);
  }, []);

  const setReducedMotion = useCallback((value: boolean) => {
    setManualReducedMotion(value);
  }, []);

  useEffect(() => {
    if (!isPlaying || frames.length <= 1) {
      return;
    }
    if (currentIndex >= maxIndex) {
      setIsPlaying(false);
      onCompleteRef.current?.();
      return;
    }

    const intervalMs = DEFAULT_STEP_INTERVAL_MS / speed;
    let rafId = 0;
    let lastTick = performance.now();

    const tick = (now: number) => {
      if (now - lastTick >= intervalMs) {
        lastTick = now;
        setCurrentIndex((prevIdx) => Math.min(maxIndex, prevIdx + 1));
      }
      rafId = requestAnimationFrame(tick);
    };

    rafId = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(rafId);
  }, [isPlaying, speed, frames.length, maxIndex, currentIndex]);

  return {
    frames,
    currentIndex,
    currentFrame: frames[currentIndex] ?? null,
    prevFrame: currentIndex > 0 ? (frames[currentIndex - 1] ?? null) : null,
    isPlaying,
    speed,
    reducedMotion,
    truncated,
    totalSteps,
    visibleSteps: frames.length,
    next,
    prev,
    play,
    pause,
    togglePlay,
    reset,
    jump,
    setSpeed,
    setReducedMotion,
  };
}
