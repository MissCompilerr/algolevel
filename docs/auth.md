# AlgoLevel Authentication & Session Architecture

This document describes the authentication flows, token lifetimes, security controls, and key rotation strategy implemented in Phase 2.

---

## 1. Token Lifetimes & Storage

| Credential / Token                 | Lifetime       | Storage (Server)                                        | Storage (Client)                                                                                      |
| ---------------------------------- | -------------- | ------------------------------------------------------- | ----------------------------------------------------------------------------------------------------- |
| **Access Token (JWT, HS256)**      | **15 minutes** | Stateless (not stored)                                  | **In-memory JS variable only** (never `localStorage` or `sessionStorage`)                             |
| **Refresh Token (Opaque 256-bit)** | **14 days**    | `refresh_tokens.token_hash` (SHA-256 hex) + `family_id` | `HttpOnly`, `Secure` (staging/prod), `SameSite=Lax`, `Path=/api/v1/auth` cookie (`algolevel_refresh`) |
| **Email Verification Token**       | **24 hours**   | `email_verification_tokens.token_hash` (SHA-256 hex)    | Single-use URL query param (`?token=...`)                                                             |
| **Password Reset Token**           | **45 minutes** | `password_reset_tokens.token_hash` (SHA-256 hex)        | Single-use URL query param (`?token=...`)                                                             |
| **CSRF Token**                     | Session-bound  | Double-submit cookie (`CookieCsrfTokenRepository`)      | `XSRF-TOKEN` cookie -> `X-XSRF-TOKEN` header on cookie flows (`/refresh`, `/logout`)                  |
| **Guest Anonymous ID**             | **30 days**    | `analytics_events.anonymous_id`                         | `HttpOnly` cookie (`algolevel_anon_id`)                                                               |

---

## 2. Core Flows

1. **Registration (`POST /api/v1/auth/register`)**:
   - Validates password policy (10–128 chars, upper/lower/digit, common-password & email-local-part rejection).
   - Hashes password with **BCrypt (cost 12)**.
   - Always returns `202 Accepted` with a generic message so callers cannot enumerate registered emails.
   - Generates a default unique username if none is provided and attaches any prior `algolevel_anon_id` guest analytics events.
2. **Email Verification (`POST /api/v1/auth/verify-email` & `/resend-verification`)**:
   - Tokens are single-use (`used_at`) and hashed with SHA-256. Resend enforces a 60-second cooldown.
3. **Login (`POST /api/v1/auth/login`)**:
   - Requires verified email and active account.
   - Issues 15-min JWT access token (`sub = userId`, `email`, `username`, `roles`) and starts a new refresh token `family_id`.
4. **Silent Refresh & Reuse Detection (`POST /api/v1/auth/refresh`)**:
   - Requires valid `algolevel_refresh` cookie **and** matching `X-XSRF-TOKEN` header.
   - Rotates the refresh token on every call (`revoked_at` + `replaced_by_token_id` within the same `family_id`).
   - **Reuse Detection**: If a previously rotated/revoked refresh token is replayed, the backend immediately revokes **every token in that `family_id`** and returns `401 REFRESH_TOKEN_REUSED`.
5. **Logout (`POST /api/v1/auth/logout` & `/logout-all`)**:
   - `/logout` revokes the current refresh token and clears the cookie.
   - `/logout-all` (Bearer-authenticated) revokes all active refresh tokens for the user.
6. **Forgot & Reset Password (`POST /api/v1/auth/forgot-password` & `/reset-password`)**:
   - Generic `202` response regardless of email existence.
   - Successful reset updates the password hash, clears lockout state, and revokes **all** active refresh token sessions.
7. **Google OAuth2 (`GET /api/v1/auth/oauth2/google/url`, `POST /api/v1/auth/oauth2/google`)**:
   - Exchanges authorization code / verifies Google ID token (`email_verified == true` and `aud == GOOGLE_CLIENT_ID`), links into `oauth_accounts`, and issues AlgoLevel JWT + refresh cookie.

---

## 3. Threat Mitigations

- **XSS Token Theft**: Access tokens never touch `localStorage`; refresh tokens are `HttpOnly`.
- **CSRF on Cookie Endpoints**: `/api/v1/auth/refresh` and `/api/v1/auth/logout` enforce `X-XSRF-TOKEN` via `CookieCsrfTokenRepository`.
- **Brute Force & Credential Stuffing**:
  - Redis per-IP and per-account rate limiting (`AuthRateLimitFilter` + `RateLimitService`) returns `429` + `Retry-After`.
  - Account-level lockout after 5 failed attempts for 15 minutes.
- **Audit & Telemetry**: `AuthAuditService` (`AUTH_AUDIT`) logs masked-email security events with `X-Request-Id`; `AuthMetrics` exports `algolevel.auth.*` counters to `/actuator/prometheus`.

---

## 4. JWT Signing Key Rotation

The HS256 signing key is injected via `JWT_SECRET` (minimum 32 bytes, never committed to git).
To rotate keys:

1. Generate a new ≥32-byte random secret (`openssl rand -base64 48`).
2. Update `JWT_SECRET` in the target environment (`staging` / `prod`) and restart the `api` container.
3. Because access tokens live at most **15 minutes**, existing clients silently obtain a new access token on their next `401` via `/api/v1/auth/refresh` without losing their session.

---

## 5. Known Production Limits

- **Email Verification Disabled Fallback (`auto-verify-when-mail-disabled: true`)**:
  - In the `prod` profile (`application-prod.yml`), when `MAIL_PASSWORD` / SMTP is not configured, newly registered accounts are automatically marked `email_verified = true` so students can log in immediately without an SMTP provider.
  - **Known Limit**: Anyone can register with an unverified or arbitrary email address while SMTP is disabled. Before enabling public leaderboards or running the comprehension study (where verified participant identity is required), configure an SMTP provider (`MAIL_HOST`, `MAIL_USERNAME`, `MAIL_PASSWORD`) and set `app.auth.email-verification.auto-verify-when-mail-disabled: false`.
