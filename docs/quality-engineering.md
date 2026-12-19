# Quality engineering strategy

## Test layers

Backend tests cover validation, service rules, controllers, repositories, real database integration, transaction concurrency and rollback, token handling, cache behavior and event persistence. Frontend tests cover components and workflows. Playwright adds real UI/API flows, database reconciliation and authorization checks. Pact verifies two selected HTTP interactions; k6 exercises the public status endpoint only.

## Run tests

Use a disposable test environment and synthetic credentials. For backend tests, supply a valid 32-byte base64 JWT secret and a dedicated test database configuration where needed; Docker must be running for Testcontainers. Do not point tests at valuable data. Run commands from repository root:

```bash
(cd backend && ./mvnw clean verify)
(cd frontend && npm ci && npm run lint && npm run test:coverage && npm run build)
```

With the local application running and Kafka enabled, copy `automation/.env.example` to `automation/.env` and privately configure a synthetic banker account and database password. Then:

```bash
(cd automation && npm ci && npx playwright install && npm run typecheck && npx playwright test)
(cd contracts && npm ci && npm run consumer && npm run provider)
node ai-testing/validate.mjs
PROFILE=smoke k6 run performance/load.js
```

For the known macOS Firefox profile issue, run `npx playwright test --project=api --project=chromium --project=webkit` from `automation/`. Linux integration CI is configured for all browsers. Inspect the actual report to confirm Firefox results.

## Evidence and limitations

| Checkpoint | Historical result |
|---|---|
| Backend security milestone | 874 tests passed; 95.96% line, 79.56% branch coverage |
| Frontend milestone | 48 tests passed; 86.39% line, 76.39% branch coverage |
| Local Docker Playwright | 18 executions passed, excluding Firefox |
| Pact | Two interactions verified |
| GitHub Actions and Jenkins | Successful runs reported by project owner |

The final repository inventory did not include generated local test reports. These numbers are historical, not latest coverage. No new suite was executed for this documentation update. k6 thresholds are p95 under 500 ms, failure rate under 1%, checks above 99%; actual measured values were not supplied. No claim of production load capacity is made.

## AI-assisted testing

Claude Code generated candidate scenarios for concurrent withdrawals, duplicate transfers, exact-balance boundaries, same-account transfers and cross-customer access. Scenarios were structurally validated, reviewed against business rules, corrected where necessary and implemented as executable Playwright API tests. See `ai-testing/review.md` and `automation/tests/api/ai-generated.spec.ts`. This demonstrates AI-assisted test design, not testing an AI model or autonomous release approval.

## Risk-based priorities

Financial integrity, unauthorized access and duplicate effects are highest priority. Verify balances and ledger records after failures, not just HTTP status. Event processing is eventually consistent; use bounded polling. Future improvements include broader contract coverage, authenticated workload performance tests, broker failure integration tests, security review and cloud validation.
