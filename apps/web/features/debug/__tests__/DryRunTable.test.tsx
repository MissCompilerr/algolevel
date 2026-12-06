import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { DryRunTable } from "../components/DryRunTable";
import { buildDryRunTable, dryRunToCsv, dryRunToMarkdown } from "../lib/dry-run-table";
import { decodeSnippetFromHash, encodeSnippetToHash } from "../lib/debug-analytics";
import type { DivergenceReport } from "../lib/divergence-engine";
import type { TraceResult } from "../worker/tracer.worker";

const TRACE: TraceResult = {
  version: 1,
  status: "ok",
  error: null,
  meta: { stepCount: 2, truncated: false },
  steps: [
    {
      i: 0,
      line: 2,
      event: "line",
      func: "binary_search",
      locals: { lo: 0, hi: 7, mid: 3 },
      stdout: "",
      explain: null,
    },
    {
      i: 1,
      line: 6,
      event: "line",
      func: "binary_search",
      locals: { lo: 3, hi: 7, mid: 5 },
      stdout: "",
      explain: null,
    },
  ],
};

const DIVERGENCE: DivergenceReport = {
  hasDivergence: true,
  stage: 2,
  checkpoint: 1,
  stepIndex: 1,
  line: 6,
  variable: "lo",
  expected: 4,
  actual: 3,
  explanation: "Diverged on lo",
  studentState: { lo: 3 },
  referenceState: { lo: 4 },
};

describe("DryRunTable & Snippet Sharing", () => {
  it("builds Markdown and CSV with Expected/Actual divergence columns", () => {
    const table = buildDryRunTable(TRACE, DIVERGENCE);
    const md = dryRunToMarkdown(table);
    const csv = dryRunToCsv(table);

    expect(md).toContain("| Step | Line | Func | Event | lo | hi | mid | Expected | Actual |");
    expect(md).toContain("| 2 | 6 | binary_search | line | 3 | 7 | 5 | 4 | 3 |");
    expect(csv).toContain("Step,Line,Func,Event,lo,hi,mid,Expected,Actual");
    expect(csv).toContain("2,6,binary_search,line,3,7,5,4,3");
  });

  it("renders DryRunTable, copies Markdown/CSV, and jumps to clicked step", () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.assign(navigator, { clipboard: { writeText } });
    const onJump = vi.fn();

    render(
      <DryRunTable
        result={TRACE}
        divergence={DIVERGENCE}
        currentStepIndex={0}
        onJumpToStep={onJump}
      />
    );

    expect(screen.getByTestId("dry-run-table-panel")).toHaveTextContent("Dry-Run Table (2 steps)");
    fireEvent.click(screen.getByRole("button", { name: "Copy as Markdown" }));
    expect(writeText).toHaveBeenCalledTimes(1);

    fireEvent.click(screen.getByRole("button", { name: "Copy as CSV" }));
    expect(writeText).toHaveBeenCalledTimes(2);

    // Click second row (line 6) -> jumps to stepIndex 1
    fireEvent.click(screen.getByText("6"));
    expect(onJump).toHaveBeenCalledWith(1);
  });

  it("encodes and decodes URL-hash code snippets cleanly", () => {
    const hash = encodeSnippetToHash("python", "def f(x):\n    return x + 1");
    const decoded = decodeSnippetFromHash(hash);
    expect(decoded).toEqual({
      lang: "python",
      code: "def f(x):\n    return x + 1",
    });
    expect(decodeSnippetFromHash("#other=123")).toBeNull();
  });
});
