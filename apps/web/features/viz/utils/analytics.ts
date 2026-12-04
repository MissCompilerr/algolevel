import { env } from "@/lib/env";

export type VizAnalyticsEvent =
  "viz_opened" | "viz_played" | "viz_completed" | "input_customized" | "step_scrubbed";

function getAnonymousId(): string {
  if (typeof window === "undefined") return "anon-ssr";
  const key = "algolevel_anon_id";
  let existing = window.localStorage.getItem(key);
  if (!existing) {
    existing =
      typeof crypto !== "undefined" && crypto.randomUUID
        ? crypto.randomUUID()
        : `anon-${Date.now()}`;
    window.localStorage.setItem(key, existing);
  }
  return existing;
}

export function trackVizEvent(
  eventName: VizAnalyticsEvent,
  properties: Record<string, unknown> = {}
): void {
  if (typeof window === "undefined") return;
  const payload = JSON.stringify({
    eventName,
    anonymousId: getAnonymousId(),
    timestamp: new Date().toISOString(),
    properties,
  });

  const url = `${env.NEXT_PUBLIC_API_URL}/api/v1/analytics/events`;
  try {
    if (typeof navigator !== "undefined" && typeof navigator.sendBeacon === "function") {
      navigator.sendBeacon(url, new Blob([payload], { type: "application/json" }));
    } else if (typeof fetch === "function") {
      void fetch(url, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: payload,
        keepalive: true,
      }).catch(() => undefined);
    }
  } catch {
    // Guest analytics must never interrupt visualization playback
  }
}
