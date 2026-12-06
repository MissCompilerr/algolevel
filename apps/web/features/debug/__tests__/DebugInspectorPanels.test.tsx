import { fireEvent, render, renderHook, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { usePlayer } from "@algolevel/viz";
import { DebugInspectorPanels } from "../components/DebugInspectorPanels";
import { traceToFrames } from "../lib/trace-to-frames";
import type { TraceResult } from "../worker/tracer.worker";

function renderWithPlayer(trace: TraceResult) {
  const frameResult = traceToFrames(trace);
  const { result } = renderHook(() => usePlayer(frameResult));
  return {
    playerRef: result,
    ...render(<DebugInspectorPanels result={trace} player={result.current} />),
  };
}

describe("DebugInspectorPanels", () => {
  it("renders variables, changed chip, dict table, call stack, stdout, and 2,000-step cap banner", () => {
    const trace: TraceResult = {
      version: 1,
      status: "step_limit",
      error: null,
      meta: { stepCount: 2000, truncated: true },
      steps: [
        {
          i: 0,
          line: 1,
          event: "call",
          func: "solve",
          locals: { count: 1, seen: { a: 10 } },
          stdout: "hello\n",
          explain: null,
        },
      ],
    };

    renderWithPlayer(trace);

    expect(screen.getByTestId("var-chip-count")).toHaveTextContent("count:1");
    expect(screen.getByText("seen (dict)")).toBeInTheDocument();
    expect(screen.getByTestId("debug-call-stack")).toHaveTextContent("solve()");
    expect(screen.getByTestId("debug-stdout")).toHaveTextContent("hello");
    expect(screen.getAllByRole("status")[0]).toHaveTextContent(
      /Showing first 1 steps \(of 2,000 total\)/i
    );
  });

  it("renders runtime error banner and Jump to failing step button", () => {
    const errTrace: TraceResult = {
      version: 1,
      status: "error",
      error: { type: "IndexError", message: "list index out of range", line: 4 },
      meta: { stepCount: 2, truncated: false },
      steps: [
        {
          i: 0,
          line: 1,
          event: "line",
          func: "<module>",
          locals: { i: 0 },
          stdout: "",
          explain: null,
        },
        {
          i: 1,
          line: 4,
          event: "exception",
          func: "<module>",
          locals: { i: 5 },
          stdout: "",
          explain: "Exception: IndexError - list index out of range",
        },
      ],
    };

    const { playerRef } = renderWithPlayer(errTrace);
    expect(screen.getByRole("alert")).toHaveTextContent("IndexError (line 4)");

    fireEvent.click(screen.getByRole("button", { name: "Jump to failing step" }));
    expect(playerRef.current.currentIndex).toBe(1);
  });
});
