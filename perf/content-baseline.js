import http from "k6/http";
import { check, sleep } from "k6";

export const options = {
  vus: 5,
  duration: "20s",
  thresholds: {
    http_req_failed: ["rate<0.01"],
    http_req_duration: ["p(95)<250"],
  },
};

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";

export default function () {
  const worlds = http.get(`${BASE_URL}/api/v1/worlds`);
  check(worlds, { "worlds 200": (r) => r.status === 200 });

  const levels = http.get(`${BASE_URL}/api/v1/worlds/dsa/levels`);
  check(levels, { "dsa levels 200": (r) => r.status === 200 });

  const algo = http.get(`${BASE_URL}/api/v1/algorithms/binary-search`);
  check(algo, { "binary-search 200": (r) => r.status === 200 });

  const quiz = http.get(`${BASE_URL}/api/v1/algorithms/binary-search/quiz`);
  check(quiz, {
    "quiz 200": (r) => r.status === 200,
    "quiz leaks zero answers": (r) =>
      r.body && !r.body.includes("correctOptionKey") && !r.body.includes("correct_option_key"),
  });

  sleep(0.5);
}
