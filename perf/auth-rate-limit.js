import http from "k6/http";
import { check, sleep } from "k6";

// Verifies Redis rate limiting returns HTTP 429 on /api/v1/auth/login (> 20 req/min per IP).
// Run: k6 run -e BASE_URL=http://localhost:8080 perf/auth-rate-limit.js

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";

export const options = {
  vus: 1,
  iterations: 25,
};

export default function () {
  const iter = __ITER;
  const payload = JSON.stringify({
    email: `ratelimit_${iter}@example.com`,
    password: "WrongPassword123!",
  });

  const res = http.post(`${BASE_URL}/api/v1/auth/login`, payload, {
    headers: { "Content-Type": "application/json" },
  });

  if (iter < 20) {
    check(res, {
      "under limit returns 401": (r) => r.status === 401,
    });
  } else {
    check(res, {
      "over limit returns 429": (r) => r.status === 429,
      "includes Retry-After header": (r) => Boolean(r.headers["Retry-After"]),
    });
  }

  sleep(0.05);
}
