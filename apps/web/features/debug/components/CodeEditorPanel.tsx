"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import dynamic from "next/dynamic";
import { useTheme } from "next-themes";
import { usePlayer } from "@algolevel/viz";
import {
  Play,
  RotateCcw,
  Square,
  Terminal,
  AlertCircle,
  CheckCircle2,
  Clock,
  GitCompare,
  Share2,
  Check,
} from "lucide-react";
import type { SupportedLanguage } from "@/features/content";
import { useTraceRunner } from "../hooks/useTraceRunner";
import {
  decodeSnippetFromHash,
  encodeSnippetToHash,
  trackDebugEvent,
} from "../lib/debug-analytics";
import { compareTracesTwoStage, type DivergenceReport } from "../lib/divergence-engine";
import { traceToFrames } from "../lib/trace-to-frames";
import { DebugInspectorPanels } from "./DebugInspectorPanels";
import { DivergenceBanner } from "./DivergenceBanner";
import { DryRunTable } from "./DryRunTable";

const MonacoEditor = dynamic(() => import("@monaco-editor/react"), {
  ssr: false,
  loading: () => (
    <div
      data-testid="monaco-loading"
      className="h-80 w-full rounded-lg border border-border bg-background/60 animate-pulse flex items-center justify-center text-xs text-foreground/60"
    >
      Loading code editor...
    </div>
  ),
});

export interface CodeEditorPanelProps {
  algorithmSlug: string;
  starterCode: Record<SupportedLanguage, string>;
  referenceCode?: string;
  semanticVars?: string[];
  actorId?: string;
}

const LANGUAGE_TABS: { key: SupportedLanguage; label: string; monacoLang: string }[] = [
  { key: "python", label: "Python", monacoLang: "python" },
  { key: "java", label: "Java", monacoLang: "java" },
  { key: "cpp", label: "C++", monacoLang: "cpp" },
];

function buildStorageKey(actorId: string, slug: string, lang: SupportedLanguage): string {
  return `algolevel:editor:${actorId}:${slug}:${lang}`;
}

interface MonacoEditorHandle {
  createDecorationsCollection: (
    decorations: Array<{
      range: {
        startLineNumber: number;
        startColumn: number;
        endLineNumber: number;
        endColumn: number;
      };
      options: {
        isWholeLine?: boolean;
        className?: string;
        linesDecorationsClassName?: string;
      };
    }>
  ) => { clear: () => void };
}

export function CodeEditorPanel({
  algorithmSlug,
  starterCode,
  referenceCode,
  semanticVars,
  actorId = "guest",
}: CodeEditorPanelProps) {
  const { resolvedTheme } = useTheme();
  const [activeLang, setActiveLang] = useState<SupportedLanguage>("python");
  const [codeByLang, setCodeByLang] = useState<Record<SupportedLanguage, string>>(starterCode);
  const [stdin, setStdin] = useState("");
  const [showStdin, setShowStdin] = useState(false);
  const [divergence, setDivergence] = useState<DivergenceReport | null>(null);
  const [copiedShare, setCopiedShare] = useState(false);

  const editorRef = useRef<MonacoEditorHandle | null>(null);
  const decorationsRef = useRef<{ clear: () => void } | null>(null);

  const { run, runSilent, cancel, reset, status, isRunning, result, error } = useTraceRunner();

  const frameResult = useMemo(
    () =>
      result
        ? traceToFrames(result)
        : { frames: [], truncated: false, totalSteps: 0, maxFrames: 2000 },
    [result]
  );

  const player = usePlayer(frameResult);

  // Hydrate saved code per user/algorithm/language from localStorage
  useEffect(() => {
    const next: Record<SupportedLanguage, string> = { ...starterCode };
    if (typeof window !== "undefined") {
      for (const tab of LANGUAGE_TABS) {
        try {
          const saved = window.localStorage.getItem(
            buildStorageKey(actorId, algorithmSlug, tab.key)
          );
          if (saved !== null) {
            next[tab.key] = saved;
          }
        } catch {
          // Ignore storage quota/privacy-mode errors
        }
      }
      const shared = decodeSnippetFromHash(window.location.hash);
      if (shared) {
        next[shared.lang] = shared.code;
        setActiveLang(shared.lang);
      }
    }
    setCodeByLang(next);

    if (typeof window === "undefined") return;
    const onHashChange = () => {
      const updated = decodeSnippetFromHash(window.location.hash);
      if (updated) {
        setCodeByLang((prev) => ({ ...prev, [updated.lang]: updated.code }));
        setActiveLang(updated.lang);
      }
    };
    window.addEventListener("hashchange", onHashChange);
    return () => window.removeEventListener("hashchange", onHashChange);
  }, [actorId, algorithmSlug, starterCode]);

  // Apply active, error, and changed-variable line decorations in Monaco
  useEffect(() => {
    const editor = editorRef.current;
    if (!editor) return;

    decorationsRef.current?.clear();
    if (activeLang !== "python") {
      decorationsRef.current = null;
      return;
    }

    const nextDecorations: Array<{
      range: {
        startLineNumber: number;
        startColumn: number;
        endLineNumber: number;
        endColumn: number;
      };
      options: {
        isWholeLine?: boolean;
        className?: string;
        linesDecorationsClassName?: string;
      };
    }> = [];

    const activeLine = player.currentFrame?.codeLine;
    if (activeLine && activeLine > 0) {
      const hasChanges = (player.currentFrame?.state.changedKeys.length ?? 0) > 0;
      nextDecorations.push({
        range: {
          startLineNumber: activeLine,
          startColumn: 1,
          endLineNumber: activeLine,
          endColumn: 1,
        },
        options: {
          isWholeLine: true,
          className: player.currentFrame?.state.isErrorStep
            ? "algolevel-debug-error-line"
            : "algolevel-debug-active-line",
          linesDecorationsClassName: hasChanges ? "algolevel-debug-changed-glyph" : undefined,
        },
      });
    }

    const divLine = divergence?.hasDivergence ? divergence.line : null;
    const redLine = error?.line ?? divLine;
    if (redLine && redLine > 0 && redLine !== activeLine) {
      nextDecorations.push({
        range: {
          startLineNumber: redLine,
          startColumn: 1,
          endLineNumber: redLine,
          endColumn: 1,
        },
        options: {
          isWholeLine: true,
          className: "algolevel-debug-error-line",
        },
      });
    }

    decorationsRef.current = editor.createDecorationsCollection(nextDecorations);
  }, [activeLang, divergence?.hasDivergence, divergence?.line, error?.line, player.currentFrame]);

  const handleCodeChange = (value: string | undefined) => {
    const updated = value ?? "";
    setCodeByLang((prev) => ({ ...prev, [activeLang]: updated }));
    if (typeof window !== "undefined") {
      try {
        window.localStorage.setItem(buildStorageKey(actorId, algorithmSlug, activeLang), updated);
      } catch {
        // Ignore storage quota/privacy-mode errors
      }
    }
  };

  const handleReset = () => {
    const original = starterCode[activeLang];
    setCodeByLang((prev) => ({ ...prev, [activeLang]: original }));
    if (typeof window !== "undefined") {
      try {
        window.localStorage.removeItem(buildStorageKey(actorId, algorithmSlug, activeLang));
      } catch {
        // Ignore storage errors
      }
    }
    setDivergence(null);
    reset();
  };

  const handleRunTrace = async () => {
    setDivergence(null);
    const res = await run(codeByLang.python, stdin);
    void trackDebugEvent("debug_run", {
      algorithmSlug,
      status: res.status,
      stepCount: res.meta.stepCount,
    });
    if (res.status !== "ok") {
      void trackDebugEvent("debug_error", {
        algorithmSlug,
        status: res.status,
        errorType: res.error?.type ?? res.status,
      });
    }
  };

  const handleCheckDivergence = async () => {
    if (!referenceCode) return;
    const studentRes = await run(codeByLang.python, stdin);
    const refRes = await runSilent(referenceCode, stdin);
    const report = compareTracesTwoStage(studentRes, refRes, {
      semanticVars,
    });
    setDivergence(report);
    void trackDebugEvent("debug_run", {
      algorithmSlug,
      status: studentRes.status,
      stepCount: studentRes.meta.stepCount,
      mode: "divergence",
    });
    if (report.hasDivergence) {
      void trackDebugEvent("divergence_shown", {
        algorithmSlug,
        line: report.line,
        variable: report.variable,
        stage: report.stage,
      });
    }
  };

  const handleShareSnippet = async () => {
    if (typeof window === "undefined") return;
    const hash = encodeSnippetToHash(activeLang, codeByLang[activeLang]);
    const url = `${window.location.origin}${window.location.pathname}${hash}`;
    window.history.replaceState(null, "", hash);
    try {
      await navigator.clipboard.writeText(url);
      setCopiedShare(true);
      setTimeout(() => setCopiedShare(false), 1800);
    } catch {
      // Ignore clipboard errors
    }
  };

  const currentTab = LANGUAGE_TABS.find((t) => t.key === activeLang) ?? LANGUAGE_TABS[0]!;
  const isPython = activeLang === "python";
  const monacoTheme = resolvedTheme === "light" ? "light" : "vs-dark";
  const vizThemeMode = resolvedTheme === "light" ? "light" : "dark";

  return (
    <div className="space-y-4" data-testid="code-editor-panel">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div role="tablist" aria-label="Playground language" className="flex gap-2">
          {LANGUAGE_TABS.map((tab) => (
            <button
              key={tab.key}
              type="button"
              role="tab"
              aria-selected={activeLang === tab.key}
              onClick={() => setActiveLang(tab.key)}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors border ${
                activeLang === tab.key
                  ? "bg-primary text-primary-foreground border-primary"
                  : "bg-secondary text-secondary-foreground border-border hover:bg-secondary/80"
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setShowStdin((s) => !s)}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-border bg-secondary text-secondary-foreground text-xs font-medium hover:bg-secondary/80"
          >
            <Terminal className="h-3.5 w-3.5" />
            <span>{showStdin ? "Hide stdin" : "stdin"}</span>
          </button>

          <button
            type="button"
            onClick={() => void handleShareSnippet()}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-border bg-secondary text-secondary-foreground text-xs font-medium hover:bg-secondary/80"
          >
            {copiedShare ? <Check className="h-3.5 w-3.5" /> : <Share2 className="h-3.5 w-3.5" />}
            <span>{copiedShare ? "Copied Link" : "Share"}</span>
          </button>

          <button
            type="button"
            onClick={handleReset}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-border bg-secondary text-secondary-foreground text-xs font-medium hover:bg-secondary/80"
          >
            <RotateCcw className="h-3.5 w-3.5" />
            <span>Reset</span>
          </button>

          {isRunning ? (
            <button
              type="button"
              onClick={cancel}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-red-600 text-white text-xs font-semibold hover:bg-red-500"
            >
              <Square className="h-3.5 w-3.5" />
              <span>Stop</span>
            </button>
          ) : (
            <>
              <button
                type="button"
                disabled={!isPython}
                onClick={() => void handleRunTrace()}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-primary text-primary-foreground text-xs font-semibold hover:opacity-90 disabled:opacity-50 disabled:cursor-not-allowed"
              >
                <Play className="h-3.5 w-3.5" />
                <span>Run &amp; Trace</span>
              </button>
              {referenceCode && (
                <button
                  type="button"
                  disabled={!isPython}
                  onClick={() => void handleCheckDivergence()}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-border bg-secondary text-secondary-foreground text-xs font-medium hover:bg-secondary/80 disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  <GitCompare className="h-3.5 w-3.5" />
                  <span>Check Divergence</span>
                </button>
              )}
            </>
          )}
        </div>
      </div>

      {!isPython && (
        <div
          role="note"
          className="p-3 rounded-lg border border-amber-500/40 bg-amber-500/10 text-xs text-amber-200"
        >
          Animation Debug Mode runs <strong>Python</strong> in-browser via Pyodide.{" "}
          {currentTab.label} editing and autosave are active; {currentTab.label} execution and
          grading arrive in Phase 7.
        </div>
      )}

      <div className="rounded-lg overflow-hidden border border-border">
        <MonacoEditor
          height="320px"
          language={currentTab.monacoLang}
          theme={monacoTheme}
          value={codeByLang[activeLang]}
          onChange={handleCodeChange}
          onMount={(editor) => {
            editorRef.current = editor as unknown as MonacoEditorHandle;
          }}
          options={{
            minimap: { enabled: false },
            fontSize: 13,
            scrollBeyondLastLine: false,
            automaticLayout: true,
            tabSize: isPython ? 4 : 2,
          }}
        />
      </div>

      {showStdin && (
        <div className="space-y-1.5">
          <label
            htmlFor={`stdin-${algorithmSlug}`}
            className="text-xs font-medium text-foreground/80"
          >
            Standard Input (stdin)
          </label>
          <textarea
            id={`stdin-${algorithmSlug}`}
            rows={3}
            value={stdin}
            onChange={(e) => setStdin(e.target.value)}
            placeholder="Optional stdin lines passed to input() / sys.stdin..."
            className="w-full rounded-lg border border-border bg-background/80 p-2.5 text-xs font-mono"
          />
        </div>
      )}

      {status !== "idle" && (
        <div
          data-testid="trace-runner-status"
          className="p-3 rounded-lg border border-border bg-background/60 text-xs space-y-1"
        >
          {status === "running" && (
            <p className="flex items-center gap-2 text-foreground/80">
              <Clock className="h-3.5 w-3.5 animate-spin" />
              <span>Running Python trace in Web Worker (5s / 2,000-step limit)...</span>
            </p>
          )}
          {status === "ok" && result && (
            <p className="flex items-center gap-2 text-emerald-400">
              <CheckCircle2 className="h-3.5 w-3.5" />
              <span>
                Traced {result.meta.stepCount} steps in {result.meta.traceMs ?? 0} ms.
              </span>
            </p>
          )}
          {(status === "syntax_error" ||
            status === "error" ||
            status === "timeout" ||
            status === "step_limit") && (
            <p className="flex items-center gap-2 text-red-400">
              <AlertCircle className="h-3.5 w-3.5" />
              <span>
                {status === "step_limit"
                  ? `Step limit reached (${result?.meta.stepCount ?? 2000} steps).`
                  : `${error?.type ?? "Error"} (line ${error?.line ?? 1}): ${error?.message ?? "Execution stopped"}`}
              </span>
            </p>
          )}
        </div>
      )}

      {divergence && status !== "running" && (
        <DivergenceBanner report={divergence} onJumpToStep={(idx) => player.jump(idx)} />
      )}

      {result && status !== "running" && (
        <>
          <DebugInspectorPanels result={result} player={player} themeMode={vizThemeMode} />
          <DryRunTable
            result={result}
            divergence={divergence}
            currentStepIndex={player.currentIndex}
            onJumpToStep={(idx) => player.jump(idx)}
          />
        </>
      )}
    </div>
  );
}
