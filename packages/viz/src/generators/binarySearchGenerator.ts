import { MAX_FRAMES, type FrameResult, type StepCounters } from "../contract";
import { FrameBuilder, resolveLine, type LineMap } from "./frameBuilder";

export interface BinarySearchInput {
  nums: number[];
  target: number;
}

export interface BinarySearchState {
  nums: number[];
  target: number;
  lo: number;
  hi: number;
  mid: number | null;
  result: number | null;
}

export interface GeneratorOptions {
  lineMap?: LineMap;
  maxFrames?: number;
}

export function generateBinarySearchFrames(
  input: BinarySearchInput,
  options: GeneratorOptions = {}
): FrameResult<BinarySearchState> {
  const nums = [...input.nums];
  const { target } = input;
  const { lineMap, maxFrames = MAX_FRAMES } = options;
  const builder = new FrameBuilder<BinarySearchState>(maxFrames);
  const counters: StepCounters = { comparisons: 0, writes: 0, queueOps: 0, recursiveCalls: 0 };

  let lo = 0;
  let hi = nums.length - 1;
  const discarded: Array<[number, number]> = [];

  builder.push({
    codeLine: resolveLine(lineMap, "init"),
    event: "init",
    state: { nums, target, lo, hi, mid: null, result: null },
    narration: `Initialize search bounds lo = 0, hi = ${hi} for target ${target}.`,
    highlights: { pointers: { lo, hi }, indices: [], discardedRanges: [] },
    counters,
  });

  while (lo <= hi) {
    const mid = lo + Math.floor((hi - lo) / 2);
    counters.comparisons += 1;

    builder.push({
      codeLine: resolveLine(lineMap, "mid"),
      event: "compare",
      state: { nums, target, lo, hi, mid, result: null },
      narration: `Check middle index mid = ${mid} with value ${nums[mid]} against target ${target}.`,
      highlights: {
        indices: [mid],
        pointers: { lo, mid, hi },
        discardedRanges: [...discarded],
      },
      counters,
    });

    if (nums[mid] === target) {
      builder.push({
        codeLine: resolveLine(lineMap, "found"),
        event: "found",
        state: { nums, target, lo, hi, mid, result: mid },
        narration: `Found target ${target} at index ${mid}.`,
        highlights: {
          indices: [mid],
          pointers: { lo, mid, hi },
          discardedRanges: [...discarded],
        },
        counters,
      });
      return builder.build();
    }

    if (nums[mid]! < target) {
      discarded.push([lo, mid]);
      lo = mid + 1;
      builder.push({
        codeLine: resolveLine(lineMap, "go_right"),
        event: "move_lo",
        state: { nums, target, lo, hi, mid, result: null },
        narration: `${nums[mid]} < ${target}, so move lo to ${lo} and discard left half.`,
        highlights: {
          indices: [],
          pointers: { lo, mid, hi },
          discardedRanges: [...discarded],
        },
        counters,
      });
    } else {
      discarded.push([mid, hi]);
      hi = mid - 1;
      builder.push({
        codeLine: resolveLine(lineMap, "go_left"),
        event: "move_hi",
        state: { nums, target, lo, hi, mid, result: null },
        narration: `${nums[mid]} > ${target}, so move hi to ${hi} and discard right half.`,
        highlights: {
          indices: [],
          pointers: { lo, mid, hi },
          discardedRanges: [...discarded],
        },
        counters,
      });
    }
  }

  builder.push({
    codeLine: resolveLine(lineMap, "not_found"),
    event: "not_found",
    state: { nums, target, lo, hi, mid: null, result: -1 },
    narration: `Search interval is empty (lo = ${lo} > hi = ${hi}); target ${target} not found (-1).`,
    highlights: {
      indices: [],
      pointers: { lo, hi },
      discardedRanges: [...discarded],
    },
    counters,
  });

  return builder.build();
}

export function countBinarySearchOps(input: BinarySearchInput): StepCounters {
  const { nums, target } = input;
  let comparisons = 0;
  let lo = 0;
  let hi = nums.length - 1;
  while (lo <= hi) {
    const mid = lo + Math.floor((hi - lo) / 2);
    comparisons += 1;
    if (nums[mid] === target) break;
    if (nums[mid]! < target) lo = mid + 1;
    else hi = mid - 1;
  }
  return { comparisons, writes: 0, queueOps: 0, recursiveCalls: 0 };
}
