# Free-Tier Budget & Limits (`2026-12-09`)

| Provider | Resource | Free-Tier Limit | Current Usage / Safeguard | Mitigation if Approaching Cap |
| --- | --- | --- | --- | --- |
| **Render** | Web Service | `750` instance-hours / month | Single service (`~744` hrs in 31-day month) | Never add a second always-on Render service; check weekly |
| **Neon** | PostgreSQL | `100` CU-hours / month, `0.5` GB | `/api/v1/ping` is DB-free so Neon scales to zero after `5` min idle | Keep readiness/DB checks low-frequency; purge study test rows |
| **Upstash** | Redis | `500,000` commands / month | Caffeine L1 (`60 s`) absorbs repeat content reads (`99.05%` hit ratio); `~120K`/mo projected | Increase L1 TTL or reduce rate-limit Redis writes |
| **Vercel** | Hobby Hosting | `100` GB bandwidth / mo, `100K` invocations | Static assets cached `1 yr` (`immutable`); public content cached in L1+Redis | Add `s-maxage` edge headers on `/worlds`, `/levels`, `/algorithms/*` |
