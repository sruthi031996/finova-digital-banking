# Finova Digital Banking

A full-stack banking portfolio application demonstrating transactional integrity, secure REST APIs, event-driven processing and automated quality engineering. Built for synthetic data and local demonstration, not real banking operations.

[![CI](https://github.com/sruthi031996/finova-digital-banking/actions/workflows/ci.yml/badge.svg)](https://github.com/sruthi031996/finova-digital-banking/actions/workflows/ci.yml) [![Integration](https://github.com/sruthi031996/finova-digital-banking/actions/workflows/integration.yml/badge.svg)](https://github.com/sruthi031996/finova-digital-banking/actions/workflows/integration.yml)

## Capabilities

- Customer registration, authentication, profile and password management.
- Staff customer search, checking/savings account creation and account lifecycle management.
- Customer deposits, withdrawals, transfers between owned accounts, transaction history and statements with CSV export.
- Transactional outbox, Kafka-driven notifications and audit records.
- Redis customer-profile caching with database fallback.

## Architecture

```mermaid
flowchart LR
    U[Customer or staff] --> F[React / Nginx]
    F --> B[Spring Boot REST API]
    B --> P[(PostgreSQL)]
    B --> R[(Redis profile cache)]
    P --> O[Outbox publisher]
    O --> K[Kafka]
    K --> N[Notification consumer]
    K --> A[Audit consumer]
    N --> P
    A --> P
```

The backend is a modular monolith, with asynchronous consumers in the same application, not independently deployed microservices. See [architecture and design decisions](docs/architecture.md).

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot, Spring Security, JPA, Maven |
| Frontend | React, TypeScript, Vite, Tailwind CSS, TanStack Query |
| Persistence | PostgreSQL, Flyway, Redis |
| Messaging | Apache Kafka, transactional outbox |
| Testing | JUnit, Mockito, MockMvc, Testcontainers, Vitest, Playwright, Pact, k6 |
| Delivery | Docker Compose, GitHub Actions, Jenkins |
| Cloud target | AWS ECS/Fargate, ECR, RDS, ElastiCache, MSK (prepared, not deployed) |

## Run locally

Prerequisites: Git, Docker with Compose, OpenSSL; Java 21 and Node 24 for host development and tests.

```bash
git clone https://github.com/sruthi031996/finova-digital-banking.git
cd finova-digital-banking
cp .env.example .env
```

Edit `.env` privately: replace `POSTGRES_PASSWORD` with a strong password and `JWT_SECRET` with the output of `openssl rand -base64 32`. Keep `.env` untracked. If reusing a database volume, use its existing password. Stop any host processes using ports 8080 or 5173.

```bash
docker compose -f docker-compose.yml -f docker-compose.deploy.yml up -d --build
bash deployment/wait.sh
curl http://localhost:8080/actuator/health
```

Open http://localhost:5173 and register a synthetic customer. Staff provisioning is required before opening accounts; see [deployment instructions](deployment/README.md) and [staff setup](docs/demo.md). Never use the CI seed script against a real database.

To stop the stack without deleting data:

```bash
docker compose -f docker-compose.yml -f docker-compose.deploy.yml down
```

## Engineering decisions

- Atomic balance and ledger updates using database transactions, decimal monetary values and ordered pessimistic locks.
- User-scoped idempotency keys and request hashing to prevent duplicate financial effects.
- JWT access tokens, rotating hashed refresh tokens, role-based access and resource ownership checks.
- Flyway-managed schema and database constraints; seven versioned migrations.
- Transactional outbox with retry handling; idempotent notification and audit persistence for at-least-once delivery.
- Cache only customer profiles, not balances or authorization decisions.

## Quality engineering

| Suite | Coverage of behavior |
|---|---|
| Backend | Unit, MVC, real PostgreSQL integration, Redis, concurrency, authorization, rollback |
| Frontend | Components, API clients, authentication and banking workflows |
| Playwright | UI, API, database reconciliation, access control, notifications, AI-assisted scenarios |
| Pact | Public status and unauthorized profile interactions |
| k6 | Local status endpoint smoke/load/stress profiles |

Historical checkpoints: 874 passing backend tests and 95.96% line coverage at the security milestone; 48 passing frontend tests and 86.39% line coverage at the frontend milestone; 18 passing Playwright executions locally across API, Chromium and WebKit after AI-assisted tests. These are not current aggregate coverage measurements. Firefox is configured in Linux CI; local macOS Firefox launch failed. Consult current workflow artifacts for latest results.

See [quality strategy and commands](docs/quality-engineering.md), [existing quality notes](QUALITY-TESTING.md) and [automation documentation](automation/README.md).

## CI/CD and cloud

GitHub Actions runs backend/frontend checks and a separate containerized integration workflow. Jenkins runs backend/frontend tests, builds containers and validates AI scenario structure. Neither pipeline is claimed to deploy to AWS automatically. See [local deployment](deployment/README.md) and [AWS preparation](deployment/aws/README.md).

## Repository map

| Directory | Purpose |
|---|---|
| `backend/` | Spring Boot application, migrations and tests |
| `frontend/` | React application and component tests |
| `automation/` | Playwright framework |
| `contracts/` | Pact consumer/provider verification |
| `performance/` | k6 scripts |
| `ai-testing/` | Prompt, scenarios, validation and human review |
| `deployment/` | Local deployment and AWS templates |
| `docs/` | Architecture, demo and API documentation |

API references: [customers](docs/api/customer-api.md), [accounts](docs/api/account-api.md), [transactions](docs/api/transaction-api.md). These module references may predate authentication; protected endpoints require a bearer token and appropriate role/ownership.

## Limitations

Educational application; no real money, external payment rails, regulatory compliance certification, production security audit or cloud deployment. Single-broker local Kafka, eventual notification delivery, short-lived cache staleness and access tokens valid until expiration are known tradeoffs. Performance checks do not establish banking throughput or production capacity.

## License

[MIT](LICENSE).
