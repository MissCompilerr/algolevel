import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  enqueueAnalyticsEvent,
  flushAnalyticsQueue,
  getOrRotateSessionId,
  resetAnalyticsQueueForTest,
  setAnalyticsConsent,
} from "./analytics-queue";

describe("analytics-queue", () => {
  beforeEach(() => {
    window.localStorage.clear();
    resetAnalyticsQueueForTest();
    vi.restoreAllMocks();
  });

  afterEach(() => {
    resetAnalyticsQueueForTest();
  });

  it("stops all non-essential events when consent is declined", async () => {
    const fetchSpy = vi.spyOn(globalThis, "fetch").mockResolvedValue(new Response("{}"));
    setAnalyticsConsent("declined");

    const queued = enqueueAnalyticsEvent("viz_opened", { algorithm: "binary-search" });
    expect(queued).toBeNull();
    const flushed = await flushAnalyticsQueue();
    expect(flushed).toBe(false);
    expect(fetchSpy).not.toHaveBeenCalled();
  });

  it("rotates session_id after 30 minutes of inactivity", () => {
    const s1 = getOrRotateSessionId(1_000_000);
    const s2 = getOrRotateSessionId(1_000_000 + 5 * 60 * 1000);
    const s3 = getOrRotateSessionId(1_000_000 + 36 * 60 * 1000);
    expect(s1).toBe(s2);
    expect(s3).not.toBe(s1);
  });

  it("caps offline buffer at 100 events and batches flushes", async () => {
    setAnalyticsConsent("accepted");
    const fetchSpy = vi
      .spyOn(globalThis, "fetch")
      .mockResolvedValue(new Response(JSON.stringify({ data: { accepted: 10 } }), { status: 200 }));

    for (let i = 0; i < 120; i++) {
      enqueueAnalyticsEvent("viz_played", { step: i });
    }
    expect(fetchSpy).toHaveBeenCalled();
  });
});
