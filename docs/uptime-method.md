# Uptime Methodology (`ADR-025`)

- **Frozen Definition Date**: 2026-12-09 (Monitor running since `2026-12-06T13:34:00Z`).
- **Monitored Endpoints**:
  - **API**: `GET https://algolevel.onrender.com/api/v1/ping` (keyword `"UP"`, zero DB queries).
  - **Web**: `GET https://algo-level.vercel.app/status` (`200 OK`).
- **Interval & Timeout**: `5`-minute checks via Better Stack (`t645896`), `30 s` timeout.
- **Counting Rules**:
  - Cold starts count as down/degraded if they fail or exceed `30 s`.
  - Planned deploys count as downtime unless announced in `docs/incidents.md` beforehand.
- **Formula**: `uptime (%) = (successful_checks / total_checks) * 100` from the Better Stack export.
