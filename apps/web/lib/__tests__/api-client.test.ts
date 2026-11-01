import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { apiClient, ApiError, ProblemDetail } from "../api-client";

describe("apiClient", () => {
  const originalFetch = global.fetch;

  beforeEach(() => {
    vi.restoreAllMocks();
  });

  afterEach(() => {
    global.fetch = originalFetch;
  });

  it("should perform successful GET and inject X-Request-Id", async () => {
    const mockData = { success: true, data: { status: "UP" } };
    let capturedHeaders: Headers | undefined;

    global.fetch = vi.fn().mockImplementation((url, init) => {
      capturedHeaders = new Headers(init?.headers);
      return Promise.resolve({
        ok: true,
        status: 200,
        json: () => Promise.resolve(mockData),
      } as Response);
    });

    const result = await apiClient<typeof mockData>("/api/v1/ping");

    expect(result).toEqual(mockData);
    expect(capturedHeaders).toBeDefined();
    expect(capturedHeaders?.get("X-Request-Id")).toBeTruthy();
    expect(capturedHeaders?.get("Accept")).toBe("application/json");
  });

  it("should normalize RFC 7807 ProblemDetail into ApiError on 4xx/5xx", async () => {
    const problem: ProblemDetail = {
      type: "https://algolevel.com/errors/not-found",
      title: "Resource Not Found",
      status: 404,
      detail: "Algorithm 'unknown-slug' does not exist",
    };

    global.fetch = vi.fn().mockResolvedValue({
      ok: false,
      status: 404,
      json: () => Promise.resolve(problem),
    } as Response);

    await expect(apiClient("/api/v1/unknown")).rejects.toThrowError(ApiError);

    try {
      await apiClient("/api/v1/unknown");
    } catch (err) {
      const apiError = err as ApiError;
      expect(apiError.status).toBe(404);
      expect(apiError.message).toBe("Algorithm 'unknown-slug' does not exist");
      expect(apiError.problem).toEqual(problem);
    }
  });

  it("should fallback gracefully if error response is not JSON", async () => {
    global.fetch = vi.fn().mockResolvedValue({
      ok: false,
      status: 502,
      json: () => Promise.reject(new Error("Invalid JSON")),
    } as Response);

    await expect(apiClient("/api/v1/bad-gateway")).rejects.toThrow(
      "Request failed with status 502"
    );
  });
});

