import { MAX_FRAMES, type FrameResult, type StepCounters } from "../contract";
import { FrameBuilder, resolveLine } from "./frameBuilder";
import type { GeneratorOptions } from "./binarySearchGenerator";

export interface MergeSortInput {
  nums: number[];
}

export interface RecursionTreeNode {
  id: string;
  label: string;
  slice: number[];
  merged?: number[];
  depth: number;
  parentId: string | null;
  status: "active" | "split" | "merged";
  cost: number;
}

export interface MergeSortState {
  nums: number[];
  treeNodes: RecursionTreeNode[];
  activeNodeId: string | null;
  callStack: string[];
  result: number[];
}

function cloneTree(nodes: Map<string, RecursionTreeNode>): RecursionTreeNode[] {
  return Array.from(nodes.values()).map((n) => ({
    ...n,
    slice: [...n.slice],
    merged: n.merged ? [...n.merged] : undefined,
  }));
}

export function generateMergeSortFrames(
  input: MergeSortInput,
  options: GeneratorOptions = {}
): FrameResult<MergeSortState> {
  const original = [...input.nums];
  const { lineMap, maxFrames = MAX_FRAMES } = options;
  const builder = new FrameBuilder<MergeSortState>(maxFrames);
  const counters: StepCounters = { comparisons: 0, writes: 0, queueOps: 0, recursiveCalls: 0 };

  const treeMap = new Map<string, RecursionTreeNode>();
  const callStack: string[] = [];
  let nextId = 0;

  function sortSlice(arr: number[], depth: number, parentId: string | null): number[] {
    const nodeId = `node-${nextId++}`;
    counters.recursiveCalls += 1;
    callStack.push(`${nodeId}([${arr.join(",")}])`);

    treeMap.set(nodeId, {
      id: nodeId,
      label: `[${arr.join(", ")}]`,
      slice: [...arr],
      depth,
      parentId,
      status: "active",
      cost: arr.length,
    });

    builder.push({
      codeLine: resolveLine(lineMap, arr.length <= 1 ? "base_case" : "split"),
      event: "call",
      state: {
        nums: [...original],
        treeNodes: cloneTree(treeMap),
        activeNodeId: nodeId,
        callStack: [...callStack],
        result: [],
      },
      narration: `Call mergeSort on [${arr.join(", ")}] at depth ${depth}.`,
      highlights: { activeTreeNodeId: nodeId },
      counters,
    });

    if (arr.length <= 1) {
      const node = treeMap.get(nodeId)!;
      node.status = "merged";
      node.merged = [...arr];
      builder.push({
        codeLine: resolveLine(lineMap, "base_case"),
        event: "return",
        state: {
          nums: [...original],
          treeNodes: cloneTree(treeMap),
          activeNodeId: nodeId,
          callStack: [...callStack],
          result: [...arr],
        },
        narration: `Base case reached for [${arr.join(", ")}]; return as sorted.`,
        highlights: { activeTreeNodeId: nodeId },
        counters,
      });
      callStack.pop();
      return [...arr];
    }

    const mid = Math.floor(arr.length / 2);
    const leftSlice = arr.slice(0, mid);
    const rightSlice = arr.slice(mid);
    treeMap.get(nodeId)!.status = "split";

    builder.push({
      codeLine: resolveLine(lineMap, "split"),
      event: "split",
      state: {
        nums: [...original],
        treeNodes: cloneTree(treeMap),
        activeNodeId: nodeId,
        callStack: [...callStack],
        result: [],
      },
      narration: `Split [${arr.join(", ")}] at mid = ${mid} into [${leftSlice.join(", ")}] and [${rightSlice.join(", ")}].`,
      highlights: { activeTreeNodeId: nodeId },
      counters,
    });

    const leftSorted = sortSlice(leftSlice, depth + 1, nodeId);
    const rightSorted = sortSlice(rightSlice, depth + 1, nodeId);

    const merged: number[] = [];
    let i = 0;
    let j = 0;

    while (i < leftSorted.length && j < rightSorted.length) {
      counters.comparisons += 1;
      const takeLeft = leftSorted[i]! <= rightSorted[j]!;
      builder.push({
        codeLine: resolveLine(lineMap, "compare"),
        event: "merge_compare",
        state: {
          nums: [...original],
          treeNodes: cloneTree(treeMap),
          activeNodeId: nodeId,
          callStack: [...callStack],
          result: [...merged],
        },
        narration: `Compare ${leftSorted[i]} and ${rightSorted[j]}; pick ${takeLeft ? leftSorted[i] : rightSorted[j]}.`,
        highlights: { activeTreeNodeId: nodeId },
        counters,
      });

      if (takeLeft) {
        merged.push(leftSorted[i++]!);
      } else {
        merged.push(rightSorted[j++]!);
      }
      counters.writes += 1;

      builder.push({
        codeLine: resolveLine(lineMap, "merge"),
        event: "write_back",
        state: {
          nums: [...original],
          treeNodes: cloneTree(treeMap),
          activeNodeId: nodeId,
          callStack: [...callStack],
          result: [...merged],
        },
        narration: `Write ${merged[merged.length - 1]} into merged buffer [${merged.join(", ")}].`,
        highlights: { activeTreeNodeId: nodeId },
        counters,
      });
    }

    while (i < leftSorted.length) {
      merged.push(leftSorted[i++]!);
      counters.writes += 1;
    }
    while (j < rightSorted.length) {
      merged.push(rightSorted[j++]!);
      counters.writes += 1;
    }

    const node = treeMap.get(nodeId)!;
    node.status = "merged";
    node.merged = [...merged];

    builder.push({
      codeLine: resolveLine(lineMap, "merge"),
      event: "return",
      state: {
        nums: [...original],
        treeNodes: cloneTree(treeMap),
        activeNodeId: nodeId,
        callStack: [...callStack],
        result: [...merged],
      },
      narration: `Merged into sorted slice [${merged.join(", ")}].`,
      highlights: { activeTreeNodeId: nodeId },
      counters,
    });

    callStack.pop();
    return merged;
  }

  const finalSorted = sortSlice(original, 0, null);
  builder.push({
    codeLine: resolveLine(lineMap, "merge"),
    event: "done",
    state: {
      nums: finalSorted,
      treeNodes: cloneTree(treeMap),
      activeNodeId: "node-0",
      callStack: [],
      result: finalSorted,
    },
    narration: `Merge Sort complete: [${finalSorted.join(", ")}].`,
    highlights: { activeTreeNodeId: "node-0" },
    counters,
  });

  return builder.build();
}

export function countMergeSortOps(input: MergeSortInput): StepCounters {
  let comparisons = 0;
  let writes = 0;
  let recursiveCalls = 0;

  function sort(arr: number[]): number[] {
    recursiveCalls += 1;
    if (arr.length <= 1) return arr;
    const mid = Math.floor(arr.length / 2);
    const left = sort(arr.slice(0, mid));
    const right = sort(arr.slice(mid));
    const merged: number[] = [];
    let i = 0;
    let j = 0;
    while (i < left.length && j < right.length) {
      comparisons += 1;
      if (left[i]! <= right[j]!) merged.push(left[i++]!);
      else merged.push(right[j++]!);
      writes += 1;
    }
    while (i < left.length) {
      merged.push(left[i++]!);
      writes += 1;
    }
    while (j < right.length) {
      merged.push(right[j++]!);
      writes += 1;
    }
    return merged;
  }

  sort(input.nums);
  return { comparisons, writes, queueOps: 0, recursiveCalls };
}
