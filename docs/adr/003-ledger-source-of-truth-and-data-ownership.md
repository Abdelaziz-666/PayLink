# ADR 003: Append-Only Ledger as Source of Truth & Idempotency Enforcement

## Status
Accepted

## Context
PayLink handles concurrent wallet top-ups, bill payments, hold reservations, refunds, and daily biller settlement reconciliation. Network retries from clients or duplicate asynchronous callbacks from billers (Hard Cases HC-01, HC-04, HC-06) can cause double-spending, negative wallet balances, or duplicate ledger entries if state mutations are not strictly guarded.

## Options Considered
1. **Mutable Balance Column Only:** Updating `wallets.balance` directly without an immutable transaction log.
    - *Pros:* Minimal schema complexity.
    - *Cons:* No auditable financial trail, impossible to prove balance integrity during reconciliation, and vulnerable to lost updates under concurrency.
2. **Optimistic Locking (`@Version`) Alone:** Relying solely on JPA version retries on `Wallet`.
    - *Pros:* Avoids database row locks during reads.
    - *Cons:* High contention on popular wallets causes frequent `OptimisticLockException` failures under concurrent payment bursts.
3. **Append-Only Ledger (`ledger_entries`) + Pessimistic Row Locking (`SELECT ... FOR UPDATE`) + Database-Level Idempotency & Constraints:**
    - Every balance mutation (`HOLD`, `RELEASE`, `DEBIT`, `CREDIT`, `REFUND`) appends an immutable record to `ledger_entries` with `balance_before` and `balance_after`.
    - Wallet mutations acquire a pessimistic write lock (`FOR UPDATE`) and enforce `CHECK (balance >= 0)` at the PostgreSQL level.
    - Incoming payment requests require a unique `idempotency_key` (`UNIQUE` constraint), and async biller callbacks deduplicate via `(biller_code, external_reference)` uniqueness.

## Decision
Establish the **append-only `ledger_entries` table** as the authoritative financial audit trail alongside pessimistic row-level locking on `wallets`, PostgreSQL `CHECK (balance >= 0)` constraints, `UNIQUE` idempotency keys on payment requests, and explicit state-machine transition guards (`INITIATED -> HELD -> PROCESSING -> COMPLETED | UNKNOWN | FAILED -> REFUNDED`).

## Consequences
- **Positive:** Mathematically prevents negative balances under concurrent requests; makes duplicate client retries and duplicate biller webhooks safe and deterministic; provides a complete audit trail for daily reconciliation.
- **Negative / Trade-offs:** Pessimistic locking serializes concurrent transactions touching the same wallet, requiring short, well-scoped database transactions (never holding DB locks while waiting on external HTTP calls to billers).