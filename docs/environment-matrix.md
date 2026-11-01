# Environment Matrix Specification

AlgoLevel maintains three discrete deployment profiles: **`local`**, **`staging`**, and **`prod`** (alongside a dedicated headless **`test`** profile for test execution).

---

## 1. Environment Comparison Matrix

| Component                 | `local` (Development)                          | `staging` (Pre-production)                  | `prod` (Production)                                 |
| ------------------------- | ---------------------------------------------- | ------------------------------------------- | --------------------------------------------------- |
| **Frontend URL**          | `http://localhost:3000`                        | `https://staging.algolevel.com`             | `https://algolevel.com`                             |
| **Backend API URL**       | `http://localhost:8080`                        | `https://api.staging.algolevel.com`         | `https://api.algolevel.com`                         |
| **Database Host**         | `localhost:5432` / `postgres`                  | Managed RDS PostgreSQL 16 (Multi-AZ)        | Managed RDS PostgreSQL 16 (Multi-AZ + Read Replica) |
| **Database Credentials**  | Local defaults (`postgres`/`postgres`)         | Retrieved from Cloud Secret Manager         | Retrieved from Cloud Secret Manager                 |
| **Redis Cache**           | `localhost:6379` / `redis` (single instance)   | Managed Redis Cluster / ElastiCache         | Managed Redis Cluster (High Availability)           |
| **Code Execution Engine** | Docker Piston on `piston-network` (:2000)      | Isolated VPC Internal Piston Cluster        | Isolated VPC Internal Autoscaling Piston Cluster    |
| **Email Dispatcher**      | **Mailpit** (`localhost:1025`, web UI `:8025`) | Amazon SES / SendGrid (Sandbox mode)        | Amazon SES / SendGrid (Production mode)             |
| **OAuth 2.0 Providers**   | GitHub / Google (Development Client IDs)       | GitHub / Google (Staging Client IDs)        | GitHub / Google (Production Client IDs)             |
| **Error Tracking**        | Console / Local Logger                         | Sentry (`staging` environment tag)          | Sentry (`prod` environment tag, alert triggers)     |
| **Swagger UI**            | **Enabled** (`/swagger-ui`)                    | **Enabled** (Behind VPN / Basic Auth)       | **Disabled** (`springdoc.swagger-ui.enabled=false`) |
| **Actuator Probes**       | Exposed (`health,info,prometheus`)             | Restricted VPC edge / Scraper access        | Restricted VPC edge / Scraper access                |
| **Logging Format**        | Pretty console colorized text                  | Structured JSON format with MDC `requestId` | Structured JSON format with MDC `requestId`         |

---

## 2. Profile Activation & Configuration

- **Local**: Triggered by default (`SPRING_PROFILES_ACTIVE=local`). Uses in-memory or Docker compose services.
- **Test**: Headless test profile (`SPRING_PROFILES_ACTIVE=test`). Flyway disabled or run against ephemeral containers.
- **Staging**: Active when `SPRING_PROFILES_ACTIVE=staging`. Requires external database and Redis credentials.
- **Production**: Active when `SPRING_PROFILES_ACTIVE=prod`. Requires full SSL, hardened security headers, and secret management.
