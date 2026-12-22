"use client";

import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  ArrayRenderer,
  GraphRenderer,
  PlayerControls,
  RecursionTreeRenderer,
  VizCanvas,
  generateBfsFrames,
  generateBinarySearchFrames,
  generateMergeSortFrames,
  usePlayer,
  type BinarySearchInput,
  type BfsInput,
  type FrameResult,
  type LegendItem,
  type MergeSortInput,
  type VizThemeMode,
} from "@algolevel/viz";
import type { AlgorithmDetailView, SupportedLanguage } from "@/features/content";
import { InputPanel } from "./InputPanel";
import { CodePanel } from "./CodePanel";
import { StateInspector } from "./StateInspector";
import { ComplexityChart } from "../complexity/ComplexityChart";
import { trackVizEvent } from "../utils/analytics";
import { decodeVizInput, encodeVizInput, type RendererType } from "../utils/inputValidation";

export interface VisualizerProps {
  algorithm: AlgorithmDetailView;
  rendererType: RendererType;
  defaultInput: BinarySearchInput | BfsInput | MergeSortInput;
  legend?: LegendItem[];
  onVisualizeComplete?: () => void;
  showComplexityChart?: boolean;
}

export function Visualizer({
  algorithm,
  rendererType,
  defaultInput,
  legend,
  onVisualizeComplete,
  showComplexityChart = true,
}: VisualizerProps) {
  const [selectedLang, setSelectedLang] = useState<SupportedLanguage>("python");
  const [theme, setTheme] = useState<VizThemeMode>("dark");
  const [activeInput, setActiveInput] = useState<BinarySearchInput | BfsInput | MergeSortInput>(
    () => {
      if (typeof window !== "undefined") {
        const param = new URLSearchParams(window.location.search).get("input");
        const decoded = decodeVizInput<BinarySearchInput | BfsInput | MergeSortInput>(param);
        if (decoded) return decoded;
      }
      return defaultInput;
    }
  );
  const [shareNotice, setShareNotice] = useState(false);

  const openedTracked = useRef(false);
  useEffect(() => {
    if (!openedTracked.current) {
      openedTracked.current = true;
      trackVizEvent("viz_opened", { slug: algorithm.slug, rendererType });
    }
  }, [algorithm.slug, rendererType]);

  const frameResult = useMemo<FrameResult<Record<string, unknown>>>(() => {
    const lineMap = algorithm.code[selectedLang]?.line_map;
    if (rendererType === "array") {
      return generateBinarySearchFrames(activeInput as BinarySearchInput, {
        lineMap,
      }) as unknown as FrameResult<Record<string, unknown>>;
    }
    if (rendererType === "graph") {
      return generateBfsFrames(activeInput as BfsInput, {
        lineMap,
      }) as unknown as FrameResult<Record<string, unknown>>;
    }
    return generateMergeSortFrames(activeInput as MergeSortInput, {
      lineMap,
    }) as unknown as FrameResult<Record<string, unknown>>;
  }, [rendererType, activeInput, algorithm.code, selectedLang]);

  const player = usePlayer(frameResult, {
    onComplete: () => {
      trackVizEvent("viz_completed", { slug: algorithm.slug });
      onVisualizeComplete?.();
    },
  });

  useEffect(() => {
    if (player.isPlaying) {
      trackVizEvent("viz_played", { slug: algorithm.slug });
    }
  }, [player.isPlaying, algorithm.slug]);

  const arrayRenderer = useMemo(() => new ArrayRenderer(), []);
  const graphRenderer = useMemo(() => new GraphRenderer(), []);
  const treeRenderer = useMemo(() => new RecursionTreeRenderer(), []);

  const handleApplyInput = (next: BinarySearchInput | BfsInput | MergeSortInput) => {
    setActiveInput(next);
    trackVizEvent("input_customized", { slug: algorithm.slug });
    if (typeof window !== "undefined") {
      const url = new URL(window.location.href);
      url.searchParams.set("input", encodeVizInput(next));
      window.history.replaceState({}, "", url.toString());
    }
  };

  const handleCopyShareLink = () => {
    if (typeof window === "undefined") return;
    const url = new URL(window.location.href);
    url.searchParams.set("input", encodeVizInput(activeInput));
    void navigator.clipboard?.writeText(url.toString()).catch(() => undefined);
    setShareNotice(true);
    setTimeout(() => setShareNotice(false), 2000);
  };

  return (
    <section className="space-y-6" aria-label={`${algorithm.title} Interactive Visualizer`}>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-lg font-semibold">Interactive Visualization</h2>
        <div className="flex items-center gap-2">
          {shareNotice && (
            <span className="text-xs text-emerald-400 font-mono">Share URL copied</span>
          )}
          <label className="flex items-center gap-1.5 text-xs text-foreground/70">
            <span>Theme</span>
            <select
              value={theme}
              onChange={(e) => setTheme(e.target.value as VizThemeMode)}
              aria-label="Visualization theme"
              className="rounded-lg border border-border bg-secondary px-2 py-1 text-xs"
            >
              <option value="dark">Dark</option>
              <option value="light">Light</option>
              <option value="high-contrast">High Contrast</option>
            </select>
          </label>
        </div>
      </div>

      {/* Desktop 70/30 split layout (8/4), mobile stacked */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
        <div className="lg:col-span-8 space-y-4 min-w-0">
          <InputPanel
            rendererType={rendererType}
            currentInput={activeInput}
            onApply={handleApplyInput}
            onCopyShareLink={handleCopyShareLink}
          />

          {rendererType === "array" && (
            <VizCanvas
              renderer={arrayRenderer as never}
              frame={player.currentFrame as never}
              prevFrame={player.prevFrame as never}
              theme={theme}
              reducedMotion={player.reducedMotion}
              legend={legend}
              title={`${algorithm.title} Array Visualization`}
            />
          )}
          {rendererType === "graph" && (
            <VizCanvas
              renderer={graphRenderer as never}
              frame={player.currentFrame as never}
              prevFrame={player.prevFrame as never}
              theme={theme}
              reducedMotion={player.reducedMotion}
              showZoomControls={true}
              title={`${algorithm.title} Graph Visualization`}
            />
          )}
          {rendererType === "recursion-tree" && (
            <VizCanvas
              renderer={treeRenderer as never}
              frame={player.currentFrame as never}
              prevFrame={player.prevFrame as never}
              theme={theme}
              reducedMotion={player.reducedMotion}
              showZoomControls={true}
              title={`${algorithm.title} Recursion Tree Visualization`}
            />
          )}

          <PlayerControls
            player={player}
            onScrub={(idx) => trackVizEvent("step_scrubbed", { slug: algorithm.slug, step: idx })}
          />
        </div>

        <div className="lg:col-span-4 space-y-4 min-w-0">
          <StateInspector frame={player.currentFrame} />
          <CodePanel
            code={algorithm.code}
            selectedLang={selectedLang}
            onSelectLang={setSelectedLang}
            activeEvent={player.currentFrame?.event}
            activeCodeLine={player.currentFrame?.codeLine}
          />
        </div>
      </div>

      {showComplexityChart && <ComplexityChart slug={algorithm.slug} />}
    </section>
  );
}
