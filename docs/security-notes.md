# AlgoLevel Security & Sandbox Limits

This document records client-side worker isolation, Content Security Policy (CSP), and resource caps for AlgoLevel.

---

## 1. Pyodide Web Worker Sandbox (Phase 6)

Python Animation Debug Mode executes user-supplied Python code completely in the browser inside an isolated Web Worker (`apps/web/features/debug/worker/tracer.worker.ts`) wrapped by `PyodideTraceClient` (`apps/web/features/debug/worker/trace-client.ts`) and `useTraceRunner` (`apps/web/features/debug/hooks/useTraceRunner.ts`).

### Enforced Resource Caps

| Guard                             | Limit                              | Enforcement Mechanism                                                                                                                          |
| --------------------------------- | ---------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| **Runtime Init Timeout**          | `45,000 ms`                        | `initTimer` waiting for worker `"ready"` handshake after cold Pyodide WASM download; calls `worker.terminate()` on expiry.                     |
| **Execution Timeout Kill Switch** | `5,000 ms`                         | `execTimer` started on `"ready"` handshake; calls `worker.terminate()` to kill infinite loops immediately without freezing the main UI thread. |
| **Trace Step Cap**                | `2,000` steps                      | `MAX_STEPS = 2000` in `pyodide-tracer.py` raises `TraceLimitExceeded` and returns `status: "step_limit"`.                                      |
| **Trace Payload Size Cap**        | `1 MB`                             | `MAX_TRACE_SIZE_BYTES = 1048576` in `pyodide-tracer.py` trims steps and sets `meta.truncated = true`.                                          |
| **Stdout Capture Cap**            | `64 KB`                            | `MAX_STDOUT_CHARS = 65536` in `pyodide-tracer.py`.                                                                                             |
| **Stdin Input Cap**               | `16 KB`                            | `DEFAULT_MAX_STDIN_CHARS = 16384` in `useTraceRunner.ts`.                                                                                      |
| **Serializer Depth / Length**     | Depth `3`, `50` items, `100` chars | `safe_serialize` in `pyodide-tracer.py` with circular-reference detection.                                                                     |

### `sys.settrace` Scope Isolation

`TraceHarness.trace_callback` filters strictly on `os.path.abspath("/tmp/user_code.py")`, preventing Pyodide bootstrap frames or standard library internals from leaking into trace steps or local variable snapshots.

---

## 2. Content Security Policy (CSP)

Configured in `apps/web/next.config.mjs`:

- `worker-src 'self' blob:` — allows bundled Web Workers (`tracer.worker.ts`) and Monaco editor workers.
- `script-src 'self' 'unsafe-inline' 'unsafe-eval' 'wasm-unsafe-eval' https://cdn.jsdelivr.net` — allows Pyodide WASM compilation and Monaco/Pyodide CDN assets.
- `connect-src 'self' <API_ORIGIN> https://cdn.jsdelivr.net` — restricts API calls to same-origin `/api/*` rewrite / configured API origin and Pyodide CDN.
- `frame-ancestors 'none'` — prevents clickjacking.

---

## 3. Auth & Cookie Isolation (Production)

- Next.js rewrites `/api/:path*` to `BACKEND_API_URL` (`https://algolevel.onrender.com`), keeping `algolevel_refresh` (`HttpOnly; Secure; SameSite=Lax`) and `XSRF-TOKEN` as **first-party cookies** on `https://algo-level.vercel.app`.
- **Known Free-Tier Limit**: Render's free tier blocks outbound SMTP port `587` and Mailpit runs only locally; when `MAIL_PASSWORD` is unset in `prod`, `app.auth.email-verification.auto-verify-when-mail-disabled: true` auto-verifies newly registered accounts so signup/login/refresh remain testable until an external email provider (e.g., Resend API key) is configured.
