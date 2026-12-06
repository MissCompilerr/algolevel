import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { compareTracesTwoStage } from "../lib/divergence-engine";
import { DivergenceBanner } from "../components/DivergenceBanner";
import type { TraceResult } from "../worker/tracer.worker";

function makeTrace(steps: TraceResult["steps"], status: TraceResult["status"] = "ok"): TraceResult {
  return {
    version: 1,
    status,
    steps,
    error: null,
    meta: { stepCount: steps.length, truncated: false },
  };
}

describe("Two-Stage Divergence Engine & DivergenceBanner", () => {
  it("returns zero divergence when Stage 1 passes even with renamed variables", () => {
    const student = makeTrace([
      {
        i: 0,
        line: 2,
        event: "line",
        func: "bs",
        locals: { left: 0, right: 7, mid: 3 },
        stdout: "",
        explain: null,
      },
    ]);
    const ref = makeTrace([
      {
        i: 0,
        line: 2,
        event: "line",
        func: "bs",
        locals: { lo: 0, hi: 7, mid: 3 },
        stdout: "",
        explain: null,
      },
    ]);

    const report = compareTracesTwoStage(student, ref, {
      semanticVars: ["lo", "hi", "mid"],
      stage1Passed: true,
    });

    expect(report.hasDivergence).toBe(false);
    expect(report.stage).toBe(1);
  });

  it("normalizes left/right to lo/hi and pinpoints Stage 2 divergence with Jump to step & side-by-side view", () => {
    const student = makeTrace([
      {
        i: 0,
        line: 2,
        event: "line",
        func: "bs",
        locals: { left: 0, right: 7, mid: 3 },
        stdout: "",
        explain: null,
      },
      {
        i: 1,
        line: 6,
        event: "line",
        func: "bs",
        locals: { left: 3, right: 7, mid: 5 },
        stdout: "",
        explain: null,
      },
    ]);
    const ref = makeTrace([
      {
        i: 0,
        line: 2,
        event: "line",
        func: "bs",
        locals: { lo: 0, hi: 7, mid: 3 },
        stdout: "",
        explain: null,
      },
      {
        i: 1,
        line: 6,
        event: "line",
        func: "bs",
        locals: { lo: 4, hi: 7, mid: 5 },
        stdout: "",
        explain: null,
      },
    ]);

    const report = compareTracesTwoStage(student, ref, {
      semanticVars: ["lo", "hi", "mid"],
      stage1Passed: false,
    });

    expect(report.hasDivergence).toBe(true);
    expect(report.stage).toBe(2);
    expect(report.checkpoint).toBe(1);
    expect(report.stepIndex).toBe(1);
    expect(report.line).toBe(6);
    expect(report.variable).toBe("lo");
    expect(report.expected).toBe(4);
    expect(report.actual).toBe(3);

    const onJump = vi.fn();
    render(<DivergenceBanner report={report} onJumpToStep={onJump} />);

    expect(screen.getByTestId("divergence-banner")).toHaveTextContent("Divergence at line 6");
    fireEvent.click(screen.getByRole("button", { name: "Jump to step" }));
    expect(onJump).toHaveBeenCalledWith(1);

    fireEvent.click(screen.getByRole("button", { name: /Yours vs Reference/i }));
    expect(screen.getByTestId("divergence-side-by-side")).toHaveTextContent(
      "Yours (Checkpoint #1)"
    );
    expect(screen.getByTestId("divergence-side-by-side")).toHaveTextContent(
      "Reference (Checkpoint #1)"
    );
  });
});
