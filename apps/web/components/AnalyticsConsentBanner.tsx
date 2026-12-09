"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { getAnalyticsConsent, setAnalyticsConsent } from "@/lib/analytics-queue";

export function AnalyticsConsentBanner() {
  const [visible, setVisible] = useState(false);

  useEffect(() => {
    if (getAnalyticsConsent() === null) {
      setVisible(true);
    }
  }, []);

  if (!visible) return null;

  return (
    <aside
      role="region"
      aria-label="Analytics consent"
      className="fixed bottom-4 left-4 right-4 z-50 mx-auto max-w-2xl rounded-xl border border-slate-700 bg-slate-900/95 p-4 text-sm text-slate-100 shadow-2xl backdrop-blur"
    >
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <p className="text-slate-300">
          AlgoLevel collects pseudonymous learning events (no names, emails, or code snippets) to
          improve algorithm lessons.{" "}
          <Link href="/privacy" className="underline text-sky-400 hover:text-sky-300">
            Privacy Policy
          </Link>
        </p>
        <div className="flex shrink-0 gap-2">
          <button
            type="button"
            onClick={() => {
              setAnalyticsConsent("declined");
              setVisible(false);
            }}
            className="rounded-lg border border-slate-600 px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-800"
          >
            Decline
          </button>
          <button
            type="button"
            onClick={() => {
              setAnalyticsConsent("accepted");
              setVisible(false);
            }}
            className="rounded-lg bg-sky-500 px-3 py-1.5 text-xs font-semibold text-slate-950 hover:bg-sky-400"
          >
            Accept
          </button>
        </div>
      </div>
    </aside>
  );
}
