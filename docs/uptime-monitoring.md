# Uptime Monitoring Setup

AlgoLevel uses an external synthetic uptime monitor (**UptimeRobot** or **Better Stack**) to track API and frontend availability from outside the hosting VPC.

## Monitor Configuration

| Field                       | Value                                                                     |
| --------------------------- | ------------------------------------------------------------------------- |
| **Provider**                | UptimeRobot / Better Stack                                                |
| **Target Endpoint (API)**   | `https://<staging-or-prod-api>/actuator/health` (or `/api/v1/ping`)       |
| **Target Endpoint (Web)**   | `https://<staging-or-prod-web>/status`                                    |
| **Check Interval**          | 60 seconds (Better Stack) / 5 minutes (UptimeRobot free tier)             |
| **Expected HTTP Status**    | `200 OK`                                                                  |
| **Alert Channels**          | Email / Slack / Discord webhook                                           |
| **Monitoring Started Date** | _Pending external account activation & staging URL (Phase 1 placeholder)_ |

## Setup Checklist

1. Create an account on [UptimeRobot](https://uptimerobot.com/) or [Better Stack](https://betterstack.com/).
2. Add an HTTP(S) keyword/status monitor pointing to `/api/v1/ping` (assert `"status":"UP"`).
3. Record the activation date and public status page URL here and in [`docs/metrics-log.md`](./metrics-log.md).
