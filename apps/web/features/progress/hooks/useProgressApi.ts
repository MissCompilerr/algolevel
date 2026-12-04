"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { createApiClient, type components } from "@algolevel/api-client";
import { env } from "@/lib/env";

const client = createApiClient({ baseUrl: env.NEXT_PUBLIC_API_URL });

export type MapLevelDto = components["schemas"]["MapLevelDto"];
export type RoadmapResponse = components["schemas"]["RoadmapResponse"];
export type ContinueResponse = components["schemas"]["ContinueResponse"];

export function getOrCreateAnonId(): string {
  if (typeof window === "undefined") return "";
  const key = "algolevel_anon_id";
  let existing = window.localStorage.getItem(key);
  if (!existing) {
    existing =
      typeof crypto !== "undefined" && crypto.randomUUID
        ? crypto.randomUUID()
        : `anon-${Date.now()}`;
    window.localStorage.setItem(key, existing);
  }
  return existing;
}

export function buildActorHeaders(): Record<string, string> {
  const anonId = getOrCreateAnonId();
  return anonId ? { "X-Anon-Id": anonId } : {};
}

export function useProgressMap(worldSlug: string) {
  return useQuery<MapLevelDto[], Error>({
    queryKey: ["progress-map", worldSlug],
    queryFn: async () => {
      const { data, error, response } = await client.raw.GET("/api/v1/progress/map", {
        params: { query: { world: worldSlug } },
        headers: buildActorHeaders(),
      });
      if (error || !data?.data) {
        throw new Error(`Failed to load map for '${worldSlug}' (HTTP ${response.status})`);
      }
      return data.data;
    },
  });
}

export function useContinueProgress() {
  return useQuery<ContinueResponse, Error>({
    queryKey: ["progress-continue"],
    queryFn: async () => {
      const { data, error, response } = await client.raw.GET("/api/v1/progress/continue", {
        headers: buildActorHeaders(),
      });
      if (error || !data?.data) {
        throw new Error(`Failed to load continue status (HTTP ${response.status})`);
      }
      return data.data;
    },
  });
}

export function useAlgorithmRoadmap(slug: string) {
  return useQuery<RoadmapResponse, Error>({
    queryKey: ["algorithm-roadmap", slug],
    enabled: Boolean(slug),
    queryFn: async () => {
      const { data, error, response } = await client.raw.GET("/api/v1/progress/algorithms/{slug}", {
        params: { path: { slug } },
        headers: buildActorHeaders(),
      });
      if (error || !data?.data) {
        throw new Error(`Failed to load roadmap for '${slug}' (HTTP ${response.status})`);
      }
      return data.data;
    },
  });
}

export function useCompleteStage(slug: string) {
  const queryClient = useQueryClient();
  return useMutation<RoadmapResponse, Error, "concept" | "visualize" | "code" | "practice">({
    mutationFn: async (stage) => {
      const { data, error, response } = await client.raw.POST(
        "/api/v1/progress/algorithms/{slug}/stages/{stage}",
        {
          params: { path: { slug, stage } },
          headers: buildActorHeaders(),
        }
      );
      if (error || !data?.data) {
        throw new Error(`Failed to complete stage '${stage}' (HTTP ${response.status})`);
      }
      return data.data;
    },
    onSuccess: (updated) => {
      queryClient.setQueryData(["algorithm-roadmap", slug], updated);
      void queryClient.invalidateQueries({ queryKey: ["progress-map"] });
      void queryClient.invalidateQueries({ queryKey: ["progress-continue"] });
    },
  });
}
