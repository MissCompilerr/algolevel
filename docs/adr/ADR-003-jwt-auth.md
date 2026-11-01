# ADR-003: Stateless JWT Authentication Strategy

## Status

Accepted

## Context

We need a scalable, secure, and modern authentication mechanism to authenticate users across the Next.js web application and the Spring Boot backend API.

## Decision

We adopt **Stateless JSON Web Tokens (JWT)**:

- Short-lived Access Tokens (15 minutes) passed via HTTP `Authorization: Bearer <token>` or secure HttpOnly cookies.
- Long-lived Refresh Tokens (7–30 days) stored securely in HttpOnly, SameSite cookies and backed by Redis for immediate revocation capabilities.
- Backend Spring Security validates JWT signatures stateless without querying PostgreSQL on every incoming request.

## Consequences

- **Positive**: Low database load, high performance, clean separation between Next.js frontend rendering and Spring Boot REST API.
- **Negative**: Token revocation requires a token blocklist or active refresh token lookup in Redis on token rotation.
