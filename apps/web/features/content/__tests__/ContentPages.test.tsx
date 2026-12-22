import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import MapPage from "@/app/map/page";
import AlgorithmDetailPage from "@/app/algorithms/[slug]/page";
import * as contentHooks from "../hooks/useContentApi";
import * as progressHooks from "@/features/progress/hooks/useProgressApi";

vi.mock("next/navigation", () => ({
  useParams: () => ({ slug: "binary-search" }),
}));

describe("Content & Level Map Pages", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("renders /map winding road, list view toggle, continue banner, and guest prompt", () => {
    vi.spyOn(progressHooks, "useProgressMap").mockReturnValue({
      data: [
        {
          levelSlug: "binary-search",
          title: "Binary Search",
          algorithmSlug: "binary-search",
          category: "Searching",
          difficulty: "beginner",
          sortOrder: 1,
          prerequisites: [],
          status: "COMPLETED",
          stars: 2,
          bestScore: 100,
          nextStep: "completed",
          comingSoon: false,
          contentUpdated: false,
        },
        {
          levelSlug: "bfs",
          title: "Breadth-First Search",
          algorithmSlug: "bfs",
          category: "Graphs",
          difficulty: "beginner",
          sortOrder: 2,
          prerequisites: [],
          status: "UNLOCKED",
          stars: 0,
          bestScore: 0,
          nextStep: "concept",
          comingSoon: false,
          contentUpdated: false,
        },
      ],
      error: null,
      isLoading: false,
      isError: false,
      isFetching: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof progressHooks.useProgressMap>);

    vi.spyOn(progressHooks, "useContinueProgress").mockReturnValue({
      data: {
        hasProgress: true,
        algorithmSlug: "bfs",
        title: "Breadth-First Search",
        worldSlug: "dsa",
        nextStage: "concept",
        stars: 0,
        status: "UNLOCKED",
      },
    } as unknown as ReturnType<typeof progressHooks.useContinueProgress>);

    render(<MapPage />);

    expect(screen.getByText("Algorithm Map")).toBeInTheDocument();
    expect(screen.getByText(/Continue Where You Left Off/i)).toBeInTheDocument();
    expect(screen.getByText(/Sign up to keep your stars/i)).toBeInTheDocument();

    // Open popover for Binary Search
    fireEvent.click(
      screen.getByRole("button", { name: "Binary Search, level 1, 2 stars, completed" })
    );
    expect(screen.getByRole("dialog", { name: "Binary Search details" })).toBeInTheDocument();

    // Switch to accessible List View
    fireEvent.click(screen.getByRole("button", { name: "Switch to list view" }));
    expect(screen.getByRole("list", { name: "DSA level list" })).toBeInTheDocument();
  });

  it("renders /map error state when loading fails", () => {
    vi.spyOn(progressHooks, "useProgressMap").mockReturnValue({
      data: undefined,
      error: new Error("Failed to load map (HTTP 503)"),
      isLoading: false,
      isError: true,
      isFetching: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof progressHooks.useProgressMap>);

    vi.spyOn(progressHooks, "useContinueProgress").mockReturnValue({
      data: undefined,
    } as unknown as ReturnType<typeof progressHooks.useContinueProgress>);

    render(<MapPage />);

    expect(screen.getByText("Could not load learning worlds")).toBeInTheDocument();
    expect(screen.getByText(/HTTP 503/)).toBeInTheDocument();
  });

  it("renders /algorithms/[slug] with complexity, code tabs, and language notes", () => {
    vi.spyOn(progressHooks, "useAlgorithmRoadmap").mockReturnValue({
      data: undefined,
      isLoading: false,
    } as unknown as ReturnType<typeof progressHooks.useAlgorithmRoadmap>);
    vi.spyOn(progressHooks, "useCompleteStage").mockReturnValue({
      mutate: vi.fn(),
    } as unknown as ReturnType<typeof progressHooks.useCompleteStage>);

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

    fireEvent.click(screen.getByTestId("workspace-tab-concept"));
    expect(screen.getAllByText("O(log n)").length).toBeGreaterThanOrEqual(2);

    fireEvent.click(screen.getByTestId("workspace-tab-code"));
    expect(screen.getByText("Python bisect module")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("tab", { name: "Java" }));
    expect(screen.getByText("Java Arrays.binarySearch")).toBeInTheDocument();
  });

  it("renders 404 state for unknown algorithm slug", () => {
    vi.spyOn(progressHooks, "useAlgorithmRoadmap").mockReturnValue({
      data: undefined,
      isLoading: false,
    } as unknown as ReturnType<typeof progressHooks.useAlgorithmRoadmap>);
    vi.spyOn(progressHooks, "useCompleteStage").mockReturnValue({
      mutate: vi.fn(),
    } as unknown as ReturnType<typeof progressHooks.useCompleteStage>);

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
