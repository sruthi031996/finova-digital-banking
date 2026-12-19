# Architecture and design decisions

## Request lifecycle

React calls the REST API through Nginx in Docker. Spring Security validates bearer tokens and loads the current user. Controllers validate DTOs and enforce authorization; services implement business rules; repositories persist entities in PostgreSQL. Redis accelerates customer-profile reads. Flyway owns schema changes.

## Transfer lifecycle

```mermaid
sequenceDiagram
    participant C as Customer
    participant S as Transaction service
    participant D as PostgreSQL
    C->>S: Transfer + Idempotency-Key
    S->>D: Lock initiating user and verify ownership
    S->>D: Acquire scoped idempotency lock and check replay
    alt Matching completed request
        D-->>S: Existing transaction
    else New request
        S->>D: Lock customers and accounts in stable order
        S->>S: Validate status, currency and funds
        S->>D: Update balances, transaction, entries and outbox
        D-->>S: Commit atomically
    end
    S-->>C: Transaction response
```

A mismatched payload for an existing key is rejected. Insufficient funds and failed writes must not leave partial balance changes. The initiating-user lock also serializes same-user writes; concurrency tests should not be interpreted as isolating account-lock behavior alone.

## Event delivery

```mermaid
flowchart LR
    T[Banking transaction] --> O[(Outbox row in same DB transaction)]
    O --> P[Scheduled publisher]
    P --> K[Kafka transaction topic]
    K --> N[Notification consumer]
    K --> A[Audit consumer]
    N --> D[(Unique event IDs in PostgreSQL)]
    A --> D
    K -. consumer recovery .-> L[Dead-letter topic]
```

Publishing is at least once: a broker acknowledgment followed by a database failure can produce duplicates. Unique event IDs prevent duplicate consumer records. Retries and dead-letter handling do not imply automatic replay or exactly-once delivery. No strict per-account event ordering is guaranteed.

## Security and cache

Customer access is restricted to owned resources; staff management access does not automatically permit movement of customer funds. Refresh tokens are hashed and rotated; reuse revokes the token family. Access tokens remain valid until expiration. Redis caches customer profiles with short TTL and eviction on update; concurrent stale refill is possible. Balances and authorization are not cached.

## Delivery workflow

```mermaid
flowchart LR
    G[Git push] --> C[GitHub Actions CI]
    G --> I[GitHub Actions integration]
    G --> J[Jenkins SCM pipeline]
    C --> T[Backend and frontend checks]
    I --> D[Isolated Docker stack]
    D --> E[Playwright and Pact]
    J --> B[Tests and container builds]
    E --> R[Reports]
    T --> R
    B --> R
```

AWS is a proposed target, with task templates and deployment guidance under `deployment/aws/`. Production networking, TLS, IAM, managed-service connectivity and cost approval require separate validation.
