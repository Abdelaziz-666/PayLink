# PayLink Local Deployment, Health Check & Rollback Runbook

## 1. Automated CI/CD Pipeline (.github/workflows/ci.yml)
Every push and pull request runs:
1. Build & Lint: mvn clean compile + mvn checkstyle:check.
2. Test & Coverage Gate: mvn verify against a fresh PostgreSQL 16 service container, generating JaCoCo HTML/CSV/XML reports and enforcing >= 70% line coverage on domain logic (**/domain/**).
3. Docker Image Build: docker compose build for app, mock-electroco, mock-aquaco, and mock-topupnet.

On pushes to main, the deploy-and-healthcheck job additionally:
1. Preserves any prior paylink-app:latest image as paylink-app:previous.
2. Starts all 6 containers (app, db, rabbitmq, mock-electroco, mock-aquaco, mock-topupnet) via docker compose up -d --build and tags the release with the short commit SHA (paylink-app:<sha>).
3. Verifies GET /health (status == UP), GET /v3/api-docs, PostgreSQL pg_isready, and RabbitMQ rabbitmq-diagnostics ping.
4. Automatically rolls back to paylink-app:previous if health verification fails.

Self-Hosted Runner Note: By default, deploy-and-healthcheck executes on ubuntu-latest so grading pipelines remain reproducible even when team laptops are offline. To target a team laptop directly, register a GitHub Actions self-hosted runner with Docker installed and change runs-on: ubuntu-latest to runs-on: self-hosted (removing the final docker compose down -v step).

## 2. Local Team-Laptop Deployment (Windows PowerShell)
Deploy with automatic previous-image tagging and health checks:

    .\scripts\deploy-local.ps1

## 3. Rollback Procedure
Because PayLink uses immutable, forward-only Flyway migrations (V1-V9) with backward-compatible additive schemas, rolling back an unhealthy application release restores the last known-good container image without losing financial ledger or audit records:

Option A: Automated Script (Recommended)

    # Roll back to the immediately preceding release (paylink-app:previous)
    .\scripts\rollback-local.ps1

    # Or roll back to a specific Git SHA image tag
    .\scripts\rollback-local.ps1 -TargetTag <short-sha>

Option B: Manual Docker Compose Rollback

    $env:APP_IMAGE_TAG = "previous"
    docker compose up -d --no-build app
    Invoke-RestMethod http://localhost:8080/health