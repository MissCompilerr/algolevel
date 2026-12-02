"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { AppHeader } from "@/components/layout/AppHeader";
import { useAuth } from "@/components/auth/AuthProvider";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { type ProfileFormValues, profileSchema } from "@/lib/auth-schemas";

export default function SettingsPage() {
  const { user, isLoading, isAuthenticated, updateProfile, logoutAll } = useAuth();
  const router = useRouter();
  const [savedMessage, setSavedMessage] = useState<string | null>(null);
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<ProfileFormValues>({
    resolver: zodResolver(profileSchema),
  });

  useEffect(() => {
    if (!isLoading && !isAuthenticated) {
      router.replace("/login?next=/settings");
    }
  }, [isLoading, isAuthenticated, router]);

  useEffect(() => {
    if (user) {
      reset({ username: user.username, preferredLanguage: "python" });
    }
  }, [user, reset]);

  const onSubmit = async (values: ProfileFormValues) => {
    setSavedMessage(null);
    setServerError(null);
    try {
      await updateProfile({
        username: values.username,
        ...(values.displayName ? { displayName: values.displayName } : {}),
        ...(values.preferredLanguage ? { preferredLanguage: values.preferredLanguage } : {}),
      });
      setSavedMessage("Profile updated.");
    } catch (err) {
      setServerError(err instanceof Error ? err.message : "Could not update profile");
    }
  };

  const handleLogoutAll = async () => {
    await logoutAll();
    router.push("/login");
  };

  if (isLoading || !user) {
    return (
      <div className="min-h-screen flex flex-col">
        <AppHeader />
        <main className="flex-1 flex items-center justify-center text-sm text-foreground/60">
          Loading account settings...
        </main>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex flex-col">
      <AppHeader />
      <main className="flex-1 max-w-2xl w-full mx-auto px-6 py-10 space-y-6">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Account Settings</h1>
          <p className="text-sm text-foreground/60">{user.email}</p>
        </div>

        <Card>
          <CardHeader>
            <CardTitle>Profile</CardTitle>
            <CardDescription>Update your public handle and preferred language.</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
              {savedMessage && (
                <div
                  className="rounded-lg border border-emerald-500/30 bg-emerald-500/10 p-3 text-sm text-emerald-300"
                  role="status"
                >
                  {savedMessage}
                </div>
              )}
              {serverError && (
                <div
                  className="rounded-lg border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-400"
                  role="alert"
                >
                  {serverError}
                </div>
              )}

              <div className="space-y-1.5">
                <label htmlFor="username" className="text-sm font-medium text-foreground/90">
                  Username
                </label>
                <Input id="username" type="text" {...register("username")} />
                {errors.username && (
                  <p className="text-xs text-red-400">{errors.username.message}</p>
                )}
              </div>

              <div className="space-y-1.5">
                <label
                  htmlFor="preferredLanguage"
                  className="text-sm font-medium text-foreground/90"
                >
                  Preferred Language
                </label>
                <select
                  id="preferredLanguage"
                  className="flex h-10 w-full rounded-lg border border-border bg-input/60 px-3 py-2 text-sm text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
                  {...register("preferredLanguage")}
                >
                  <option value="python">Python</option>
                  <option value="java">Java</option>
                  <option value="cpp">C++</option>
                </select>
              </div>

              <Button type="submit" disabled={isSubmitting}>
                {isSubmitting ? "Saving..." : "Save changes"}
              </Button>
            </form>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Sessions</CardTitle>
            <CardDescription>Revoke all active refresh tokens across devices.</CardDescription>
          </CardHeader>
          <CardContent>
            <Button variant="destructive" onClick={handleLogoutAll}>
              Sign out of all sessions
            </Button>
          </CardContent>
        </Card>
      </main>
    </div>
  );
}
