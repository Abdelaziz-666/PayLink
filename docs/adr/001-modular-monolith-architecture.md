# ADR 001: Modular Monolith Architecture

## Status
Accepted

## Context
PayLink requires strict transactional consistency across wallets, holds, ledger entries, fraud checks, pricing, and external biller integrations, while also supporting clean separation of concerns, independent module testing, and future extensibility (such as adding new billers without modifying core payment logic). The team consists of four developers working concurrently within a 20-day delivery window.

## Options Considered
1. **Distributed Microservices:** Separate deployable services per bounded context (`account`, `payment`, `notification`, `reconciliation`).
    - *Pros:* Independent deployment and scaling.
    - *Cons:* Introduces distributed transaction complexity (Saga/2PC), network latency, operational overhead in Docker/CI, and slower team velocity.
2. **Layered Monolith (Technical Packaging):** Grouping all classes globally under `controllers/`, `services/`, and `repositories/`.
    - *Pros:* Fast initial setup.
    - *Cons:* High coupling across domains, blurred boundaries, and frequent Git merge conflicts when multiple developers edit shared service layers.
3. **Modular Monolith (Domain-Centric Packaging):** Single Spring Boot deployable organized into isolated bounded contexts (`account`, `wallet`, `billercatalog`, `payment`, `billerintegration`, `pricing`, `fraud`, `notification`, `reconciliation`, `audit`), each enforcing internal `api`, `application`, `domain`, and `infrastructure` layers.
    - *Pros:* ACID database transactions across core financial steps, zero network overhead, strict domain encapsulation, and parallel team development with minimal merge conflicts.
    - *Cons:* Requires discipline (enforced via code review and package boundaries) to prevent direct repository access across modules.

## Decision
Adopt a **Modular Monolith** architecture inside a single Spring Boot 3 / Java 21 application backed by a single PostgreSQL database (managed via Flyway migrations `V1`–`V9`). Cross-module communication is restricted to public application services or in-process Spring domain events rather than direct cross-module database/repository coupling.

## Consequences
- **Positive:** Guarantees atomic ACID commits for wallet holds, balance deductions, and ledger writes; simplifies local `docker-compose` and GitHub Actions CI execution; isolates team branches by module.
- **Negative / Trade-offs:** All modules share the same JVM process and database connection pool, requiring careful connection pool sizing and bounded thread pools for asynchronous event listeners.