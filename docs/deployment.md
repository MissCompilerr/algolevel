# AlgoLevel Free-Tier Deployment Guide

AlgoLevel's staging/demo deployment uses a zero-cost, GitHub-connected stack:

| Layer                        | Provider                              | Key Config                                                                                                                                                                    |
| ---------------------------- | ------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Frontend (`apps/web`)**    | **Vercel**                            | Root directory `apps/web`, `NEXT_PUBLIC_API_URL=""` (relative `/api/v1/*`), `apps/web/vercel.json` rewrites `/api/:path*` to Render so `HttpOnly` cookies stay **same-site**. |
| **Backend API (`apps/api`)** | **Render (Free Docker Web Service)**  | `render.yaml`, `SPRING_PROFILES_ACTIVE=prod`, `JAVA_TOOL_OPTIONS=-Xmx300m`, `lazy-initialization: true`, Hikari `maximum-pool-size: 5`, health check `/actuator/health`.      |
| **PostgreSQL**               | **Neon (Free Tier)**                  | `JDBC_DATABASE_URL=jdbc:postgresql://<host>/<db>?sslmode=require` + `DB_USER` + `DB_PASSWORD`.                                                                                |
| **Redis**                    | **Upstash (Free Tier, 500K cmds/mo)** | `UPSTASH_REDIS_URL=rediss://default:<password>@<host>:6379` (used only for rate limits with TTLs).                                                                            |
| **Transactional Email**      | **Resend**                            | `smtp.resend.com:587` with `STARTTLS` (`MAIL_PASSWORD=<resend-api-key>`).                                                                                                     |
| **Uptime & Keep-Alive**      | **Better Stack**                      | Monitor `t645896` pinging `https://<render-service>.onrender.com/actuator/health` every 5 minutes.                                                                            |

---

## Secrets Setup (`.env.deploy`)

1. Create a local `.env.deploy` (already in `.gitignore`; **never commit**):
   ```env
   NEON_DATABASE_URL=postgresql://...
   UPSTASH_REDIS_URL=rediss://...
   JWT_SIGNING_KEY=<openssl rand -base64 48>
   VERCEL_TOKEN=...
   RENDER_API_KEY=...
   ```
2. Push secrets to GitHub Environments without echoing values:
   ```bash
   ./scripts/deploy-secrets.sh .env.deploy production
   ```

---

## Cold Starts & Uptime Notes

- **Render Free Tier Spin-Down**: Render free web services spin down after **15 minutes of no inbound HTTP traffic**. The first request after spin-down incurs a **30–50 second cold start** (JVM startup + Hikari/Flyway check).
- **Mitigations**:
  - `prod` profile enables `spring.main.lazy-initialization: true`, `JAVA_TOOL_OPTIONS=-Xmx300m`, and `hikari.maximum-pool-size: 5` to fit comfortably within Render's 512 MB RAM cap and keep startup fast.
  - **Better Stack** synthetic checks at a **5-minute interval** against `/actuator/health` both measure uptime SLA and keep the service warm during active monitoring windows (if Render's 750 free instance-hours/month budget allows).
- **Same-Site Cookie Architecture**: Because `apps/web/vercel.json` proxies `/api/*` directly to Render, the browser only talks to `https://<app>.vercel.app`, allowing `SameSite=Lax; HttpOnly; Secure` refresh cookies without third-party cookie blocking.
