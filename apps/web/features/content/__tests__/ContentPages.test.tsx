import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import MapPage from "@/app/map/page";
import AlgorithmDetailPage from "@/app/algorithms/[slug]/page";
import * as contentHooks from "../hooks/useContentApi";

vi.mock("next/navigation", () => ({
  useParams: () => ({ slug: "binary-search" }),
}));

describe("Content Pages", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("renders /map with DSA and DAA worlds and level links", () => {
    vi.spyOn(contentHooks, "useWorldsWithLevels").mockReturnValue({
      data: [
        {
          world: {
            slug: "dsa",
            title: "Data Structures & Algorithms",
            description: "Core structures",
            sortOrder: 1,
          },
          levels: [
            {
              slug: "binary-search",
              title: "Binary Search",
              algorithmSlug: "binary-search",
              category: "Searching",
              difficulty: "beginner",
              sortOrder: 1,
              prerequisites: [],
            },
          ],
        },
        {
          world: {
            slug: "daa",
            title: "Design & Analysis of Algorithms",
            description: "Paradigms",
            sortOrder: 2,
          },
          levels: [
            {
              slug: "merge-sort",
              title: "Merge Sort",
              algorithmSlug: "merge-sort",
              category: "Divide and Conquer",
              difficulty: "intermediate",
              sortOrder: 1,
              prerequisites: ["binary-search"],
            },
          ],
        },
      ],
      error: null,
      isLoading: false,
      isError: false,
      isFetching: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof contentHooks.useWorldsWithLevels>);

    render(<MapPage />);

    expect(screen.getByText("Algorithm Map")).toBeInTheDocument();
    expect(screen.getByText("Data Structures & Algorithms")).toBeInTheDocument();
    expect(screen.getByText("Design & Analysis of Algorithms")).toBeInTheDocument();
    expect(screen.getByText("Binary Search")).toBeInTheDocument();
    expect(screen.getByText("Merge Sort")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Binary Search/i })).toHaveAttribute(
      "href",
      "/algorithms/binary-search"
    );
  });

  it("renders /map error state when loading fails", () => {
    vi.spyOn(contentHooks, "useWorldsWithLevels").mockReturnValue({
      data: undefined,
      error: new Error("Failed to load worlds (HTTP 503)"),
      isLoading: false,
      isError: true,
      isFetching: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof contentHooks.useWorldsWithLevels>);

    render(<MapPage />);

    expect(screen.getByText("Could not load learning worlds")).toBeInTheDocument();
    expect(screen.getByText(/HTTP 503/)).toBeInTheDocument();
  });

  it("renders /algorithms/[slug] with complexity, code tabs, and language notes", () => {
    vi.spyOn(contentHooks, "useAlgorithmDetail").mockReturnValue({
      data: {
        slug: "binary-search",
        title: "Binary Search",
        worldSlug: "dsa",
        category: "Searching",
        difficulty: "beginner",
        versionNumber: 1,
        reviewedBy: "Shivani",
        concept: {
          summary: "Halves a sorted array.",
          intuition: "Compare middle element with target.",
          real_world_uses: ["B-tree index search"],
          complexity: {
            best: "O(1)",
            average: "O(log n)",
            worst: "O(log n)",
            space: "O(1)",
            recurrence: "T(n) = T(n/2) + O(1)",
          },
          common_mistakes: ["Using on unsorted array"],
        },
        code: {
          python: {
            source: "def binary_search(nums, target):\n    return -1",
            line_explanations: { "1": "Function header" },
            line_map: { init: 1 },
          },
          java: {
            source: "public class Solution { }",
            line_explanations: {},
            line_map: { init: 1 },
          },
          cpp: {
            source: "int binarySearch() { return -1; }",
            line_explanations: {},
            line_map: { init: 1 },
          },
        },
        learnInLanguages: {
          python: {
            title: "Python bisect module",
            notes: "Use bisect_left",
            standard_library: "bisect.bisect_left",
            gotchas: ["Returns insertion index"],
          },
          java: {
            title: "Java Arrays.binarySearch",
            notes: "Avoid (lo + hi) / 2 overflow",
            standard_library: "Arrays.binarySearch",
            gotchas: ["Negative insertion point"],
          },
          cpp: {
            title: "C++ std::lower_bound",
            notes: "Returns iterator",
            standard_library: "std::lower_bound",
            gotchas: ["Unsigned size_t underflow"],
          },
        },
      },
      error: null,
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof contentHooks.useAlgorithmDetail>);

    render(<AlgorithmDetailPage />);

    expect(screen.getByText("Binary Search")).toBeInTheDocument();
    expect(screen.getAllByText("O(log n)")).toHaveLength(2);
    expect(screen.getByText("Python bisect module")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("tab", { name: "Java" }));
    expect(screen.getByText("Java Arrays.binarySearch")).toBeInTheDocument();
  });

  it("renders 404 state for unknown algorithm slug", () => {
    vi.spyOn(contentHooks, "useAlgorithmDetail").mockReturnValue({
      data: undefined,
      error: new contentHooks.ContentNotFoundError("unknown-algo"),
      isLoading: false,
      isError: true,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof contentHooks.useAlgorithmDetail>);

    render(<AlgorithmDetailPage />);

    expect(screen.getByText(/404 — Algorithm Not Found/i)).toBeInTheDocument();
  });
});
