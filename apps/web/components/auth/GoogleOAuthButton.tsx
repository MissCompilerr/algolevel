"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { type ApiEnvelope, authFetch } from "@/lib/auth-client";

export function GoogleOAuthButton({ label = "Continue with Google" }: { label?: string }) {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleClick = async () => {
    setLoading(true);
    setError(null);
    try {
      const state =
        typeof crypto !== "undefined" && crypto.randomUUID
          ? crypto.randomUUID()
          : String(Date.now());
      const res = await authFetch<ApiEnvelope<{ url: string }>>(
        `/api/v1/auth/oauth2/google/url?state=${encodeURIComponent(state)}`,
        { method: "GET" },
        false
      );
      window.location.href = res.data.url;
    } catch (err) {
      const msg = err instanceof Error ? err.message : "";
      if (msg.toLowerCase().includes("not configured")) {
        setError(
          "Google Sign-In is disabled in this environment — please use email & password."
        );
      } else {
        setError(msg || "Google sign-in is unavailable");
      }
      setLoading(false);
    }
  };

  return (
    <div className="space-y-2">
      <Button
        type="button"
        variant="outline"
        className="w-full"
        onClick={handleClick}
        disabled={loading}
      >
        {loading ? "Redirecting to Google..." : label}
      </Button>
      {error && (
        <p className="text-xs text-red-400 text-center" role="alert">
          {error}
        </p>
      )}
    </div>
  );
}
