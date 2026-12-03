import * as d3 from "d3";
import type { Frame, VizOptions, VizRenderer } from "../contract";
import type { MergeSortState, RecursionTreeNode } from "../generators/mergeSortGenerator";
import { ensureSvgAccessibility, getTransitionDuration, getVizPalette } from "./theme";

export class RecursionTreeRenderer implements VizRenderer<MergeSortState> {
  private root: d3.Selection<SVGGElement, number, SVGSVGElement, unknown> | null = null;
  private viewport: d3.Selection<SVGGElement, unknown, SVGSVGElement, unknown> | null = null;
  private costHud: d3.Selection<SVGGElement, unknown, SVGSVGElement, unknown> | null = null;
  private zoomBehavior: d3.ZoomBehavior<SVGSVGElement, unknown> | null = null;
  private svgEl: SVGSVGElement | null = null;

  zoomIn(): void {
    if (this.svgEl && this.zoomBehavior) {
      d3.select(this.svgEl).transition().duration(150).call(this.zoomBehavior.scaleBy, 1.25);
    }
  }

  zoomOut(): void {
    if (this.svgEl && this.zoomBehavior) {
      d3.select(this.svgEl).transition().duration(150).call(this.zoomBehavior.scaleBy, 0.8);
    }
  }

  resetZoom(): void {
    if (this.svgEl && this.zoomBehavior) {
      d3.select(this.svgEl)
        .transition()
        .duration(150)
        .call(this.zoomBehavior.transform, d3.zoomIdentity);
    }
  }

  render(
    container: SVGSVGElement,
    frame: Frame<MergeSortState>,
    _prevFrame: Frame<MergeSortState> | null,
    options: VizOptions
  ): void {
    this.svgEl = container;
    const svg = d3.select<SVGSVGElement, unknown>(container);
    const width = Math.max(320, options.width);
    const height = Math.max(280, options.height);
    const palette = getVizPalette(options.theme);
    const duration = getTransitionDuration(options);

    svg.attr("viewBox", `0 0 ${width} ${height}`).attr("preserveAspectRatio", "xMidYMid meet");
    ensureSvgAccessibility(
      svg,
      options.title ?? "Merge Sort Recursion Tree Visualization",
      options.description ?? frame.narration
    );

    let root = this.root;
    if (!root || root.node()?.ownerSVGElement !== container) {
      root = svg
        .selectAll<SVGGElement, number>("g.viz-tree-root")
        .data([1])
        .join("g")
        .attr("class", "viz-tree-root");
      const vp = root.append("g").attr("class", "tree-viewport");
      vp.append("g").attr("class", "tree-links");
      vp.append("g").attr("class", "tree-nodes");
      this.viewport = vp as unknown as d3.Selection<SVGGElement, unknown, SVGSVGElement, unknown>;
      this.costHud = root.append("g").attr("class", "tree-cost-hud") as unknown as d3.Selection<
        SVGGElement,
        unknown,
        SVGSVGElement,
        unknown
      >;
      this.root = root;

      this.zoomBehavior = d3
        .zoom<SVGSVGElement, unknown>()
        .scaleExtent([0.4, 2.5])
        .on("zoom", (event) => {
          this.viewport?.attr("transform", event.transform.toString());
        });
      svg.call(this.zoomBehavior);
    }

    const viewport = this.viewport!;
    const costHud = this.costHud!;

    const { treeNodes, activeNodeId } = frame.state;
    if (treeNodes.length === 0) return;

    const stratify = d3
      .stratify<RecursionTreeNode>()
      .id((d) => d.id)
      .parentId((d) => d.parentId);

    const hierarchy = stratify(treeNodes);
    const innerW = Math.max(240, width - 80);
    const innerH = Math.max(180, height - 100);
    const treeLayout = d3.tree<RecursionTreeNode>().size([innerW, innerH]);
    const layoutRoot = treeLayout(hierarchy);

    const offsetX = 40;
    const offsetY = 36;

    const links = layoutRoot.links();
    const linkJoin = viewport
      .select<SVGGElement>("g.tree-links")
      .selectAll<SVGPathElement, d3.HierarchyPointLink<RecursionTreeNode>>("path.tree-link")
      .data(links, (d) => `${d.source.data.id}->${d.target.data.id}`)
      .join("path")
      .attr("class", "tree-link");

    const linkGen = d3
      .linkVertical<
        d3.HierarchyPointLink<RecursionTreeNode>,
        d3.HierarchyPointNode<RecursionTreeNode>
      >()
      .x((d) => d.x + offsetX)
      .y((d) => d.y + offsetY);

    if (duration > 0) {
      linkJoin
        .transition()
        .duration(duration)
        .attr("d", (d) => linkGen(d) ?? "")
        .attr("fill", "none")
        .attr("stroke", palette.edgeDefault)
        .attr("stroke-width", 1.5);
    } else {
      linkJoin
        .attr("d", (d) => linkGen(d) ?? "")
        .attr("fill", "none")
        .attr("stroke", palette.edgeDefault)
        .attr("stroke-width", 1.5);
    }

    const descendants = layoutRoot.descendants();
    const nodeJoin = viewport
      .select<SVGGElement>("g.tree-nodes")
      .selectAll<SVGGElement, d3.HierarchyPointNode<RecursionTreeNode>>("g.tree-node")
      .data(descendants, (d) => d.data.id)
      .join(
        (enter) => {
          const g = enter.append("g").attr("class", "tree-node");
          g.append("rect").attr("rx", 6).attr("ry", 6);
          g.append("text").attr("class", "tree-slice").attr("text-anchor", "middle");
          g.append("text").attr("class", "tree-merged").attr("text-anchor", "middle");
          return g;
        },
        (update) => update,
        (exit) => exit.remove()
      );

    const nodePos = (d: d3.HierarchyPointNode<RecursionTreeNode>) =>
      `translate(${d.x + offsetX}, ${d.y + offsetY})`;
    if (duration > 0) {
      nodeJoin.transition().duration(duration).attr("transform", nodePos);
    } else {
      nodeJoin.attr("transform", nodePos);
    }

    const strokeFor = (node: RecursionTreeNode) => {
      if (node.id === activeNodeId) return palette.compare;
      if (node.status === "merged") return palette.found;
      return palette.active;
    };

    nodeJoin.select<SVGRectElement>("rect").each(function (d) {
      const textLen = Math.max(
        d.data.label.length,
        d.data.merged ? `[${d.data.merged.join(", ")}]`.length : 0
      );
      const w = Math.max(46, Math.min(140, textLen * 7 + 16));
      const h = d.data.merged ? 36 : 24;
      const sel = d3.select(this);
      if (duration > 0) {
        sel
          .transition()
          .duration(duration)
          .attr("x", -w / 2)
          .attr("y", -h / 2)
          .attr("width", w)
          .attr("height", h)
          .attr("fill", palette.cellFill)
          .attr("stroke", strokeFor(d.data))
          .attr("stroke-width", d.data.id === activeNodeId ? 2.5 : 1.5);
      } else {
        sel
          .attr("x", -w / 2)
          .attr("y", -h / 2)
          .attr("width", w)
          .attr("height", h)
          .attr("fill", palette.cellFill)
          .attr("stroke", strokeFor(d.data))
          .attr("stroke-width", d.data.id === activeNodeId ? 2.5 : 1.5);
      }
    });

    nodeJoin
      .select<SVGTextElement>("text.tree-slice")
      .attr("y", (d) => (d.data.merged ? -2 : 4))
      .attr("font-family", palette.fontMono)
      .attr("font-size", 10)
      .attr("fill", palette.text)
      .text((d) => d.data.label);

    nodeJoin
      .select<SVGTextElement>("text.tree-merged")
      .attr("y", 12)
      .attr("font-family", palette.fontMono)
      .attr("font-size", 9)
      .attr("fill", palette.found)
      .text((d) => (d.data.merged ? `-> [${d.data.merged.join(", ")}]` : ""));

    const levelCosts = new Map<number, number>();
    for (const n of treeNodes) {
      levelCosts.set(n.depth, (levelCosts.get(n.depth) ?? 0) + n.cost);
    }
    const costSummary = Array.from(levelCosts.entries())
      .sort(([a], [b]) => a - b)
      .map(([depth, cost]) => `L${depth}: ${cost}`)
      .join(" | ");

    costHud
      .attr("transform", `translate(16, ${height - 14})`)
      .selectAll<SVGTextElement, string>("text.cost-line")
      .data([`Level work: ${costSummary}`])
      .join("text")
      .attr("class", "cost-line")
      .attr("font-family", palette.fontMono)
      .attr("font-size", 11)
      .attr("fill", palette.mutedText)
      .text((d) => d);
  }

  destroy(): void {
    this.root?.remove();
    this.root = null;
    this.viewport = null;
    this.costHud = null;
    this.zoomBehavior = null;
    this.svgEl = null;
  }
}
