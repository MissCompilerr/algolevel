import React from "react";
import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { InputPanel } from "../components/InputPanel";
import { CodePanel } from "../components/CodePanel";
import { ComplexityChart } from "../complexity/ComplexityChart";
import { runComplexityBenchmark } from "../complexity/benchmarkEngine";
import { validateBfsInput } from "../utils/inputValidation";

describe("Visualizer Shell & Empirical Complexity Chart", () => {
  it("validates unsorted Binary Search input and sorts it via Sort for me", () => {
    const onApply = vi.fn();
    render(
      <InputPanel
        rendererType="array"
        currentInput={{ nums: [2, 5, 8], target: 5 }}
        onApply={onApply}
        onCopyShareLink={vi.fn()}
      />
    );

    const arrInput = screen.getByLabelText("Array values");
    fireEvent.change(arrInput, { target: { value: "9, 2, 7, 1" } });
    fireEvent.click(screen.getByRole("button", { name: "Apply Input" }));

    expect(screen.getByText(/Binary Search requires a sorted array/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /Sort for me/i }));
    expect(onApply).toHaveBeenCalledWith({ nums: [1, 2, 7, 9], target: 5 });
  });

  it("validates BFS graph edge list and start node", () => {
    const bad = validateBfsInput("0-1, bad-edge", "0");
    expect(bad.ok).toBe(false);
    expect(bad.error).toContain("Invalid edge");

    const missingStart = validateBfsInput("0-1, 1-2", "9");
    expect(missingStart.ok).toBe(false);
    expect(missingStart.error).toContain("Start node");

    const ok = validateBfsInput("0-1, 1-2", "0");
    expect(ok.ok).toBe(true);
    expect(ok.value?.adj["1"]).toEqual([0, 2]);
  });

  it("switches active code line across Python, Java, and C++ tabs", () => {
    const code = {
      python: {
        source: "line1\nlo = 0\nmid = 1",
        line_explanations: { "2": "Init bounds" },
        line_map: { init: 2, mid: 3 },
      },
      java: {
        source: "class S {\n  int lo = 0;\n  int mid = 1;\n}",
        line_explanations: {},
        line_map: { init: 2, mid: 3 },
      },
      cpp: {
        source: "int f() {\n  int lo = 0;\n  int mid = 1;\n  return -1;\n}",
        line_explanations: {},
        line_map: { init: 2, mid: 3 },
      },
    };

    const { container, rerender } = render(
      <CodePanel
        code={code}
        selectedLang="python"
        onSelectLang={vi.fn()}
        activeEvent="init"
        activeCodeLine={2}
      />
    );
    expect(container.querySelector('[data-active-line="true"]')?.textContent).toContain("lo = 0");

    rerender(
      <CodePanel
        code={code}
        selectedLang="java"
        onSelectLang={vi.fn()}
        activeEvent="compare"
        activeCodeLine={3}
      />
    );
    expect(container.querySelector('[data-active-line="true"]')?.textContent).toContain(
      "int mid = 1;"
    );
  });

  it("classifies Binary Search, BFS, and Merge Sort empirical complexities", () => {
    const bs = runComplexityBenchmark("binary-search", "worst");
    expect(bs.points.map((p) => p.n)).toEqual([10, 100, 1000, 10000]);
    expect(bs.fitLabel).toBe("Looks like O(log n)");

    const bfs = runComplexityBenchmark("bfs", "worst");
    expect(bfs.fitLabel).toBe("Looks like O(V + E)");

    const ms = runComplexityBenchmark("merge-sort", "worst");
    expect(ms.fitLabel).toBe("Looks like O(n log n)");
  });

  it("renders ComplexityChart with Best/Average/Worst toggle", () => {
    render(<ComplexityChart slug="merge-sort" />);
    expect(screen.getByTestId("complexity-fit-label")).toHaveTextContent("Looks like O(n log n)");
    fireEvent.click(screen.getByRole("button", { name: "Best" }));
    expect(screen.getByRole("button", { name: "Best" })).toHaveAttribute("aria-pressed", "true");
  });
});
