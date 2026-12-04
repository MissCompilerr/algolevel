import * as d3 from "d3";
import type { Frame, VizOptions, VizRenderer } from "../contract";
import type { BinarySearchState } from "../generators/binarySearchGenerator";
import { ensureSvgAccessibility, getTransitionDuration, getVizPalette } from "./theme";

interface CellDatum {
  idx: number;
  value: number;
  status: "active" | "compare" | "found" | "discarded";
}

interface PointerDatum {
  name: string;
  idx: number;
  color: string;
  row: number;
}

export class ArrayRenderer implements VizRenderer<BinarySearchState> {
  private root: d3.Selection<SVGGElement, number, SVGSVGElement, unknown> | null = null;

  render(
    container: SVGSVGElement,
    frame: Frame<BinarySearchState>,
    _prevFrame: Frame<BinarySearchState> | null,
    options: VizOptions
  ): void {
    const svg = d3.select<SVGSVGElement, unknown>(container);
    const width = Math.max(320, options.width);
    const height = Math.max(220, options.height);
    const palette = getVizPalette(options.theme);
    const duration = getTransitionDuration(options);

    svg.attr("viewBox", `0 0 ${width} ${height}`).attr("preserveAspectRatio", "xMidYMid meet");
    ensureSvgAccessibility(
      svg,
      options.title ?? "Binary Search Array Visualization",
      options.description ?? frame.narration
    );

    let root = this.root;
    if (!root || root.node()?.ownerSVGElement !== container) {
      root = svg
        .selectAll<SVGGElement, number>("g.viz-array-root")
        .data([1])
        .join("g")
        .attr("class", "viz-array-root");
      root.append("g").attr("class", "array-cells");
      root.append("g").attr("class", "array-pointers");
      root.append("g").attr("class", "array-legend");
      this.root = root;
    }

    const { nums, lo, hi, mid, result } = frame.state;
    const discarded = frame.highlights.discardedRanges ?? [];

    const isDiscarded = (idx: number) =>
      discarded.some(([start, end]) => idx >= start && idx <= end);

    const cells: CellDatum[] = nums.map((value, idx) => {
      let status: CellDatum["status"] = "active";
      if (result === idx && frame.event === "found") {
        status = "found";
      } else if (mid === idx) {
        status = "compare";
      } else if (isDiscarded(idx) || idx < lo || idx > hi) {
        status = "discarded";
      }
      return { idx, value, status };
    });

    const padX = 24;
    const count = Math.max(1, nums.length);
    const gap = Math.max(4, Math.min(10, Math.floor((width - padX * 2) / (count * 6))));
    const cellW = Math.max(
      22,
      Math.min(64, Math.floor((width - padX * 2 - gap * (count - 1)) / count))
    );
    const cellH = Math.min(56, Math.max(36, Math.floor(height * 0.24)));
    const totalW = count * cellW + (count - 1) * gap;
    const startX = Math.max(padX, (width - totalW) / 2);
    const baseY = Math.max(78, Math.floor(height * 0.44));

    const fillFor = (status: CellDatum["status"]) => {
      if (status === "found") return palette.found;
      if (status === "compare") return palette.compare;
      if (status === "discarded") return palette.surface;
      return palette.cellFill;
    };

    const strokeFor = (status: CellDatum["status"]) => {
      if (status === "found") return palette.found;
      if (status === "compare") return palette.compare;
      if (status === "discarded") return palette.discarded;
      return palette.active;
    };

    const cellsGroup = root.select<SVGGElement>("g.array-cells");
    const cellJoin = cellsGroup
      .selectAll<SVGGElement, CellDatum>("g.array-cell")
      .data(cells, (d) => String(d.idx))
      .join(
        (enter) => {
          const g = enter.append("g").attr("class", "array-cell");
          g.append("rect").attr("rx", palette.radius).attr("ry", palette.radius);
          g.append("text").attr("class", "cell-value").attr("text-anchor", "middle");
          g.append("text").attr("class", "cell-index").attr("text-anchor", "middle");
          g.append("text").attr("class", "cell-tag").attr("text-anchor", "middle");
          return g;
        },
        (update) => update,
        (exit) => exit.remove()
      );

    const cellPos = (d: CellDatum) => `translate(${startX + d.idx * (cellW + gap)}, ${baseY})`;
    if (duration > 0) {
      cellJoin.transition().duration(duration).attr("transform", cellPos);
    } else {
      cellJoin.attr("transform", cellPos);
    }

    const rectSel = cellJoin.select<SVGRectElement>("rect");
    if (duration > 0) {
      rectSel
        .transition()
        .duration(duration)
        .attr("width", cellW)
        .attr("height", cellH)
        .attr("fill", (d) => fillFor(d.status))
        .attr("fill-opacity", (d) => (d.status === "found" || d.status === "compare" ? 0.25 : 1))
        .attr("stroke", (d) => strokeFor(d.status))
        .attr("stroke-width", (d) => (d.status === "found" || d.status === "compare" ? 2.5 : 1.5))
        .attr("stroke-dasharray", (d) => (d.status === "discarded" ? "4 3" : "none"));
    } else {
      rectSel
        .attr("width", cellW)
        .attr("height", cellH)
        .attr("fill", (d) => fillFor(d.status))
        .attr("fill-opacity", (d) => (d.status === "found" || d.status === "compare" ? 0.25 : 1))
        .attr("stroke", (d) => strokeFor(d.status))
        .attr("stroke-width", (d) => (d.status === "found" || d.status === "compare" ? 2.5 : 1.5))
        .attr("stroke-dasharray", (d) => (d.status === "discarded" ? "4 3" : "none"));
    }

    cellJoin
      .select<SVGTextElement>("text.cell-value")
      .attr("x", cellW / 2)
      .attr("y", cellH / 2 + 5)
      .attr("font-family", palette.fontMono)
      .attr("font-size", cellW < 32 ? 11 : 14)
      .attr("font-weight", 700)
      .attr("fill", (d) => (d.status === "discarded" ? palette.mutedText : palette.text))
      .text((d) => String(d.value));

    cellJoin
      .select<SVGTextElement>("text.cell-index")
      .attr("x", cellW / 2)
      .attr("y", cellH + 16)
      .attr("font-family", palette.fontMono)
      .attr("font-size", 10)
      .attr("fill", palette.mutedText)
      .text((d) => String(d.idx));

    cellJoin
      .select<SVGTextElement>("text.cell-tag")
      .attr("x", cellW / 2)
      .attr("y", cellH + 29)
      .attr("font-family", palette.fontSans)
      .attr("font-size", 9)
      .attr("fill", (d) => strokeFor(d.status))
      .text((d) => (d.status === "found" ? "HIT" : d.status === "compare" ? "MID" : ""));

    const pointerMap = new Map<number, number>();
    const rawPointers: Array<{ name: string; idx: number; color: string }> = [];
    if (nums.length > 0) {
      rawPointers.push({
        name: "lo",
        idx: Math.max(0, Math.min(nums.length - 1, lo)),
        color: palette.active,
      });
      if (mid !== null && mid >= 0 && mid < nums.length) {
        rawPointers.push({ name: "mid", idx: mid, color: palette.compare });
      }
      rawPointers.push({
        name: "hi",
        idx: Math.max(0, Math.min(nums.length - 1, hi)),
        color: palette.found,
      });
    }

    const pointers: PointerDatum[] = rawPointers.map((p) => {
      const row = pointerMap.get(p.idx) ?? 0;
      pointerMap.set(p.idx, row + 1);
      return { ...p, row };
    });

    const ptrGroup = root.select<SVGGElement>("g.array-pointers");
    const ptrJoin = ptrGroup
      .selectAll<SVGGElement, PointerDatum>("g.array-pointer")
      .data(pointers, (d) => d.name)
      .join(
        (enter) => {
          const g = enter.append("g").attr("class", "array-pointer");
          g.append("rect").attr("rx", 4).attr("ry", 4);
          g.append("text").attr("text-anchor", "middle");
          return g;
        },
        (update) => update,
        (exit) => exit.remove()
      );

    const ptrPos = (d: PointerDatum) => {
      const px = startX + d.idx * (cellW + gap) + cellW / 2;
      const py = baseY - 26 - d.row * 22;
      return `translate(${px}, ${py})`;
    };
    if (duration > 0) {
      ptrJoin.transition().duration(duration).attr("transform", ptrPos);
    } else {
      ptrJoin.attr("transform", ptrPos);
    }

    ptrJoin
      .select<SVGRectElement>("rect")
      .attr("x", -16)
      .attr("y", -14)
      .attr("width", 32)
      .attr("height", 18)
      .attr("fill", (d) => d.color);

    ptrJoin
      .select<SVGTextElement>("text")
      .attr("y", -1)
      .attr("font-family", palette.fontMono)
      .attr("font-size", 10)
      .attr("font-weight", 700)
      .attr("fill", palette.surface)
      .text((d) => d.name);

    const legendItems = options.legend ?? [
      { key: "active", label: "Active", color: palette.active },
      { key: "mid", label: "Mid Probe", color: palette.compare },
      { key: "found", label: "Found", color: palette.found },
      { key: "discarded", label: "Eliminated", color: palette.discarded },
    ];

    const legendGroup = root
      .select<SVGGElement>("g.array-legend")
      .attr("transform", `translate(20, ${height - 24})`);

    const legendJoin = legendGroup
      .selectAll<SVGGElement, { key: string; label: string; color: string }>("g.legend-item")
      .data(legendItems, (d) => d.key)
      .join((enter) => {
        const g = enter.append("g").attr("class", "legend-item");
        g.append("rect").attr("width", 10).attr("height", 10).attr("rx", 2);
        g.append("text").attr("x", 15).attr("y", 9);
        return g;
      });

    legendJoin.attr("transform", (_d, i) => `translate(${i * 115}, 0)`);
    legendJoin.select("rect").attr("fill", (d) => d.color);
    legendJoin
      .select("text")
      .attr("font-family", palette.fontSans)
      .attr("font-size", 10)
      .attr("fill", palette.mutedText)
      .text((d) => d.label);
  }

  destroy(): void {
    this.root?.remove();
    this.root = null;
  }
}
