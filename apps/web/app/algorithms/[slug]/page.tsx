"use client";

import { useState } from "react";
import dynamic from "next/dynamic";
import Link from "next/link";
import { useParams } from "next/navigation";
import { ArrowLeft, BookOpen, Code2, Cpu, AlertTriangle, FileQuestion } from "lucide-react";
import {
  ContentNotFoundError,
  type SupportedLanguage,
  useAlgorithmDetail,
} from "@/features/content";
import { useAlgorithmRoadmap, useCompleteStage } from "@/features/progress/hooks/useProgressApi";
import { RoadmapStepper } from "@/features/progress/components/RoadmapStepper";
import { QuizRunner } from "@/features/quiz/components/QuizRunner";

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

export default function AlgorithmDetailPage() {
  const params = useParams<{ slug: string }>();
  const slug = typeof params?.slug === "string" ? params.slug : "";
  const [selectedLang, setSelectedLang] = useState<SupportedLanguage>("python");
  const [showQuiz, setShowQuiz] = useState(false);
  const { data, error, isLoading, isError, refetch } = useAlgorithmDetail(slug);
  const roadmapQuery = useAlgorithmRoadmap(slug);
  const completeStage = useCompleteStage(slug);

  const isNotFound = error instanceof ContentNotFoundError;

  return (
    <div className="flex flex-col min-h-screen">
      <header className="border-b border-border/40 px-6 py-4 flex items-center justify-between">
        <Link
          href="/map"
          className="inline-flex items-center gap-2 text-sm text-foreground/70 hover:text-foreground transition-colors"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Map</span>
        </Link>
        <span className="text-xs font-mono text-foreground/70">
          {data ? `${data.worldSlug.toUpperCase()} • v${data.versionNumber ?? 1}` : "Algorithm"}
        </span>
      </header>

      <main className="flex-1 max-w-5xl w-full mx-auto px-6 py-10 space-y-8">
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
            <section className="space-y-3">
              <div className="flex flex-wrap items-center gap-2 text-xs font-mono">
                <span className="px-2 py-0.5 rounded bg-sky-500/15 text-sky-300 border border-sky-500/30 uppercase">
                  {data.worldSlug}
                </span>
                <span className="px-2 py-0.5 rounded bg-secondary text-foreground/70">
                  {data.category}
                </span>
                <span className="px-2 py-0.5 rounded bg-secondary text-foreground/70 capitalize">
                  {data.difficulty}
                </span>
                {data.reviewedBy && (
                  <span className="text-foreground/50">Reviewed by {data.reviewedBy}</span>
                )}
              </div>
              <h1 className="text-3xl font-bold tracking-tight">{data.title}</h1>
              <p className="text-base text-foreground/80">{data.concept.summary}</p>
            </section>

            {/* Algorithm Roadmap Stepper */}
            <RoadmapStepper
              roadmap={roadmapQuery.data}
              isLoading={roadmapQuery.isLoading}
              onCompleteStage={(stage) => completeStage.mutate(stage)}
              onStartQuiz={() => setShowQuiz(true)}
              onOpenPractice={() => {
                document
                  .getElementById("practice-workspace")
                  ?.scrollIntoView({ behavior: "smooth" });
              }}
            />

            {/* Graded Quiz Runner */}
            {showQuiz && (
              <QuizRunner algorithmSlug={data.slug} onClose={() => setShowQuiz(false)} />
            )}

            {/* Interactive Visualizer */}
            {data.visualization && (
              <DynamicVisualizer
                algorithm={data}
                rendererType={data.visualization.renderer}
                defaultInput={data.visualization.default_input as never}
                legend={data.visualization.legend}
                onVisualizeComplete={() => {
                  if (!roadmapQuery.data?.stages?.visualizeDone) {
                    completeStage.mutate("visualize");
                  }
                }}
              />
            )}

            {/* Concept & Intuition */}
            <section className="p-6 rounded-xl border border-border bg-card/60 space-y-5">
              <h2 className="text-lg font-semibold flex items-center gap-2">
                <BookOpen className="h-5 w-5 text-primary" />
                <span>Concept & Intuition</span>
              </h2>
              <p className="text-sm text-foreground/80 leading-relaxed">{data.concept.intuition}</p>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-6 pt-2">
                <div>
                  <h3 className="text-xs font-semibold uppercase tracking-wider text-foreground/50 mb-2">
                    Real-World Uses
                  </h3>
                  <ul className="list-disc list-inside space-y-1.5 text-sm text-foreground/80">
                    {data.concept.real_world_uses.map((use, i) => (
                      <li key={i}>{use}</li>
                    ))}
                  </ul>
                </div>
                <div>
                  <h3 className="text-xs font-semibold uppercase tracking-wider text-foreground/50 mb-2">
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

            {/* Complexity Table */}
            <section className="p-6 rounded-xl border border-border bg-card/60 space-y-4">
              <h2 className="text-lg font-semibold flex items-center gap-2">
                <Cpu className="h-5 w-5 text-primary" />
                <span>Complexity Analysis</span>
              </h2>
              <div className="overflow-x-auto">
                <table className="w-full text-sm text-left border-collapse">
                  <thead>
                    <tr className="border-b border-border/60 text-foreground/60">
                      <th className="py-2 pr-4 font-medium">Best</th>
                      <th className="py-2 pr-4 font-medium">Average</th>
                      <th className="py-2 pr-4 font-medium">Worst</th>
                      <th className="py-2 font-medium">Space</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr className="font-mono">
                      <td className="py-3 pr-4">{data.concept.complexity.best}</td>
                      <td className="py-3 pr-4">{data.concept.complexity.average}</td>
                      <td className="py-3 pr-4">{data.concept.complexity.worst}</td>
                      <td className="py-3">{data.concept.complexity.space}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
              {data.concept.complexity.recurrence && (
                <p className="text-xs font-mono text-foreground/70">
                  Recurrence: {data.concept.complexity.recurrence}
                </p>
              )}
            </section>

            {/* Code Tabs + Learn in Languages */}
            <section className="p-6 rounded-xl border border-border bg-card/60 space-y-5">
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
                  <div className="space-y-5">
                    <pre
                      tabIndex={0}
                      aria-label="Reference implementation code listing"
                      className="p-4 rounded-lg bg-background/80 border border-border overflow-x-auto text-xs font-mono leading-6"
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

                    <div className="p-4 rounded-lg bg-background/50 border border-border/60 space-y-3">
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

            {/* Interactive Code Playground & Debug Sandbox */}
            <section
              aria-label="Interactive Code Playground"
              className="p-6 rounded-xl border border-border bg-card/60 space-y-4"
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

            {/* GfG-Style Practice Problems Workspace */}
            <DynamicPracticeWorkspace algorithmSlug={data.slug} />
          </>
        )}
      </main>
    </div>
  );
}
