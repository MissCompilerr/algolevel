# Production Incident & Maintenance Log

| Date (UTC) | Component | Duration | Cause | Resolution |
| --- | --- | --- | --- | --- |
| 2026-12-06 | Render API (`/api/v1/algorithms/*`) | Pre-launch fix | `Dockerfile.api` omitted `./content` directory on initial deploy (`404` on algorithm endpoints) | Copied `./content` into `Dockerfile.api` image (`65f7017`) and verified `200 OK` |
| 2026-12-06 | Render API Latency | Pre-Phase 8 tuning | Render service in US region talking to Neon `ap-southeast-1` (`p50 = 995 ms`) | Moved Render service to **Singapore** (`ap-southeast-1`) |
| 2026-12-09 | Render Cache (Condition B) | ~20 mins (benchmark) | Coarse `synchronized` monitor + `200 ms` Redis timeout caused Upstash `~184 ms` RTT to trip fail-open | Added Caffeine L1 (`60 s`) + per-key miss locking + `400 ms` timeout (`444125d`) |
