import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen } from "@testing-library/react";
import StatusPage from "@/app/status/page";
import * as useApiHealthModule from "../hooks/useApiHealth";

describe("StatusPage Component", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("renders connected state when API responds with UP", () => {
    vi.spyOn(useApiHealthModule, "useApiHealth").mockReturnValue({
      data: {
        success: true,
        data: {
          status: "UP",
          service: "algolevel-api",
          version: "v1",
        },
        timestamp: "2026-11-01T19:00:00Z",
      },
      error: null,
      isLoading: false,
      isError: false,
      isFetching: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useApiHealthModule.useApiHealth>);

    render(<StatusPage />);

    expect(screen.getByText("System Status")).toBeInTheDocument();
    expect(screen.getByText("API Connected")).toBeInTheDocument();
    expect(screen.getByText("algolevel-api")).toBeInTheDocument();
  });

  it("renders error state when API is unreachable", () => {
    vi.spyOn(useApiHealthModule, "useApiHealth").mockReturnValue({
      data: undefined,
      error: new Error("Failed to fetch from backend"),
      isLoading: false,
      isError: true,
      isFetching: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useApiHealthModule.useApiHealth>);

    render(<StatusPage />);

    expect(screen.getByText("API Unreachable")).toBeInTheDocument();
    expect(screen.getByText(/Failed to fetch from backend/i)).toBeInTheDocument();
  });
});

