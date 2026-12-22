"use client";

import { useEffect, useState } from "react";
import dynamic from "next/dynamic";
import Link from "next/link";
import { useParams } from "next/navigation";
import {
  ArrowLeft,
  ArrowRight,
  BookOpen,
  Code2,
  Cpu,
  AlertTriangle,
  FileQuestion,
  HelpCircle,
  Lock,
  PlayCircle,
  Terminal,
} from "lucide-react";
import {
  ContentNotFoundError,
  type SupportedLanguage,
  useAlgorithmDetail,
} from "@/features/content";
import { useAlgorithmRoadmap, useCompleteStage } from "@/features/progress/hooks/useProgressApi";
import { RoadmapStepper } from "@/features/progress/components/RoadmapStepper";
import { QuizRunner } from "@/features/quiz/components/QuizRunner";
import { ComplexityChart } from "@/features/viz/complexity/ComplexityChart";

const DynamicPracticeWorkspace = dynamic(
  () => import("@/features/practice/components/PracticeWorkspace").then((m) => m.PracticeWorkspace),
  { ssr: false }
);

const DynamicVisualizer = dynamic(
  () => import("@/features/viz/components/Visualizer").then((m) => m.Visualizer),
  {
    ssr: false,
    loading: () => (
      <div className="h-72 rounded-xl border border-border bg-card/40 animate-pulse" />
    ),
  }
);

const DynamicCodeEditorPanel = dynamic(
  () => import("@/features/debug/components/CodeEditorPanel").then((m) => m.CodeEditorPanel),
  {
    ssr: false,
    loading: () => (
      <div className="h-80 rounded-xl border border-border bg-card/40 animate-pulse" />
    ),
  }
);

const LANGUAGES: { key: SupportedLanguage; label: string }[] = [
  { key: "python", label: "Python" },
  { key: "java", label: "Java" },
  { key: "cpp", label: "C++" },
];

const KEYWORDS = new Set([
  "def",
  "return",
  "if",
  "elif",
  "else",
  "while",
  "for",
  "in",
  "not",
  "and",
  "or",
  "from",
  "import",
  "public",
  "private",
  "class",
  "static",
  "int",
  "void",
  "new",
  "const",
  "auto",
  "size_t",
]);

function highlightLine(line: string) {
  const commentIdx = Math.min(
    ...[line.indexOf("#"), line.indexOf("//")].filter((idx) => idx >= 0),
    line.length
  );
  const codePart = line.slice(0, commentIdx);
  const commentPart = line.slice(commentIdx);
  const tokens = codePart.split(/(\b[A-Za-z_][A-Za-z0-9_]*\b)/g);

  return (
    <>
      {tokens.map((token, idx) =>
        KEYWORDS.has(token) ? (
          <span key={idx} className="text-sky-400 font-medium">
            {token}
          </span>
        ) : (
          <span key={idx}>{token}</span>
        )
      )}
      {commentPart && <span className="text-foreground/45 italic">{commentPart}</span>}
    </>
  );
}

type WorkspaceStage = "concept" | "visualize" | "code" | "practice" | "quiz";

const WORKSPACE_TABS: Array<{
  key: WorkspaceStage;
  label: string;
  icon: typeof BookOpen;
}> = [
  { key: "concept", label: "1. Concept", icon: BookOpen },
  { key: "visualize", label: "2. Visualize", icon: PlayCircle },
  { key: "code", label: "3. Code & Debug", icon: Code2 },
  { key: "practice", label: "4. Practice", icon: Terminal },
  { key: "quiz", label: "5. Quiz", icon: HelpCircle },
];

export default function AlgorithmDetailPage() {
  const params = useParams<{ slug: string }>();
  const slug = typeof params?.slug === "string" ? params.slug : "";
  const [selectedLang, setSelectedLang] = useState<SupportedLanguage>("python");
  const [activeStage, setActiveStage] = useState<WorkspaceStage>("visualize");
  const [showQuiz, setShowQuiz] = useState(false);
  const { data, error, isLoading, isError, refetch } = useAlgorithmDetail(slug);
  const roadmapQuery = useAlgorithmRoadmap(slug);
  const completeStage = useCompleteStage(slug);

  useEffect(() => {
    if (typeof window === "undefined") return;
    if (window.location.hash.includes("snippet=")) {
      setActiveStage("code");
      return;
    }
    const tabParam = new URLSearchParams(window.location.search).get("tab");
    if (
      tabParam === "concept" ||
      tabParam === "visualize" ||
      tabParam === "code" ||
      tabParam === "practice" ||
      tabParam === "quiz"
    ) {
      setActiveStage(tabParam);
      if (tabParam === "quiz") {
        setShowQuiz(true);
      }
    }
  }, []);

  const selectStage = (stage: WorkspaceStage) => {
    setActiveStage(stage);
    if (stage === "quiz") {
      setShowQuiz(true);
    }
    if (typeof window !== "undefined") {
      const url = new URL(window.location.href);
      url.searchParams.set("tab", stage);
      window.history.replaceState({}, "", url.toString());
    }
  };

  const isNotFound = error instanceof ContentNotFoundError;

  return (
    <div className="flex flex-col min-h-screen">
      <header className="sticky top-0 z-20 border-b border-border/50 bg-background/90 backdrop-blur-md">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 py-3 flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <Link
              href="/map"
              className="inline-flex items-center gap-1.5 text-sm text-foreground/70 hover:text-foreground transition-colors shrink-0"
            >
              <ArrowLeft className="h-4 w-4" />
              <span>Back to Map</span>
            </Link>
            {data && (
              <div className="hidden sm:flex items-center gap-2 text-xs font-mono border-l border-border/60 pl-3 min-w-0">
                <span className="px-2 py-0.5 rounded bg-sky-500/15 text-sky-300 border border-sky-500/30 uppercase">
                  {data.worldSlug}
                </span>
                <span className="px-2 py-0.5 rounded bg-secondary text-foreground/75">
                  {data.category}
                </span>
                <span className="px-2 py-0.5 rounded bg-secondary text-foreground/75 capitalize">
                  {data.difficulty}
                </span>
              </div>
            )}
          </div>
          <div className="flex items-center gap-3 text-xs font-mono text-foreground/65">
            {data?.reviewedBy && (
              <span className="hidden md:inline">Reviewed by {data.reviewedBy}</span>
            )}
            <span>{data ? `v${data.versionNumber ?? 1}` : "Algorithm"}</span>
          </div>
        </div>
      </header>

      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 pt-6 pb-24 space-y-6">
        {isLoading && (
          <div role="status" className="space-y-6 animate-pulse">
            <div className="h-9 w-72 bg-secondary rounded" />
            <div className="h-24 w-full bg-secondary/60 rounded-xl" />
            <div className="h-64 w-full bg-secondary/40 rounded-xl" />
            <span className="sr-only">Loading algorithm...</span>
          </div>
        )}

        {isError && isNotFound && (
          <div
            role="alert"
            className="p-8 rounded-xl border border-border bg-card/60 text-center space-y-4"
          >
            <FileQuestion className="h-10 w-10 text-foreground/50 mx-auto" />
            <h1 className="text-2xl font-bold">404 — Algorithm Not Found</h1>
            <p className="text-sm text-foreground/60">
              No published algorithm matches <code className="font-mono">{slug}</code>.
            </p>
            <Link
              href="/map"
              className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-primary text-primary-foreground text-sm font-medium"
            >
              Return to Algorithm Map
            </Link>
          </div>
        )}

        {isError && !isNotFound && (
          <div
            role="alert"
            className="p-6 rounded-xl border border-red-500/30 bg-red-500/10 text-red-300 space-y-3"
          >
            <div className="flex items-center gap-2 font-semibold">
              <AlertTriangle className="h-5 w-5" />
              <span>Failed to load algorithm</span>
            </div>
            <p className="text-sm font-mono">{error?.message}</p>
            <button
              onClick={() => refetch()}
              className="px-3 py-1.5 rounded-lg bg-red-500/20 hover:bg-red-500/30 text-xs font-medium"
            >
              Retry
            </button>
          </div>
        )}

        {!isLoading && !isError && data && (
          <>
            <section className="space-y-2">
              <div className="flex flex-wrap items-center gap-2 text-xs font-mono sm:hidden">
                <span className="px-2 py-0.5 rounded bg-sky-500/15 text-sky-300 border border-sky-500/30 uppercase">
                  {data.worldSlug}
                </span>
                <span className="px-2 py-0.5 rounded bg-secondary text-foreground/70">
                  {data.category}
                </span>
                <span className="px-2 py-0.5 rounded bg-secondary text-foreground/70 capitalize">
                  {data.difficulty}
                </span>
              </div>
              <h1 className="text-2xl sm:text-3xl font-bold tracking-tight">{data.title}</h1>
              <p className="text-sm sm:text-base text-foreground/80 max-w-4xl">
                {data.concept.summary}
              </p>
            </section>

            {/* Algorithm Roadmap Stepper */}
            <RoadmapStepper
              roadmap={roadmapQuery.data}
              isLoading={roadmapQuery.isLoading}
              activeStage={activeStage}
              onSelectStage={selectStage}
              onCompleteStage={(stage) => completeStage.mutate(stage)}
              onStartQuiz={() => {
                setShowQuiz(true);
                selectStage("quiz");
              }}
              onOpenPractice={() => selectStage("practice")}
            />

            {/* Dynamic 5-Stage Workspace Tab Bar */}
            <div
              role="tablist"
              aria-label="Algorithm Workspace Stages"
              className="flex items-center gap-1 border-b border-border/60 overflow-x-auto pb-px"
            >
              {WORKSPACE_TABS.map((tab) => {
                const Icon = tab.icon;
                const isActive = activeStage === tab.key;
                const isQuizLocked =
                  tab.key === "quiz" && !roadmapQuery.data?.stages?.visualizeDone;
                return (
                  <button
                    key={tab.key}
                    role="tab"
                    type="button"
                    aria-selected={isActive}
                    data-testid={`workspace-tab-${tab.key}`}
                    onClick={() => selectStage(tab.key)}
                    className={`inline-flex items-center gap-2 px-4 py-2.5 text-sm font-medium whitespace-nowrap border-b-2 transition-colors ${
                      isActive
                        ? "border-primary text-primary bg-primary/5"
                        : "border-transparent text-foreground/65 hover:text-foreground hover:bg-secondary/40"
                    }`}
                  >
                    <Icon className="h-4 w-4 shrink-0" />
                    <span>{tab.label}</span>
                    {isQuizLocked && <Lock className="h-3 w-3 text-foreground/45" />}
                  </button>
                );
              })}
            </div>

            {/* Stage 5: Graded Quiz */}
            {activeStage === "quiz" && (
              <div className="max-w-3xl mx-auto w-full space-y-4">
                {showQuiz || roadmapQuery.data?.stages?.visualizeDone ? (
                  <QuizRunner
                    algorithmSlug={data.slug}
                    onClose={() => {
                      setShowQuiz(false);
                      selectStage("visualize");
                    }}
                  />
                ) : (
                  <div className="p-8 rounded-xl border border-border bg-card/60 text-center space-y-4">
                    <Lock className="h-8 w-8 text-foreground/50 mx-auto" />
                    <h2 className="text-lg font-semibold">Complete Visualize to Unlock Quiz</h2>
                    <p className="text-sm text-foreground/70 max-w-md mx-auto">
                      Step through the interactive visualization first so you can verify how the
                      algorithm behaves before taking the graded quiz.
                    </p>
                    <button
                      type="button"
                      onClick={() => selectStage("visualize")}
                      className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-primary text-primary-foreground text-sm font-medium"
                    >
                      <span>Go to Visualize</span>
                      <ArrowRight className="h-4 w-4" />
                    </button>
                  </div>
                )}
              </div>
            )}

            {/* Stage 2: Interactive Visualizer */}
            {activeStage === "visualize" && data.visualization && (
              <div className="space-y-4">
                <DynamicVisualizer
                  algorithm={data}
                  rendererType={data.visualization.renderer}
                  defaultInput={data.visualization.default_input as never}
                  legend={data.visualization.legend}
                  showComplexityChart={false}
                  onVisualizeComplete={() => {
                    if (!roadmapQuery.data?.stages?.visualizeDone) {
                      completeStage.mutate("visualize");
                    }
                  }}
                />
                <div className="flex justify-end">
                  <button
                    type="button"
                    onClick={() => selectStage("code")}
                    className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-secondary hover:bg-secondary/80 border border-border text-xs font-medium"
                  >
                    <span>Next: Code &amp; Debug</span>
                    <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            )}

            {/* Stage 1: Concept & Complexity (2-column editorial) */}
            {activeStage === "concept" && (
              <div className="space-y-4">
                <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
                  <section className="lg:col-span-7 p-6 rounded-xl border border-border bg-card/60 space-y-5">
                    <h2 className="text-lg font-semibold flex items-center gap-2">
                      <BookOpen className="h-5 w-5 text-primary" />
                      <span>Concept &amp; Intuition</span>
                    </h2>
                    <p className="text-sm text-foreground/85 leading-relaxed">
                      {data.concept.intuition}
                    </p>

                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-2">
                      <div className="p-4 rounded-lg border border-border/60 bg-background/50 space-y-2">
                        <h3 className="text-xs font-semibold uppercase tracking-wider text-emerald-400">
                          Real-World Uses
                        </h3>
                        <ul className="list-disc list-inside space-y-1.5 text-sm text-foreground/80">
                          {data.concept.real_world_uses.map((use, i) => (
                            <li key={i}>{use}</li>
                          ))}
                        </ul>
                      </div>
                      <div className="p-4 rounded-lg border border-amber-500/20 bg-amber-500/5 space-y-2">
                        <h3 className="text-xs font-semibold uppercase tracking-wider text-amber-400">
                          Common Mistakes
                        </h3>
                        <ul className="list-disc list-inside space-y-1.5 text-sm text-foreground/80">
                          {data.concept.common_mistakes.map((mistake, i) => (
                            <li key={i}>{mistake}</li>
                          ))}
                        </ul>
                      </div>
                    </div>
                  </section>

                  <div className="lg:col-span-5 lg:sticky lg:top-20 space-y-5">
                    <section className="p-5 rounded-xl border border-border bg-card/60 space-y-4">
                      <h2 className="text-base font-semibold flex items-center gap-2">
                        <Cpu className="h-4 w-4 text-primary" />
                        <span>Complexity Analysis</span>
                      </h2>
                      <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-xs font-mono">
                        <div className="p-2.5 rounded-lg bg-background/60 border border-border/50">
                          <span className="text-foreground/50 block">Best</span>
                          <span className="font-semibold text-emerald-400">
                            {data.concept.complexity.best}
                          </span>
                        </div>
                        <div className="p-2.5 rounded-lg bg-background/60 border border-border/50">
                          <span className="text-foreground/50 block">Average</span>
                          <span className="font-semibold text-sky-400">
                            {data.concept.complexity.average}
                          </span>
                        </div>
                        <div className="p-2.5 rounded-lg bg-background/60 border border-border/50">
                          <span className="text-foreground/50 block">Worst</span>
                          <span className="font-semibold text-amber-400">
                            {data.concept.complexity.worst}
                          </span>
                        </div>
                        <div className="p-2.5 rounded-lg bg-background/60 border border-border/50">
                          <span className="text-foreground/50 block">Space</span>
                          <span className="font-semibold">{data.concept.complexity.space}</span>
                        </div>
                      </div>
                      {data.concept.complexity.recurrence && (
                        <p className="text-xs font-mono text-foreground/70 pt-1">
                          Recurrence: {data.concept.complexity.recurrence}
                        </p>
                      )}
                    </section>

                    <ComplexityChart slug={data.slug} />
                  </div>
                </div>
                <div className="flex justify-end">
                  <button
                    type="button"
                    onClick={() => selectStage("visualize")}
                    className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-primary text-primary-foreground text-xs font-medium"
                  >
                    <span>Next: Interactive Visualizer</span>
                    <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            )}

            {/* Stage 3: Reference Code & Interactive Debug Mode */}
            {activeStage === "code" && (
              <div className="space-y-6">
                <section
                  aria-label="Interactive Code Playground"
                  className="p-5 sm:p-6 rounded-xl border border-border bg-card/60 space-y-4"
                >
                  <h2 className="text-lg font-semibold flex items-center gap-2">
                    <Code2 className="h-5 w-5 text-primary" />
                    <span>Code Playground &amp; Debug Mode</span>
                  </h2>
                  <DynamicCodeEditorPanel
                    algorithmSlug={data.slug}
                    referenceCode={data.code.python.source}
                    starterCode={{
                      python: data.code.python.source,
                      java: data.code.java.source,
                      cpp: data.code.cpp.source,
                    }}
                  />
                </section>

                <section className="p-5 sm:p-6 rounded-xl border border-border bg-card/60 space-y-5">
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <h2 className="text-lg font-semibold flex items-center gap-2">
                      <Code2 className="h-5 w-5 text-primary" />
                      <span>Reference Implementation</span>
                    </h2>
                    <div role="tablist" aria-label="Code language" className="flex gap-2">
                      {LANGUAGES.map((lang) => (
                        <button
                          key={lang.key}
                          role="tab"
                          aria-selected={selectedLang === lang.key}
                          onClick={() => setSelectedLang(lang.key)}
                          className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors border ${
                            selectedLang === lang.key
                              ? "bg-primary text-primary-foreground border-primary"
                              : "bg-secondary text-secondary-foreground border-border hover:bg-secondary/80"
                          }`}
                        >
                          {lang.label}
                        </button>
                      ))}
                    </div>
                  </div>

                  {(() => {
                    const codeEntry = data.code[selectedLang];
                    const note = data.learnInLanguages[selectedLang];
                    const lines = codeEntry.source.split("\n");

                    return (
                      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
                        <pre
                          tabIndex={0}
                          aria-label="Reference implementation code listing"
                          className="lg:col-span-7 p-4 rounded-lg bg-background/80 border border-border overflow-x-auto text-xs font-mono leading-6"
                        >
                          <code>
                            {lines.map((line, idx) => {
                              const lineNo = String(idx + 1);
                              const explanation = codeEntry.line_explanations?.[lineNo];
                              return (
                                <div
                                  key={lineNo}
                                  title={explanation}
                                  className="flex gap-4 hover:bg-secondary/30 px-1 rounded"
                                >
                                  <span className="w-6 text-right select-none text-foreground/60">
                                    {lineNo}
                                  </span>
                                  <span className="flex-1">{highlightLine(line)}</span>
                                </div>
                              );
                            })}
                          </code>
                        </pre>

                        <div className="lg:col-span-5 p-4 rounded-lg bg-background/50 border border-border/60 space-y-3">
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <h3 className="text-sm font-semibold">{note.title}</h3>
                            <code className="text-xs font-mono px-2 py-0.5 rounded bg-secondary text-foreground/80">
                              {note.standard_library}
                            </code>
                          </div>
                          <p className="text-sm text-foreground/75">{note.notes}</p>
                          <ul className="list-disc list-inside space-y-1 text-xs text-foreground/70">
                            {note.gotchas.map((g, i) => (
                              <li key={i}>{g}</li>
                            ))}
                          </ul>
                        </div>
                      </div>
                    );
                  })()}
                </section>

                <div className="flex justify-end">
                  <button
                    type="button"
                    onClick={() => selectStage("practice")}
                    className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-secondary hover:bg-secondary/80 border border-border text-xs font-medium"
                  >
                    <span>Next: Practice Problems</span>
                    <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            )}

            {/* Stage 4: GfG-Style Practice Problems Workspace */}
            {activeStage === "practice" && <DynamicPracticeWorkspace algorithmSlug={data.slug} />}
          </>
        )}
      </main>
    </div>
  );
}
