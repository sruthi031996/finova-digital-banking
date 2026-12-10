# Account Management API

## Overview

The Account Management module provides banking account
creation, retrieval, filtering, balance inquiries and
account lifecycle management.

Base URL:

http://localhost:8080/api/v1/accounts

## Supported Account Types

- CHECKING
- SAVINGS

## Supported Account Statuses

- ACTIVE
- FROZEN
- CLOSED

## Business Rules

- Only active customers can open accounts.
- A customer can own multiple accounts.
- Account numbers are unique and contain 12 digits.
- Account numbers are generated using a PostgreSQL sequence.
- Newly created accounts have a zero balance.
- USD is the supported currency.
- Negative balances are prohibited.
- Accounts must have a zero balance before closing.
- Closed accounts cannot be reopened.
- Permanent account deletion is not supported.
- Status updates require the current account version.
- Balance modifications will be handled by the
  Transaction Management module.

## API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /api/v1/accounts | Open account |
| GET | /api/v1/accounts/{id} | Retrieve account |
| GET | /api/v1/accounts | List accounts |
| GET | /api/v1/accounts/number/{accountNumber} | Find by account number |
| GET | /api/v1/accounts/customer/{customerId} | List customer accounts |
| GET | /api/v1/accounts/filter | Filter accounts |
| GET | /api/v1/accounts/{id}/balance | Retrieve balance |
| PATCH | /api/v1/accounts/{id}/status | Update account status |

## 1. Open Account

POST /api/v1/accounts

### Request

```json
{
  "customerId": "11111111-1111-1111-1111-111111111111",
  "accountType": "CHECKING"
}
```

### Response

HTTP 201 Created

```json
{
  "success": true,
  "message": "Account created successfully",
  "data": {
    "id": "22222222-2222-2222-2222-222222222222",
    "customerId": "11111111-1111-1111-1111-111111111111",
    "accountNumber": "100000000001",
    "accountType": "CHECKING",
    "balance": 0.00,
    "currency": "USD",
    "status": "ACTIVE",
    "createdAt": "2026-12-04T10:00:00Z",
    "updatedAt": "2026-12-04T10:00:00Z",
    "version": 0
  },
  "timestamp": "2026-12-04T10:00:00Z"
}
```

The response includes a Location header containing
the URI of the newly created account.

## 2. Retrieve Account

GET /api/v1/accounts/{id}

Returns complete account information.

HTTP 200 OK

## 3. List Accounts

GET /api/v1/accounts?page=0&size=10

### Pagination Parameters

| Parameter | Default |
|-----------|---------|
| page | 0 |
| size | 10 |
| sortBy | createdAt |
| sortDirection | desc |

Maximum page size: 100.

Supported sorting fields:

- accountNumber
- accountType
- balance
- status
- createdAt
- updatedAt

## 4. Retrieve Account by Number

GET /api/v1/accounts/number/100000000001

Returns account information for the specified
12-digit account number.

## 5. Retrieve Customer Accounts

GET /api/v1/accounts/customer/{customerId}

Returns a paginated list of accounts belonging
to the specified customer.

## 6. Filter Accounts

GET /api/v1/accounts/filter?status=ACTIVE&accountType=SAVINGS

Both filter parameters are optional.

Pagination and sorting are supported.

## 7. Retrieve Account Balance

GET /api/v1/accounts/{id}/balance

### Response

HTTP 200 OK

```json
{
  "success": true,
  "message": "Account balance retrieved successfully",
  "data": {
    "accountId": "22222222-2222-2222-2222-222222222222",
    "accountNumber": "100000000001",
    "balance": 0.00,
    "currency": "USD",
    "status": "ACTIVE",
    "updatedAt": "2026-12-04T10:00:00Z"
  },
  "timestamp": "2026-12-04T10:00:00Z"
}
```

## 8. Update Account Status

PATCH /api/v1/accounts/{id}/status

### Request

```json
{
  "status": "FROZEN",
  "version": 0
}
```

### Supported Status Transitions

| Current Status | Allowed New Status |
|----------------|--------------------|
| ACTIVE | FROZEN, CLOSED |
| FROZEN | ACTIVE, CLOSED |
| CLOSED | None |

Requests that retain the current status are allowed
when the supplied version is current.

Successful status changes increment the version.

## Error Responses

| HTTP Status | Error Code |
|-------------|------------|
| 400 | VALIDATION_FAILED |
| 400 | INVALID_REQUEST |
| 400 | INVALID_PARAMETER |
| 400 | BUSINESS_RULE_VIOLATION |
| 404 | RESOURCE_NOT_FOUND |
| 405 | HTTP_405 |
| 409 | OPTIMISTIC_LOCK_CONFLICT |
| 409 | DATA_INTEGRITY_VIOLATION |
| 500 | INTERNAL_SERVER_ERROR |

## Automated Testing

The module includes:

- JUnit 5 unit tests
- Mockito service tests
- DTO validation tests
- MockMvc controller tests
- PostgreSQL repository integration tests
- Testcontainers integration tests
- Concurrent account number generation tests
- Optimistic locking validation
- Account lifecycle testing
- Database integrity validation

## Security

This application is a portfolio banking simulation.

Authentication and authorization are planned for
the Security module.

Use synthetic customer information and simulated
account balances only.
