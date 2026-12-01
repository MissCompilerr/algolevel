import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  authFetch,
  clearInMemorySession,
  getAccessToken,
  setAccessToken,
  silentRefresh,
} from "../auth-client";

describe("auth-client", () => {
  beforeEach(() => {
    clearInMemorySession();
    vi.restoreAllMocks();
    localStorage.clear();
  });

  it("keeps access token in memory only and never writes to localStorage", () => {
    setAccessToken("in-memory-jwt");
    expect(getAccessToken()).toBe("in-memory-jwt");
    expect(localStorage.length).toBe(0);
  });

  it("silently refreshes on 401 and retries the original request", async () => {
    setAccessToken("expired-jwt");
    document.cookie = "XSRF-TOKEN=csrf-123; Path=/";

    const fetchMock = vi
      .spyOn(globalThis, "fetch")
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ title: "Unauthorized", status: 401 }), {
          status: 401,
          headers: { "Content-Type": "application/problem+json" },
        })
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            success: true,
            message: "Success",
            data: {
              accessToken: "fresh-jwt",
              tokenType: "Bearer",
              expiresInSeconds: 900,
              user: {
                id: "u1",
                email: "a@example.com",
                username: "alice",
                emailVerified: true,
                active: true,
                roles: ["STUDENT"],
                createdAt: new Date().toISOString(),
              },
            },
            timestamp: new Date().toISOString(),
          }),
          { status: 200, headers: { "Content-Type": "application/json" } }
        )
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            success: true,
            message: "Success",
            data: { id: "u1", username: "alice" },
            timestamp: new Date().toISOString(),
          }),
          { status: 200, headers: { "Content-Type": "application/json" } }
        )
      );

    const res = await authFetch<{ success: boolean; data: { username: string } }>(
      "/api/v1/users/me"
    );

    expect(res.data.username).toBe("alice");
    expect(getAccessToken()).toBe("fresh-jwt");
    expect(fetchMock).toHaveBeenCalledTimes(3);
  });

  it("clears in-memory session if silentRefresh fails", async () => {
    setAccessToken("stale-jwt");
    document.cookie = "XSRF-TOKEN=csrf-123; Path=/";

    vi.spyOn(globalThis, "fetch").mockResolvedValueOnce(
      new Response(JSON.stringify({ title: "Unauthorized", status: 401 }), { status: 401 })
    );

    const result = await silentRefresh();
    expect(result).toBeNull();
    expect(getAccessToken()).toBeNull();
  });
});
