import { countBfsOps, countBinarySearchOps, countMergeSortOps } from "@algolevel/viz";

export type ComplexityCase = "best" | "average" | "worst";
export type ReferenceClass = "O(log n)" | "O(n)" | "O(n log n)" | "O(n^2)";

export interface BenchmarkPoint {
  n: number;
  ops: number;
  elapsedMs: number;
}

export interface BenchmarkResult {
  slug: string;
  caseType: ComplexityCase;
  points: BenchmarkPoint[];
  bestFit: ReferenceClass;
  fitLabel: string;
}

export const BENCHMARK_SIZES = [10, 100, 1000, 10000] as const;

const REFERENCE_FNS: Record<ReferenceClass, (n: number) => number> = {
  "O(log n)": (n) => Math.max(1, Math.log2(n)),
  "O(n)": (n) => n,
  "O(n log n)": (n) => n * Math.max(1, Math.log2(n)),
  "O(n^2)": (n) => n * n,
};

function buildBinarySearchInput(n: number, caseType: ComplexityCase) {
  const nums = Array.from({ length: n }, (_, i) => i * 2);
  if (caseType === "best") {
    const mid = Math.floor((n - 1) / 2);
    return { nums, target: nums[mid]! };
  }
  if (caseType === "average") {
    const idx = Math.floor(n * 0.37);
    return { nums, target: nums[idx]! };
  }
  return { nums, target: -1 };
}

function buildBfsInput(n: number, caseType: ComplexityCase) {
  const adj: Record<string, number[]> = {};
  for (let i = 0; i < n; i++) {
    adj[String(i)] = [];
  }
  if (caseType === "best") {
    // Disconnected start node -> O(1)
    return { adj, start: 0 };
  }
  const extraStride = caseType === "worst" ? 3 : 7;
  for (let i = 0; i < n - 1; i++) {
    adj[String(i)]!.push(i + 1);
    adj[String(i + 1)]!.push(i);
    if (i + extraStride < n) {
      adj[String(i)]!.push(i + extraStride);
      adj[String(i + extraStride)]!.push(i);
    }
  }
  return { adj, start: 0 };
}

function buildMergeSortInput(n: number, caseType: ComplexityCase) {
  if (caseType === "best") {
    return { nums: Array.from({ length: n }, (_, i) => i) };
  }
  if (caseType === "worst") {
    return { nums: Array.from({ length: n }, (_, i) => n - i) };
  }
  // Deterministic pseudo-random shuffle
  const nums = Array.from({ length: n }, (_, i) => ((i * 2654435761) >>> 0) % (n * 4));
  return { nums };
}

export function classifyComplexity(points: BenchmarkPoint[]): ReferenceClass {
  const classes: ReferenceClass[] = ["O(log n)", "O(n)", "O(n log n)", "O(n^2)"];
  let bestClass: ReferenceClass = "O(n)";
  let bestError = Number.POSITIVE_INFINITY;

  const lastMeasured = Math.max(1, points[points.length - 1]?.ops ?? 1);

  for (const cls of classes) {
    const fn = REFERENCE_FNS[cls];
    const refVals = points.map((p) => fn(p.n));
    const maxRef = Math.max(1, refVals[refVals.length - 1] ?? 1);

    // Optimal scale factor c in log space via least squares on normalized ratios
    let sumLogDiff = 0;
    for (let i = 0; i < points.length; i++) {
      const m = Math.max(1, points[i]!.ops);
      const r = Math.max(1, refVals[i]!);
      sumLogDiff += Math.log(m) - Math.log(r);
    }
    const logC = sumLogDiff / points.length;

    let sse = 0;
    for (let i = 0; i < points.length; i++) {
      const m = Math.max(1, points[i]!.ops);
      const r = Math.max(1, refVals[i]!);
      const err = Math.log(m) - (logC + Math.log(r));
      sse += err * err;
    }

    // Break ties cleanly when ops are nearly constant
    const penalty = lastMeasured <= 2 && maxRef > nThresholdForLog(points) ? 0.01 : 0;
    if (sse + penalty < bestError) {
      bestError = sse + penalty;
      bestClass = cls;
    }
  }

  return bestClass;
}

function nThresholdForLog(points: BenchmarkPoint[]): number {
  return Math.log2(points[points.length - 1]?.n ?? 10);
}

export function runComplexityBenchmark(slug: string, caseType: ComplexityCase): BenchmarkResult {
  const points: BenchmarkPoint[] = BENCHMARK_SIZES.map((n) => {
    const start = typeof performance !== "undefined" ? performance.now() : Date.now();
    let ops = 1;

    if (slug === "binary-search") {
      const counters = countBinarySearchOps(buildBinarySearchInput(n, caseType));
      ops = Math.max(1, counters.comparisons);
    } else if (slug === "bfs") {
      const counters = countBfsOps(buildBfsInput(n, caseType));
      ops = Math.max(1, counters.comparisons + counters.queueOps + counters.writes);
    } else {
      const counters = countMergeSortOps(buildMergeSortInput(n, caseType));
      ops = Math.max(1, counters.comparisons + counters.writes);
    }

    const end = typeof performance !== "undefined" ? performance.now() : Date.now();
    return {
      n,
      ops,
      elapsedMs: Number((end - start).toFixed(3)),
    };
  });

  const bestFit = classifyComplexity(points);
  const displayFit = slug === "bfs" && bestFit === "O(n)" ? "O(V + E)" : bestFit;

  return {
    slug,
    caseType,
    points,
    bestFit,
    fitLabel: `Looks like ${displayFit}`,
  };
}
