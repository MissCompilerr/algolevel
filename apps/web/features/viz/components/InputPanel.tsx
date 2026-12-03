"use client";

import React, { useEffect, useState } from "react";
import { Shuffle, Share2, ArrowUpDown } from "lucide-react";
import type { BinarySearchInput, BfsInput, MergeSortInput } from "@algolevel/viz";
import {
  adjToEdgeList,
  parseNumberList,
  validateBinarySearchInput,
  validateBfsInput,
  validateMergeSortInput,
  type RendererType,
} from "../utils/inputValidation";

export interface InputPanelProps {
  rendererType: RendererType;
  currentInput: BinarySearchInput | BfsInput | MergeSortInput;
  onApply: (nextInput: BinarySearchInput | BfsInput | MergeSortInput) => void;
  onCopyShareLink: () => void;
}

export function InputPanel({
  rendererType,
  currentInput,
  onApply,
  onCopyShareLink,
}: InputPanelProps) {
  const [arrayText, setArrayText] = useState("");
  const [targetText, setTargetText] = useState("");
  const [edgesText, setEdgesText] = useState("");
  const [startText, setStartText] = useState("0");
  const [error, setError] = useState<string | null>(null);
  const [needsSort, setNeedsSort] = useState(false);

  useEffect(() => {
    if (rendererType === "array") {
      const inp = currentInput as BinarySearchInput;
      setArrayText(inp.nums.join(", "));
      setTargetText(String(inp.target));
    } else if (rendererType === "recursion-tree") {
      const inp = currentInput as MergeSortInput;
      setArrayText(inp.nums.join(", "));
    } else if (rendererType === "graph") {
      const inp = currentInput as BfsInput;
      setEdgesText(adjToEdgeList(inp.adj));
      setStartText(String(inp.start));
    }
    setError(null);
    setNeedsSort(false);
  }, [rendererType, currentInput]);

  const handleApply = (overrideArray?: string) => {
    const arrStr = overrideArray ?? arrayText;
    if (rendererType === "array") {
      const res = validateBinarySearchInput(arrStr, targetText);
      if (!res.ok) {
        setError(res.error ?? "Invalid input.");
        setNeedsSort(Boolean(res.needsSort));
        return;
      }
      setError(null);
      setNeedsSort(false);
      onApply(res.value!);
    } else if (rendererType === "recursion-tree") {
      const res = validateMergeSortInput(arrStr);
      if (!res.ok) {
        setError(res.error ?? "Invalid input.");
        return;
      }
      setError(null);
      onApply(res.value!);
    } else {
      const res = validateBfsInput(edgesText, startText);
      if (!res.ok) {
        setError(res.error ?? "Invalid graph input.");
        return;
      }
      setError(null);
      onApply(res.value!);
    }
  };

  const handleSortForMe = () => {
    const parsed = parseNumberList(arrayText);
    if (!parsed) return;
    const sorted = [...parsed].sort((a, b) => a - b);
    const nextStr = sorted.join(", ");
    setArrayText(nextStr);
    handleApply(nextStr);
  };

  const handleRandomize = () => {
    if (rendererType === "array") {
      const len = 8 + Math.floor(Math.random() * 5);
      const nums = Array.from({ length: len }, () => Math.floor(Math.random() * 90) + 1).sort(
        (a, b) => a - b
      );
      const target = nums[Math.floor(Math.random() * nums.length)]!;
      const next: BinarySearchInput = { nums, target };
      setArrayText(nums.join(", "));
      setTargetText(String(target));
      setError(null);
      setNeedsSort(false);
      onApply(next);
    } else if (rendererType === "recursion-tree") {
      const len = 6 + Math.floor(Math.random() * 4);
      const nums = Array.from({ length: len }, () => Math.floor(Math.random() * 99) + 1);
      setArrayText(nums.join(", "));
      setError(null);
      onApply({ nums });
    } else {
      const n = 6;
      const pairs: string[] = [];
      for (let i = 1; i < n; i++) {
        const p = Math.floor(Math.random() * i);
        pairs.push(`${p}-${i}`);
      }
      pairs.push(`1-${n - 1}`);
      const edgeStr = pairs.join(", ");
      setEdgesText(edgeStr);
      setStartText("0");
      const res = validateBfsInput(edgeStr, "0");
      if (res.ok) {
        setError(null);
        onApply(res.value!);
      }
    }
  };

  return (
    <div className="rounded-xl border border-border bg-card/60 p-4 space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-sm font-semibold">Custom Input</h3>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={handleRandomize}
            className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg border border-border bg-secondary text-xs font-medium hover:bg-secondary/80"
          >
            <Shuffle className="h-3.5 w-3.5" />
            <span>Randomize</span>
          </button>
          <button
            type="button"
            onClick={onCopyShareLink}
            className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg border border-border bg-secondary text-xs font-medium hover:bg-secondary/80"
          >
            <Share2 className="h-3.5 w-3.5" />
            <span>Share</span>
          </button>
        </div>
      </div>

      {rendererType === "graph" ? (
        <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
          <label className="sm:col-span-3 space-y-1 text-xs">
            <span className="text-foreground/70">Edges (u-v, comma-separated, 2–12 nodes)</span>
            <textarea
              rows={2}
              value={edgesText}
              onChange={(e) => setEdgesText(e.target.value)}
              aria-label="Graph edge list"
              className="w-full rounded-lg border border-border bg-background px-3 py-1.5 font-mono text-xs"
            />
          </label>
          <label className="space-y-1 text-xs">
            <span className="text-foreground/70">Start node</span>
            <input
              type="text"
              value={startText}
              onChange={(e) => setStartText(e.target.value)}
              aria-label="Start node"
              className="w-full rounded-lg border border-border bg-background px-3 py-1.5 font-mono text-xs"
            />
          </label>
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
          <label
            className={
              rendererType === "array"
                ? "sm:col-span-3 space-y-1 text-xs"
                : "sm:col-span-4 space-y-1 text-xs"
            }
          >
            <span className="text-foreground/70">
              Array values (comma-separated, 2–20 integers)
            </span>
            <input
              type="text"
              value={arrayText}
              onChange={(e) => setArrayText(e.target.value)}
              aria-label="Array values"
              className="w-full rounded-lg border border-border bg-background px-3 py-1.5 font-mono text-xs"
            />
          </label>
          {rendererType === "array" && (
            <label className="space-y-1 text-xs">
              <span className="text-foreground/70">Target</span>
              <input
                type="text"
                value={targetText}
                onChange={(e) => setTargetText(e.target.value)}
                aria-label="Search target"
                className="w-full rounded-lg border border-border bg-background px-3 py-1.5 font-mono text-xs"
              />
            </label>
          )}
        </div>
      )}

      {error && (
        <div
          role="alert"
          className="flex flex-wrap items-center justify-between gap-2 p-2.5 rounded-lg bg-red-500/10 border border-red-500/30 text-xs text-red-300"
        >
          <span>{error}</span>
          {needsSort && (
            <button
              type="button"
              onClick={handleSortForMe}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded bg-primary text-primary-foreground font-medium"
            >
              <ArrowUpDown className="h-3 w-3" />
              <span>Sort for me</span>
            </button>
          )}
        </div>
      )}

      <div className="flex justify-end">
        <button
          type="button"
          onClick={() => handleApply()}
          className="px-3.5 py-1.5 rounded-lg bg-primary text-primary-foreground text-xs font-semibold hover:opacity-90"
        >
          Apply Input
        </button>
      </div>
    </div>
  );
}
