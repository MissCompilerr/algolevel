import { useQuery } from "@tanstack/react-query";
import { apiClient } from "@/lib/api-client";

interface FeaturesApiResponse {
  success: boolean;
  data: Record<string, boolean>;
}

/**
 * Fetches all platform feature flags from the backend.
 */
export function useFeatures() {
  return useQuery<Record<string, boolean>>({
    queryKey: ["features"],
    queryFn: async () => {
      try {
        const response = await apiClient<FeaturesApiResponse>("/api/v1/features");
        return response.data || {};
      } catch {
        return {};
      }
    },
    staleTime: 5 * 60 * 1000,
  });
}

/**
 * Checks if a specific feature flag is active.
 *
 * @param flagName Name of the feature flag (e.g., 'python-trace-visualizer')
 * @param defaultValue Fallback value if flag is unresolved
 * @returns boolean flag status
 */
export function useFeature(flagName: string, defaultValue = false): boolean {
  const { data: features } = useFeatures();

  if (!features || !(flagName in features)) {
    return defaultValue;
  }

  return Boolean(features[flagName]);
}
