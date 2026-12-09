# Operations Runbook

## 1. Alert Fires (Better Stack `t645896`)
1. Check `https://algolevel.onrender.com/api/v1/ping` (check `appVersion`, `commitSha`) and `https://algo-level.vercel.app/status`.
2. Inspect Render logs (note free-tier log retention is short; record cause immediately in `docs/incidents.md`).
3. If caused by a recent deploy, roll back per `docs/release-process.md`.

## 2. Backup & Restore (`backup-neon.yml`)
- Weekly encrypted `pg_dump` (`algolevel-*.dump.enc`, Sundays `02:00 UTC` to conserve GitHub Actions minutes) is stored in private GitHub Actions artifacts (`14`-day retention).
- To restore locally for verification:
  ```bash
  openssl enc -d -aes-256-cbc -pbkdf2 -in algolevel.dump.enc -out algolevel.dump -pass env:ENC_PASS
  pg_restore --clean --no-owner --dbname="$LOCAL_DB_URL" algolevel.dump
  ```

## 3. Secret Rotation
- Rotate `JWT_SECRET`, `UPSTASH_REDIS_URL`, `NEON_READONLY_DATABASE_URL`, and `BACKUP_ENCRYPTION_PASSPHRASE` in Render, Vercel, and GitHub Actions Secrets, then trigger a redeploy and verify `post-deploy-smoke.yml`.
