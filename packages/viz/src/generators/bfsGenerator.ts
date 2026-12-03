import { MAX_FRAMES, type FrameResult, type StepCounters } from "../contract";
import { FrameBuilder, resolveLine } from "./frameBuilder";
import type { GeneratorOptions } from "./binarySearchGenerator";

export interface BfsInput {
  adj: Record<string, number[]>;
  start: number;
}

export interface BfsState {
  adj: Record<string, number[]>;
  start: number;
  queue: number[];
  visited: number[];
  order: number[];
  currentNode: number | null;
  checkingNeighbor: number | null;
}

export function generateBfsFrames(
  input: BfsInput,
  options: GeneratorOptions = {}
): FrameResult<BfsState> {
  const { adj, start } = input;
  const { lineMap, maxFrames = MAX_FRAMES } = options;
  const builder = new FrameBuilder<BfsState>(maxFrames);
  const counters: StepCounters = { comparisons: 0, writes: 0, queueOps: 0, recursiveCalls: 0 };

  const visitedSet = new Set<number>([start]);
  const visitedOrder: number[] = [start];
  const queue: number[] = [start];
  const order: number[] = [];
  counters.queueOps += 1;

  builder.push({
    codeLine: resolveLine(lineMap, "init"),
    event: "init",
    state: {
      adj,
      start,
      queue: [...queue],
      visited: [...visitedOrder],
      order: [],
      currentNode: null,
      checkingNeighbor: null,
    },
    narration: `Initialize BFS at start node ${start}, marking it visited and pushing it to the queue.`,
    highlights: { activeNodes: [start], activeEdges: [] },
    counters,
  });

  while (queue.length > 0) {
    const node = queue.shift()!;
    counters.queueOps += 1;

    builder.push({
      codeLine: resolveLine(lineMap, "dequeue"),
      event: "dequeue",
      state: {
        adj,
        start,
        queue: [...queue],
        visited: [...visitedOrder],
        order: [...order],
        currentNode: node,
        checkingNeighbor: null,
      },
      narration: `Dequeue node ${node} from the front of the queue.`,
      highlights: { activeNodes: [node], activeEdges: [] },
      counters,
    });

    order.push(node);
    counters.writes += 1;

    builder.push({
      codeLine: resolveLine(lineMap, "visit"),
      event: "visit",
      state: {
        adj,
        start,
        queue: [...queue],
        visited: [...visitedOrder],
        order: [...order],
        currentNode: node,
        checkingNeighbor: null,
      },
      narration: `Visit node ${node} (traversal order so far: [${order.join(", ")}]).`,
      highlights: { activeNodes: [node], activeEdges: [] },
      counters,
    });

    const neighbors = adj[String(node)] ?? [];
    for (const nei of neighbors) {
      counters.comparisons += 1;
      const alreadyVisited = visitedSet.has(nei);

      builder.push({
        codeLine: resolveLine(lineMap, "neighbor"),
        event: "neighbor_check",
        state: {
          adj,
          start,
          queue: [...queue],
          visited: [...visitedOrder],
          order: [...order],
          currentNode: node,
          checkingNeighbor: nei,
        },
        narration: alreadyVisited
          ? `Check edge ${node} -> ${nei}: node ${nei} is already visited.`
          : `Check edge ${node} -> ${nei}: node ${nei} is unvisited.`,
        highlights: { activeNodes: [node, nei], activeEdges: [[node, nei]] },
        counters,
      });

      if (!alreadyVisited) {
        visitedSet.add(nei);
        visitedOrder.push(nei);
        queue.push(nei);
        counters.queueOps += 1;

        builder.push({
          codeLine: resolveLine(lineMap, "enqueue"),
          event: "enqueue",
          state: {
            adj,
            start,
            queue: [...queue],
            visited: [...visitedOrder],
            order: [...order],
            currentNode: node,
            checkingNeighbor: nei,
          },
          narration: `Mark node ${nei} visited and enqueue it at the back of the queue.`,
          highlights: { activeNodes: [node, nei], activeEdges: [[node, nei]] },
          counters,
        });
      }
    }
  }

  builder.push({
    codeLine: resolveLine(lineMap, "done"),
    event: "done",
    state: {
      adj,
      start,
      queue: [],
      visited: [...visitedOrder],
      order: [...order],
      currentNode: null,
      checkingNeighbor: null,
    },
    narration: `BFS complete. Visited ${order.length} reachable node(s): [${order.join(", ")}].`,
    highlights: { activeNodes: [], activeEdges: [] },
    counters,
  });

  return builder.build();
}

export function countBfsOps(input: BfsInput): StepCounters {
  const { adj, start } = input;
  const visited = new Set<number>([start]);
  const queue: number[] = [start];
  let queueOps = 1;
  let comparisons = 0;
  let writes = 0;

  while (queue.length > 0) {
    const node = queue.shift()!;
    queueOps += 1;
    writes += 1;
    const neighbors = adj[String(node)] ?? [];
    for (const nei of neighbors) {
      comparisons += 1;
      if (!visited.has(nei)) {
        visited.add(nei);
        queue.push(nei);
        queueOps += 1;
      }
    }
  }
  return { comparisons, writes, queueOps, recursiveCalls: 0 };
}
