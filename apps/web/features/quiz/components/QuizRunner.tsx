"use client";

import React, { useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { motion, useReducedMotion } from "framer-motion";
import { CheckCircle2, Clock, Star, XCircle, AlertTriangle } from "lucide-react";
import {
  useStartQuiz,
  useSubmitQuiz,
  type QuizAttemptStartResponse,
  type QuizSubmitResponse,
} from "../hooks/useQuizApi";

export interface QuizRunnerProps {
  algorithmSlug: string;
  onClose?: () => void;
}

export function QuizRunner({ algorithmSlug, onClose }: QuizRunnerProps) {
  const startQuiz = useStartQuiz(algorithmSlug);
  const submitQuiz = useSubmitQuiz(algorithmSlug);
  const prefersReducedMotion = useReducedMotion();

  const [attempt, setAttempt] = useState<QuizAttemptStartResponse | null>(null);
  const [result, setResult] = useState<QuizSubmitResponse | null>(null);
  const [currentIdx, setCurrentIdx] = useState(0);
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [secondsLeft, setSecondsLeft] = useState<number>(20 * 60);

  const idempotencyKey = useMemo(
    () => (attempt?.attemptId ? `submit-${attempt.attemptId}` : "submit-pending"),
    [attempt?.attemptId]
  );

  const handleStart = async () => {
    setResult(null);
    setConfirmOpen(false);
    setCurrentIdx(0);
    setAnswers({});
    try {
      const started = await startQuiz.mutateAsync();
      setAttempt(started);
    } catch {
      // Error surfaced via startQuiz.isError
    }
  };

  useEffect(() => {
    if (!attempt?.expiresAt || result) return;
    const updateTimer = () => {
      const diff = Math.max(
        0,
        Math.floor((new Date(attempt.expiresAt!).getTime() - Date.now()) / 1000)
      );
      setSecondsLeft(diff);
    };
    updateTimer();
    const id = window.setInterval(updateTimer, 1000);
    return () => window.clearInterval(id);
  }, [attempt?.expiresAt, result]);

  const questions = useMemo(() => attempt?.questions ?? [], [attempt?.questions]);
  const currentQuestion = questions[currentIdx];

  useEffect(() => {
    if (!attempt || result || !currentQuestion) return;

    const onKeyDown = (e: KeyboardEvent) => {
      if (e.target instanceof HTMLElement && e.target.tagName === "INPUT") return;
      const opts = currentQuestion.options ?? [];
      if (["1", "2", "3", "4"].includes(e.key)) {
        const opt = opts[Number(e.key) - 1];
        if (opt?.key && currentQuestion.questionId) {
          setAnswers((prev) => ({ ...prev, [currentQuestion.questionId!]: opt.key! }));
        }
      } else if (e.key === "Enter") {
        e.preventDefault();
        if (currentIdx < questions.length - 1) {
          setCurrentIdx((i) => i + 1);
        } else {
          setConfirmOpen(true);
        }
      }
    };

    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [attempt, result, currentQuestion, currentIdx, questions.length]);

  const handleSubmit = async () => {
    if (!attempt?.attemptId) return;
    const payload = questions.map((q) => ({
      questionId: q.questionId!,
      selectedOptionKey: answers[q.questionId!] ?? "",
    }));
    const validAnswers = payload.filter((a) => a.selectedOptionKey.length > 0);
    try {
      const res = await submitQuiz.mutateAsync({
        attemptId: attempt.attemptId,
        body: {
          answers: validAnswers,
          idempotencyKey,
        },
      });
      setResult(res);
      setConfirmOpen(false);
    } catch {
      // Answers remain in state; error surfaced via submitQuiz.isError
    }
  };

  if (!attempt && !result) {
    return (
      <section className="rounded-xl border border-primary/40 bg-card/70 p-6 space-y-4">
        <div className="flex items-center justify-between gap-2">
          <h3 className="text-lg font-bold">Graded Quiz</h3>
          {onClose && (
            <button type="button" onClick={onClose} className="text-xs text-foreground/70">
              Close
            </button>
          )}
        </div>
        <p className="text-sm text-foreground/75">
          Score 70%+ for 1 star (unlocks next level), 85%+ for 2 stars, and 100% + practice for 3
          stars.
        </p>
        {startQuiz.isError && (
          <p role="alert" className="text-xs text-red-300 font-mono">
            {startQuiz.error.message}
          </p>
        )}
        <button
          type="button"
          onClick={handleStart}
          disabled={startQuiz.isPending}
          className="px-4 py-2 rounded-lg bg-primary text-primary-foreground text-sm font-semibold disabled:opacity-50"
        >
          {startQuiz.isPending ? "Starting..." : "Begin Quiz Attempt"}
        </button>
      </section>
    );
  }

  if (result) {
    return (
      <section
        aria-label="Quiz Results"
        className="rounded-xl border border-border bg-card/70 p-6 space-y-5"
      >
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-border/50 pb-4">
          <div>
            <h3 className="text-xl font-bold">
              Quiz Results: {result.score}% ({result.correctCount}/{result.totalQuestions})
            </h3>
            <p className="text-xs text-foreground/70">
              {result.passed
                ? "Passed! Your progress and stars have been saved."
                : "Score below 70%. Review the explanations below and retry."}
            </p>
          </div>

          <div className="flex items-center gap-1" aria-label={`${result.totalStars} stars`}>
            {[1, 2, 3].map((s) => (
              <motion.div
                key={s}
                initial={prefersReducedMotion ? false : { scale: 0.5, opacity: 0 }}
                animate={{ scale: 1, opacity: 1 }}
                transition={prefersReducedMotion ? { duration: 0 } : { delay: s * 0.12 }}
              >
                <Star
                  className={`h-6 w-6 ${
                    s <= (result.totalStars ?? 0)
                      ? "fill-amber-400 text-amber-400"
                      : "text-foreground/25"
                  }`}
                />
              </motion.div>
            ))}
          </div>
        </div>

        {result.unlockedLevels && result.unlockedLevels.length > 0 && (
          <div
            role="status"
            className="p-3 rounded-lg bg-emerald-500/15 border border-emerald-500/30 text-emerald-300 text-sm font-semibold"
          >
            Unlocked: {result.unlockedLevels.join(", ")}!
          </div>
        )}

        <div className="space-y-3">
          {(result.review ?? []).map((item, i) => (
            <div
              key={item.questionId ?? i}
              className="p-4 rounded-lg border border-border bg-background/60 space-y-1.5 text-sm"
            >
              <div className="flex items-start justify-between gap-2">
                <span className="font-medium">
                  {i + 1}. {item.prompt}
                </span>
                {item.isCorrect ? (
                  <CheckCircle2 className="h-4 w-4 text-emerald-400 shrink-0" />
                ) : (
                  <XCircle className="h-4 w-4 text-rose-400 shrink-0" />
                )}
              </div>
              <p className="text-xs font-mono text-foreground/70">
                Your answer: {item.selectedOptionKey || "(none)"} • Correct: {item.correctOptionKey}
              </p>
              <p className="text-xs text-foreground/80">{item.explanation}</p>
            </div>
          ))}
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <button
            type="button"
            onClick={handleStart}
            className="px-4 py-2 rounded-lg bg-primary text-primary-foreground text-xs font-semibold"
          >
            Retry Quiz
          </button>
          <Link
            href="/map"
            className="px-4 py-2 rounded-lg border border-border bg-secondary text-xs font-semibold"
          >
            Back to Map
          </Link>
        </div>
      </section>
    );
  }

  const mins = Math.floor(secondsLeft / 60);
  const secs = String(secondsLeft % 60).padStart(2, "0");
  const answeredCount = Object.keys(answers).length;

  return (
    <section
      aria-label="Active Quiz"
      className="rounded-xl border border-primary/40 bg-card/70 p-6 space-y-5"
    >
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs font-mono">
        <span>
          Question {currentIdx + 1} of {questions.length}
        </span>
        <span className="inline-flex items-center gap-1 text-foreground/80">
          <Clock className="h-3.5 w-3.5" />
          <span>
            {mins}:{secs}
          </span>
        </span>
      </div>

      {currentQuestion && (
        <div className="space-y-4">
          <p className="text-base font-semibold">{currentQuestion.prompt}</p>
          <div className="space-y-2" role="radiogroup" aria-label="Answer options">
            {(currentQuestion.options ?? []).map((opt, idx) => {
              const selected = answers[currentQuestion.questionId!] === opt.key;
              return (
                <button
                  key={opt.key}
                  type="button"
                  role="radio"
                  aria-checked={selected}
                  onClick={() =>
                    setAnswers((prev) => ({
                      ...prev,
                      [currentQuestion.questionId!]: opt.key!,
                    }))
                  }
                  className={`w-full text-left p-3 rounded-lg border text-sm transition-colors flex items-center gap-3 ${
                    selected
                      ? "border-primary bg-primary/15 text-foreground"
                      : "border-border bg-background/50 hover:bg-background/80"
                  }`}
                >
                  <span className="font-mono text-xs px-2 py-0.5 rounded bg-secondary">
                    {idx + 1}
                  </span>
                  <span>{opt.text}</span>
                </button>
              );
            })}
          </div>
        </div>
      )}

      {submitQuiz.isError && (
        <div
          role="alert"
          className="p-3 rounded-lg border border-red-500/30 bg-red-500/10 text-red-300 text-xs space-y-2"
        >
          <div className="flex items-center gap-2 font-semibold">
            <AlertTriangle className="h-4 w-4" />
            <span>{submitQuiz.error.message}</span>
          </div>
          {submitQuiz.error.status === 410 ? (
            <button
              type="button"
              onClick={handleStart}
              className="px-3 py-1 rounded bg-primary text-primary-foreground font-semibold"
            >
              Start New Attempt
            </button>
          ) : (
            <button
              type="button"
              onClick={handleSubmit}
              className="px-3 py-1 rounded bg-red-500/20 font-semibold"
            >
              Retry Submit (answers kept)
            </button>
          )}
        </div>
      )}

      {confirmOpen ? (
        <div className="p-4 rounded-lg border border-amber-500/30 bg-amber-500/10 flex flex-wrap items-center justify-between gap-3">
          <span className="text-xs font-medium">
            Submit {answeredCount} of {questions.length} answered questions?
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => setConfirmOpen(false)}
              className="px-3 py-1.5 rounded border border-border bg-secondary text-xs"
            >
              Review
            </button>
            <button
              type="button"
              disabled={submitQuiz.isPending}
              onClick={handleSubmit}
              className="px-3 py-1.5 rounded bg-primary text-primary-foreground text-xs font-semibold"
            >
              {submitQuiz.isPending ? "Grading..." : "Confirm Submit"}
            </button>
          </div>
        </div>
      ) : (
        <div className="flex items-center justify-between gap-2">
          <button
            type="button"
            disabled={currentIdx === 0}
            onClick={() => setCurrentIdx((i) => Math.max(0, i - 1))}
            className="px-3 py-1.5 rounded-lg border border-border bg-secondary text-xs disabled:opacity-40"
          >
            Previous
          </button>

          {currentIdx < questions.length - 1 ? (
            <button
              type="button"
              onClick={() => setCurrentIdx((i) => Math.min(questions.length - 1, i + 1))}
              className="px-4 py-1.5 rounded-lg bg-primary text-primary-foreground text-xs font-semibold"
            >
              Next Question
            </button>
          ) : (
            <button
              type="button"
              onClick={() => setConfirmOpen(true)}
              className="px-4 py-1.5 rounded-lg bg-primary text-primary-foreground text-xs font-semibold"
            >
              Finish & Submit
            </button>
          )}
        </div>
      )}
    </section>
  );
}
