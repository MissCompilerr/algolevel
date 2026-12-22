"use client";

import Link from "next/link";
import { ArrowLeft, CheckCircle2, XCircle, RefreshCw, Server, Globe } from "lucide-react";
import { useApiHealth } from "@/features/status/hooks/useApiHealth";
import { env } from "@/lib/env";

export default function StatusPage() {
  const { data, error, isLoading, isError, refetch, isFetching } = useApiHealth();

  return (
    <div className="flex flex-col min-h-screen">
      {/* Header */}
      <header className="border-b border-border/40 px-6 py-4 flex items-center justify-between">
        <Link
          href="/"
          className="inline-flex items-center gap-2 text-sm text-foreground/70 hover:text-foreground transition-colors"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Home</span>
        </Link>
        <span className="text-xs font-mono text-foreground/40">Phase 1 Foundation</span>
      </header>

      {/* Main Status Container */}
      <main className="flex-1 max-w-3xl w-full mx-auto px-6 py-12">
        <div className="flex items-center justify-between mb-8">
          <div>
            <h1 className="text-2xl font-bold tracking-tight">System Status</h1>
            <p className="text-sm text-foreground/60 mt-1">
              Verifying live connectivity between Next.js frontend and Spring Boot backend.
            </p>
          </div>
          <button
            onClick={() => refetch()}
            disabled={isFetching}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg bg-secondary text-secondary-foreground text-sm font-medium hover:bg-secondary/80 transition-colors border border-border disabled:opacity-50"
          >
            <RefreshCw className={`h-4 w-4 ${isFetching ? "animate-spin" : ""}`} />
            <span>Refresh</span>
          </button>
        </div>

        {/* Status Card */}
        <div className="p-6 rounded-xl border border-border bg-card/60 backdrop-blur-sm space-y-6">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div className="flex items-center gap-3 min-w-0">
              <div className="p-2.5 rounded-lg bg-primary/10 text-primary shrink-0">
                <Server className="h-5 w-5" />
              </div>
              <div className="min-w-0">
                <h2 className="text-base font-semibold">Backend API Gateway</h2>
                <span className="text-xs font-mono text-foreground/50 break-all block">
                  Target: {env.NEXT_PUBLIC_API_URL}/api/v1/ping
                </span>
              </div>
            </div>

            {isLoading ? (
              <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-medium bg-secondary text-foreground/70 border border-border">
                <RefreshCw className="h-3 w-3 animate-spin" />
                Connecting...
              </span>
            ) : isError ? (
              <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-medium bg-red-500/10 text-red-400 border border-red-500/20">
                <XCircle className="h-3.5 w-3.5" />
                API Unreachable
              </span>
            ) : (
              <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-medium bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                <CheckCircle2 className="h-3.5 w-3.5" />
                API Connected
              </span>
            )}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 pt-4 border-t border-border/40 text-sm">
            <div>
              <span className="text-xs text-foreground/50 block mb-1">Service Status</span>
              <span className="font-mono font-medium">
                {isLoading ? "Checking..." : isError ? "DOWN" : data?.data?.status || "UNKNOWN"}
              </span>
            </div>
            <div>
              <span className="text-xs text-foreground/50 block mb-1">Service Name</span>
              <span className="font-mono font-medium">
                {data?.data?.service || "algolevel-api"}
              </span>
            </div>
            <div>
              <span className="text-xs text-foreground/50 block mb-1">API Version</span>
              <span className="font-mono font-medium">{data?.data?.version || "v1"}</span>
            </div>
          </div>

          {isError && (
            <div className="p-4 rounded-lg bg-red-500/10 border border-red-500/20 text-xs text-red-300 space-y-1">
              <span className="font-semibold block">Connection Error:</span>
              <p className="font-mono break-all">
                {error instanceof Error ? error.message : "Failed to fetch from backend"}
              </p>
              <p className="text-red-400/80 pt-1">
                Make sure the backend is running (`mvn spring-boot:run` in `apps/api`) on{" "}
                {env.NEXT_PUBLIC_API_URL}.
              </p>
            </div>
          )}

          {data && (
            <div className="p-3 rounded-lg bg-emerald-500/5 border border-emerald-500/20 text-xs text-emerald-300 flex flex-wrap items-center justify-between gap-2">
              <span>Server Timestamp:</span>
              <span className="font-mono break-all">{data.timestamp}</span>
            </div>
          )}
        </div>

        {/* Monorepo Architecture Overview */}
        <div className="mt-8 p-6 rounded-xl border border-border/60 bg-secondary/20 space-y-4 text-xs text-foreground/70">
          <div className="flex items-center gap-2 font-medium text-foreground">
            <Globe className="h-4 w-4 text-primary" />
            <span>Architecture & Gateway Protocol</span>
          </div>
          <p className="leading-relaxed">
            Requests from this Next.js app to the Spring Boot modular monolith automatically inject
            a unique
            <code className="mx-1 px-1.5 py-0.5 rounded bg-secondary font-mono text-foreground">
              X-Request-Id
            </code>
            header for distributed MDC tracing, and all error responses conform to the RFC 7807
            Problem Detail specification.
          </p>
        </div>
      </main>
    </div>
  );
}
