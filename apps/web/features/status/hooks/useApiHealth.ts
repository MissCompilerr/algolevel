"use client";

import { useQuery } from "@tanstack/react-query";
import { createApiClient, type ApiResponseMapStringString } from "@algolevel/api-client";
import { env } from "@/lib/env";

const client = createApiClient({ baseUrl: env.NEXT_PUBLIC_API_URL });

export type ApiHealthResponse = ApiResponseMapStringString;

export function useApiHealth() {
  return useQuery({
    queryKey: ["api-ping"],
    queryFn: async () => {
      const { data, error } = await client.ping();
      if (error || !data) {
        throw new Error(
          (error as { message?: string })?.message || "Failed to connect to backend API"
        );
      }
      return data;
    },
    refetchInterval: 5000,
  });
}
