"use client";

import { useQuery } from "@tanstack/react-query";
import { apiClient } from "@/lib/api-client";

export interface PingData {
  status: string;
  service: string;
  version: string;
}

export interface ApiResponse<T> {
  success: boolean;
  data: T;
  message?: string;
  timestamp: string;
}

export function useApiHealth() {
  return useQuery({
    queryKey: ["api-ping"],
    queryFn: () => apiClient<ApiResponse<PingData>>("/api/v1/ping"),
    refetchInterval: 5000,
  });
}

