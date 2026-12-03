import * as d3 from "d3";
import type { VizOptions, VizThemeMode } from "../contract";

export interface VizPalette {
  surface: string;
  cellFill: string;
  cellStroke: string;
  text: string;
  mutedText: string;
  active: string;
  compare: string;
  found: string;
  discarded: string;
  queued: string;
  edgeDefault: string;
  fontMono: string;
  fontSans: string;
  radius: number;
}

const PALETTES: Record<VizThemeMode, VizPalette> = {
  dark: {
    surface: "#090d16",
    cellFill: "#111827",
    cellStroke: "#334155",
    text: "#f8fafc",
    mutedText: "#94a3b8",
    active: "#38bdf8",
    compare: "#f59e0b",
    found: "#10b981",
    discarded: "#475569",
    queued: "#a855f7",
    edgeDefault: "#475569",
    fontMono: "ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace",
    fontSans: "system-ui, -apple-system, Segoe UI, Roboto, sans-serif",
    radius: 8,
  },
  light: {
    surface: "#f8fafc",
    cellFill: "#ffffff",
    cellStroke: "#cbd5e1",
    text: "#0f172a",
    mutedText: "#475569",
    active: "#0284c7",
    compare: "#d97706",
    found: "#059669",
    discarded: "#94a3b8",
    queued: "#7c3aed",
    edgeDefault: "#94a3b8",
    fontMono: "ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace",
    fontSans: "system-ui, -apple-system, Segoe UI, Roboto, sans-serif",
    radius: 8,
  },
  "high-contrast": {
    surface: "#000000",
    cellFill: "#000000",
    cellStroke: "#ffffff",
    text: "#ffffff",
    mutedText: "#e2e8f0",
    active: "#00e5ff",
    compare: "#ffea00",
    found: "#00ff66",
    discarded: "#737373",
    queued: "#ff66ff",
    edgeDefault: "#ffffff",
    fontMono: "ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace",
    fontSans: "system-ui, -apple-system, Segoe UI, Roboto, sans-serif",
    radius: 4,
  },
};

export function getVizPalette(theme: VizThemeMode): VizPalette {
  return PALETTES[theme] ?? PALETTES.dark;
}

export function getTransitionDuration(options: VizOptions): number {
  if (options.reducedMotion) return 0;
  return options.transitionMs ?? 240;
}

export function ensureSvgAccessibility(
  svg: d3.Selection<SVGSVGElement, unknown, null, undefined>,
  title: string,
  description: string
): void {
  svg
    .selectAll<SVGTitleElement, string>("title.viz-title")
    .data([title])
    .join("title")
    .attr("class", "viz-title")
    .text((d) => d);

  svg
    .selectAll<SVGDescElement, string>("desc.viz-desc")
    .data([description])
    .join("desc")
    .attr("class", "viz-desc")
    .text((d) => d);
}
