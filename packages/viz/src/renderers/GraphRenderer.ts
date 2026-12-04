import * as d3 from "d3";
import type { Frame, VizOptions, VizRenderer } from "../contract";
import type { BfsState } from "../generators/bfsGenerator";
import { ensureSvgAccessibility, getTransitionDuration, getVizPalette } from "./theme";

interface GraphNodeDatum extends d3.SimulationNodeDatum {
  id: number;
  x: number;
  y: number;
}

interface GraphEdgeDatum {
  key: string;
  sourceId: number;
  targetId: number;
}

export class GraphRenderer implements VizRenderer<BfsState> {
  private root: d3.Selection<SVGGElement, number, SVGSVGElement, unknown> | null = null;
  private viewport: d3.Selection<SVGGElement, unknown, SVGSVGElement, unknown> | null = null;
  private hud: d3.Selection<SVGGElement, unknown, SVGSVGElement, unknown> | null = null;
  private zoomBehavior: d3.ZoomBehavior<SVGSVGElement, unknown> | null = null;
  private svgEl: SVGSVGElement | null = null;
  private layoutKey = "";
  private positions = new Map<number, { x: number; y: number }>();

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

  private computeFrozenLayout(
    adj: Record<string, number[]>,
    width: number,
    height: number
  ): GraphEdgeDatum[] {
    const nodeIds = Array.from(
      new Set([...Object.keys(adj).map(Number), ...Object.values(adj).flat()])
    ).sort((a, b) => a - b);

    const edgeSet = new Set<string>();
    const edges: GraphEdgeDatum[] = [];
    for (const [uStr, neighbors] of Object.entries(adj)) {
      const u = Number(uStr);
      for (const v of neighbors) {
        const a = Math.min(u, v);
        const b = Math.max(u, v);
        const key = `${a}-${b}`;
        if (!edgeSet.has(key)) {
          edgeSet.add(key);
          edges.push({ key, sourceId: a, targetId: b });
        }
      }
    }

    const nextKey = `${nodeIds.join(",")}::${edges.map((e) => e.key).join(",")}`;
    if (nextKey !== this.layoutKey) {
      this.layoutKey = nextKey;
      this.positions.clear();

      const simNodes: GraphNodeDatum[] = nodeIds.map((id, i) => ({
        id,
        x: width / 2 + Math.cos((i / Math.max(1, nodeIds.length)) * Math.PI * 2) * 80,
        y: height / 2 + Math.sin((i / Math.max(1, nodeIds.length)) * Math.PI * 2) * 80,
      }));
      const simLinks = edges.map((e) => ({ source: e.sourceId, target: e.targetId }));

      const sim = d3
        .forceSimulation<GraphNodeDatum>(simNodes)
        .force(
          "link",
          d3
            .forceLink<GraphNodeDatum, { source: number; target: number }>(simLinks)
            .id((d) => d.id)
            .distance(85)
        )
        .force("charge", d3.forceManyBody().strength(-260))
        .force("center", d3.forceCenter(width / 2, (height - 48) / 2))
        .stop();

      for (let i = 0; i < 180; i++) {
        sim.tick();
      }

      for (const node of simNodes) {
        this.positions.set(node.id, {
          x: Math.max(36, Math.min(width - 36, node.x)),
          y: Math.max(36, Math.min(height - 70, node.y)),
        });
      }
    }

    return edges;
  }

  render(
    container: SVGSVGElement,
    frame: Frame<BfsState>,
    _prevFrame: Frame<BfsState> | null,
    options: VizOptions
  ): void {
    this.svgEl = container;
    const svg = d3.select<SVGSVGElement, unknown>(container);
    const width = Math.max(320, options.width);
    const height = Math.max(260, options.height);
    const palette = getVizPalette(options.theme);
    const duration = getTransitionDuration(options);

    svg.attr("viewBox", `0 0 ${width} ${height}`).attr("preserveAspectRatio", "xMidYMid meet");
    ensureSvgAccessibility(
      svg,
      options.title ?? "Breadth-First Search Graph Visualization",
      options.description ?? frame.narration
    );

    let root = this.root;
    if (!root || root.node()?.ownerSVGElement !== container) {
      root = svg
        .selectAll<SVGGElement, number>("g.viz-graph-root")
        .data([1])
        .join("g")
        .attr("class", "viz-graph-root");
      const vp = root.append("g").attr("class", "graph-viewport");
      vp.append("g").attr("class", "graph-edges");
      vp.append("g").attr("class", "graph-nodes");
      this.viewport = vp as unknown as d3.Selection<SVGGElement, unknown, SVGSVGElement, unknown>;
      this.hud = root.append("g").attr("class", "graph-hud") as unknown as d3.Selection<
        SVGGElement,
        unknown,
        SVGSVGElement,
        unknown
      >;
      this.root = root;

      this.zoomBehavior = d3
        .zoom<SVGSVGElement, unknown>()
        .scaleExtent([0.5, 2.5])
        .on("zoom", (event) => {
          this.viewport?.attr("transform", event.transform.toString());
        });
      svg.call(this.zoomBehavior);
    }

    const viewport = this.viewport!;
    const hud = this.hud!;

    const { adj, queue, visited, order, currentNode } = frame.state;
    const edges = this.computeFrozenLayout(adj, width, height);
    const activeEdgeSet = new Set(
      (frame.highlights.activeEdges ?? []).map(
        ([a, b]) => `${Math.min(Number(a), Number(b))}-${Math.max(Number(a), Number(b))}`
      )
    );
    const queueSet = new Set(queue);
    const visitedSet = new Set(visited);
    const orderSet = new Set(order);

    const nodes: GraphNodeDatum[] = Array.from(this.positions.entries()).map(([id, pos]) => ({
      id,
      x: pos.x,
      y: pos.y,
    }));

    const edgesGroup = viewport.select<SVGGElement>("g.graph-edges");
    const edgeJoin = edgesGroup
      .selectAll<SVGLineElement, GraphEdgeDatum>("line.graph-edge")
      .data(edges, (d) => d.key)
      .join("line")
      .attr("class", "graph-edge")
      .attr("x1", (d) => this.positions.get(d.sourceId)?.x ?? 0)
      .attr("y1", (d) => this.positions.get(d.sourceId)?.y ?? 0)
      .attr("x2", (d) => this.positions.get(d.targetId)?.x ?? 0)
      .attr("y2", (d) => this.positions.get(d.targetId)?.y ?? 0);

    if (duration > 0) {
      edgeJoin
        .transition()
        .duration(duration)
        .attr("stroke", (d) => (activeEdgeSet.has(d.key) ? palette.compare : palette.edgeDefault))
        .attr("stroke-width", (d) => (activeEdgeSet.has(d.key) ? 3 : 1.5));
    } else {
      edgeJoin
        .attr("stroke", (d) => (activeEdgeSet.has(d.key) ? palette.compare : palette.edgeDefault))
        .attr("stroke-width", (d) => (activeEdgeSet.has(d.key) ? 3 : 1.5));
    }

    const statusFor = (id: number) => {
      if (currentNode === id) return "current" as const;
      if (queueSet.has(id)) return "queued" as const;
      if (orderSet.has(id) || visitedSet.has(id)) return "visited" as const;
      return "unvisited" as const;
    };

    const colorFor = (status: ReturnType<typeof statusFor>) => {
      if (status === "current") return palette.compare;
      if (status === "queued") return palette.queued;
      if (status === "visited") return palette.found;
      return palette.cellStroke;
    };

    const badgeFor = (status: ReturnType<typeof statusFor>) => {
      if (status === "current") return "*";
      if (status === "queued") return "Q";
      if (status === "visited") return "V";
      return "";
    };

    const dragBehavior = d3.drag<SVGGElement, GraphNodeDatum>().on("drag", (event, d) => {
      d.x = event.x;
      d.y = event.y;
      this.positions.set(d.id, { x: d.x, y: d.y });
      viewport
        .selectAll<SVGGElement, GraphNodeDatum>("g.graph-node")
        .attr(
          "transform",
          (n) =>
            `translate(${this.positions.get(n.id)?.x ?? n.x}, ${this.positions.get(n.id)?.y ?? n.y})`
        );
      edgesGroup
        .selectAll<SVGLineElement, GraphEdgeDatum>("line.graph-edge")
        .attr("x1", (e) => this.positions.get(e.sourceId)?.x ?? 0)
        .attr("y1", (e) => this.positions.get(e.sourceId)?.y ?? 0)
        .attr("x2", (e) => this.positions.get(e.targetId)?.x ?? 0)
        .attr("y2", (e) => this.positions.get(e.targetId)?.y ?? 0);
    });

    const nodesGroup = viewport.select<SVGGElement>("g.graph-nodes");
    const nodeJoin = nodesGroup
      .selectAll<SVGGElement, GraphNodeDatum>("g.graph-node")
      .data(nodes, (d) => String(d.id))
      .join(
        (enter) => {
          const g = enter.append("g").attr("class", "graph-node").style("cursor", "grab");
          g.append("circle").attr("r", 20);
          g.append("text")
            .attr("class", "node-label")
            .attr("text-anchor", "middle")
            .attr("dy", "0.35em");
          g.append("text").attr("class", "node-badge").attr("text-anchor", "middle").attr("y", -24);
          return g;
        },
        (update) => update,
        (exit) => exit.remove()
      );

    nodeJoin.call(dragBehavior).attr("transform", (d) => `translate(${d.x}, ${d.y})`);

    const circleSel = nodeJoin.select<SVGCircleElement>("circle");
    if (duration > 0) {
      circleSel
        .transition()
        .duration(duration)
        .attr("fill", palette.cellFill)
        .attr("stroke", (d) => colorFor(statusFor(d.id)))
        .attr("stroke-width", (d) => (statusFor(d.id) === "unvisited" ? 1.5 : 3))
        .attr("stroke-dasharray", (d) => (statusFor(d.id) === "unvisited" ? "4 2" : "none"));
    } else {
      circleSel
        .attr("fill", palette.cellFill)
        .attr("stroke", (d) => colorFor(statusFor(d.id)))
        .attr("stroke-width", (d) => (statusFor(d.id) === "unvisited" ? 1.5 : 3))
        .attr("stroke-dasharray", (d) => (statusFor(d.id) === "unvisited" ? "4 2" : "none"));
    }

    nodeJoin
      .select<SVGTextElement>("text.node-label")
      .attr("font-family", palette.fontMono)
      .attr("font-size", 13)
      .attr("font-weight", 700)
      .attr("fill", palette.text)
      .text((d) => String(d.id));

    nodeJoin
      .select<SVGTextElement>("text.node-badge")
      .attr("font-family", palette.fontMono)
      .attr("font-size", 10)
      .attr("font-weight", 700)
      .attr("fill", (d) => colorFor(statusFor(d.id)))
      .text((d) => badgeFor(statusFor(d.id)));

    const hudLines = [`Queue: [${queue.join(", ")}]`, `Order: [${order.join(", ")}]`];
    hud
      .attr("transform", `translate(16, ${height - 34})`)
      .selectAll<SVGTextElement, string>("text.hud-line")
      .data(hudLines)
      .join("text")
      .attr("class", "hud-line")
      .attr("x", 0)
      .attr("y", (_d, i) => i * 16)
      .attr("font-family", palette.fontMono)
      .attr("font-size", 11)
      .attr("fill", palette.mutedText)
      .text((d) => d);
  }

  destroy(): void {
    this.root?.remove();
    this.root = null;
    this.viewport = null;
    this.hud = null;
    this.zoomBehavior = null;
    this.svgEl = null;
    this.positions.clear();
  }
}
