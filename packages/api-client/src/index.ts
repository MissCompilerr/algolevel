import createClient, { type ClientOptions } from "openapi-fetch";
import type { paths, components, operations } from "./schema.js";

export type { paths, components, operations };
export type ApiResponseMapStringString =
  components["schemas"]["ApiResponseMapStringString"];

export interface ApiClientConfig {
  baseUrl?: string;
  headers?: Record<string, string>;
}

export function createApiClient(config: ApiClientConfig = {}) {
  const baseUrl = config.baseUrl || "http://localhost:8080";

  const client = createClient<paths>({
    baseUrl,
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
      ...config.headers,
    },
  });

  return {
    raw: client,
    ping: async (customHeaders: Record<string, string> = {}) => {
      const requestId =
        typeof crypto !== "undefined" && crypto.randomUUID
          ? crypto.randomUUID()
          : `req-${Date.now()}`;

      return client.GET("/api/v1/ping", {
        headers: {
          "X-Request-Id": requestId,
          ...customHeaders,
        },
      });
    },
  };
}

export type ApiClient = ReturnType<typeof createApiClient>;

