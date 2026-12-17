# PayLink — Utility Bill Payment & Digital Wallet Backend

PayLink is a modular-monolith backend (Java 21 + Spring Boot 3.3.5 + PostgreSQL 16 + RabbitMQ) evolved with event-driven Notifications and Reconciliation, supporting ElectroCo (REST v2 with HMAC-SHA256 & piasters), AquaCo (SOAP/XML), TopUpNet (async REST callbacks), and NetCo (CSV batch reconciliation).

---

## Quick Start (2 Commands)

Prerequisites: **Git** and **Docker** (with Docker Compose v2).

1. **Clone the repository and enter the project directory:**
   git clone https://github.com/Abdelaziz-666/PayLink.git && cd PayLink

2. **Build and start the full 6-container stack (App, PostgreSQL, RabbitMQ, and 3 Mock Billers):**
   docker compose up -d --build

Once started (~15 seconds):
- **Web Console UI:** http://localhost:8080/
- **Swagger / OpenAPI UI:** http://localhost:8080/swagger-ui/index.html
- **Health Check:** http://localhost:8080/health
- **RabbitMQ Management UI:** http://localhost:15672 (user: `paylink` / pass: `paylink_pass`)

---

## Running Tests & Domain Coverage Gate

Ensure PostgreSQL is running (`docker compose up -d db`), then run:

    ./mvnw verify          # Linux / macOS
    .\mvnw.cmd verify      # Windows PowerShell

This executes all **97 automated tests** (including all 8 Hard Cases `HC01`–`HC08` and `NFR03` resilience) and enforces the **>= 70%** JaCoCo domain line-coverage threshold (`target/site/jacoco/index.html`).

---

## Performance Load Test (NFR-02: 100 TPS for 60s)

With the Docker Compose stack running, execute the k6 load test:

    # Linux / macOS
    docker run --rm -i --network paylink_default -e BASE_URL=http://paylink-app:8080 grafana/k6 run - < load-tests/payment-100tps.js

    # Windows PowerShell
    Get-Content -Raw load-tests\payment-100tps.js | docker run --rm -i --network paylink_default -e BASE_URL=http://paylink-app:8080 grafana/k6 run -

---

## Deployment & Rollback

- **Local Deploy (PowerShell):** `.\scripts\deploy-local.ps1`
- **Instant Rollback:** `.\scripts\rollback-local.ps1`
- Full runbook: `docs/deployment-and-rollback.md`