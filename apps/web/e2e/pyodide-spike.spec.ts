import { execFileSync } from "node:child_process";
import path from "node:path";
import { test, expect } from "@playwright/test";
import type { TraceResult } from "../features/debug/worker/tracer.worker";

const BINARY_SEARCH_CODE = `def binary_search(arr, target):
    lo = 0
    hi = len(arr) - 1
    while lo <= hi:
        mid = (lo + hi) // 2
        if arr[mid] == target:
            return mid
        elif arr[mid] < target:
            lo = mid + 1
        else:
            hi = mid - 1
    return -1

ans = binary_search([1, 3, 5, 7, 9, 11, 13, 15], 13)
print(ans)
`;

const MERGE_SORT_20_CODE = `def merge_sort(arr):
    if len(arr) <= 1:
        return arr
    mid = len(arr) // 2
    left = merge_sort(arr[:mid])
    right = merge_sort(arr[mid:])
    res = []
    i = j = 0
    while i < len(left) and j < len(right):
        if left[i] <= right[j]:
            res.append(left[i])
            i += 1
        else:
            res.append(right[j])
            j += 1
    res.extend(left[i:])
    res.extend(right[j:])
    return res

sorted_arr = merge_sort([20, 19, 18, 17, 16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1])
print(len(sorted_arr))
`;

const FACTORIAL_CODE = `def fact(n):
    acc = 1
    for i in range(2, n + 1):
        acc *= i
    return acc

out = fact(6)
print(out)
`;

function runNativeTracer(code: string): TraceResult {
  const repoRoot = path.resolve(process.cwd(), "../..");
  const pyScript = `
import json, sys
sys.path.insert(0, ${JSON.stringify(repoRoot)})
from services.tracer.harness import run_traced_code
code = sys.stdin.read()
print(json.dumps(run_traced_code(code)))
`;
  const pythonBin = process.platform === "win32" ? "py" : "python3";
  const stdout = execFileSync(pythonBin, ["-c", pyScript], {
    input: code,
    encoding: "utf-8",
  });
  return JSON.parse(stdout) as TraceResult;
}

function normalizeSteps(res: TraceResult) {
  return res.steps.map((s) => ({
    i: s.i,
    line: s.line,
    event: s.event,
    func: s.func,
    locals: s.locals,
    stdout: s.stdout,
  }));
}

test.describe("Phase 6 Chunk 1: Real-Browser Pyodide Spike", () => {
  test("measures cold/cached load, trace times, 5s infinite-loop kill switch, and 3-program native parity", async ({
    page,
  }) => {
    test.setTimeout(120_000);

    let cdnBytes = 0;
    let cdnRequests = 0;
    page.on("response", async (res) => {
      if (res.url().includes("cdn.jsdelivr.net/pyodide")) {
        cdnRequests += 1;
        const cl = res.headers()["content-length"];
        if (cl) {
          cdnBytes += Number(cl);
        } else {
          try {
            const body = await res.body();
            cdnBytes += body.byteLength;
          } catch {
            // ignore streamed/aborted body
          }
        }
      }
    });

    await page.goto("/debug/spike");
    await page.waitForFunction(() => typeof window.__runPyodideSpike === "function");

    // 1. Cold load + Binary Search trace
    const coldStart = Date.now();
    const bsBrowser = await page.evaluate(
      (code) => window.__runPyodideSpike!(code),
      BINARY_SEARCH_CODE
    );
    const coldWallMs = Date.now() - coldStart;
    expect(bsBrowser.status).toBe("ok");

    // 2. 20-element Merge Sort trace (warm Pyodide)
    const msBrowser = await page.evaluate(
      (code) => window.__runPyodideSpike!(code),
      MERGE_SORT_20_CODE
    );
    expect(msBrowser.status).toBe("ok");

    // 3. Factorial trace (warm Pyodide)
    const factBrowser = await page.evaluate(
      (code) => window.__runPyodideSpike!(code),
      FACTORIAL_CODE
    );
    expect(factBrowser.status).toBe("ok");

    // 4. Native tracer parity across all 3 programs
    const bsNative = runNativeTracer(BINARY_SEARCH_CODE);
    const msNative = runNativeTracer(MERGE_SORT_20_CODE);
    const factNative = runNativeTracer(FACTORIAL_CODE);

    expect(normalizeSteps(bsBrowser)).toEqual(normalizeSteps(bsNative));
    expect(normalizeSteps(msBrowser)).toEqual(normalizeSteps(msNative));
    expect(normalizeSteps(factBrowser)).toEqual(normalizeSteps(factNative));

    // 5. Infinite loop kill switch (~5s) + UI responsiveness + fresh worker recovery
    const loopStart = Date.now();
    const loopRes = await page.evaluate(
      (code) => window.__runPyodideSpike!(code, 5000, 1_000_000),
      "while True:\n    pass\n"
    );
    const loopElapsedMs = Date.now() - loopStart;
    expect(loopRes.status).toBe("timeout");
    expect(loopRes.error?.type).toBe("TimeoutError");
    expect(loopElapsedMs).toBeGreaterThanOrEqual(4500);
    expect(loopElapsedMs).toBeLessThan(7000);

    // UI remains responsive right after worker termination
    const uiBtn = page.getByRole("button", { name: /UI Responsive/i });
    await uiBtn.click();
    await expect(uiBtn).toContainText("UI Responsive (1)");

    // Fresh worker recovers cleanly after kill switch
    const recovered = await page.evaluate(
      (code) => window.__runPyodideSpike!(code),
      "x = 7\nprint(x)\n"
    );
    expect(recovered.status).toBe("ok");
    expect(recovered.steps.length).toBeGreaterThan(0);

    // 6. Cached reload measurement
    await page.reload();
    await page.waitForFunction(() => typeof window.__runPyodideSpike === "function");
    const cachedStart = Date.now();
    const cachedBs = await page.evaluate(
      (code) => window.__runPyodideSpike!(code),
      BINARY_SEARCH_CODE
    );
    const cachedWallMs = Date.now() - cachedStart;
    expect(cachedBs.status).toBe("ok");

    console.log(
      JSON.stringify(
        {
          cdnRequests,
          cdnDownloadMB: Number((cdnBytes / (1024 * 1024)).toFixed(2)),
          coldLoadMs: bsBrowser.meta.pyodideLoadMs,
          coldWallMs,
          cachedLoadMs: cachedBs.meta.pyodideLoadMs,
          cachedWallMs,
          binarySearchTraceMs: bsBrowser.meta.traceMs,
          binarySearchSteps: bsBrowser.meta.stepCount,
          mergeSort20TraceMs: msBrowser.meta.traceMs,
          mergeSort20Steps: msBrowser.meta.stepCount,
          factorialTraceMs: factBrowser.meta.traceMs,
          infiniteLoopKillMs: loopElapsedMs,
        },
        null,
        2
      )
    );
  });
});
