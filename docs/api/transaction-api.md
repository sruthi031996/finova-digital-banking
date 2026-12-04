# Finova Transaction Management API

## Overview

The Transaction Management module provides financial operations
for simulated digital banking accounts, including deposits,
withdrawals, atomic fund transfers, transaction history,
and account statements.

Base URL: `/api/v1/transactions`

## API Endpoints

| Method | Endpoint                       | Description                          |
| ------ | ------------------------------ | ------------------------------------ |
| POST   | /deposit                       | Deposit funds                        |
| POST   | /withdraw                      | Withdraw funds                       |
| POST   | /transfer                      | Transfer funds between accounts      |
| GET    | /{id}                          | Retrieve transaction by ID           |
| GET    | /reference/{referenceNumber}   | Retrieve transaction by reference    |
| GET    | /account/{accountId}           | Retrieve account transaction history |
| GET    | /account/{accountId}/statement | Generate financial statement         |

## Deposit

POST `/api/v1/transactions/deposit`

Required header:

`Idempotency-Key: <UUID>`

Request:

```json
{
  "accountId": "<account-uuid>",
  "amount": 1000.0,
  "description": "Initial deposit"
}
```

Successful response: HTTP 201 Created.

## Withdrawal

POST `/api/v1/transactions/withdraw`

Required header:

`Idempotency-Key: <UUID>`

Request:

```json
{
  "accountId": "<account-uuid>",
  "amount": 200.0,
  "description": "ATM withdrawal"
}
```

Successful response: HTTP 201 Created.

## Fund Transfer

POST `/api/v1/transactions/transfer`

Required header:

`Idempotency-Key: <UUID>`

Request:

```json
{
  "sourceAccountId": "<source-account-uuid>",
  "destinationAccountId": "<destination-account-uuid>",
  "amount": 300.0,
  "description": "Monthly savings transfer"
}
```

Successful response: HTTP 201 Created.

## Transaction History

GET `/api/v1/transactions/account/{accountId}`

### Query Parameters

| Parameter       | Default   | Description                   |
| --------------- | --------- | ----------------------------- |
| page            | 0         | Zero-based page number        |
| size            | 10        | Page size, maximum 100        |
| sortBy          | createdAt | Sorting field                 |
| sortDirection   | desc      | asc or desc                   |
| transactionType | None      | DEPOSIT, WITHDRAWAL, TRANSFER |
| startDate       | None      | Inclusive UTC timestamp       |
| endDate         | None      | Exclusive UTC timestamp       |

Supported sorting fields:

- createdAt
- amount
- entryType
- balanceBefore
- balanceAfter

## Account Statement

GET `/api/v1/transactions/account/{accountId}/statement`

Required query parameters:

- startDate: Inclusive ISO-8601 timestamp
- endDate: Exclusive ISO-8601 timestamp

The statement includes:

- Account ID and account number
- Currency
- Statement period
- Opening balance
- Closing balance
- Total credits
- Total debits
- Transaction count
- Chronologically ordered transaction entries
- Statement generation timestamp

Maximum statement period: 366 days.

Maximum statement entries: 10,000.

Financial reconciliation:

Closing Balance = Opening Balance + Credits - Debits

## Business Rules

- Only active customers and active accounts can perform
  financial transactions.
- All financial operations use USD.
- Transaction amounts must be positive.
- Amounts support a maximum of two decimal places.
- Withdrawals and transfers cannot overdraw an account.
- Source and destination accounts must be different.
- Frozen and closed accounts cannot perform transactions.
- Completed transactions cannot be edited or deleted through
  the API.
- Transaction references are generated using a PostgreSQL
  sequence.

## Idempotency

Every financial write operation requires a UUID
Idempotency-Key header.

- Same key and same normalized request: returns the original
  transaction.
- Same key and different request: HTTP 409 Conflict.
- Concurrent duplicate requests are serialized using
  PostgreSQL transaction-level advisory locks.
- Failed transactions do not persist their idempotency key.

Successful initial requests and successful replays both
return HTTP 201 Created.

## Concurrency and Atomicity

- Pessimistic account-level database locking.
- Consistent lock acquisition order.
- Customer-level shared locking.
- Optimistic account versioning.
- Atomic database transactions.
- Complete rollback when financial writes fail.
- Repeatable-read isolation for financial statements.

## Error Responses

| HTTP Status | Description                                   |
| ----------- | --------------------------------------------- |
| 400         | Validation failure or business rule violation |
| 404         | Account or transaction not found              |
| 409         | Idempotency conflict or database conflict     |
| 500         | Unexpected internal server error              |

## Automated Testing

The module includes:

- DTO validation tests
- Repository integration tests
- Mapper unit tests
- Transaction reference generation tests
- Idempotency tests
- Service unit tests
- MockMvc controller tests
- PostgreSQL integration tests
- Concurrent financial operation tests
- Commit failure and atomic rollback tests
- Financial statement reconciliation tests

## Current Limitations

- Simulated financial transactions only.
- USD currency only.
- Authentication and authorization are planned separately.
- JSON statements only.
- The ledger is not a complete double-entry accounting system.
- Entries sharing identical timestamps have deterministic
  ordering but not guaranteed financial posting order.
