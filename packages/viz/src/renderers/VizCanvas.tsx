import React, { useEffect, useRef, useState } from "react";
import type { Frame, LegendItem, VizRenderer, VizThemeMode } from "../contract";

export interface ZoomableVizRenderer<TState> extends VizRenderer<TState> {
  zoomIn?: () => void;
  zoomOut?: () => void;
  resetZoom?: () => void;
}

export interface VizCanvasProps<TState = Record<string, unknown>> {
  renderer: ZoomableVizRenderer<TState>;
  frame: Frame<TState> | null;
  prevFrame: Frame<TState> | null;
  theme?: VizThemeMode;
  reducedMotion?: boolean;
  legend?: LegendItem[];
  title?: string;
  description?: string;
  showZoomControls?: boolean;
  className?: string;
}

export function VizCanvas<TState = Record<string, unknown>>({
  renderer,
  frame,
  prevFrame,
  theme = "dark",
  reducedMotion = false,
  legend,
  title,
  description,
  showZoomControls = false,
  className = "",
}: VizCanvasProps<TState>) {
  const wrapperRef = useRef<HTMLDivElement | null>(null);
  const svgRef = useRef<SVGSVGElement | null>(null);
  const [size, setSize] = useState({ width: 640, height: 340 });

  useEffect(() => {
    const el = wrapperRef.current;
    if (!el || typeof ResizeObserver === "undefined") return;

    const updateSize = () => {
      const rect = el.getBoundingClientRect();
      if (rect.width > 0) {
        setSize({
          width: Math.max(320, Math.floor(rect.width)),
          height: Math.max(260, Math.min(440, Math.floor(rect.width * 0.56))),
        });
      }
    };

    updateSize();
    const observer = new ResizeObserver(() => updateSize());
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    const svg = svgRef.current;
    if (!svg || !frame) return;
    renderer.render(svg, frame, prevFrame, {
      width: size.width,
      height: size.height,
      theme,
      reducedMotion,
      legend,
      title,
      description,
    });
  }, [
    renderer,
    frame,
    prevFrame,
    size.width,
    size.height,
    theme,
    reducedMotion,
    legend,
    title,
    description,
  ]);

  useEffect(() => {
    return () => {
      renderer.destroy();
    };
  }, [renderer]);

  return (
    <div
      ref={wrapperRef}
      className={`relative w-full rounded-xl border border-border bg-card/60 overflow-hidden ${className}`}
    >
      {showZoomControls && (
        <div className="absolute top-3 right-3 z-10 flex items-center gap-1">
          <button
            type="button"
            onClick={() => renderer.zoomIn?.()}
            aria-label="Zoom in"
            className="px-2 py-1 rounded border border-border bg-secondary/90 text-xs font-mono hover:bg-secondary"
          >
            +
          </button>
          <button
            type="button"
            onClick={() => renderer.zoomOut?.()}
            aria-label="Zoom out"
            className="px-2 py-1 rounded border border-border bg-secondary/90 text-xs font-mono hover:bg-secondary"
          >
            -
          </button>
          <button
            type="button"
            onClick={() => renderer.resetZoom?.()}
            aria-label="Reset zoom"
            className="px-2 py-1 rounded border border-border bg-secondary/90 text-xs font-mono hover:bg-secondary"
          >
            1:1
          </button>
        </div>
      )}
      <svg
        ref={svgRef}
        role="img"
        aria-label={title ?? "Algorithm visualization"}
        className="w-full h-auto block select-none"
      />
    </div>
  );
}
