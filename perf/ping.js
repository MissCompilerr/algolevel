import http from "k6/http";
import { check, sleep } from "k6";

export const options = {
  vus: 5,
  duration: "15s",
  thresholds: {
    http_req_failed: ["rate<0.01"],
    http_req_duration: ["p(95)<200"],
  },
};

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";

export default function () {
  const pingRes = http.get(`${BASE_URL}/api/v1/ping`);
  check(pingRes, {
    "ping status is 200": (r) => r.status === 200,
    "ping reports UP": (r) => r.body && r.body.includes('"UP"'),
  });

  const healthRes = http.get(`${BASE_URL}/actuator/health`);
  check(healthRes, {
    "health status is 200": (r) => r.status === 200,
  });

  sleep(1);
}
