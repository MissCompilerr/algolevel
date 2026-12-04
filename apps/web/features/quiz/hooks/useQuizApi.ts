"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { createApiClient, type components } from "@algolevel/api-client";
import { env } from "@/lib/env";
import { buildActorHeaders } from "@/features/progress/hooks/useProgressApi";

const client = createApiClient({ baseUrl: env.NEXT_PUBLIC_API_URL });

export type QuizAttemptStartResponse = components["schemas"]["QuizAttemptStartResponse"];
export type QuizSubmitRequest = components["schemas"]["QuizSubmitRequest"];
export type QuizSubmitResponse = components["schemas"]["QuizSubmitResponse"];

export class QuizApiError extends Error {
  public readonly status: number;
  constructor(message: string, status: number) {
    super(message);
    this.name = "QuizApiError";
    this.status = status;
  }
}

export function useStartQuiz(algorithmSlug: string) {
  return useMutation<QuizAttemptStartResponse, QuizApiError>({
    mutationFn: async () => {
      const { data, error, response } = await client.raw.POST(
        "/api/v1/quizzes/{algorithmSlug}/attempts",
        {
          params: { path: { algorithmSlug } },
          headers: buildActorHeaders(),
        }
      );
      if (error || !data?.data) {
        throw new QuizApiError(`Failed to start quiz (HTTP ${response.status})`, response.status);
      }
      return data.data;
    },
  });
}

export function useSubmitQuiz(algorithmSlug: string) {
  const queryClient = useQueryClient();
  return useMutation<
    QuizSubmitResponse,
    QuizApiError,
    { attemptId: string; body: QuizSubmitRequest }
  >({
    mutationFn: async ({ attemptId, body }) => {
      const { data, error, response } = await client.raw.POST(
        "/api/v1/quizzes/attempts/{id}/submit",
        {
          params: { path: { id: attemptId } },
          headers: buildActorHeaders(),
          body,
        }
      );
      if (error || !data?.data) {
        throw new QuizApiError(
          response.status === 410
            ? "Your quiz attempt has expired. Please start a new attempt."
            : `Failed to submit quiz (HTTP ${response.status})`,
          response.status
        );
      }
      return data.data;
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["algorithm-roadmap", algorithmSlug] });
      void queryClient.invalidateQueries({ queryKey: ["progress-map"] });
      void queryClient.invalidateQueries({ queryKey: ["progress-continue"] });
    },
  });
}
