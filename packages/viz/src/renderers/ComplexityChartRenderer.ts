import * as d3 from "d3";

export type ComplexityReferenceClass = "O(log n)" | "O(n)" | "O(n log n)" | "O(n^2)";

export interface ComplexityBenchmarkPoint {
  n: number;
  ops: number;
  elapsedMs: number;
}

const REFERENCE_SERIES: {
  label: ComplexityReferenceClass;
  color: string;
  fn: (n: number) => number;
}[] = [
  { label: "O(log n)", color: "#38bdf8", fn: (n) => Math.max(1, Math.log2(n)) },
  { label: "O(n)", color: "#10b981", fn: (n) => n },
  { label: "O(n log n)", color: "#a855f7", fn: (n) => n * Math.max(1, Math.log2(n)) },
  { label: "O(n^2)", color: "#f43f5e", fn: (n) => n * n },
];

export function renderComplexityChart(
  svgEl: SVGSVGElement,
  points: ComplexityBenchmarkPoint[],
  onHoverPoint?: (point: ComplexityBenchmarkPoint | null) => void
): void {
  const width = 560;
  const height = 270;
  const margin = { top: 20, right: 96, bottom: 40, left: 60 };
  const innerW = width - margin.left - margin.right;
  const innerH = height - margin.top - margin.bottom;

  const svg = d3.select<SVGSVGElement, unknown>(svgEl);
  svg.attr("viewBox", `0 0 ${width} ${height}`);

  const root = svg
    .selectAll<SVGGElement, number>("g.complexity-root")
    .data([1])
    .join("g")
    .attr("class", "complexity-root")
    .attr("transform", `translate(${margin.left}, ${margin.top})`);

  const x = d3.scaleLog().domain([10, 10000]).range([0, innerW]);
  const maxY = Math.max(
    100,
    ...points.map((p) => p.ops),
    ...REFERENCE_SERIES.map((s) => s.fn(10000))
  );
  const y = d3.scaleLog().domain([1, maxY]).range([innerH, 0]).nice();

  root
    .selectAll<SVGGElement, number>("g.x-axis")
    .data([1])
    .join("g")
    .attr("class", "x-axis")
    .attr("transform", `translate(0, ${innerH})`)
    .call(d3.axisBottom(x).tickValues([10, 100, 1000, 10000]).tickFormat(d3.format("~s")))
    .selectAll("text")
    .attr("fill", "#94a3b8");

  root
    .selectAll<SVGGElement, number>("g.y-axis")
    .data([1])
    .join("g")
    .attr("class", "y-axis")
    .call(d3.axisLeft(y).ticks(4, "~s"))
    .selectAll("text")
    .attr("fill", "#94a3b8");

  const lineGen = d3
    .line<{ n: number; val: number }>()
    .x((d) => x(d.n))
    .y((d) => y(Math.max(1, d.val)));

  root
    .selectAll<SVGPathElement, (typeof REFERENCE_SERIES)[number]>("path.ref-line")
    .data(REFERENCE_SERIES, (d) => d.label)
    .join("path")
    .attr("class", "ref-line")
    .attr("fill", "none")
    .attr("stroke", (d) => d.color)
    .attr("stroke-width", 1.5)
    .attr("stroke-dasharray", "4 4")
    .attr("opacity", 0.55)
    .attr("d", (series) => lineGen(points.map((p) => ({ n: p.n, val: series.fn(p.n) }))) ?? "");

  root
    .selectAll<SVGTextElement, (typeof REFERENCE_SERIES)[number]>("text.ref-label")
    .data(REFERENCE_SERIES, (d) => d.label)
    .join("text")
    .attr("class", "ref-label")
    .attr("x", innerW + 6)
    .attr("y", (d) => y(Math.max(1, d.fn(10000))) + 3)
    .attr("font-size", 10)
    .attr("font-family", "monospace")
    .attr("fill", (d) => d.color)
    .text((d) => d.label);

  root
    .selectAll<SVGPathElement, ComplexityBenchmarkPoint[]>("path.measured-line")
    .data([points])
    .join("path")
    .attr("class", "measured-line")
    .attr("fill", "none")
    .attr("stroke", "#f59e0b")
    .attr("stroke-width", 2.5)
    .attr("d", (pts) => lineGen(pts.map((p) => ({ n: p.n, val: p.ops }))) ?? "");

  root
    .selectAll<SVGCircleElement, ComplexityBenchmarkPoint>("circle.measured-dot")
    .data(points, (d) => String(d.n))
    .join("circle")
    .attr("class", "measured-dot")
    .attr("r", 4.5)
    .attr("cx", (d) => x(d.n))
    .attr("cy", (d) => y(Math.max(1, d.ops)))
    .attr("fill", "#f59e0b")
    .style("cursor", "pointer")
    .on("mouseenter", (_e, d) => onHoverPoint?.(d))
    .on("mouseleave", () => onHoverPoint?.(null));
}
