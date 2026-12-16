# ADR 002: Event-Driven Evolution for Notifications and Reconciliation via RabbitMQ

## Status
Accepted (Evolved in Phase 2 from in-process Spring Events to RabbitMQ)

## Context
PayLink initially started as a Modular Monolith (ADR-001) using synchronous ports for core financial flows (`payment` -> `wallet`, `fraud`, `pricing`, `billerintegration`). However, two downstream domains exhibit fundamentally different latency, reliability, and workload profiles:
1. **Notifications (SMS, Email, Push):** External messaging gateways frequently suffer latency spikes or outages. A notification failure must never roll back a committed payment or delay the customer's HTTP response (HC-05, FR-22, FR-23).
2. **Reconciliation (Daily Settlement Files):** Ingesting and comparing biller settlement files (CSV, JSON, XML) is a heavy batch workload that produces discrepancy alerts for operations teams and resolves `UNKNOWN` payments asynchronously (HC-07, FR-26).

In Phase 1 / initial Phase 2, we decoupled these modules using in-process Spring `ApplicationEventPublisher` with `@TransactionalEventListener(phase = AFTER_COMMIT)` and `@Async`. To satisfy production durability, backpressure, and dead-letter handling requirements in Phase 2, we evolved both **Notifications** and **Reconciliation** onto a dedicated **RabbitMQ** message broker running in `docker-compose.yml`.

## Options Considered
1. **Synchronous Calls Inside Core Transactions:**
   - *Pros:* Simplest code path; no broker infrastructure.
   - *Cons:* Holds PostgreSQL locks while waiting on unreliable SMS gateways or large settlement file parsing; directly violates HC-05 and degrades 100 TPS payment throughput (NFR-02).
2. **In-Process Spring Application Events (`@TransactionalEventListener` + `@Async`) Only:**
   - *Pros:* Zero extra containers; fast local execution; commits before dispatching.
   - *Cons:* Events live only in JVM memory—a process crash or container restart during delivery drops in-flight messages unless custom outbox/polling tables recover them; cannot independently scale consumers or route poison messages to a dead-letter queue.
3. **External Message Broker (RabbitMQ Topic Exchange + Durable Queues + DLQ) with After-Commit Bridge:**
   - *Pros:* Durable disk-backed queues survive JVM restarts; decouples `payment` from `notification` and `reconciliation` over AMQP; built-in Dead-Letter Exchange (`paylink.events.dlx`) captures poison payloads; enables extracting `notification` or `reconciliation` into standalone microservices later without changing `PaymentService`.
   - *Cons:* Adds one container (`rabbitmq:3-management-alpine`) to Docker Compose and requires JSON serialization configuration (`Jackson2JsonMessageConverter`).

## Decision
Evolve **Notifications** and **Reconciliation** to an **event-driven architecture backed by RabbitMQ** (`rabbitmq:3-management-alpine` in `docker-compose.yml`), bridged after database commit:
- **Exchange:** Durable `TopicExchange("paylink.events")` with Dead-Letter Exchange `DirectExchange("paylink.events.dlx")`.
- **Notifications Flow:** `PaymentService` emits `PaymentOutcomeEvent` -> `RabbitEventBridge` (`@TransactionalEventListener(AFTER_COMMIT)`) publishes to routing key `payment.outcome` -> `paylink.notifications.queue` -> `RabbitNotificationConsumer` invokes `NotificationService` (with 3-retry DB tracking and DLQ `paylink.notifications.dlq`).
- **Reconciliation Flow:** `POST /api/v1/reconciliation/files/async` emits `ReconciliationRequestedEvent` -> `paylink.reconciliation.requests.queue` -> `RabbitReconciliationConsumer` executes `ReconciliationService.reconcile(...)`, which emits `ReconciliationCompletedEvent` -> `paylink.reconciliation.events.queue` for discrepancy alerting (with DLQ `paylink.reconciliation.dlq`).
- **Testability Toggle:** Controlled via `paylink.messaging.broker-enabled` (`true` in Docker Compose; `false` fallback to in-process `@Async` listeners for fast isolated unit/integration test runs).

## Consequences
- **Positive:** Complete fault isolation between core money movement and external notification/batch workloads; durable event delivery across restarts; observable queues via RabbitMQ Management UI (`:15672`); clean path to future microservice extraction.
- **Negative / Trade-offs:** Eventual consistency between payment commit and notification/reconciliation execution (milliseconds), requiring idempotent consumers (enforced via unique `(payment_id, template_id)` on `notifications` and unique `file_name` on `settlement_files`).