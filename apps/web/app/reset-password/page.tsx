"use client";

import { Suspense, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { AuthShell } from "@/components/auth/AuthShell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { type ApiEnvelope, authFetch } from "@/lib/auth-client";
import { type ResetPasswordFormValues, resetPasswordSchema } from "@/lib/auth-schemas";

function ResetPasswordForm() {
  const searchParams = useSearchParams();
  const initialToken = searchParams.get("token") || "";
  const [serverMessage, setServerMessage] = useState<string | null>(null);
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ResetPasswordFormValues>({
    resolver: zodResolver(resetPasswordSchema),
    defaultValues: { token: initialToken, newPassword: "", confirmPassword: "" },
  });

  const onSubmit = async (values: ResetPasswordFormValues) => {
    setServerError(null);
    setServerMessage(null);
    try {
      const res = await authFetch<ApiEnvelope<{ message: string }>>(
        "/api/v1/auth/reset-password",
        {
          method: "POST",
          body: JSON.stringify({ token: values.token, newPassword: values.newPassword }),
        },
        false
      );
      setServerMessage(res.data.message);
    } catch (err) {
      setServerError(err instanceof Error ? err.message : "Could not reset password");
    }
  };

  if (serverMessage) {
    return (
      <div className="space-y-4">
        <div
          className="rounded-lg border border-emerald-500/30 bg-emerald-500/10 p-4 text-sm text-emerald-300"
          role="status"
        >
          {serverMessage}
        </div>
        <Link href="/login" className="block">
          <Button className="w-full">Sign in with new password</Button>
        </Link>
      </div>
    );
  }

  return (
    <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
      {serverError && (
        <div
          className="rounded-lg border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-400"
          role="alert"
        >
          {serverError}
        </div>
      )}

      {!initialToken && (
        <div className="space-y-1.5">
          <label htmlFor="token" className="text-sm font-medium text-foreground/90">
            Reset Token
          </label>
          <Input id="token" type="text" placeholder="Paste reset token" {...register("token")} />
          {errors.token && <p className="text-xs text-red-400">{errors.token.message}</p>}
        </div>
      )}

      <div className="space-y-1.5">
        <label htmlFor="newPassword" className="text-sm font-medium text-foreground/90">
          New Password
        </label>
        <Input
          id="newPassword"
          type="password"
          autoComplete="new-password"
          placeholder="At least 10 characters"
          {...register("newPassword")}
        />
        {errors.newPassword && <p className="text-xs text-red-400">{errors.newPassword.message}</p>}
      </div>

      <div className="space-y-1.5">
        <label htmlFor="confirmPassword" className="text-sm font-medium text-foreground/90">
          Confirm New Password
        </label>
        <Input
          id="confirmPassword"
          type="password"
          autoComplete="new-password"
          {...register("confirmPassword")}
        />
        {errors.confirmPassword && (
          <p className="text-xs text-red-400">{errors.confirmPassword.message}</p>
        )}
      </div>

      <Button type="submit" className="w-full" disabled={isSubmitting}>
        {isSubmitting ? "Resetting password..." : "Update password"}
      </Button>
    </form>
  );
}

export default function ResetPasswordPage() {
  return (
    <AuthShell title="Set a new password" description="Choose a strong password for your account.">
      <Suspense fallback={<div className="text-sm text-foreground/60">Loading...</div>}>
        <ResetPasswordForm />
      </Suspense>
    </AuthShell>
  );
}
