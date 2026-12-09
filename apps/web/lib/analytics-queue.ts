import { resolveApiUrl } from "@/lib/api-client";

export type AnalyticsConsentState = "accepted" | "declined" | null;

export interface QueuedAnalyticsEvent {
  eventName: string;
  anonymousId?: string;
  properties: Record<string, unknown>;
  eventId: string;
  sessionId: string;
  schemaVersion: 1;
  clientOccurredAt: string;
}

const CONSENT_KEY = "algolevel_analytics_consent";
const SESSION_ID_KEY = "algolevel_session_id";
const SESSION_ACTIVE_KEY = "algolevel_session_last_active";
const BUFFER_KEY = "algolevel_analytics_buffer";
const ANON_ID_KEY = "algolevel_anon_id";

const SESSION_IDLE_MS = 30 * 60 * 1000;
const MAX_BUFFER_SIZE = 100;
const BATCH_SIZE = 10;

let memoryQueue: QueuedAnalyticsEvent[] = [];
let flushTimer: ReturnType<typeof setTimeout> | null = null;
let initialized = false;

function generateUuid(): string {
  if (typeof crypto !== "undefined" && typeof crypto.randomUUID === "function") {
    return crypto.randomUUID();
  }
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  bytes[6] = (bytes[6]! & 0x0f) | 0x40;
  bytes[8] = (bytes[8]! & 0x3f) | 0x80;
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

export function getAnalyticsConsent(): AnalyticsConsentState {
  if (typeof window === "undefined") return null;
  const val = window.localStorage.getItem(CONSENT_KEY);
  if (val === "accepted" || val === "declined") return val;
  return null;
}

export function setAnalyticsConsent(state: "accepted" | "declined"): void {
  if (typeof window === "undefined") return;
  window.localStorage.setItem(CONSENT_KEY, state);
  if (state === "declined") {
    memoryQueue = [];
    window.localStorage.removeItem(BUFFER_KEY);
    if (flushTimer) {
      clearTimeout(flushTimer);
      flushTimer = null;
    }
  } else {
    void flushAnalyticsQueue();
  }
}

export function getOrRotateSessionId(nowMs = Date.now()): string {
  if (typeof window === "undefined") return generateUuid();
  const existingId = window.localStorage.getItem(SESSION_ID_KEY);
  const lastActiveRaw = window.localStorage.getItem(SESSION_ACTIVE_KEY);
  const lastActive = lastActiveRaw ? Number(lastActiveRaw) : 0;

  if (!existingId || !lastActive || nowMs - lastActive > SESSION_IDLE_MS) {
    const nextId = generateUuid();
    window.localStorage.setItem(SESSION_ID_KEY, nextId);
    window.localStorage.setItem(SESSION_ACTIVE_KEY, String(nowMs));
    return nextId;
  }
  window.localStorage.setItem(SESSION_ACTIVE_KEY, String(nowMs));
  return existingId;
}

function loadOfflineBuffer(): QueuedAnalyticsEvent[] {
  if (typeof window === "undefined") return [];
  try {
    const raw = window.localStorage.getItem(BUFFER_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function saveOfflineBuffer(items: QueuedAnalyticsEvent[]): void {
  if (typeof window === "undefined") return;
  try {
    const capped = items.slice(-MAX_BUFFER_SIZE);
    window.localStorage.setItem(BUFFER_KEY, JSON.stringify(capped));
  } catch {
    // Ignore storage quota errors
  }
}

function ensureLifecycleHooks(): void {
  if (initialized || typeof window === "undefined") return;
  initialized = true;
  const onLeave = () => {
    flushWithBeacon();
  };
  window.addEventListener("pagehide", onLeave);
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "hidden") {
      flushWithBeacon();
    }
  });
}

export function enqueueAnalyticsEvent(
  eventName: string,
  properties: Record<string, unknown> = {},
  immediate = false
): QueuedAnalyticsEvent | null {
  if (typeof window === "undefined") return null;
  if (getAnalyticsConsent() === "declined") {
    return null;
  }
  ensureLifecycleHooks();

  const anonymousId = window.localStorage.getItem(ANON_ID_KEY) ?? undefined;
  const event: QueuedAnalyticsEvent = {
    eventName,
    anonymousId,
    properties,
    eventId: generateUuid(),
    sessionId: getOrRotateSessionId(),
    schemaVersion: 1,
    clientOccurredAt: new Date().toISOString(),
  };

  memoryQueue.push(event);
  if (memoryQueue.length > MAX_BUFFER_SIZE) {
    memoryQueue = memoryQueue.slice(-MAX_BUFFER_SIZE);
  }
  saveOfflineBuffer(memoryQueue);

  if (immediate || memoryQueue.length >= BATCH_SIZE) {
    if (flushTimer) {
      clearTimeout(flushTimer);
      flushTimer = null;
    }
    void flushAnalyticsQueue();
  } else if (!flushTimer) {
    flushTimer = setTimeout(() => {
      flushTimer = null;
      void flushAnalyticsQueue();
    }, 1500);
  }

  return event;
}

export function flushWithBeacon(): void {
  if (typeof window === "undefined" || getAnalyticsConsent() === "declined") return;
  const pending = memoryQueue.length > 0 ? [...memoryQueue] : loadOfflineBuffer();
  if (pending.length === 0) return;

  const chunk = pending.slice(0, 25);
  if (typeof navigator !== "undefined" && typeof navigator.sendBeacon === "function") {
    const blob = new Blob([JSON.stringify({ events: chunk })], {
      type: "application/json",
    });
    const ok = navigator.sendBeacon(resolveApiUrl("/api/v1/analytics/events/batch"), blob);
    if (ok) {
      memoryQueue = pending.slice(chunk.length);
      saveOfflineBuffer(memoryQueue);
    }
  }
}

export async function flushAnalyticsQueue(attempt = 0): Promise<boolean> {
  if (typeof window === "undefined" || getAnalyticsConsent() === "declined") return false;
  if (memoryQueue.length === 0) {
    memoryQueue = loadOfflineBuffer();
  }
  if (memoryQueue.length === 0) return true;

  const batch = memoryQueue.slice(0, BATCH_SIZE);
  try {
    const res = await fetch(resolveApiUrl("/api/v1/analytics/events/batch"), {
      method: "POST",
      credentials: "include",
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json",
      },
      body: JSON.stringify({ events: batch }),
    });
    if (res.ok || res.status === 400) {
      // Drop sent or permanently invalid batch
      memoryQueue = memoryQueue.slice(batch.length);
      saveOfflineBuffer(memoryQueue);
      if (memoryQueue.length > 0) {
        return flushAnalyticsQueue(0);
      }
      return true;
    }
  } catch {
    // Offline or transient error -> retry with backoff
  }

  if (attempt < 2) {
    const delayMs = 500 * Math.pow(3, attempt);
    await new Promise((r) => setTimeout(r, delayMs));
    return flushAnalyticsQueue(attempt + 1);
  }
  saveOfflineBuffer(memoryQueue);
  return false;
}

export function resetAnalyticsQueueForTest(): void {
  memoryQueue = [];
  if (flushTimer) {
    clearTimeout(flushTimer);
    flushTimer = null;
  }
}
