# Customer Management API

## Overview

The Customer Management module provides REST APIs for
creating, retrieving, updating, searching, filtering,
and managing the lifecycle of banking customers.

## Base URL

http://localhost:8080/api/v1/customers

## API Endpoints

| Method | Endpoint     | Description             |
| ------ | ------------ | ----------------------- |
| POST   | /            | Create customer         |
| GET    | /{id}        | Retrieve customer       |
| GET    | /            | List customers          |
| GET    | /search      | Search by last name     |
| GET    | /filter      | Filter by status        |
| PUT    | /{id}        | Update customer profile |
| PATCH  | /{id}/status | Update customer status  |

## Create Customer Request

```json
{
  "firstName": "Alex",
  "lastName": "Morgan",
  "email": "alex@example.com",
  "phoneNumber": "+15550101234",
  "dateOfBirth": "1995-05-15"
}
```

Successful creation returns HTTP 201 with a Location header.

## Business Rules

- Customers must be at least 18 years old.
- Email addresses must be unique, ignoring case.
- Email addresses are normalized to lowercase.
- Leading and trailing whitespace is removed from names.
- New customers have ACTIVE status.
- Phone numbers must follow the supported international format.
- Customer updates require the current resource version.
- Customers are deactivated rather than permanently deleted.

## Customer Status Transitions

| Current Status | Allowed New Status  |
| -------------- | ------------------- |
| ACTIVE         | SUSPENDED, INACTIVE |
| SUSPENDED      | ACTIVE, INACTIVE    |
| INACTIVE       | ACTIVE              |

Requests that retain the existing status are treated
as no-op operations.

## Pagination

Supported query parameters:

| Parameter     | Default   |
| ------------- | --------- |
| page          | 0         |
| size          | 10        |
| sortBy        | createdAt |
| sortDirection | desc      |

The search endpoint defaults to lastName ascending.

Maximum page size: 100.

Supported sort fields:

- firstName
- lastName
- email
- status
- createdAt
- updatedAt

## Error Handling

| HTTP Status | Error Code               |
| ----------- | ------------------------ |
| 400         | VALIDATION_FAILED        |
| 400         | INVALID_REQUEST          |
| 400         | INVALID_PARAMETER        |
| 400         | BUSINESS_RULE_VIOLATION  |
| 404         | RESOURCE_NOT_FOUND       |
| 409         | DUPLICATE_RESOURCE       |
| 409         | OPTIMISTIC_LOCK_CONFLICT |
| 409         | DATA_INTEGRITY_VIOLATION |
| 500         | INTERNAL_SERVER_ERROR    |

## Optimistic Locking

The customer entity uses JPA optimistic locking through
the @Version annotation.

Clients must provide the current version when updating
a customer profile or status.

Outdated versions return HTTP 409 Conflict.

## Testing Strategy

The Customer module includes:

- DTO validation tests
- Mapper unit tests
- Mockito service tests
- MockMvc controller tests
- PostgreSQL repository integration tests
- Full backend integration tests using Testcontainers
- Customer lifecycle and state transition tests
- Database persistence verification
- Optimistic locking regression tests

## Security

Authentication and authorization are planned for a
subsequent development milestone.

The current APIs are intended for local development
using synthetic customer data only.
