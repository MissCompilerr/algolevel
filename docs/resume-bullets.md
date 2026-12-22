# Resume Bullets (Ready to Use — 100% Verified Evidence)

Every claim below is backed by measured results in `docs/results.md` and `docs/metrics-log.md` (with no unmeasured study or uptime placeholders):

1. **Full-Stack Platform & Divergence Debugger** _(verified on test corpus)_:

   > Engineered a full-stack algorithm learning platform (Java 21, Spring Boot, Next.js, D3.js) with an in-browser Pyodide step debugger and two-stage trace comparator (`1.00` precision, `1.00` recall, `0` false positives across `53` variants) plus a controlled `/study` evaluation engine.

2. **Two-Level Caching (`k6` Alternating Same-Build Re-Check, `20` VUs × `60 s`, zero `p50` overlap)**:

   > Cut median API latency **30.8%** (`1,240 ms` → `858 ms`) and p95 **12.2%** (`2.86 s` → `2.51 s`) (`k6`, 20 VUs) with a Caffeine + Redis two-level cache, after finding cross-region Redis alone (`~184 ms` RTT) was slower than direct queries.

3. **CI/CD & Production Operations** _(100% Cleared — Better Stack `100.0000%` availability, `0` incidents, Dec 6–22)_:
   > Built CI/CD with GitHub Actions (automated tests, OpenAPI contract checks, CodeQL/Gitleaks scans, post-deploy smoke tests, and weekly encrypted Neon `pg_dump` backups with verified `pg_restore` and a `2m 58s` rollback drill), achieving **100% monitored uptime over 2+ weeks** (Better Stack, `0` incidents).
