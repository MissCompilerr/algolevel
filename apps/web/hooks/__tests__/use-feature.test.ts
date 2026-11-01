import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useFeature, useFeatures } from "../use-feature";
import { apiClient } from "@/lib/api-client";
import React from "react";

vi.mock("@/lib/api-client", () => ({
  apiClient: vi.fn(),
}));

describe("useFeature", () => {
  let queryClient: QueryClient;

  beforeEach(() => {
    vi.clearAllMocks();
    queryClient = new QueryClient({
      defaultOptions: {
        queries: {
          retry: false,
        },
      },
    });
  });

  const wrapper = ({ children }: { children: React.ReactNode }) =>
    React.createElement(QueryClientProvider, { client: queryClient }, children);

  it("resolves feature flag state from backend", async () => {
    vi.mocked(apiClient).mockResolvedValueOnce({
      success: true,
      data: {
        "python-trace-visualizer": true,
        "quiz-mode": false,
      },
    });

    const { result } = renderHook(() => useFeatures(), { wrapper });

    await waitFor(() => expect(result.current.isSuccess).toBe(true));

    expect(result.current.data).toEqual({
      "python-trace-visualizer": true,
      "quiz-mode": false,
    });
  });

  it("returns default value when flag is missing", () => {
    const { result } = renderHook(() => useFeature("non-existent-feature", false), { wrapper });
    expect(result.current).toBe(false);
  });
});
