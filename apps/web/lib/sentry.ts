/**
 * Sentry SDK Error Tracking Placeholder
 * Disabled unless NEXT_PUBLIC_SENTRY_DSN is populated.
 */
export function initSentry() {
  const dsn = process.env.NEXT_PUBLIC_SENTRY_DSN;
  if (!dsn) {
    // Sentry disabled unless DSN is explicitly populated
    return;
  }
  console.info("[Sentry] Error tracking initialized with configured DSN.");
}

export function captureException(error: unknown) {
  if (process.env.NEXT_PUBLIC_SENTRY_DSN) {
    console.error("[Sentry captured]", error);
  }
}

