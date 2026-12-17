# Resume Bullets (Evidence-Locked)

Final resume wording follows the verified numbers in `docs/metrics-log.md` and `docs/results.md` (once Phase 11 closes):

1. **Learning Platform & Pilot Study** _(pending Phase 11 `n >= 10/group` study)_:

   > Engineered a full-stack algorithm learning platform (Java 21, Spring Boot, Next.js, D3.js) with an in-browser step debugger that locates where a student's logic diverges from a reference solution; `[Z]%` faster time-to-pass in an `n=[ ]` pilot study.

2. **Two-Level Caching (`k6` Alternating Same-Build Re-Check, `20` VUs × `60 s`, zero `p50` overlap)**:

   > Cut median API latency **30.8%** (`1,240 ms` → `858 ms`) and p95 **12.2%** (`2.86 s` → `2.51 s`) (`k6`, 20 VUs) with a Caffeine + Redis two-level cache, after finding cross-region Redis alone (`~184 ms` RTT) was slower than direct queries.

3. **CI/CD & Production Reliability** _(pending 4+ week Better Stack uptime export)_:
   > Built CI/CD with GitHub Actions (tests, contract checks, security scans, smoke tests, automated backups), running on a free-tier stack with `[U]%` monitored uptime over `[N]` weeks.
