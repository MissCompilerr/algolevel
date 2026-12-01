"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { AuthShell } from "@/components/auth/AuthShell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { type ApiEnvelope, authFetch } from "@/lib/auth-client";
import { type ForgotPasswordFormValues, forgotPasswordSchema } from "@/lib/auth-schemas";

function VerifyEmailContent() {
  const searchParams = useSearchParams();
  const token = searchParams.get("token");
  const [status, setStatus] = useState<"idle" | "verifying" | "verified" | "error">(
    token ? "verifying" : "idle"
  );
  const [message, setMessage] = useState<string | null>(null);
  const [resendMessage, setResendMessage] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ForgotPasswordFormValues>({
    resolver: zodResolver(forgotPasswordSchema),
  });

  useEffect(() => {
    if (!token) {
      return;
    }
    let active = true;
    (async () => {
      try {
        const res = await authFetch<ApiEnvelope<{ message: string }>>(
          "/api/v1/auth/verify-email",
          {
            method: "POST",
            body: JSON.stringify({ token }),
          },
          false
        );
        if (active) {
          setStatus("verified");
          setMessage(res.data.message);
        }
      } catch (err) {
        if (active) {
          setStatus("error");
          setMessage(err instanceof Error ? err.message : "Verification failed");
        }
      }
    })();
    return () => {
      active = false;
    };
  }, [token]);

  const onResend = async (values: ForgotPasswordFormValues) => {
    setResendMessage(null);
    try {
      const res = await authFetch<ApiEnvelope<{ message: string }>>(
        "/api/v1/auth/resend-verification",
        {
          method: "POST",
          body: JSON.stringify({ email: values.email }),
        },
        false
      );
      setResendMessage(res.data.message);
    } catch (err) {
      setResendMessage(err instanceof Error ? err.message : "Could not resend verification email");
    }
  };

  if (status === "verifying") {
    return <p className="text-sm text-foreground/70">Verifying your email address...</p>;
  }

  if (status === "verified") {
    return (
      <div className="space-y-4">
        <div
          className="rounded-lg border border-emerald-500/30 bg-emerald-500/10 p-4 text-sm text-emerald-300"
          role="status"
        >
          {message || "Email verified successfully."}
        </div>
        <Link href="/login" className="block">
          <Button className="w-full">Continue to Sign in</Button>
        </Link>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      {status === "error" && message && (
        <div
          className="rounded-lg border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-400"
          role="alert"
        >
          {message}
        </div>
      )}

      <form onSubmit={handleSubmit(onResend)} className="space-y-3" noValidate>
        <div className="space-y-1.5">
          <label htmlFor="email" className="text-sm font-medium text-foreground/90">
            Resend verification link
          </label>
          <Input id="email" type="email" placeholder="you@example.com" {...register("email")} />
          {errors.email && <p className="text-xs text-red-400">{errors.email.message}</p>}
        </div>
        <Button type="submit" variant="secondary" className="w-full" disabled={isSubmitting}>
          {isSubmitting ? "Sending..." : "Resend verification email"}
        </Button>
      </form>

      {resendMessage && (
        <p className="text-xs text-foreground/70 text-center" role="status">
          {resendMessage}
        </p>
      )}
    </div>
  );
}

export default function VerifyEmailPage() {
  return (
    <AuthShell
      title="Verify your email"
      description="Confirm your email address to activate sign in."
    >
      <Suspense fallback={<div className="text-sm text-foreground/60">Loading...</div>}>
        <VerifyEmailContent />
      </Suspense>
    </AuthShell>
  );
}
