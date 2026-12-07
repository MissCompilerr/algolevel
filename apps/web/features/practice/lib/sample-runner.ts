import { PyodideTraceClient } from "@/features/debug/worker/trace-client";
import type { SampleTestDto } from "../hooks/usePracticeApi";

export interface SampleCaseOutcome {
  label: string;
  passed: boolean;
  input: string;
  expected: string;
  actual: string;
  error?: string;
}

export interface SampleRunSummary {
  allPassed: boolean;
  passedCount: number;
  totalCount: number;
  outcomes: SampleCaseOutcome[];
}

function pythonCallForSlug(problemSlug: string): string {
  switch (problemSlug) {
    case "binary-search-exact":
      return "binary_search(tc['nums'], tc['target'])";
    case "binary-search-lower-bound":
      return "lower_bound(tc['nums'], tc['target'])";
    case "binary-search-rotated-min":
      return "find_min(tc['nums'])";
    case "bfs-level-order-traversal":
      return "bfs({int(k): v for k, v in tc['adj'].items()}, tc['start'])";
    case "bfs-shortest-path-unweighted":
      return "shortest_distance({int(k): v for k, v in tc['adj'].items()}, tc['start'], tc['target'])";
    case "bfs-rotting-grid":
      return "oranges_rotting([list(r) for r in tc['grid']])";
    case "merge-sort-array":
      return "merge_sort(tc['nums'])";
    case "merge-sort-count-inversions":
      return "count_inversions(tc['nums'])";
    case "merge-two-sorted-lists":
      return "merge_sorted(tc['left'], tc['right'])";
    default:
      throw new Error(`Unsupported problem slug: ${problemSlug}`);
  }
}

export async function runPythonSampleTests(
  problemSlug: string,
  userCode: string,
  samples: SampleTestDto[],
  client?: PyodideTraceClient
): Promise<SampleRunSummary> {
  const ownedClient = client ? null : new PyodideTraceClient();
  const activeClient = client ?? ownedClient!;

  try {
    const outcomes: SampleCaseOutcome[] = [];
    const callExpr = pythonCallForSlug(problemSlug);

    for (const tc of samples) {
      const wrapped = [
        "import json",
        "from collections import deque",
        userCode,
        `tc = json.loads(${JSON.stringify(JSON.stringify(tc.input))})`,
        `__algolevel_out = ${callExpr}`,
        "print(json.dumps(__algolevel_out))",
      ].join("\n");

      const res = await activeClient.runTrace({
        code: wrapped,
        stdin: "",
        maxSteps: 2000,
        timeoutMs: 5000,
      });

      const expectedStr = JSON.stringify(tc.expectedOutput);
      const inputStr = JSON.stringify(tc.input);

      if (res.status !== "ok") {
        outcomes.push({
          label: tc.label,
          passed: false,
          input: inputStr,
          expected: expectedStr,
          actual: res.error?.message || res.status,
          error: res.error?.message || res.status,
        });
        continue;
      }

      const lastStep = res.steps?.[res.steps.length - 1];
      const stdout = lastStep?.stdout ?? "";
      const lines = stdout.trim().split(/\r?\n/);
      const lastLine = lines[lines.length - 1]?.trim() ?? "";
      let passed = false;
      try {
        passed = JSON.stringify(JSON.parse(lastLine)) === expectedStr;
      } catch {
        passed = lastLine === expectedStr;
      }

      outcomes.push({
        label: tc.label,
        passed,
        input: inputStr,
        expected: expectedStr,
        actual: lastLine,
      });
    }

    const passedCount = outcomes.filter((o) => o.passed).length;
    return {
      allPassed: outcomes.length > 0 && passedCount === outcomes.length,
      passedCount,
      totalCount: outcomes.length,
      outcomes,
    };
  } finally {
    ownedClient?.dispose();
  }
}
