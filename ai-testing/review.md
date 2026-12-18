# AI-generated scenario review

## Review process

For each generated ID record: source evidence verified, expected result verified, duplicate of existing test?, approve/reject, reason. Only approved scenarios may be converted into deterministic tests. Run the new tests locally; never treat model output as a test oracle.

For failure analysis, give Claude Code a sanitized assertion error and relevant test/source only. Ask for observed facts, ranked hypotheses, evidence for each, and a minimal proposed fix. Verify by reproducing before changing code. Never include credentials, tokens or customer records.

## Human approval

All five scenarios in `ai-testing/scenarios.json` (AI-001 to AI-005) were reviewed and **approved by the human reviewer**, with these extra requirements:

| ID | Decision | Extra requirement from the reviewer |
|---|---|---|
| AI-001 | Approved | Exactly one successful withdrawal, final balance 40.00, exactly one withdrawal debit. Do not claim the test validates account-level locking on its own. |
| AI-002 | Approved | Both responses return the same transaction ID; funds move only once. |
| AI-003 | Approved | Check the balance right after the rejected withdrawal and right after the successful one. |
| AI-004 | Approved | Check rejection, unchanged balance, and no new transaction or ledger entries. |
| AI-005 | Approved | Create two independent synthetic customers; check that both balances stay unchanged. |

None of them repeat a test in `automation/tests/api/banking.spec.ts`. That file covers sequential deposit replay, a basic withdrawal and transfer, withdrawing from an empty account, and depositing zero.

## Assumptions checked against the source code

Source files read during implementation (production code was not modified):

- `transaction/controller/TransactionController.java`: all three endpoints require the `Idempotency-Key` header (as a UUID) and `@Valid` on the body, and return `201 Created` on success. That includes an idempotent replay, which returns through the same `ResponseEntity.created` path.
- `common/exception/GlobalExceptionHandler.java`: maps exceptions to error responses. The body is `ErrorResponse(success=false, status, errorCode, message, path, timestamp, errors)`.
  - `BusinessRuleException` → `400`, `BUSINESS_RULE_VIOLATION`, the exception's own message
  - `AccessDeniedException` → `403`, `ACCESS_DENIED`, the fixed message `"You do not have permission to access this resource"`
  - `DuplicateResourceException` → `409`, `DUPLICATE_RESOURCE`
- `transaction/service/TransactionServiceImpl.java`:
  - `validateSufficientFunds` rejects only when `balance < amount`
  - `transfer` checks that source ≠ destination before checking ownership, and checks ownership of both accounts
  - `requireInitiatingUser` locks the user's row (`findByIdForUpdate`) before the idempotency lookup
- `transaction/idempotency/TransactionIdempotencyService.java` and `IdempotencyLockManager.java`: take `pg_advisory_xact_lock(hash(userId, key))`, then look up an existing transaction. If one is found, they return it when the request hash matches and throw `DuplicateResourceException` when it differs.
- `transaction/repository/TransactionEntryRepository.java#findAccountHistory`: lists ledger entries per account and can filter by `transactionType`. Tests read it through `GET /transactions/account/{id}`, which is limited to the account owner by `resourceAuthorization.canAccessAccount`.

## Corrections to the generated scenarios

`scenarios.json` is kept exactly as approved. Corrections are recorded here instead.

| ID | Generated claim | Verified behaviour / correction |
|---|---|---|
| AI-001 | 400 "inferred from the existing spec" | **Confirmed** from the handler: `400 BUSINESS_RULE_VIOLATION "Insufficient funds"`. The note that the user-row lock serializes the two requests is correct, so the test checks the outcome and **does not** independently validate account-level `SELECT … FOR UPDATE` locking. |
| AI-002 | "Hypothesis: both 201 with same id"; idempotency internals were out of scope | **Confirmed.** Replays are serialized twice: first by the user-row lock, then by a per-(user, key) PostgreSQL advisory lock, and both responses return 201 through the controller. The suggested fallback ("record the actual status if a unique-constraint conflict occurs") was not needed and is not in the test. |
| AI-003 | 400 for 50.01, 201 for exactly 50.00 | **Confirmed**, no correction. |
| AI-004 | 400 was a hypothesis | **Confirmed**: `400 BUSINESS_RULE_VIOLATION "Source and destination accounts must be different"`. **Added check:** "no new transaction" can't be observed directly by a customer (`GET /transactions/{id}` is banker/admin only). After the rejection, the test reuses the same Idempotency-Key with a different, valid transfer. If a transaction row had been stored under that key, the server would have returned 409 because the request hash differs; the test expects 201. |
| AI-005 | Message `"You do not have permission to access this account"`; 403 was a hypothesis | **Corrected.** The service throws that message, but `GlobalExceptionHandler` replaces it. The client receives `403 ACCESS_DENIED "You do not have permission to access this resource"`. The test asserts the message the client actually gets. |

## Traceability

All tests are in `automation/tests/api/ai-generated.spec.ts` under the `AI-generated scenarios (human approved)` describe block.

| Scenario | Test title | Key assertions |
|---|---|---|
| AI-001 | `AI-001 concurrent withdrawals with distinct keys cannot overdraw` | Statuses `[201, 400]`; error body for the 400; balance 40; exactly one `WITHDRAWAL` history entry, which is a 60.00 DEBIT |
| AI-002 | `AI-002 parallel transfer replay with the same Idempotency-Key moves funds once` | Both 201, same `id`; balances 75 / 25; one `TRANSFER` entry per account, both linked to that id |
| AI-003 | `AI-003 withdrawal of balance + 0.01 is rejected; exact full balance succeeds` | 400 + balance 50 after the rejection; 201 + balance 0 after the success; DEBIT entry 50 → 0 |
| AI-004 | `AI-004 transfer to the same account is rejected with no balance, transaction or ledger change` | 400 + exact message; both balances unchanged; history counts unchanged; rejected key then accepted (201) for a different request |
| AI-005 | `AI-005 transfer into another customer's account is denied and neither balance changes` | Second customer from `createCustomer`; 403 + `ACCESS_DENIED`; A = 100, B = 0; history counts unchanged for both |

### Test data and isolation

- Each test uses a fresh synthetic customer from the existing `customer` fixture. AI-005 also creates a second customer with the existing `createCustomer(request, banker)` helper.
- Every request gets a new `randomUUID()` Idempotency-Key, except where a scenario deliberately reuses one.
- There are no sleeps or polling. Concurrency comes from `Promise.all`.
- No fixture changes were needed.

## Execution results (2026-12-18, local stack)

- `npm run typecheck`: passed, no errors.
- `npx playwright test tests/api/ai-generated.spec.ts --project=api`: **5 passed** (2.7 s).
- Stability check with `--repeat-each=5`: **25 / 25 passed**.
- Caveat: the tests ran against the backend already running on `localhost:8080`. It was not confirmed that this process was built from the current working tree, which has uncommitted changes in `TransactionServiceImpl.java`. Re-run after rebuilding the backend before merging.
