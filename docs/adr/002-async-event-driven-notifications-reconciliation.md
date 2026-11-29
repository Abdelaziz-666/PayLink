# ADR 002: Asynchronous Event-Driven Notifications & Audit Logging

## Status
Accepted

## Context
When a payment transitions to `COMPLETED`, `FAILED`, or `REFUNDED`, PayLink must send user notifications (SMS/Email) and record immutable audit entries. External SMS/Email providers are inherently unreliable and can experience latency spikes or outages. A notification failure must never roll back a committed financial payment or block the HTTP response to the user (Hard Case HC-05).

## Options Considered
1. **Synchronous Provider Calls inside the Payment Transaction:** Calling the SMS/Email gateway directly inside `PaymentService.executePayment()`.
    - *Pros:* Simple linear control flow.
    - *Cons:* External SMS timeouts hold database locks open, degrade API latency, and risk rolling back valid payments if an unhandled provider exception occurs.
2. **External Distributed Message Broker (Kafka / RabbitMQ):** Publishing domain events to a standalone broker container.
    - *Pros:* Durable queuing and cross-service replayability.
    - *Cons:* Adds extra infrastructure containers, serialization boilerplate, and operational complexity unnecessary for a single-node Modular Monolith.
3. **In-Process Spring Application Events with `@TransactionalEventListener(phase = AFTER_COMMIT)` + `@Async` + DB Retry Table:** Publishing domain events (`PaymentCompletedEvent`, `PaymentFailedEvent`) inside the transaction and handling them asynchronously only after PostgreSQL commits, backed by a `notifications` persistence table for retry tracking.
    - *Pros:* Zero extra broker infrastructure; guarantees notifications only fire for committed transactions; isolates SMS/Email failures from the payment execution thread.
    - *Cons:* In-memory async tasks require persisting notification intent in the database (`PENDING` / `FAILED` status) so a scheduled retry job can recover missed sends after a JVM restart.

## Decision
Use **Spring Application Events** (`ApplicationEventPublisher`) combined with `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` and `@Async` on a dedicated executor pool. Every notification attempt is persisted in the `notifications` table so failed SMS deliveries are caught, logged without affecting payment status, and retried via a background scheduler.

## Consequences
- **Positive:** Decouples `payment` from `notification` and `audit`; guarantees SMS provider outages never block or fail bill payments; keeps Docker Compose lightweight.
- **Negative / Trade-offs:** Notification delivery is eventually consistent (milliseconds after commit) rather than synchronous, requiring idempotent notification status tracking in PostgreSQL.