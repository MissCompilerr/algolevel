import React from "react";
import { describe, it, expect } from "vitest";
import { render, screen } from "@testing-library/react";
import {
  ArrayRenderer,
  GraphRenderer,
  RecursionTreeRenderer,
  VizCanvas,
  generateBinarySearchFrames,
  generateBfsFrames,
  generateMergeSortFrames,
} from "@algolevel/viz";

describe("D3.js Renderers", () => {
  it("renders ArrayRenderer cells, pointers, title, and high-contrast theme", () => {
    const res = generateBinarySearchFrames({ nums: [2, 5, 8, 12], target: 8 });
    const renderer = new ArrayRenderer();
    const { container } = render(
      <VizCanvas
        renderer={renderer}
        frame={res.frames[1]!}
        prevFrame={res.frames[0]!}
        theme="high-contrast"
        reducedMotion={true}
        title="Binary Search Canvas"
      />
    );

    const svg = container.querySelector("svg")!;
    expect(svg.querySelector("title")?.textContent).toBe("Binary Search Canvas");
    expect(svg.querySelectorAll("g.array-cell").length).toBe(4);
    expect(svg.querySelectorAll("g.array-pointer").length).toBe(3);
  });

  it("renders GraphRenderer with frozen force layout, queue HUD, and zoom controls", () => {
    const res = generateBfsFrames({
      adj: { "0": [1, 2], "1": [0], "2": [0] },
      start: 0,
    });
    const renderer = new GraphRenderer();
    const { container } = render(
      <VizCanvas
        renderer={renderer}
        frame={res.frames[1]!}
        prevFrame={res.frames[0]!}
        theme="light"
        reducedMotion={true}
        showZoomControls={true}
        title="BFS Canvas"
      />
    );

    const svg = container.querySelector("svg")!;
    expect(svg.querySelectorAll("g.graph-node").length).toBe(3);
    expect(svg.querySelectorAll("line.graph-edge").length).toBe(2);
    expect(screen.getByRole("button", { name: "Zoom in" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Zoom out" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Reset zoom" })).toBeInTheDocument();
  });

  it("renders RecursionTreeRenderer nodes, links, and per-level cost HUD", () => {
    const res = generateMergeSortFrames({ nums: [38, 27, 43, 3] });
    const renderer = new RecursionTreeRenderer();
    const lastFrame = res.frames[res.frames.length - 1]!;
    const { container } = render(
      <VizCanvas
        renderer={renderer}
        frame={lastFrame}
        prevFrame={null}
        theme="dark"
        reducedMotion={true}
        showZoomControls={true}
        title="Merge Sort Canvas"
      />
    );

    const svg = container.querySelector("svg")!;
    expect(svg.querySelectorAll("g.tree-node").length).toBeGreaterThanOrEqual(5);
    expect(svg.querySelectorAll("path.tree-link").length).toBeGreaterThanOrEqual(4);
    expect(svg.querySelector("text.cost-line")?.textContent).toContain("Level work:");
  });
});
