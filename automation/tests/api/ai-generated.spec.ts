// Executable tests for the human-approved scenarios in ai-testing/scenarios.json.
// Traceability and verified assumptions: ai-testing/review.md.
import {test, expect, data, apiUrl, headers, deposit, balance, createCustomer, Customer} from '../../fixtures/banking';
import {APIRequestContext, APIResponse} from '@playwright/test';
import {randomUUID} from 'node:crypto';

type Entry = {entryType: 'DEBIT' | 'CREDIT'; amount: number; balanceBefore: number; balanceAfter: number};
type Txn = {id: string; transactionType: string; entries: Entry[]};
type HistoryItem = {transactionId: string; transactionType: string; entryType: string; amount: number};
type Page<T> = {content: T[]; totalElements: number};
type ErrorBody = {success: boolean; status: number; errorCode: string; message: string};

const post = (api: APIRequestContext, c: Customer, path: 'withdraw' | 'transfer', body: object, key: string = randomUUID()) =>
  api.post(`${apiUrl}/transactions/${path}`, {headers: {...headers(c.token), 'Idempotency-Key': key}, data: body});

// GlobalExceptionHandler -> ErrorResponse(success=false, status, errorCode, message, ...)
async function error(r: APIResponse, status: number, errorCode: string, message: string) {
  expect(r.status(), r.url()).toBe(status);
  const body = await r.json() as ErrorBody;
  expect(body).toMatchObject({success: false, status, errorCode, message});
}

// GET /transactions/account/{id} — ledger entries for one account, optionally filtered by transaction type.
async function history(api: APIRequestContext, c: Customer, accountId: string, transactionType?: string) {
  const params: Record<string, string | number> = {size: 100};
  if (transactionType) params.transactionType = transactionType;
  return data<Page<HistoryItem>>(await api.get(`${apiUrl}/transactions/account/${accountId}`, {headers: headers(c.token), params}));
}

test.describe('AI-generated scenarios (human approved)', () => {
  test('AI-001 concurrent withdrawals with distinct keys cannot overdraw', async ({request, customer}) => {
    await data(await deposit(request, customer, 100), 201);

    const responses = await Promise.all([
      post(request, customer, 'withdraw', {accountId: customer.checking, amount: 60}),
      post(request, customer, 'withdraw', {accountId: customer.checking, amount: 60}),
    ]);

    // Outcome check only: both requests come from one user, so the user-row lock in
    // requireInitiatingUser serializes them before the account lock is reached.
    // This test does NOT independently validate account-level (SELECT ... FOR UPDATE) locking.
    expect(responses.map(r => r.status()).sort()).toEqual([201, 400]);
    await error(responses.find(r => r.status() === 400)!, 400, 'BUSINESS_RULE_VIOLATION', 'Insufficient funds');

    expect(await balance(request, customer)).toBe(40);
    const withdrawals = await history(request, customer, customer.checking, 'WITHDRAWAL');
    expect(withdrawals.totalElements).toBe(1);
    expect(withdrawals.content[0]).toMatchObject({entryType: 'DEBIT', transactionType: 'WITHDRAWAL'});
    expect(Number(withdrawals.content[0].amount)).toBe(60);
  });

  test('AI-002 parallel transfer replay with the same Idempotency-Key moves funds once', async ({request, customer}) => {
    await data(await deposit(request, customer, 100), 201);
    const key = randomUUID();
    const body = {sourceAccountId: customer.checking, destinationAccountId: customer.savings, amount: 25};

    const [first, second] = await Promise.all([
      post(request, customer, 'transfer', body, key),
      post(request, customer, 'transfer', body, key),
    ]);
    const a = await data<Txn>(first, 201);
    const b = await data<Txn>(second, 201);

    expect(b.id).toBe(a.id);
    expect(await balance(request, customer)).toBe(75);
    expect(await balance(request, customer, customer.savings)).toBe(25);

    const sourceTransfers = await history(request, customer, customer.checking, 'TRANSFER');
    const destinationTransfers = await history(request, customer, customer.savings, 'TRANSFER');
    expect(sourceTransfers.totalElements).toBe(1);
    expect(destinationTransfers.totalElements).toBe(1);
    expect(sourceTransfers.content[0]).toMatchObject({transactionId: a.id, entryType: 'DEBIT'});
    expect(destinationTransfers.content[0]).toMatchObject({transactionId: a.id, entryType: 'CREDIT'});
  });

  test('AI-003 withdrawal of balance + 0.01 is rejected; exact full balance succeeds', async ({request, customer}) => {
    await data(await deposit(request, customer, 50), 201);

    await error(
      await post(request, customer, 'withdraw', {accountId: customer.checking, amount: 50.01}),
      400, 'BUSINESS_RULE_VIOLATION', 'Insufficient funds');
    expect(await balance(request, customer)).toBe(50);

    const txn = await data<Txn>(await post(request, customer, 'withdraw', {accountId: customer.checking, amount: 50}), 201);
    expect(await balance(request, customer)).toBe(0);
    expect(txn.entries).toHaveLength(1);
    expect(txn.entries[0].entryType).toBe('DEBIT');
    expect(Number(txn.entries[0].balanceBefore)).toBe(50);
    expect(Number(txn.entries[0].balanceAfter)).toBe(0);
  });

  test('AI-004 transfer to the same account is rejected with no balance, transaction or ledger change', async ({request, customer}) => {
    await data(await deposit(request, customer, 100), 201);
    const checkingBefore = await history(request, customer, customer.checking);
    const savingsBefore = await history(request, customer, customer.savings);
    expect(checkingBefore.totalElements).toBe(1);
    expect(savingsBefore.totalElements).toBe(0);
    const key = randomUUID();

    await error(
      await post(request, customer, 'transfer', {sourceAccountId: customer.checking, destinationAccountId: customer.checking, amount: 10}, key),
      400, 'BUSINESS_RULE_VIOLATION', 'Source and destination accounts must be different');

    expect(await balance(request, customer)).toBe(100);
    expect(await balance(request, customer, customer.savings)).toBe(0);
    expect((await history(request, customer, customer.checking)).totalElements).toBe(checkingBefore.totalElements);
    expect((await history(request, customer, customer.savings)).totalElements).toBe(savingsBefore.totalElements);

    // No transaction row was stored under the rejected key: if one existed, reusing the key with a
    // different request hash would be refused with 409 by TransactionIdempotencyService.
    const valid = await data<Txn>(await post(request, customer, 'transfer',
      {sourceAccountId: customer.checking, destinationAccountId: customer.savings, amount: 10}, key), 201);
    expect(valid.transactionType).toBe('TRANSFER');
  });

  test('AI-005 transfer into another customer\'s account is denied and neither balance changes', async ({request, banker, customer}) => {
    const owner = customer;
    const other = await createCustomer(request, banker);
    expect(other.id).not.toBe(owner.id);
    await data(await deposit(request, owner, 100), 201);

    await error(
      await post(request, owner, 'transfer', {sourceAccountId: owner.checking, destinationAccountId: other.checking, amount: 10}),
      403, 'ACCESS_DENIED', 'You do not have permission to access this resource');

    expect(await balance(request, owner)).toBe(100);
    expect(await balance(request, other)).toBe(0);
    expect((await history(request, owner, owner.checking)).totalElements).toBe(1);
    expect((await history(request, other, other.checking)).totalElements).toBe(0);
  });
});
