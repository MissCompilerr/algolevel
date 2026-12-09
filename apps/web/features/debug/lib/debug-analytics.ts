import { enqueueAnalyticsEvent } from "@/lib/analytics-queue";
import type { SupportedLanguage } from "@/features/content";

export type DebugAnalyticsEvent = "debug_run" | "debug_error" | "divergence_shown";

export async function trackDebugEvent(
  eventName: DebugAnalyticsEvent,
  properties: Record<string, unknown>
): Promise<void> {
  enqueueAnalyticsEvent(eventName, properties, true);
}

export function encodeSnippetToHash(lang: SupportedLanguage, code: string): string {
  const payload = JSON.stringify({ lang, code });
  const bytes = new TextEncoder().encode(payload);
  let binary = "";
  for (let i = 0; i < bytes.length; i += 1) {
    binary += String.fromCharCode(bytes[i]!);
  }
  return `#snippet=${encodeURIComponent(btoa(binary))}`;
}

export function decodeSnippetFromHash(
  hash: string
): { lang: SupportedLanguage; code: string } | null {
  if (!hash.startsWith("#snippet=")) return null;
  try {
    const raw = decodeURIComponent(hash.slice("#snippet=".length));
    const binary = atob(raw);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i += 1) {
      bytes[i] = binary.charCodeAt(i);
    }
    const decoded = JSON.parse(new TextDecoder().decode(bytes)) as {
      lang?: unknown;
      code?: unknown;
    };
    if (
      (decoded.lang === "python" || decoded.lang === "java" || decoded.lang === "cpp") &&
      typeof decoded.code === "string"
    ) {
      return { lang: decoded.lang, code: decoded.code };
    }
    return null;
  } catch {
    return null;
  }
}
