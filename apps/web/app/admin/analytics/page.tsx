"use client";

import React, { useEffect, useState } from "react";
import { useAuth } from "@/components/auth/AuthProvider";
import { authFetch } from "@/lib/auth-client";
import { resolveApiUrl } from "@/lib/api-client";

interface FunnelRow {
  algorithm: string;
  vizOpened: number;
  vizCompleted: number;
  quizStarted: number;
  quizPassed: number;
  levelCompleted: number;
}

interface DebugUsageRow {
  algorithm: string;
  debugRuns: number;
  debugErrors: number;
  divergenceShown: number;
}

interface PracticeSummaryRow {
  algorithm: string;
  problemsOpened: number;
  sampleRuns: number;
  submissions: number;
  selfVerifiedSolves: number;
  serverVerifiedSolves: number;
  hintsUnlocked: number;
}

interface GroupSummary {
  group: string;
  n: number;
  passedCount: number;
  completionRate: number;
  medianTimeSeconds: number | null;
  meanTimeSeconds: number | null;
  iqrSeconds: number | null;
}

interface StudyComparisonStats {
  groupA: GroupSummary;
  groupB: GroupSummary;
  medianDiffSeconds: number | null;
  bootstrapCiLowSeconds: number | null;
  bootstrapCiHighSeconds: number | null;
  mannWhitneyU: number | null;
  pValueApprox: number | null;
  smallSampleWarning: boolean;
  notice: string;
}

interface StudyParticipantRow {
  pseudonymousCode: string;
  assignedGroup: string;
  preQuizScore: number | null;
  algorithmSlug: string | null;
  status: string | null;
  timeToPassSeconds: number | null;
  firstAttemptScore: number | null;
  attemptsCount: number;
  confidenceRating: number | null;
}

interface DashboardData {
  funnel: FunnelRow[];
  debugUsage: DebugUsageRow[];
  practiceSummary: PracticeSummaryRow[];
  studyStats: StudyComparisonStats;
  studyRows: StudyParticipantRow[];
}

export default function AdminAnalyticsPage() {
  const { user } = useAuth();
  const [data, setData] = useState<DashboardData | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [showTableView, setShowTableView] = useState(true);

  useEffect(() => {
    async function load() {
      try {
        const dashboard = await authFetch<DashboardData>("/api/v1/admin/analytics/dashboard");
        setData(dashboard);
      } catch (err) {
        const status =
          typeof err === "object" && err !== null && "status" in err
            ? Number((err as { status: unknown }).status)
            : 0;
        if (status === 401 || status === 403) {
          setError("Admin role required (403 Forbidden).");
          return;
        }
        setError(err instanceof Error ? err.message : "Failed to load admin analytics");
      }
    }
    void load();
  }, []);

  async function handleExportCsv() {
    const res = await fetch(resolveApiUrl("/api/v1/admin/analytics/study.csv"), {
      credentials: "include",
    });
    if (!res.ok) return;
    const csv = await res.text();
    const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "algolevel-study-pseudonymous.csv";
    a.click();
    URL.revokeObjectURL(url);
  }

  return (
    <main className="mx-auto max-w-6xl px-4 py-10 text-slate-100 space-y-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">Learning Analytics &amp; Study</h1>
          <p className="mt-1 text-sm text-slate-400">
            Admin-only funnel, debug/practice telemetry, and controlled study comparison
            {user ? ` (${user.email})` : ""}
          </p>
        </div>
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => setShowTableView((v) => !v)}
            className="rounded-lg border border-slate-700 px-3 py-1.5 text-xs font-medium hover:bg-slate-800"
          >
            {showTableView ? "Hide Accessible Tables" : "Show Accessible Tables"}
          </button>
          {data && (
            <button
              type="button"
              onClick={handleExportCsv}
              className="rounded-lg bg-sky-500 px-3 py-1.5 text-xs font-semibold text-slate-950 hover:bg-sky-400"
            >
              Export Study CSV (Pseudonymous)
            </button>
          )}
        </div>
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-xl border border-rose-500/40 bg-rose-950/50 p-4 text-sm text-rose-200"
        >
          {error}
        </div>
      )}

      {data && (
        <>
          {/* Study Comparison Panel */}
          <section
            aria-labelledby="study-heading"
            className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 space-y-4"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 id="study-heading" className="text-xl font-semibold">
                Controlled Study Comparison (Group A vs Group B)
              </h2>
              {data.studyStats.smallSampleWarning && (
                <span
                  role="status"
                  className="rounded-full border border-amber-500/50 bg-amber-500/10 px-3 py-1 text-xs font-medium text-amber-300"
                >
                  {data.studyStats.notice}
                </span>
              )}
            </div>

            <div className="grid gap-4 sm:grid-cols-3">
              {[data.studyStats.groupA, data.studyStats.groupB].map((g) => (
                <div
                  key={g.group}
                  className="rounded-lg border border-slate-800 bg-slate-950/70 p-4 space-y-1"
                >
                  <div className="text-xs uppercase tracking-wider text-slate-400">
                    Group {g.group} ({g.group === "A" ? "Control" : "Platform"})
                  </div>
                  <div className="text-2xl font-bold">
                    {g.medianTimeSeconds !== null ? `${g.medianTimeSeconds}s` : "—"}
                    <span className="ml-2 text-xs font-normal text-slate-400">median</span>
                  </div>
                  <div className="text-xs text-slate-400">
                    n={g.n} &bull; passed={g.passedCount} (
                    {Math.round(g.completionRate * 100)}%) &bull; mean=
                    {g.meanTimeSeconds !== null ? `${g.meanTimeSeconds}s` : "—"} &bull; IQR=
                    {g.iqrSeconds !== null ? `${g.iqrSeconds}s` : "—"}
                  </div>
                </div>
              ))}
              <div className="rounded-lg border border-slate-800 bg-slate-950/70 p-4 space-y-1">
                <div className="text-xs uppercase tracking-wider text-slate-400">
                  Difference &amp; Non-Parametric Test
                </div>
                <div className="text-lg font-semibold">
                  Δ median:{" "}
                  {data.studyStats.medianDiffSeconds !== null
                    ? `${data.studyStats.medianDiffSeconds}s`
                    : "—"}
                </div>
                <div className="text-xs text-slate-400">
                  95% Bootstrap CI:{" "}
                  {data.studyStats.bootstrapCiLowSeconds !== null
                    ? `[${data.studyStats.bootstrapCiLowSeconds}s, ${data.studyStats.bootstrapCiHighSeconds}s]`
                    : "—"}
                </div>
                <div className="text-xs text-slate-400">
                  Mann-Whitney U={data.studyStats.mannWhitneyU ?? "—"} &bull; p≈
                  {data.studyStats.pValueApprox ?? "—"}
                </div>
              </div>
            </div>

            {/* Strip Plot SVG of Time-to-Pass */}
            {data.studyRows.some((r) => r.timeToPassSeconds !== null) && (
              <figure aria-label="Time to pass strip plot by study group">
                <svg
                  viewBox="0 0 600 130"
                  className="w-full rounded-lg border border-slate-800 bg-slate-950 p-2"
                  role="img"
                  aria-label="Time-to-pass distribution for Group A and Group B"
                >
                  {(() => {
                    const times = data.studyRows
                      .filter((r) => r.timeToPassSeconds !== null)
                      .map((r) => r.timeToPassSeconds!);
                    const maxT = Math.max(60, ...times);
                    return (
                      <>
                        <text x="12" y="42" fill="#94a3b8" fontSize="12">
                          Group A
                        </text>
                        <line x1="80" y1="38" x2="570" y2="38" stroke="#334155" />
                        <text x="12" y="92" fill="#94a3b8" fontSize="12">
                          Group B
                        </text>
                        <line x1="80" y1="88" x2="570" y2="88" stroke="#334155" />
                        {data.studyRows
                          .filter((r) => r.timeToPassSeconds !== null)
                          .map((r, i) => {
                            const x = 80 + ((r.timeToPassSeconds || 0) / maxT) * 480;
                            const y = r.assignedGroup === "A" ? 38 : 88;
                            const color = r.assignedGroup === "A" ? "#f59e0b" : "#38bdf8";
                            return (
                              <circle key={`${r.pseudonymousCode}-${i}`} cx={x} cy={y} r="5" fill={color}>
                                <title>
                                  {r.pseudonymousCode}: {r.timeToPassSeconds}s
                                </title>
                              </circle>
                            );
                          })}
                      </>
                    );
                  })()}
                </svg>
              </figure>
            )}
          </section>

          {/* Funnel Chart */}
          <section
            aria-labelledby="funnel-heading"
            className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 space-y-4"
          >
            <h2 id="funnel-heading" className="text-xl font-semibold">
              Learning Funnel (viz_opened &rarr; level_completed)
            </h2>
            {data.funnel.length === 0 ? (
              <p className="text-sm text-slate-400">No funnel events recorded yet.</p>
            ) : (
              <div className="space-y-4">
                {data.funnel.map((row) => {
                  const maxVal = Math.max(1, row.vizOpened);
                  const steps = [
                    { label: "viz_opened", count: row.vizOpened },
                    { label: "viz_completed", count: row.vizCompleted },
                    { label: "quiz_started", count: row.quizStarted },
                    { label: "quiz_passed", count: row.quizPassed },
                    { label: "level_completed", count: row.levelCompleted },
                  ];
                  return (
                    <div key={row.algorithm} className="space-y-2">
                      <h3 className="text-sm font-semibold text-sky-300">{row.algorithm}</h3>
                      <div className="space-y-1.5">
                        {steps.map((s) => (
                          <div key={s.label} className="flex items-center gap-3 text-xs">
                            <span className="w-32 text-slate-400">{s.label}</span>
                            <div className="flex-1 rounded bg-slate-950 h-4 overflow-hidden">
                              <div
                                className="h-full bg-sky-500"
                                style={{ width: `${Math.round((s.count / maxVal) * 100)}%` }}
                              />
                            </div>
                            <span className="w-12 text-right font-mono">{s.count}</span>
                          </div>
                        ))}
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </section>

          {/* Accessible Summary Tables */}
          {showTableView && (
            <section className="grid gap-6 md:grid-cols-2">
              <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-4 overflow-x-auto">
                <h2 className="mb-3 text-sm font-semibold">Debug Usage Summary</h2>
                <table className="w-full text-left text-xs">
                  <thead className="text-slate-400 border-b border-slate-800">
                    <tr>
                      <th className="py-1.5">Algorithm</th>
                      <th className="py-1.5">Runs</th>
                      <th className="py-1.5">Errors</th>
                      <th className="py-1.5">Divergence</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.debugUsage.map((r) => (
                      <tr key={r.algorithm} className="border-b border-slate-800/50">
                        <td className="py-1.5">{r.algorithm}</td>
                        <td className="py-1.5">{r.debugRuns}</td>
                        <td className="py-1.5">{r.debugErrors}</td>
                        <td className="py-1.5">{r.divergenceShown}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-4 overflow-x-auto">
                <h2 className="mb-3 text-sm font-semibold">Practice Usage Summary</h2>
                <table className="w-full text-left text-xs">
                  <thead className="text-slate-400 border-b border-slate-800">
                    <tr>
                      <th className="py-1.5">Algorithm</th>
                      <th className="py-1.5">Opened</th>
                      <th className="py-1.5">Runs</th>
                      <th className="py-1.5">Self-Ver</th>
                      <th className="py-1.5">Server-Ver</th>
                      <th className="py-1.5">Hints</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.practiceSummary.map((r) => (
                      <tr key={r.algorithm} className="border-b border-slate-800/50">
                        <td className="py-1.5">{r.algorithm}</td>
                        <td className="py-1.5">{r.problemsOpened}</td>
                        <td className="py-1.5">{r.sampleRuns}</td>
                        <td className="py-1.5">{r.selfVerifiedSolves}</td>
                        <td className="py-1.5">{r.serverVerifiedSolves}</td>
                        <td className="py-1.5">{r.hintsUnlocked}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>
          )}
        </>
      )}
    </main>
  );
}
