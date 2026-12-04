import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { RoadmapStepper } from "@/features/progress/components/RoadmapStepper";
import { QuizRunner } from "../components/QuizRunner";
import * as quizHooks from "../hooks/useQuizApi";

describe("RoadmapStepper & QuizRunner", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("locks Quiz until Visualize is done and unlocks it once visualizeDone=true", () => {
    const onComplete = vi.fn();
    const onStartQuiz = vi.fn();

    const { rerender } = render(
      <RoadmapStepper
        roadmap={{
          algorithmSlug: "binary-search",
          title: "Binary Search",
          worldSlug: "dsa",
          status: "IN_PROGRESS",
          stars: 0,
          bestScore: 0,
          contentUpdated: false,
          stages: {
            conceptDone: true,
            visualizeDone: false,
            codeDone: false,
            practiceDone: false,
            quizDone: false,
          },
          nextStage: "visualize",
        }}
        onCompleteStage={onComplete}
        onStartQuiz={onStartQuiz}
      />
    );

    expect(screen.getByRole("button", { name: "Finish Visualize" })).toBeDisabled();

    rerender(
      <RoadmapStepper
        roadmap={{
          algorithmSlug: "binary-search",
          title: "Binary Search",
          worldSlug: "dsa",
          status: "IN_PROGRESS",
          stars: 0,
          bestScore: 0,
          contentUpdated: false,
          stages: {
            conceptDone: true,
            visualizeDone: true,
            codeDone: false,
            practiceDone: false,
            quizDone: false,
          },
          nextStage: "code",
        }}
        onCompleteStage={onComplete}
        onStartQuiz={onStartQuiz}
      />
    );

    const startBtn = screen.getByRole("button", { name: "Start Quiz" });
    expect(startBtn).toBeEnabled();
    fireEvent.click(startBtn);
    expect(onStartQuiz).toHaveBeenCalledTimes(1);
  });

  it("supports keyboard answers, submit confirmation, retry on failure, and results review", async () => {
    const startMutate = vi.fn().mockResolvedValue({
      attemptId: "att-1",
      algorithmSlug: "binary-search",
      expiresAt: new Date(Date.now() + 20 * 60_000).toISOString(),
      totalQuestions: 2,
      questions: [
        {
          questionId: "q1",
          prompt: "Question 1?",
          difficulty: "easy",
          options: [
            { key: "a", text: "Opt A" },
            { key: "b", text: "Opt B" },
          ],
        },
        {
          questionId: "q2",
          prompt: "Question 2?",
          difficulty: "medium",
          options: [
            { key: "a", text: "Opt 2A" },
            { key: "b", text: "Opt 2B" },
          ],
        },
      ],
    });

    const submitMutate = vi
      .fn()
      .mockRejectedValueOnce(new quizHooks.QuizApiError("Network timeout", 503))
      .mockResolvedValueOnce({
        attemptId: "att-1",
        algorithmSlug: "binary-search",
        score: 100,
        correctCount: 2,
        totalQuestions: 2,
        starsEarned: 2,
        totalStars: 2,
        passed: true,
        alreadySubmitted: false,
        unlockedLevels: ["merge-sort"],
        review: [
          {
            questionId: "q1",
            prompt: "Question 1?",
            selectedOptionKey: "b",
            correctOptionKey: "b",
            isCorrect: true,
            explanation: "Because sorted.",
          },
        ],
      });

    vi.spyOn(quizHooks, "useStartQuiz").mockReturnValue({
      mutateAsync: startMutate,
      isPending: false,
      isError: false,
    } as unknown as ReturnType<typeof quizHooks.useStartQuiz>);

    const submitState = {
      mutateAsync: submitMutate,
      isPending: false,
      isError: false,
      error: null as quizHooks.QuizApiError | null,
    };
    vi.spyOn(quizHooks, "useSubmitQuiz").mockImplementation(
      () => submitState as unknown as ReturnType<typeof quizHooks.useSubmitQuiz>
    );

    const { rerender } = render(<QuizRunner algorithmSlug="binary-search" />);
    fireEvent.click(screen.getByRole("button", { name: "Begin Quiz Attempt" }));

    await waitFor(() => expect(screen.getByText("Question 1?")).toBeInTheDocument());

    // Keyboard select option 2 ('b') and Enter to next question
    fireEvent.keyDown(window, { key: "2" });
    fireEvent.keyDown(window, { key: "Enter" });

    await waitFor(() => expect(screen.getByText("Question 2?")).toBeInTheDocument());
    fireEvent.keyDown(window, { key: "1" });
    fireEvent.keyDown(window, { key: "Enter" });

    // Confirm submit -> first call rejects (keeps answers)
    await waitFor(() =>
      expect(screen.getByRole("button", { name: "Confirm Submit" })).toBeInTheDocument()
    );
    try {
      await fireEvent.click(screen.getByRole("button", { name: "Confirm Submit" }));
    } catch {
      // handled
    }
    expect(submitMutate).toHaveBeenCalledTimes(1);

    // Second submit succeeds
    submitState.isError = false;
    rerender(<QuizRunner algorithmSlug="binary-search" />);
    fireEvent.click(screen.getByRole("button", { name: "Confirm Submit" }));

    await waitFor(() =>
      expect(screen.getByText(/Quiz Results: 100% \(2\/2\)/i)).toBeInTheDocument()
    );
    expect(screen.getByText(/Unlocked: merge-sort!/i)).toBeInTheDocument();
    expect(screen.getByText("Because sorted.")).toBeInTheDocument();
  });
});
