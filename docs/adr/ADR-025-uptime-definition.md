# ADR-025: Uptime Definition and Free-Tier Reliability

- **Status**: Accepted
- **Date**: 2026-12-09
- **Context**: AlgoLevel runs on free-tier hosting (Render Singapore, Neon PostgreSQL `ap-southeast-1`, Upstash Redis, Vercel). Without an explicit definition, uptime percentages can be misleadingly inflated or cold-start skewed.

## Decision

1. **Monitored Endpoints**:
   - API: `GET https://algolevel.onrender.com/api/v1/ping` (must NEVER query Neon PostgreSQL so Neon can scale to zero after `5` minutes idle).
   - Web: `GET https://algo-level.vercel.app/status` (`200 OK`).
2. **Failure Criteria**:
   - Any check returning non-`200`, missing expected `"UP"` body, or timing out after **`30 s`** counts as **down**.
   - **Cold starts count** as downtime/degradation because real users experience them.
   - **Planned deploys count** unless a maintenance window is announced and recorded in advance in `docs/incidents.md`.
3. **Formula**: `uptime (%) = (successful_checks / total_checks) * 100` exported directly from Better Stack (`t645896`, `5`-minute interval, running since `2026-12-06`).

## Consequences

- The uptime definition is frozen in `docs/uptime-method.md` and cannot be changed retroactively after observing results.
