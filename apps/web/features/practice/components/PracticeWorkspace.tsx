"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import dynamic from "next/dynamic";
import { useTheme } from "next-themes";
import {
  AlertCircle,
  ArrowRight,
  CheckCircle2,
  ChevronDown,
  Code2,
  Eye,
  Lightbulb,
  Lock,
  Play,
  RotateCcw,
  Send,
  ShieldCheck,
  Sparkles,
  Terminal,
} from "lucide-react";
import type { SupportedLanguage } from "@/features/content";
import { useFeature } from "@/hooks/use-feature";
import {
  fetchPracticeHint,
  fetchPracticeSolution,
  formatPracticeApiError,
  usePracticeProblem,
  usePracticeProblems,
  usePracticeSubmissions,
  useSelfVerifyPractice,
  useSubmitPractice,
  type PracticeSubmissionResponse,
} from "../hooks/usePracticeApi";
import { runPythonSampleTests, type SampleRunSummary } from "../lib/sample-runner";
import { PracticeSidebar } from "./PracticeSidebar";

const MonacoEditor = dynamic(() => import("@monaco-editor/react"), {
  ssr: false,
  loading: () => (
    <div
      data-testid="practice-monaco-loading"
      className="h-72 w-full rounded-lg border border-border bg-background/60 animate-pulse flex items-center justify-center text-xs text-foreground/60"
    >
      Loading practice editor...
    </div>
  ),
});

export interface PracticeWorkspaceProps {
  algorithmSlug: string;
  judgingEnabledOverride?: boolean;
  sampleRunnerOverride?: (
    problemSlug: string,
    code: string,
    samples: Array<{ label: string; input: Record<string, unknown>; expectedOutput: unknown }>
  ) => Promise<SampleRunSummary>;
}

const LANGUAGES: Array<{ key: SupportedLanguage; label: string }> = [
  { key: "python", label: "Python" },
  { key: "java", label: "Java" },
  { key: "cpp", label: "C++" },
];

type DetailTab = "description" | "hints" | "solution" | "submissions";

function storageKey(problemId: string, lang: SupportedLanguage): string {
  return `algolevel:practice:${problemId}:${lang}`;
}

export function PracticeWorkspace({
  algorithmSlug,
  judgingEnabledOverride,
  sampleRunnerOverride,
}: PracticeWorkspaceProps) {
  const { resolvedTheme } = useTheme();
  const featureJudging = useFeature("judging.enabled", false);
  const judgingEnabled = judgingEnabledOverride ?? featureJudging;

  const problemsQuery = usePracticeProblems(algorithmSlug);
  const problems = problemsQuery.data ?? [];

  const [selectedId, setSelectedId] = useState<string | null>(null);
  useEffect(() => {
    if (!selectedId && problems.length > 0) {
      setSelectedId(problems[0].id);
    }
  }, [problems, selectedId]);

  const detailQuery = usePracticeProblem(selectedId);
  const detail = detailQuery.data;
  const submissionsQuery = usePracticeSubmissions(selectedId);

  const submitMutation = useSubmitPractice(algorithmSlug, selectedId);
  const selfVerifyMutation = useSelfVerifyPractice(algorithmSlug, selectedId);

  const [activeTab, setActiveTab] = useState<DetailTab>("description");
  const [isSidebarOpen, setIsSidebarOpen] = useState(true);
  const [language, setLanguage] = useState<SupportedLanguage>("python");
  const [code, setCode] = useState<string>("");

  const [isRunningSamples, setIsRunningSamples] = useState(false);
  const [pyodideLoadingNotice, setPyodideLoadingNotice] = useState(false);
  const [sampleResult, setSampleResult] = useState<SampleRunSummary | null>(null);
  const [submitResult, setSubmitResult] = useState<PracticeSubmissionResponse | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const [loadedHints, setLoadedHints] = useState<Record<number, string>>({});
  const [hintError, setHintError] = useState<string | null>(null);
  const [solutionData, setSolutionData] = useState<Record<string, string> | null>(null);
  const [solutionError, setSolutionError] = useState<string | null>(null);
  const [viewedCodeId, setViewedCodeId] = useState<string | null>(null);

  const pyodideWarmedRef = useRef(false);

  // Load saved or starter code when problem/language changes
  useEffect(() => {
    if (!detail) return;
    let initial = detail.starterCode?.[language] ?? "";
    if (typeof window !== "undefined") {
      const saved = window.localStorage.getItem(storageKey(detail.id, language));
      if (saved !== null && saved.length > 0) {
        initial = saved;
      }
    }
    setCode(initial);
  }, [detail, language]);

  // Reset per-problem transient UI state when switching problems
  useEffect(() => {
    setSampleResult(null);
    setSubmitResult(null);
    setActionError(null);
    setLoadedHints({});
    setHintError(null);
    setSolutionData(null);
    setSolutionError(null);
    setViewedCodeId(null);
  }, [selectedId]);

  const handleCodeChange = useCallback(
    (next: string) => {
      setCode(next);
      setSampleResult(null);
      if (detail && typeof window !== "undefined") {
        window.localStorage.setItem(storageKey(detail.id, language), next);
      }
    },
    [detail, language]
  );

  const handleReset = () => {
    if (!detail) return;
    const starter = detail.starterCode?.[language] ?? "";
    setCode(starter);
    setSampleResult(null);
    if (typeof window !== "undefined") {
      window.localStorage.removeItem(storageKey(detail.id, language));
    }
  };

  const handleRunSamples = useCallback(async () => {
    if (!detail) return;
    setActionError(null);
    if (language !== "python" && !judgingEnabled) {
      setActionError("Run unavailable here for Java/C++ unless server judging is enabled.");
      return;
    }

    setIsRunningSamples(true);
    if (!pyodideWarmedRef.current && !sampleRunnerOverride) {
      setPyodideLoadingNotice(true);
    }
    try {
      const runner = sampleRunnerOverride ?? runPythonSampleTests;
      const summary = await runner(detail.slug, code, detail.sampleTests);
      pyodideWarmedRef.current = true;
      setSampleResult(summary);
    } catch (err) {
      setActionError(formatPracticeApiError(err));
    } finally {
      setIsRunningSamples(false);
      setPyodideLoadingNotice(false);
    }
  }, [detail, language, judgingEnabled, sampleRunnerOverride, code]);

  const handleSubmit = async () => {
    if (!detail) return;
    setActionError(null);
    try {
      const key =
        typeof crypto !== "undefined" && crypto.randomUUID
          ? crypto.randomUUID()
          : `sub-${Date.now()}`;
      const res = await submitMutation.mutateAsync({
        language,
        code,
        idempotencyKey: key,
      });
      setSubmitResult(res);
    } catch (err) {
      setActionError(formatPracticeApiError(err));
    }
  };

  const handleSelfVerify = async () => {
    if (!detail || !sampleResult?.allPassed) return;
    setActionError(null);
    try {
      const key =
        typeof crypto !== "undefined" && crypto.randomUUID
          ? crypto.randomUUID()
          : `sv-${Date.now()}`;
      const res = await selfVerifyMutation.mutateAsync({
        language,
        code,
        passed: true,
        idempotencyKey: key,
      });
      setSubmitResult(res);
    } catch (err) {
      setActionError(formatPracticeApiError(err));
    }
  };

  const handleOpenHint = async (level: number) => {
    if (!detail) return;
    setHintError(null);
    if (loadedHints[level]) return;
    try {
      const res = await fetchPracticeHint(detail.id, level);
      setLoadedHints((prev) => ({ ...prev, [level]: res.hintText }));
    } catch (err) {
      setHintError(formatPracticeApiError(err));
    }
  };

  const handleOpenSolution = async () => {
    if (!detail) return;
    setSolutionError(null);
    try {
      const res = await fetchPracticeSolution(detail.id);
      setSolutionData(res.solutions);
    } catch (err) {
      setSolutionError(formatPracticeApiError(err));
    }
  };

  const currentIdx = useMemo(
    () => problems.findIndex((p) => p.id === selectedId),
    [problems, selectedId]
  );
  const nextProblem =
    currentIdx >= 0 && currentIdx + 1 < problems.length ? problems[currentIdx + 1] : null;
  const isSolvedNow =
    submitResult?.verdict === "ACCEPTED" ||
    detail?.status === "SOLVED" ||
    detail?.status === "SELF_VERIFIED";

  return (
    <section
      id="practice-workspace"
      data-testid="practice-workspace"
      aria-label="Practice Problems Workspace"
      className="space-y-4"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => setIsSidebarOpen((prev) => !prev)}
            className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg border border-border bg-secondary/70 hover:bg-secondary text-xs font-medium"
          >
            <span>{isSidebarOpen ? "Hide Problems" : `Problems (${problems.length})`}</span>
          </button>
          <div>
            <h2 className="text-lg font-semibold flex items-center gap-2">
              <Code2 className="h-5 w-5 text-primary" />
              <span>Practice Problems</span>
            </h2>
            <p className="text-xs text-foreground/70">
              Run sample tests in your browser, unlock staged hints, and verify solutions.
            </p>
          </div>
        </div>

        {detail && (detail.verificationLevel || submitResult?.verificationLevel) && (
          <span
            data-testid="verification-badge"
            className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium ${
              (submitResult?.verificationLevel ?? detail.verificationLevel) === "SERVER_VERIFIED"
                ? "bg-emerald-500/15 text-emerald-600 dark:text-emerald-300"
                : "bg-sky-500/15 text-sky-600 dark:text-sky-300"
            }`}
          >
            <ShieldCheck className="h-3.5 w-3.5" />
            {(submitResult?.verificationLevel ?? detail.verificationLevel) === "SERVER_VERIFIED"
              ? "Server-Verified (XP eligible)"
              : "Self-Verified (no XP)"}
          </span>
        )}
      </div>

      {!judgingEnabled && (
        <div
          role="status"
          data-testid="judging-unavailable-banner"
          className="rounded-lg border border-amber-500/30 bg-amber-500/10 px-4 py-2.5 text-xs text-amber-800 dark:text-amber-200 flex flex-wrap items-center justify-between gap-2"
        >
          <span>Judging unavailable here, run samples to check your code</span>
          <span className="text-[11px] opacity-80">
            Self-verified solves complete the Practice stage but do not earn XP or leaderboard
            credit (3 stars need server judging).
          </span>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-4 items-start">
        {isSidebarOpen && (
          <div className="lg:col-span-3">
            <PracticeSidebar
              problems={problems}
              selectedId={selectedId}
              onSelect={(id) => {
                setSelectedId(id);
                setActiveTab("description");
              }}
            />
          </div>
        )}

        <div
          className={`${isSidebarOpen ? "lg:col-span-4" : "lg:col-span-5"} rounded-xl border border-border bg-card/60 p-4 space-y-4`}
        >
          {detail ? (
            <>
              <div className="flex flex-wrap gap-1.5 border-b border-border pb-2">
                {(
                  [
                    { key: "description", label: "Description" },
                    { key: "hints", label: `Hints (${detail.hintCount})` },
                    { key: "solution", label: "Solution" },
                    { key: "submissions", label: "Submissions" },
                  ] as const
                ).map((t) => (
                  <button
                    key={t.key}
                    type="button"
                    onClick={() => {
                      setActiveTab(t.key);
                      if (t.key === "solution" && !solutionData) {
                        handleOpenSolution();
                      }
                    }}
                    className={`px-2.5 py-1 rounded text-xs font-medium transition-colors ${
                      activeTab === t.key
                        ? "bg-primary text-primary-foreground"
                        : "text-foreground/70 hover:bg-secondary"
                    }`}
                  >
                    {t.label}
                  </button>
                ))}
              </div>

              {activeTab === "description" && (
                <div className="space-y-3 text-sm">
                  <div className="flex items-center justify-between gap-2">
                    <h3 className="font-semibold text-base">{detail.title}</h3>
                    <span className="px-2 py-0.5 rounded bg-secondary text-xs capitalize">
                      {detail.difficulty}
                    </span>
                  </div>
                  <p className="text-foreground/85 leading-relaxed">{detail.promptMd}</p>
                  {detail.inputFormat && (
                    <div>
                      <h4 className="text-xs font-semibold uppercase tracking-wide text-foreground/60">
                        Input Format
                      </h4>
                      <p className="text-xs text-foreground/80 mt-0.5">{detail.inputFormat}</p>
                    </div>
                  )}
                  {detail.outputFormat && (
                    <div>
                      <h4 className="text-xs font-semibold uppercase tracking-wide text-foreground/60">
                        Output Format
                      </h4>
                      <p className="text-xs text-foreground/80 mt-0.5">{detail.outputFormat}</p>
                    </div>
                  )}
                  {detail.constraints?.length > 0 && (
                    <div>
                      <h4 className="text-xs font-semibold uppercase tracking-wide text-foreground/60">
                        Constraints
                      </h4>
                      <ul className="list-disc pl-4 text-xs text-foreground/80 space-y-0.5 mt-1 font-mono">
                        {detail.constraints.map((c, idx) => (
                          <li key={idx}>{c}</li>
                        ))}
                      </ul>
                    </div>
                  )}
                  <div className="space-y-2 pt-1">
                    <h4 className="text-xs font-semibold uppercase tracking-wide text-foreground/60">
                      Sample Test Cases
                    </h4>
                    {detail.sampleTests.map((tc, i) => (
                      <div
                        key={tc.label || i}
                        className="rounded-lg border border-border bg-background/60 p-2.5 text-xs font-mono space-y-1"
                      >
                        <div className="font-semibold text-foreground/70">
                          Sample {i + 1}: {tc.label}
                        </div>
                        <div className="break-all">
                          <span className="text-foreground/60">Input: </span>
                          {JSON.stringify(tc.input)}
                        </div>
                        <div className="break-all">
                          <span className="text-foreground/60">Expected: </span>
                          {JSON.stringify(tc.expectedOutput)}
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {activeTab === "hints" && (
                <div className="space-y-2.5">
                  <p className="text-xs text-foreground/70">
                    Hint 1 is open. Hint 2 unlocks after 2 failed attempts; Hint 3 after 4.
                  </p>
                  {hintError && (
                    <div className="text-xs text-rose-500 flex items-center gap-1.5">
                      <AlertCircle className="h-3.5 w-3.5" />
                      <span>{hintError}</span>
                    </div>
                  )}
                  {Array.from({ length: detail.hintCount }, (_, idx) => idx + 1).map((level) => {
                    const isUnlocked = detail.unlockedHints.includes(level);
                    return (
                      <div
                        key={level}
                        className="rounded-lg border border-border bg-background/50 p-3 space-y-1.5"
                      >
                        <button
                          type="button"
                          onClick={() => handleOpenHint(level)}
                          className="w-full flex items-center justify-between text-xs font-medium"
                        >
                          <span className="flex items-center gap-1.5">
                            {isUnlocked ? (
                              <Lightbulb className="h-3.5 w-3.5 text-amber-400" />
                            ) : (
                              <Lock className="h-3.5 w-3.5 text-foreground/50" />
                            )}
                            Hint {level}
                          </span>
                          <ChevronDown className="h-3.5 w-3.5 text-foreground/50" />
                        </button>
                        {loadedHints[level] && (
                          <p className="text-xs text-foreground/85 pt-1">{loadedHints[level]}</p>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}

              {activeTab === "solution" && (
                <div className="space-y-3">
                  {solutionError && (
                    <div className="rounded-lg border border-border bg-background/60 p-3 text-xs text-foreground/80 flex items-center gap-2">
                      <Lock className="h-4 w-4 text-foreground/50 shrink-0" />
                      <span>{solutionError}</span>
                    </div>
                  )}
                  {solutionData && (
                    <pre className="rounded-lg border border-border bg-background/70 p-3 text-xs font-mono overflow-x-auto">
                      {solutionData[language] ?? solutionData.python ?? ""}
                    </pre>
                  )}
                </div>
              )}

              {activeTab === "submissions" && (
                <div className="space-y-2">
                  {(submissionsQuery.data ?? []).map((sub) => (
                    <div
                      key={sub.id}
                      className="rounded-lg border border-border bg-background/60 p-2.5 text-xs space-y-1.5"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-semibold">{sub.verdict}</span>
                        <span className="text-foreground/60 capitalize">{sub.language}</span>
                      </div>
                      <div className="flex items-center justify-between text-[11px] text-foreground/70">
                        <span>
                          {sub.verificationLevel} · {sub.passedCount}/{sub.totalCount} passed
                        </span>
                        <button
                          type="button"
                          onClick={() => setViewedCodeId((cur) => (cur === sub.id ? null : sub.id))}
                          className="inline-flex items-center gap-1 text-primary hover:underline"
                        >
                          <Eye className="h-3 w-3" />
                          View code
                        </button>
                      </div>
                      {viewedCodeId === sub.id && (
                        <pre className="rounded bg-secondary/40 p-2 text-[11px] font-mono overflow-x-auto">
                          {sub.code}
                        </pre>
                      )}
                    </div>
                  ))}
                  {(submissionsQuery.data ?? []).length === 0 && (
                    <p className="text-xs text-foreground/60">No submissions yet.</p>
                  )}
                </div>
              )}
            </>
          ) : (
            <div className="text-xs text-foreground/60 py-8 text-center">
              Select a practice problem from the list.
            </div>
          )}
        </div>

        <div
          className="lg:col-span-5 rounded-xl border border-border bg-card/60 p-4 space-y-3"
          onKeyDown={(e) => {
            if ((e.ctrlKey || e.metaKey) && e.key === "Enter") {
              e.preventDefault();
              handleRunSamples();
            }
          }}
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-1.5">
              {LANGUAGES.map((l) => (
                <button
                  key={l.key}
                  type="button"
                  onClick={() => setLanguage(l.key)}
                  className={`px-2.5 py-1 rounded text-xs font-medium transition-colors ${
                    language === l.key
                      ? "bg-primary text-primary-foreground"
                      : "bg-secondary text-foreground/75 hover:bg-secondary/80"
                  }`}
                >
                  {l.label}
                </button>
              ))}
            </div>
            <button
              type="button"
              onClick={handleReset}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded text-xs border border-border hover:bg-secondary"
            >
              <RotateCcw className="h-3.5 w-3.5" />
              Reset
            </button>
          </div>

          <div className="rounded-lg border border-border overflow-hidden">
            <MonacoEditor
              height="280px"
              language={language}
              value={code}
              theme={resolvedTheme === "light" ? "vs" : "vs-dark"}
              onChange={(val) => handleCodeChange(val ?? "")}
              options={{
                minimap: { enabled: false },
                fontSize: 13,
                scrollBeyondLastLine: false,
                automaticLayout: true,
              }}
            />
          </div>

          {pyodideLoadingNotice && (
            <div
              data-testid="pyodide-loading-indicator"
              className="text-xs text-sky-600 dark:text-sky-300 flex items-center gap-1.5"
            >
              <Sparkles className="h-3.5 w-3.5 animate-spin" />
              <span>Loading Python runtime (~16 MB first time)...</span>
            </div>
          )}

          {actionError && (
            <div
              role="alert"
              data-testid="practice-action-error"
              className="rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-2 text-xs text-rose-600 dark:text-rose-300 flex items-center gap-2"
            >
              <AlertCircle className="h-4 w-4 shrink-0" />
              <span>{actionError}</span>
            </div>
          )}

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={handleRunSamples}
              disabled={!detail || isRunningSamples}
              data-testid="practice-run-btn"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-secondary text-foreground text-xs font-medium hover:bg-secondary/80 disabled:opacity-50"
            >
              <Play className="h-3.5 w-3.5" />
              {isRunningSamples ? "Running..." : "Run Samples (Ctrl+Enter)"}
            </button>

            {judgingEnabled ? (
              <button
                type="button"
                onClick={handleSubmit}
                disabled={!detail || submitMutation.isPending}
                data-testid="practice-submit-btn"
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-primary text-primary-foreground text-xs font-medium hover:bg-primary/90 disabled:opacity-50"
              >
                <Send className="h-3.5 w-3.5" />
                {submitMutation.isPending ? "Judging..." : "Submit"}
              </button>
            ) : (
              <button
                type="button"
                onClick={handleSelfVerify}
                disabled={!detail || !sampleResult?.allPassed || selfVerifyMutation.isPending}
                data-testid="practice-self-verify-btn"
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-primary text-primary-foreground text-xs font-medium hover:bg-primary/90 disabled:opacity-50"
              >
                <ShieldCheck className="h-3.5 w-3.5" />
                {selfVerifyMutation.isPending ? "Saving..." : "Mark as solved (self-verified)"}
              </button>
            )}

            {isSolvedNow && nextProblem && (
              <button
                type="button"
                onClick={() => setSelectedId(nextProblem.id)}
                data-testid="practice-next-problem-btn"
                className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg border border-emerald-500/40 text-emerald-600 dark:text-emerald-300 text-xs font-medium hover:bg-emerald-500/10 ml-auto"
              >
                Next problem
                <ArrowRight className="h-3.5 w-3.5" />
              </button>
            )}
          </div>

          {sampleResult && (
            <div
              data-testid="sample-run-results"
              className="rounded-lg border border-border bg-background/60 p-3 space-y-2 text-xs"
            >
              <div className="flex items-center justify-between font-semibold">
                <span className="flex items-center gap-1.5">
                  <Terminal className="h-3.5 w-3.5" />
                  Sample Tests: {sampleResult.passedCount}/{sampleResult.totalCount} passed
                </span>
                {sampleResult.allPassed ? (
                  <span className="text-emerald-600 dark:text-emerald-400">All Passed</span>
                ) : (
                  <span className="text-rose-600 dark:text-rose-400">Failed</span>
                )}
              </div>
              {sampleResult.outcomes.map((o) => (
                <div
                  key={o.label}
                  className="rounded border border-border/70 p-2 font-mono space-y-0.5"
                >
                  <div className="flex items-center justify-between">
                    <span>{o.label}</span>
                    <span className={o.passed ? "text-emerald-500" : "text-rose-500"}>
                      {o.passed ? "PASS" : "FAIL"}
                    </span>
                  </div>
                  {!o.passed && (
                    <div className="text-[11px] text-foreground/80">
                      Expected: {o.expected} · Actual: {o.actual}
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}

          {submitResult && (
            <div
              data-testid="submission-verdict-panel"
              className="rounded-lg border border-border bg-background/60 p-3 space-y-2 text-xs"
            >
              <div className="flex items-center justify-between">
                <span className="font-semibold flex items-center gap-1.5">
                  <CheckCircle2
                    className={`h-4 w-4 ${
                      submitResult.verdict === "ACCEPTED" ? "text-emerald-500" : "text-amber-500"
                    }`}
                  />
                  Verdict: {submitResult.verdict}
                </span>
                <span className="text-foreground/70">
                  {submitResult.passedCount}/{submitResult.totalCount} tests
                  {submitResult.runtimeMs !== null ? ` · ${submitResult.runtimeMs} ms` : ""}
                </span>
              </div>

              {submitResult.testResults.length > 0 && (
                <div className="flex flex-wrap gap-1.5">
                  {submitResult.testResults.map((t) => (
                    <span
                      key={t.testIndex}
                      className={`px-2 py-0.5 rounded text-[11px] font-mono ${
                        t.verdict === "ACCEPTED"
                          ? "bg-emerald-500/15 text-emerald-600 dark:text-emerald-300"
                          : "bg-rose-500/15 text-rose-600 dark:text-rose-300"
                      }`}
                    >
                      #{t.testIndex + 1} {t.isSample ? "(sample)" : "(hidden)"}: {t.verdict}
                    </span>
                  ))}
                </div>
              )}

              {submitResult.firstFailingSample && (
                <div className="rounded border border-rose-500/30 bg-rose-500/10 p-2 font-mono text-[11px] space-y-0.5">
                  <div className="font-semibold">
                    First failing sample ({submitResult.firstFailingSample.label}):
                  </div>
                  <div>Expected: {submitResult.firstFailingSample.expectedOutput}</div>
                  <div>Actual: {submitResult.firstFailingSample.actualOutput}</div>
                </div>
              )}

              {submitResult.errorDetail && (
                <pre className="rounded bg-secondary/40 p-2 text-[11px] font-mono overflow-x-auto">
                  {submitResult.errorDetail}
                </pre>
              )}
            </div>
          )}
        </div>
      </div>
    </section>
  );
}
