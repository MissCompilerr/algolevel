import { describe, it, expect } from "vitest";
import fc from "fast-check";
import {
  generateBinarySearchFrames,
  generateBfsFrames,
  generateMergeSortFrames,
  countBinarySearchOps,
  countBfsOps,
  countMergeSortOps,
  MAX_FRAMES,
} from "@algolevel/viz";

describe("Algorithm Step Generators", () => {
  describe("Binary Search", () => {
    const lineMap = { init: 2, loop: 3, mid: 4, found: 6, go_right: 8, go_left: 10, not_found: 11 };

    it("emits init -> compare -> move -> found with codeLine and counters", () => {
      const res = generateBinarySearchFrames(
        { nums: [2, 5, 8, 12, 16, 23, 38, 56, 72, 91], target: 23 },
        { lineMap }
      );
      expect(res.truncated).toBe(false);
      expect(res.frames[0]!.event).toBe("init");
      expect(res.frames[0]!.codeLine).toBe(2);
      const last = res.frames[res.frames.length - 1]!;
      expect(last.event).toBe("found");
      expect(last.state.result).toBe(5);
      expect(last.codeLine).toBe(6);
      expect(last.counters.comparisons).toBeGreaterThan(0);
    });

    it("handles edge cases: empty array, single element, duplicates, and target not found", () => {
      const empty = generateBinarySearchFrames({ nums: [], target: 7 }, { lineMap });
      expect(empty.frames[empty.frames.length - 1]!.event).toBe("not_found");
      expect(empty.frames[empty.frames.length - 1]!.state.result).toBe(-1);

      const singleHit = generateBinarySearchFrames({ nums: [42], target: 42 }, { lineMap });
      expect(singleHit.frames[singleHit.frames.length - 1]!.state.result).toBe(0);

      const singleMiss = generateBinarySearchFrames({ nums: [42], target: 99 }, { lineMap });
      expect(singleMiss.frames[singleMiss.frames.length - 1]!.state.result).toBe(-1);

      const dups = generateBinarySearchFrames({ nums: [1, 2, 2, 2, 3], target: 2 }, { lineMap });
      const idx = dups.frames[dups.frames.length - 1]!.state.result!;
      expect([1, 2, 3]).toContain(idx);
    });

    it("satisfies fast-check property against indexOf on unique sorted arrays", () => {
      fc.assert(
        fc.property(
          fc.uniqueArray(fc.integer({ min: -500, max: 500 }), { maxLength: 40 }),
          fc.integer({ min: -500, max: 500 }),
          (arr, target) => {
            const sorted = [...arr].sort((a, b) => a - b);
            const res = generateBinarySearchFrames({ nums: sorted, target });
            const finalResult = res.frames[res.frames.length - 1]!.state.result;
            expect(finalResult).toBe(sorted.indexOf(target));
            expect(countBinarySearchOps({ nums: sorted, target }).comparisons).toBe(
              res.frames[res.frames.length - 1]!.counters.comparisons
            );
          }
        )
      );
    });
  });

  describe("Breadth-First Search", () => {
    const lineMap = { init: 4, loop: 7, dequeue: 8, visit: 9, neighbor: 10, enqueue: 13, done: 14 };

    it("traverses cycle and disconnected graphs without revisiting nodes", () => {
      const adj = {
        "0": [1, 2],
        "1": [0, 2],
        "2": [0, 1],
        "3": [4],
        "4": [3],
      };
      const res = generateBfsFrames({ adj, start: 0 }, { lineMap });
      const last = res.frames[res.frames.length - 1]!;
      expect(last.event).toBe("done");
      expect(last.state.order).toEqual([0, 1, 2]);
      expect(new Set(last.state.order).size).toBe(last.state.order.length);
      expect(last.counters.queueOps).toBeGreaterThan(0);
    });

    it("handles single-node graph", () => {
      const res = generateBfsFrames({ adj: { "0": [] }, start: 0 }, { lineMap });
      expect(res.frames[res.frames.length - 1]!.state.order).toEqual([0]);
    });

    it("satisfies fast-check valid BFS level-order property", () => {
      fc.assert(
        fc.property(
          fc.integer({ min: 1, max: 12 }),
          fc.array(fc.tuple(fc.nat(11), fc.nat(11)), { maxLength: 24 }),
          (n, rawEdges) => {
            const adj: Record<string, number[]> = {};
            for (let i = 0; i < n; i++) adj[String(i)] = [];
            for (const [uRaw, vRaw] of rawEdges) {
              const u = uRaw % n;
              const v = vRaw % n;
              if (u !== v && !adj[String(u)]!.includes(v)) {
                adj[String(u)]!.push(v);
                adj[String(v)]!.push(u);
              }
            }
            const res = generateBfsFrames({ adj, start: 0 });
            const order = res.frames[res.frames.length - 1]!.state.order;
            expect(order[0]).toBe(0);
            expect(new Set(order).size).toBe(order.length);

            // Verify shortest-path distances are non-decreasing in BFS visit order
            const dist = new Map<number, number>([[0, 0]]);
            const q = [0];
            while (q.length > 0) {
              const cur = q.shift()!;
              for (const nei of adj[String(cur)] ?? []) {
                if (!dist.has(nei)) {
                  dist.set(nei, dist.get(cur)! + 1);
                  q.push(nei);
                }
              }
            }
            expect(order.length).toBe(dist.size);
            for (let i = 1; i < order.length; i++) {
              expect(dist.get(order[i]!)!).toBeGreaterThanOrEqual(dist.get(order[i - 1]!)!);
            }
            expect(countBfsOps({ adj, start: 0 }).queueOps).toBe(
              res.frames[res.frames.length - 1]!.counters.queueOps
            );
          }
        )
      );
    });
  });

  describe("Merge Sort", () => {
    const lineMap = {
      base_case: 2,
      split: 4,
      recurse_left: 5,
      recurse_right: 6,
      merge: 7,
      compare: 13,
    };

    it("produces recursion-tree nodes and sorted output on default and edge inputs", () => {
      const empty = generateMergeSortFrames({ nums: [] }, { lineMap });
      expect(empty.frames[empty.frames.length - 1]!.state.result).toEqual([]);

      const single = generateMergeSortFrames({ nums: [7] }, { lineMap });
      expect(single.frames[single.frames.length - 1]!.state.result).toEqual([7]);

      const res = generateMergeSortFrames({ nums: [38, 27, 43, 3, 9, 82, 10] }, { lineMap });
      const last = res.frames[res.frames.length - 1]!;
      expect(last.event).toBe("done");
      expect(last.state.result).toEqual([3, 9, 10, 27, 38, 43, 82]);
      expect(last.state.treeNodes.length).toBeGreaterThan(1);
      expect(last.counters.recursiveCalls).toBe(last.state.treeNodes.length);
    });

    it("truncates cleanly at MAX_FRAMES for 1,000-element input", () => {
      const large = Array.from({ length: 1000 }, (_, i) => 1000 - i);
      const res = generateMergeSortFrames({ nums: large }, { lineMap });
      expect(res.truncated).toBe(true);
      expect(res.frames.length).toBe(MAX_FRAMES);
      expect(res.totalSteps).toBeGreaterThan(MAX_FRAMES);
    });

    it("satisfies fast-check sorting property against native sort", () => {
      fc.assert(
        fc.property(fc.array(fc.integer({ min: -1000, max: 1000 }), { maxLength: 30 }), (nums) => {
          const res = generateMergeSortFrames({ nums });
          const finalResult = res.frames[res.frames.length - 1]!.state.result;
          expect(finalResult).toEqual([...nums].sort((a, b) => a - b));
          expect(countMergeSortOps({ nums }).comparisons).toBe(
            res.frames[res.frames.length - 1]!.counters.comparisons
          );
        })
      );
    });
  });

  it("generates default frames for all 3 algorithms in under 100ms", () => {
    const start = performance.now();
    generateBinarySearchFrames({ nums: [2, 5, 8, 12, 16, 23, 38, 56, 72, 91], target: 23 });
    generateBfsFrames({
      adj: { "0": [1, 2], "1": [0, 3, 4], "2": [0, 5], "3": [1], "4": [1, 5], "5": [2, 4] },
      start: 0,
    });
    generateMergeSortFrames({ nums: [38, 27, 43, 3, 9, 82, 10] });
    const elapsedMs = performance.now() - start;
    expect(elapsedMs).toBeLessThan(100);
  });
});
