# Uptime Monitoring Setup

AlgoLevel uses **Better Stack Uptime** (free tier, 3-minute check interval) to track API and frontend availability from outside the hosting VPC.

## Monitor Configuration

| Field                                      | Value                                                                           |
| ------------------------------------------ | ------------------------------------------------------------------------------- |
| **Provider**                               | Better Stack Uptime (`t645896`)                                                 |
| **Target Endpoint (Phase 1 Placeholder)**  | `https://github.com/MissCompilerr/algolevel`                                    |
| **Target Endpoint (Phase 29+ Production)** | `https://<prod-api>/api/v1/ping` (keyword `"UP"`) & `https://<prod-web>/status` |
| **Check Interval**                         | 3 minutes                                                                       |
| **Expected HTTP Status**                   | `200 OK`                                                                        |
| **Alert Channels**                         | Email (Better Stack default)                                                    |
| **Monitoring Started Date**                | `2026-12-01`                                                                    |

## Phase 29 Cutover Checklist

1. Replace the Phase 1 placeholder URL with `https://<staging-or-prod-api>/api/v1/ping`.
2. Add a second monitor for `https://<staging-or-prod-web>/status`.
3. Create a public Better Stack Status Page and link it in `README.md` and [`docs/metrics-log.md`](./metrics-log.md).
