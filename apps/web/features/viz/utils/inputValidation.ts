import type { BinarySearchInput, BfsInput, MergeSortInput } from "@algolevel/viz";

export type RendererType = "array" | "graph" | "recursion-tree";

export interface ValidationResult<T> {
  ok: boolean;
  value?: T;
  error?: string;
  needsSort?: boolean;
}

export function parseNumberList(raw: string): number[] | null {
  const parts = raw
    .split(/[,\s]+/)
    .map((s) => s.trim())
    .filter(Boolean);
  if (parts.length === 0) return [];
  const nums: number[] = [];
  for (const part of parts) {
    const n = Number(part);
    if (!Number.isFinite(n) || !Number.isInteger(n)) {
      return null;
    }
    nums.push(n);
  }
  return nums;
}

export function validateBinarySearchInput(
  rawArray: string,
  rawTarget: string
): ValidationResult<BinarySearchInput> {
  const nums = parseNumberList(rawArray);
  if (nums === null) {
    return { ok: false, error: "Enter comma-separated integers only." };
  }
  if (nums.length < 2 || nums.length > 20) {
    return { ok: false, error: "Array must contain between 2 and 20 elements." };
  }
  const target = Number(rawTarget.trim());
  if (rawTarget.trim() === "" || !Number.isInteger(target)) {
    return { ok: false, error: "Target must be a valid integer." };
  }
  for (let i = 1; i < nums.length; i++) {
    if (nums[i]! < nums[i - 1]!) {
      return {
        ok: false,
        error: "Binary Search requires a sorted array.",
        needsSort: true,
      };
    }
  }
  return { ok: true, value: { nums, target } };
}

export function validateMergeSortInput(rawArray: string): ValidationResult<MergeSortInput> {
  const nums = parseNumberList(rawArray);
  if (nums === null) {
    return { ok: false, error: "Enter comma-separated integers only." };
  }
  if (nums.length < 2 || nums.length > 20) {
    return { ok: false, error: "Array must contain between 2 and 20 elements." };
  }
  return { ok: true, value: { nums } };
}

export function validateBfsInput(rawEdges: string, rawStart: string): ValidationResult<BfsInput> {
  const tokens = rawEdges
    .split(/[\n,;]+/)
    .map((s) => s.trim())
    .filter(Boolean);

  if (tokens.length === 0) {
    return { ok: false, error: "Enter at least one edge (e.g. 0-1, 0-2)." };
  }

  const adjMap = new Map<number, Set<number>>();
  for (const token of tokens) {
    const match = token.match(/^(\d+)\s*[-:]\s*(\d+)$/);
    if (!match) {
      return { ok: false, error: `Invalid edge "${token}". Use format u-v (e.g. 0-1).` };
    }
    const u = Number(match[1]);
    const v = Number(match[2]);
    if (!adjMap.has(u)) adjMap.set(u, new Set());
    if (!adjMap.has(v)) adjMap.set(v, new Set());
    if (u !== v) {
      adjMap.get(u)!.add(v);
      adjMap.get(v)!.add(u);
    }
  }

  if (adjMap.size < 2 || adjMap.size > 12) {
    return { ok: false, error: "Graph must have between 2 and 12 nodes." };
  }

  const start = Number(rawStart.trim());
  if (rawStart.trim() === "" || !Number.isInteger(start) || !adjMap.has(start)) {
    return {
      ok: false,
      error: `Start node must be one of [${Array.from(adjMap.keys())
        .sort((a, b) => a - b)
        .join(", ")}].`,
    };
  }

  const adj: Record<string, number[]> = {};
  for (const [k, set] of adjMap.entries()) {
    adj[String(k)] = Array.from(set).sort((a, b) => a - b);
  }
  return { ok: true, value: { adj, start } };
}

export function adjToEdgeList(adj: Record<string, number[]>): string {
  const seen = new Set<string>();
  const edges: string[] = [];
  for (const [uStr, list] of Object.entries(adj)) {
    const u = Number(uStr);
    for (const v of list) {
      const a = Math.min(u, v);
      const b = Math.max(u, v);
      const key = `${a}-${b}`;
      if (!seen.has(key)) {
        seen.add(key);
        edges.push(key);
      }
    }
  }
  return edges.join(", ");
}

export function encodeVizInput(payload: unknown): string {
  try {
    return encodeURIComponent(JSON.stringify(payload));
  } catch {
    return "";
  }
}

export function decodeVizInput<T>(raw: string | null): T | null {
  if (!raw) return null;
  try {
    return JSON.parse(decodeURIComponent(raw)) as T;
  } catch {
    return null;
  }
}
