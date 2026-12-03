"use client";

import { useQuery } from "@tanstack/react-query";
import { createApiClient, type components } from "@algolevel/api-client";
import { env } from "@/lib/env";

const client = createApiClient({ baseUrl: env.NEXT_PUBLIC_API_URL });

export type WorldSummary = components["schemas"]["WorldSummary"];
export type LevelSummary = components["schemas"]["LevelSummary"];
export type AlgorithmDetailRaw = components["schemas"]["AlgorithmDetailResponse"];

export interface ConceptData {
  summary: string;
  intuition: string;
  real_world_uses: string[];
  complexity: {
    best: string;
    average: string;
    worst: string;
    space: string;
    recurrence?: string;
  };
  common_mistakes: string[];
}

export interface CodeEntryData {
  source: string;
  line_explanations: Record<string, string>;
  line_map: Record<string, number>;
}

export interface LanguageNoteData {
  title: string;
  notes: string;
  standard_library: string;
  gotchas: string[];
}

export type SupportedLanguage = "python" | "java" | "cpp";

export interface VisualizationData {
  renderer: "array" | "graph" | "recursion-tree";
  default_input: Record<string, unknown>;
  legend?: Array<{ key: string; label: string; color: string }>;
}

export interface AlgorithmDetailView {
  algorithmId?: string;
  versionId?: string;
  versionNumber?: number;
  slug: string;
  title: string;
  worldSlug: string;
  category: string;
  difficulty: string;
  reviewedBy?: string;
  concept: ConceptData;
  visualization?: VisualizationData;
  code: Record<SupportedLanguage, CodeEntryData>;
  learnInLanguages: Record<SupportedLanguage, LanguageNoteData>;
}

export interface WorldWithLevels {
  world: WorldSummary;
  levels: LevelSummary[];
}

export class ContentNotFoundError extends Error {
  constructor(slug: string) {
    super(`Algorithm '${slug}' was not found.`);
    this.name = "ContentNotFoundError";
  }
}

export function useWorldsWithLevels() {
  return useQuery<WorldWithLevels[], Error>({
    queryKey: ["content-map"],
    queryFn: async () => {
      const { data, error, response } = await client.raw.GET("/api/v1/worlds");
      if (error || !data?.data) {
        throw new Error(`Failed to load worlds (HTTP ${response.status})`);
      }

      const worlds = [...data.data].sort((a, b) => (a.sortOrder ?? 0) - (b.sortOrder ?? 0));

      const results = await Promise.all(
        worlds.map(async (world) => {
          const slug = world.slug ?? "";
          const levelsRes = await client.raw.GET("/api/v1/worlds/{slug}/levels", {
            params: { path: { slug } },
          });
          if (levelsRes.error || !levelsRes.data?.data) {
            throw new Error(
              `Failed to load levels for world '${slug}' (HTTP ${levelsRes.response.status})`
            );
          }
          const levels = [...levelsRes.data.data].sort(
            (a, b) => (a.sortOrder ?? 0) - (b.sortOrder ?? 0)
          );
          return { world, levels };
        })
      );

      return results;
    },
  });
}

export function useAlgorithmDetail(slug: string) {
  return useQuery<AlgorithmDetailView, Error>({
    queryKey: ["algorithm-detail", slug],
    enabled: Boolean(slug),
    retry: (failureCount, err) => !(err instanceof ContentNotFoundError) && failureCount < 2,
    queryFn: async () => {
      const { data, error, response } = await client.raw.GET("/api/v1/algorithms/{slug}", {
        params: { path: { slug } },
      });

      if (response.status === 404) {
        throw new ContentNotFoundError(slug);
      }

      if (error || !data?.data) {
        throw new Error(`Failed to load algorithm '${slug}' (HTTP ${response.status})`);
      }

      const raw = data.data;
      return {
        algorithmId: raw.algorithmId,
        versionId: raw.versionId,
        versionNumber: raw.versionNumber,
        slug: raw.slug ?? slug,
        title: raw.title ?? slug,
        worldSlug: raw.worldSlug ?? "dsa",
        category: raw.category ?? "",
        difficulty: raw.difficulty ?? "beginner",
        reviewedBy: raw.reviewedBy,
        concept: raw.concept as unknown as ConceptData,
        visualization: raw.visualization as unknown as VisualizationData | undefined,
        code: raw.code as unknown as Record<SupportedLanguage, CodeEntryData>,
        learnInLanguages: raw.learnInLanguages as unknown as Record<
          SupportedLanguage,
          LanguageNoteData
        >,
      };
    },
  });
}
