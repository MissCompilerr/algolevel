"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiClient, ApiError } from "@/lib/api-client";

export interface PracticeProblemSummary {
  id: string;
  slug: string;
  title: string;
  difficulty: "easy" | "medium" | "hard";
  sortOrder: number;
  status: "UNSOLVED" | "ATTEMPTED" | "SELF_VERIFIED" | "SOLVED";
  attempts: number;
  failedAttempts: number;
  verificationLevel: "SERVER_VERIFIED" | "SELF_VERIFIED" | null;
}

export interface SampleTestDto {
  label: string;
  input: Record<string, unknown>;
  expectedOutput: unknown;
}

export interface PracticeProblemDetail {
  id: string;
  algorithmSlug: string;
  slug: string;
  title: string;
  difficulty: "easy" | "medium" | "hard";
  promptMd: string;
  inputFormat: string;
  outputFormat: string;
  constraints: string[];
  starterCode: Record<"python" | "java" | "cpp", string>;
  sampleTests: SampleTestDto[];
  hintCount: number;
  unlockedHints: number[];
  solutionUnlocked: boolean;
  status: "UNSOLVED" | "ATTEMPTED" | "SELF_VERIFIED" | "SOLVED";
  attempts: number;
  failedAttempts: number;
  verificationLevel: "SERVER_VERIFIED" | "SELF_VERIFIED" | null;
}

export interface PracticeSubmissionResponse {
  id: string | null;
  problemId: string;
  language: "python" | "java" | "cpp";
  verdict:
    | "ACCEPTED"
    | "WRONG_ANSWER"
    | "TIME_LIMIT"
    | "RUNTIME_ERROR"
    | "COMPILE_ERROR"
    | "JUDGE_UNAVAILABLE";
  verificationLevel: "SERVER_VERIFIED" | "SELF_VERIFIED";
  countsForXp: boolean;
  runtimeMs: number | null;
  passedCount: number;
  totalCount: number;
  errorDetail: string | null;
  firstFailingSample: {
    label: string;
    input: string;
    expectedOutput: string;
    actualOutput: string;
  } | null;
  testResults: Array<{
    testIndex: number;
    isSample: boolean;
    verdict: string;
    runtimeMs: number;
  }>;
  createdAt: string;
}

export interface PracticeSubmissionHistoryItem {
  id: string;
  language: "python" | "java" | "cpp";
  code: string;
  verdict: string;
  verificationLevel: "SERVER_VERIFIED" | "SELF_VERIFIED";
  countsForXp: boolean;
  runtimeMs: number | null;
  passedCount: number;
  totalCount: number;
  createdAt: string;
}

export interface PracticeHintResponse {
  level: number;
  hintText: string;
  unlocked: boolean;
}

export interface PracticeSolutionResponse {
  problemId: string;
  slug: string;
  solutions: Record<string, string>;
}

interface ApiEnvelope<T> {
  success: boolean;
  data: T;
}

export function usePracticeProblems(algorithmSlug: string) {
  return useQuery<PracticeProblemSummary[]>({
    queryKey: ["practice", "problems", algorithmSlug],
    queryFn: async () => {
      const res = await apiClient<ApiEnvelope<PracticeProblemSummary[]>>(
        `/api/v1/practice/problems?algorithm=${encodeURIComponent(algorithmSlug)}`
      );
      return res.data;
    },
    enabled: Boolean(algorithmSlug),
  });
}

export function usePracticeProblem(problemId: string | null) {
  return useQuery<PracticeProblemDetail>({
    queryKey: ["practice", "problem", problemId],
    queryFn: async () => {
      const res = await apiClient<ApiEnvelope<PracticeProblemDetail>>(
        `/api/v1/practice/problems/${problemId}`
      );
      return res.data;
    },
    enabled: Boolean(problemId),
  });
}

export function usePracticeSubmissions(problemId: string | null) {
  return useQuery<PracticeSubmissionHistoryItem[]>({
    queryKey: ["practice", "submissions", problemId],
    queryFn: async () => {
      const res = await apiClient<ApiEnvelope<PracticeSubmissionHistoryItem[]>>(
        `/api/v1/practice/problems/${problemId}/submissions`
      );
      return res.data;
    },
    enabled: Boolean(problemId),
  });
}

export async function fetchPracticeHint(
  problemId: string,
  level: number
): Promise<PracticeHintResponse> {
  const res = await apiClient<ApiEnvelope<PracticeHintResponse>>(
    `/api/v1/practice/problems/${problemId}/hints/${level}`
  );
  return res.data;
}

export async function fetchPracticeSolution(problemId: string): Promise<PracticeSolutionResponse> {
  const res = await apiClient<ApiEnvelope<PracticeSolutionResponse>>(
    `/api/v1/practice/problems/${problemId}/solution`
  );
  return res.data;
}

export function useSubmitPractice(algorithmSlug: string, problemId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (payload: {
      language: "python" | "java" | "cpp";
      code: string;
      idempotencyKey: string;
    }) => {
      const res = await apiClient<ApiEnvelope<PracticeSubmissionResponse>>(
        `/api/v1/practice/problems/${problemId}/submissions`,
        {
          method: "POST",
          body: JSON.stringify(payload),
        }
      );
      return res.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["practice", "problems", algorithmSlug] });
      queryClient.invalidateQueries({ queryKey: ["practice", "problem", problemId] });
      queryClient.invalidateQueries({ queryKey: ["practice", "submissions", problemId] });
      queryClient.invalidateQueries({ queryKey: ["progress", "roadmap", algorithmSlug] });
    },
  });
}

export function useSelfVerifyPractice(algorithmSlug: string, problemId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (payload: {
      language: "python" | "java" | "cpp";
      code: string;
      passed: boolean;
      idempotencyKey: string;
    }) => {
      const res = await apiClient<ApiEnvelope<PracticeSubmissionResponse>>(
        `/api/v1/practice/problems/${problemId}/self-verify`,
        {
          method: "POST",
          body: JSON.stringify(payload),
        }
      );
      return res.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["practice", "problems", algorithmSlug] });
      queryClient.invalidateQueries({ queryKey: ["practice", "problem", problemId] });
      queryClient.invalidateQueries({ queryKey: ["practice", "submissions", problemId] });
      queryClient.invalidateQueries({ queryKey: ["progress", "roadmap", algorithmSlug] });
    },
  });
}

export function formatPracticeApiError(err: unknown): string {
  if (err instanceof ApiError) {
    if (err.status === 429) {
      return "Too many submissions — please wait a moment before submitting again. Sample runs still work.";
    }
    return err.message;
  }
  if (err instanceof Error) {
    return err.message;
  }
  return "Request failed";
}
