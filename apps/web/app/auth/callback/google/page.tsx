"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { AuthShell } from "@/components/auth/AuthShell";
import { useAuth } from "@/components/auth/AuthProvider";
import { Button } from "@/components/ui/button";

function GoogleCallbackContent() {
  const searchParams = useSearchParams();
  const router = useRouter();
  const { loginWithGoogleCode } = useAuth();
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const code = searchParams.get("code");
    const oauthError = searchParams.get("error");
    if (oauthError) {
      setError("Google sign-in was cancelled or denied.");
      return;
    }
    if (!code) {
      setError("Missing authorization code from Google.");
      return;
    }
    let active = true;
    (async () => {
      try {
        await loginWithGoogleCode(code, `${window.location.origin}/auth/callback/google`);
        if (active) {
          router.replace("/");
        }
      } catch (err) {
        if (active) {
          setError(err instanceof Error ? err.message : "Google sign-in failed");
        }
      }
    })();
    return () => {
      active = false;
    };
  }, [searchParams, loginWithGoogleCode, router]);

  if (error) {
    return (
      <div className="space-y-4">
        <div
          className="rounded-lg border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-400"
          role="alert"
        >
          {error}
        </div>
        <Link href="/login" className="block">
          <Button className="w-full">Back to Sign in</Button>
        </Link>
      </div>
    );
  }

  return <p className="text-sm text-foreground/70">Completing Google sign-in...</p>;
}

export default function GoogleCallbackPage() {
  return (
    <AuthShell title="Google Sign-In" description="Connecting your Google account to AlgoLevel.">
      <Suspense fallback={<div className="text-sm text-foreground/60">Loading...</div>}>
        <GoogleCallbackContent />
      </Suspense>
    </AuthShell>
  );
}
