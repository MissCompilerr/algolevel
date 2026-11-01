# Piston Sandboxed Execution Engine

AlgoLevel uses Piston to run untrusted student algorithm code in an isolated sandbox.

## Security Constraints

- **Cardinal Rule**: Never expose Piston directly to the browser or public ingress.
- In Docker Compose, Piston runs on an internal network (`piston-network`, `internal: true`) reachable only by the Spring Boot backend (`api`).

## Runtimes & Versions

- **Python**: 3.12.x (`python`)
- **Java**: OpenJDK 21.x (`java`)
- **C++**: GCC 10.2.x / 11.x (`gcc`)

## Installation & Verification

When spinning up a fresh environment or container:

```bash
# Bash:
./infra/piston/install-runtimes.sh http://localhost:2000

# PowerShell:
./infra/piston/install-runtimes.ps1 -BaseUrl "http://localhost:2000"
```

The script queries `/api/v2/packages` and installs Python, Java, and GCC runtimes automatically.
