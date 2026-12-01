"use client";

import React, { useEffect, useRef } from "react";
import * as d3 from "d3";

export interface VizPlaceholderProps {
  /** Array values to render as D3 SVG cells. */
  values?: number[];
  /** Optional index to highlight. */
  activeIndex?: number;
}

/**
 * Placeholder D3.js visualization component for `@algolevel/viz`.
 * Establishes the React ref / D3 DOM isolation boundary ahead of Phase 4.
 */
export const VizPlaceholder: React.FC<VizPlaceholderProps> = ({
  values = [1, 3, 5, 7, 9],
  activeIndex = 2,
}) => {
  const svgRef = useRef<SVGSVGElement | null>(null);

  useEffect(() => {
    if (!svgRef.current) return;

    const cellSize = 40;
    const gap = 8;
    const width = Math.max(values.length * (cellSize + gap) + 16, 200);
    const height = 64;

    const svg = d3.select(svgRef.current).attr("viewBox", `0 0 ${width} ${height}`);
    const layer = svg.select<SVGGElement>("g.viz-layer");

    const cells = layer.selectAll<SVGGElement, number>("g.cell").data(values, (_, i) => i);

    const enter = cells
      .enter()
      .append("g")
      .attr("class", "cell")
      .attr("transform", (_, i) => `translate(${8 + i * (cellSize + gap)}, 12)`);

    enter
      .append("rect")
      .attr("width", cellSize)
      .attr("height", cellSize)
      .attr("rx", 6)
      .attr("stroke-width", 1.5);

    enter
      .append("text")
      .attr("x", cellSize / 2)
      .attr("y", cellSize / 2 + 5)
      .attr("text-anchor", "middle")
      .attr("font-family", "monospace")
      .attr("font-size", "13px")
      .attr("fill", "#f8fafc");

    const merged = enter.merge(cells);
    merged.attr("transform", (_, i) => `translate(${8 + i * (cellSize + gap)}, 12)`);

    merged
      .select("rect")
      .attr("fill", (_, i) => (i === activeIndex ? "#0c4a6e" : "#18181b"))
      .attr("stroke", (_, i) => (i === activeIndex ? "#38bdf8" : "#27272a"));

    merged.select("text").text((d) => String(d));

    cells.exit().remove();
  }, [values, activeIndex]);

  return (
    <svg
      ref={svgRef}
      role="img"
      aria-label="AlgoLevel D3 visualization placeholder"
      className="w-full h-16 block"
    >
      <g className="viz-layer" />
    </svg>
  );
};
