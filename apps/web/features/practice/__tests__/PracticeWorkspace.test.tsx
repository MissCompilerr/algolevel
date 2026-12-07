import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { PracticeWorkspace } from "../components/PracticeWorkspace";
import * as apiClientModule from "@/lib/api-client";

vi.mock("@monaco-editor/react", () => ({
  default: ({ value, onChange }: { value?: string; onChange?: (v: string) => void }) => (
    <textarea
      data-testid="mock-monaco"
      value={value}
      onChange={(e) => onChange?.(e.target.value)}
    />
  ),
}));

vi.mock("next-themes", () => ({
  useTheme: () => ({ resolvedTheme: "dark" }),
}));

const PROBLEMS = [
  {
    id: "prob-1",
    slug: "binary-search-exact",
    title: "Classic Binary Search",
    difficulty: "easy",
    sortOrder: 1,
    status: "UNSOLVED",
    attempts: 0,
    failedAttempts: 0,
    verificationLevel: null,
  },
  {
    id: "prob-2",
    slug: "binary-search-lower-bound",
    title: "First Position >= Target",
    difficulty: "medium",
    sortOrder: 2,
    status: "UNSOLVED",
    attempts: 0,
    failedAttempts: 0,
    verificationLevel: null,
  },
];

const DETAIL = {
  id: "prob-1",
  algorithmSlug: "binary-search",
  slug: "binary-search-exact",
  title: "Classic Binary Search",
  difficulty: "easy",
  promptMd: "Find target in sorted array.",
  inputFormat: "Sorted array nums and target.",
  outputFormat: "Index or -1.",
  constraints: ["0 <= nums.length <= 10^4"],
  starterCode: {
    python: "def binary_search(nums, target):\n    pass\n",
    java: "class Solution {}",
    cpp: "int binarySearch() { return -1; }",
  },
  sampleTests: [
    { label: "found", input: { nums: [1, 3, 5], target: 3 }, expectedOutput: 1 },
    { label: "missing", input: { nums: [1, 3, 5], target: 2 }, expectedOutput: -1 },
  ],
  hintCount: 3,
  unlockedHints: [1],
  solutionUnlocked: false,
  status: "UNSOLVED",
  attempts: 0,
  failedAttempts: 0,
  verificationLevel: null,
};

function renderWithClient(ui: React.ReactElement) {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(<QueryClientProvider client={qc}>{ui}</QueryClientProvider>);
}

describe("PracticeWorkspace", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    window.localStorage.clear();
  });

  it("handles judging.enabled=false: fails sample, then passes all samples and marks self-verified", async () => {
    const apiSpy = vi.spyOn(apiClientModule, "apiClient").mockImplementation(async (url, init) => {
      if (url.startsWith("/api/v1/practice/problems?algorithm=")) {
        return { success: true, data: PROBLEMS };
      }
      if (url === "/api/v1/practice/problems/prob-1" && (!init || !init.method)) {
        return { success: true, data: DETAIL };
      }
      if (url === "/api/v1/practice/problems/prob-1/submissions" && (!init || !init.method)) {
        return { success: true, data: [] };
      }
      if (url === "/api/v1/practice/problems/prob-1/self-verify") {
        return {
          success: true,
          data: {
            id: "sub-sv-1",
            problemId: "prob-1",
            language: "python",
            verdict: "ACCEPTED",
            verificationLevel: "SELF_VERIFIED",
            countsForXp: false,
            runtimeMs: 0,
            passedCount: 2,
            totalCount: 2,
            errorDetail: null,
            firstFailingSample: null,
            testResults: [],
            createdAt: "2026-12-07T00:00:00Z",
          },
        };
      }
      return { success: true, data: {} };
    });

    let call = 0;
    const sampleRunner = vi.fn(async () => {
      call++;
      if (call === 1) {
        return {
          allPassed: false,
          passedCount: 1,
          totalCount: 2,
          outcomes: [
            { label: "found", passed: true, input: "{}", expected: "1", actual: "1" },
            { label: "missing", passed: false, input: "{}", expected: "-1", actual: "0" },
          ],
        };
      }
      return {
        allPassed: true,
        passedCount: 2,
        totalCount: 2,
        outcomes: [
          { label: "found", passed: true, input: "{}", expected: "1", actual: "1" },
          { label: "missing", passed: true, input: "{}", expected: "-1", actual: "-1" },
        ],
      };
    });

    renderWithClient(
      <PracticeWorkspace
        algorithmSlug="binary-search"
        judgingEnabledOverride={false}
        sampleRunnerOverride={sampleRunner}
      />
    );

    await waitFor(() => {
      expect(screen.getByTestId("judging-unavailable-banner")).toHaveTextContent(
        "Judging unavailable here, run samples to check your code"
      );
      expect(screen.getByTestId("practice-run-btn")).not.toBeDisabled();
    });

    const svBtn = screen.getByTestId("practice-self-verify-btn");
    expect(svBtn).toBeDisabled();

    // First run: 1/2 failed -> still disabled
    fireEvent.click(screen.getByTestId("practice-run-btn"));
    await waitFor(() => {
      expect(screen.getByTestId("sample-run-results")).toHaveTextContent("1/2 passed");
    });
    expect(svBtn).toBeDisabled();

    // Second run: 2/2 passed -> enabled -> click Mark as solved (self-verified)
    fireEvent.click(screen.getByTestId("practice-run-btn"));
    await waitFor(() => {
      expect(svBtn).not.toBeDisabled();
    });
    fireEvent.click(svBtn);

    await waitFor(() => {
      expect(screen.getByTestId("verification-badge")).toHaveTextContent("Self-Verified (no XP)");
    });
    expect(apiSpy).toHaveBeenCalledWith(
      "/api/v1/practice/problems/prob-1/self-verify",
      expect.objectContaining({ method: "POST" })
    );
  });

  it("handles judging.enabled=true: Wrong Answer then Accepted with Next problem CTA", async () => {
    let subCall = 0;
    vi.spyOn(apiClientModule, "apiClient").mockImplementation(async (url, init) => {
      if (url.startsWith("/api/v1/practice/problems?algorithm=")) {
        return { success: true, data: PROBLEMS };
      }
      if (url === "/api/v1/practice/problems/prob-1" && (!init || !init.method)) {
        return { success: true, data: DETAIL };
      }
      if (url === "/api/v1/practice/problems/prob-1/submissions" && !init?.method) {
        return { success: true, data: [] };
      }
      if (url === "/api/v1/practice/problems/prob-1/submissions" && init?.method === "POST") {
        subCall++;
        if (subCall === 1) {
          return {
            success: true,
            data: {
              id: "sub-1",
              problemId: "prob-1",
              language: "python",
              verdict: "WRONG_ANSWER",
              verificationLevel: "SERVER_VERIFIED",
              countsForXp: false,
              runtimeMs: 12,
              passedCount: 1,
              totalCount: 2,
              errorDetail: null,
              firstFailingSample: {
                label: "missing",
                input: "6 2",
                expectedOutput: "-1",
                actualOutput: "0",
              },
              testResults: [
                { testIndex: 0, isSample: true, verdict: "ACCEPTED", runtimeMs: 6 },
                { testIndex: 1, isSample: true, verdict: "WRONG_ANSWER", runtimeMs: 6 },
              ],
              createdAt: "2026-12-07T00:00:00Z",
            },
          };
        }
        return {
          success: true,
          data: {
            id: "sub-2",
            problemId: "prob-1",
            language: "python",
            verdict: "ACCEPTED",
            verificationLevel: "SERVER_VERIFIED",
            countsForXp: true,
            runtimeMs: 10,
            passedCount: 2,
            totalCount: 2,
            errorDetail: null,
            firstFailingSample: null,
            testResults: [
              { testIndex: 0, isSample: true, verdict: "ACCEPTED", runtimeMs: 5 },
              { testIndex: 1, isSample: false, verdict: "ACCEPTED", runtimeMs: 5 },
            ],
            createdAt: "2026-12-07T00:00:01Z",
          },
        };
      }
      return { success: true, data: {} };
    });

    renderWithClient(
      <PracticeWorkspace algorithmSlug="binary-search" judgingEnabledOverride={true} />
    );

    await waitFor(() => {
      expect(screen.getByTestId("practice-submit-btn")).not.toBeDisabled();
    });

    fireEvent.click(screen.getByTestId("practice-submit-btn"));
    await waitFor(() => {
      expect(screen.getByTestId("submission-verdict-panel")).toHaveTextContent(
        "Verdict: WRONG_ANSWER"
      );
    });

    fireEvent.click(screen.getByTestId("practice-submit-btn"));
    await waitFor(() => {
      expect(screen.getByTestId("submission-verdict-panel")).toHaveTextContent("Verdict: ACCEPTED");
      expect(screen.getByTestId("practice-next-problem-btn")).toBeInTheDocument();
    });
  });
});
