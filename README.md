# Finova — Digital Banking Platform

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-green)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-blue)
![Docker](https://img.shields.io/badge/Docker-Enabled-blue)
![Tests](https://img.shields.io/badge/Tests-637%20Passed-brightgreen)
![Line Coverage](https://img.shields.io/badge/Line%20Coverage-98.93%25-brightgreen)
![Branch Coverage](https://img.shields.io/badge/Branch%20Coverage-95.10%25-brightgreen)
![License](https://img.shields.io/badge/License-MIT-blue)
![Status](https://img.shields.io/badge/Status-Active%20Development-yellow)

## Overview

Finova is a full-stack digital banking platform designed to demonstrate modern software engineering practices, financial transaction processing, scalable backend architecture, and comprehensive test automation.

The platform aims to simulate real-world banking operations, including customer onboarding, account management, atomic fund transfers, transaction processing, audit logging, and financial analytics.

Finova follows a modular monolith architecture with clear separation of concerns, transactional consistency, database integrity, and a multi-layered automated testing strategy.

**Current Milestone:** Customer Management module completed.

**Project Status:** Active development.

---

## Implemented Features

### Customer Management

- Customer onboarding and profile management
- Seven RESTful API endpoints with standardized response contracts
- Request validation using Jakarta Bean Validation
- Customer age and business rule validation
- Case-insensitive email uniqueness
- Customer data normalization
- Customer search, filtering, pagination, and sorting
- Customer lifecycle and status management
- Optimistic locking for stale update prevention
- Centralized exception handling
- PostgreSQL persistence with Flyway schema migrations
- Comprehensive unit, API, repository, and integration testing

### Backend Infrastructure

- Spring Boot application with layered architecture
- PostgreSQL database integration
- Docker-based local development environment
- HikariCP database connection pooling
- Flyway database migration management
- Spring Boot Actuator health monitoring
- Environment-based configuration
- Standardized API success and error responses
- JaCoCo code coverage reporting

### Planned Features

- Checking and savings account management
- Deposits and withdrawals
- Atomic fund transfers
- Transaction history and statements
- Idempotent transaction processing
- JWT-based authentication
- Role-based access control
- Audit logging
- Redis caching
- Kafka-based event processing
- Financial analytics dashboard
- Responsive React frontend
- Playwright end-to-end automation
- Performance and load testing
- Automated CI/CD pipelines
- AWS cloud deployment

### Account Management

- Checking and savings account creation
- Automatic 12-digit account number generation
- Customer-to-account relationships
- Account retrieval and balance inquiries
- Pagination, sorting and filtering
- Account freezing, reactivation and closure
- Optimistic locking for status updates
- Database-level financial integrity constraints
- Concurrent account number generation testing
- Comprehensive unit and integration testing

### Transaction Management

- Deposit and withdrawal operations
- Atomic fund transfers between accounts
- Unique transaction reference generation
- Transaction ledger with before and after balances
- Idempotent financial API requests
- PostgreSQL pessimistic locking
- Concurrent transaction processing
- Insufficient funds and overdraft prevention
- Transaction history with pagination, sorting and filtering
- Historical financial statements
- Opening and closing balance reconciliation
- Database commit failure and atomic rollback testing
- Comprehensive unit, controller and integration testing

### Automated Testing and Quality

#### Backend Testing

- JUnit 5
- Mockito
- Spring MockMvc
- PostgreSQL Testcontainers
- Jakarta Bean Validation
- AssertJ
- JaCoCo code coverage
- Multithreaded concurrency testing
- Database fault injection and rollback validation

#### Frontend Testing

- Vitest
- React Testing Library
- User interaction and component testing
- API request and response validation
- Role-based authorization testing
- Transaction idempotency and retry validation
- Form validation and error handling
- V8 code coverage

#### Test Coverage

| Testing Layer | Passing Tests | Line Coverage |
| ------------- | ------------: | ------------: |
| Backend       |           874 |        95.96% |
| Frontend      |            48 |        86.39% |
| **Total**     |       **922** |               |

#### Continuous Integration

GitHub Actions executes independent backend and frontend validation pipelines:

- Backend unit and integration testing against PostgreSQL
- Frontend component and workflow testing
- JaCoCo and Vitest coverage reporting
- ESLint static analysis
- Automated coverage quality gates
- Production build verification
- Automated test report and build artifact publishing

### Backend Code Coverage

| Metric               | Coverage |
| -------------------- | -------- |
| Line Coverage        | 98.93%   |
| Branch Coverage      | 95.10%   |
| Instruction Coverage | 98.77%   |
| Method Coverage      | 98.31%   |
| Class Coverage       | 100%     |

### API Documentation

- [Customer Management API](docs/api/customer-api.md)
- [Account Management API](docs/api/account-api.md)
- [Transaction Management API](docs/api/transaction-api.md)

---

## Technology Stack

| Layer                | Technologies                | Status      |
| -------------------- | --------------------------- | ----------- |
| Programming Language | Java 21                     | Implemented |
| Backend              | Spring Boot 4.2             | Implemented |
| REST API             | Spring MVC                  | Implemented |
| ORM                  | Hibernate, Spring Data JPA  | Implemented |
| Database             | PostgreSQL 17               | Implemented |
| Database Migration   | Flyway                      | Implemented |
| Validation           | Jakarta Bean Validation     | Implemented |
| Build Tool           | Maven                       | Implemented |
| Containerization     | Docker, Docker Compose      | Implemented |
| Unit Testing         | JUnit 5, Mockito, AssertJ   | Implemented |
| API Testing          | MockMvc, JSONPath, Hamcrest | Implemented |
| Integration Testing  | Testcontainers              | Implemented |
| Code Coverage        | JaCoCo                      | Implemented |
| Monitoring           | Spring Boot Actuator        | Implemented |
| Frontend             | React, TypeScript           | Planned     |
| Security             | Spring Security, JWT        | Planned     |
| Caching              | Redis                       | Planned     |
| Messaging            | Apache Kafka                | Planned     |
| UI Automation        | Playwright, TypeScript      | Planned     |
| Performance Testing  | k6                          | Planned     |
| CI/CD                | Jenkins                     | Planned     |
| Cloud Infrastructure | AWS                         | Planned     |

---

## Backend Architecture

Finova follows a layered, modular architecture to promote maintainability, testability, and separation of concerns.

```mermaid
flowchart TD
    Client["API Client / Postman"] --> Controller["REST Controller"]
    Controller --> Validation["Request Validation"]
    Validation --> Service["Service Layer"]
    Service --> Mapper["DTO Mapper"]
    Service --> Repository["Spring Data JPA"]
    Repository --> Database[("PostgreSQL")]
    Controller -.-> Exception["Global Exception Handler"]
    Service -.-> Exception
    Flyway["Flyway Migrations"] --> Database
    Actuator["Spring Boot Actuator"] --> Health["Health Monitoring"]
```

### Architectural Principles

- Separation of concerns
- Dependency injection
- Interface-based service design
- Domain-based package organization
- DTO-based API contracts
- Centralized exception handling
- Transactional consistency
- Database-level integrity constraints
- Optimistic concurrency control
- Testable and maintainable components

---

## Project Structure

```text
finova-digital-banking/
│
├── backend/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/finova/banking/
│   │   │   │   ├── common/
│   │   │   │   │   ├── exception/
│   │   │   │   │   └── response/
│   │   │   │   ├── customer/
│   │   │   │   │   ├── controller/
│   │   │   │   │   ├── dto/
│   │   │   │   │   ├── entity/
│   │   │   │   │   ├── mapper/
│   │   │   │   │   ├── repository/
│   │   │   │   │   └── service/
│   │   │   │   └── system/
│   │   │   │       └── controller/
│   │   │   └── resources/
│   │   │       ├── db/migration/
│   │   │       └── application.properties
│   │   └── test/
│   │       └── java/com/finova/banking/
│   ├── pom.xml
│   └── mvnw
│
├── frontend/              # React frontend (planned)
├── automation/            # Playwright automation (planned)
├── infrastructure/        # Deployment infrastructure
├── docs/
│   └── api/
│       └── customer-api.md
│
├── docker-compose.yml
├── .env.example
├── .gitignore
├── LICENSE
└── README.md
```

---

## Database Design

The current database schema includes the Customer Management domain.

```mermaid
erDiagram
    CUSTOMERS {
        UUID id PK
        VARCHAR first_name
        VARCHAR last_name
        VARCHAR email
        VARCHAR phone_number
        DATE date_of_birth
        VARCHAR status
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        BIGINT version
    }
```

### Database Integrity

- UUID-based primary keys
- Case-insensitive unique email index
- Database-level check constraints
- Customer status validation
- Creation and modification timestamps
- Optimistic locking through version management
- Version-controlled schema migrations using Flyway

---

## API Endpoints

### System APIs

| Method | Endpoint                | Description              |
| ------ | ----------------------- | ------------------------ |
| GET    | `/actuator/health`      | Application health check |
| GET    | `/api/v1/system/status` | System status            |

### Customer Management APIs

| Method | Endpoint                        | Description             |
| ------ | ------------------------------- | ----------------------- |
| POST   | `/api/v1/customers`             | Create customer         |
| GET    | `/api/v1/customers/{id}`        | Retrieve customer       |
| GET    | `/api/v1/customers`             | List customers          |
| GET    | `/api/v1/customers/search`      | Search by last name     |
| GET    | `/api/v1/customers/filter`      | Filter by status        |
| PUT    | `/api/v1/customers/{id}`        | Update customer profile |
| PATCH  | `/api/v1/customers/{id}/status` | Update customer status  |

Detailed documentation:

- [Customer Management API Documentation](docs/api/customer-api.md)

- [Account Management API](docs/api/account-api.md)

---

## Customer Lifecycle

```mermaid
stateDiagram-v2
    [*] --> ACTIVE: Create Customer
    ACTIVE --> SUSPENDED: Suspend
    ACTIVE --> INACTIVE: Deactivate
    SUSPENDED --> ACTIVE: Reactivate
    SUSPENDED --> INACTIVE: Deactivate
    INACTIVE --> ACTIVE: Reactivate
```

### Business Rules

- Customers must be at least 18 years old.
- Customer email addresses must be unique, ignoring case.
- Email addresses are normalized to lowercase.
- Newly created customers have ACTIVE status.
- Customer status transitions follow predefined business rules.
- Profile and status updates require the current resource version.
- Stale updates return HTTP 409 Conflict.
- Customers are deactivated rather than permanently deleted.

---

## Getting Started

### Prerequisites

Ensure the following tools are installed:

- Java 21
- Docker Desktop or a compatible Docker environment
- Docker Compose
- Git

Maven is provided through the Maven Wrapper.

### 1. Clone the Repository

```bash
git clone https://github.com/sruthi031996/finova-digital-banking.git

cd finova-digital-banking
```

### 2. Configure Environment Variables

Create a local environment configuration file:

```bash
cp .env.example .env
```

Update the PostgreSQL password in the `.env` file:

```properties
POSTGRES_PASSWORD=your_local_password
```

The `.env` file is excluded from version control.

Never commit passwords, credentials, or other sensitive information.

### 3. Start PostgreSQL

```bash
docker compose up -d
```

Verify the database container:

```bash
docker compose ps
```

Wait until the PostgreSQL container reports a healthy status.

### 4. Start the Backend

```bash
cd backend

./mvnw spring-boot:run
```

Flyway automatically applies the required database migrations during application startup.

The backend is available at:

```text
http://localhost:8080
```

### 5. Verify Application Health

Open a separate terminal and execute:

```bash
curl http://localhost:8080/actuator/health
```

Expected health status:

```json
{
  "status": "UP"
}
```

### 6. Verify System Status

```bash
curl http://localhost:8080/api/v1/system/status
```

### 7. Stop the Application

Stop Spring Boot using `Ctrl + C`.

From the project root, stop the infrastructure:

```bash
docker compose down
```

---

## Example API Usage

### Create a Customer

```bash
curl -i -X POST http://localhost:8080/api/v1/customers \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "Alex",
    "lastName": "Morgan",
    "email": "alex@example.com",
    "phoneNumber": "+15550101234",
    "dateOfBirth": "1995-05-15"
  }'
```

Expected HTTP status:

```text
201 Created
```

The response includes the generated customer ID, customer details, status, timestamps, and resource version.

### List Customers

```bash
curl "http://localhost:8080/api/v1/customers?page=0&size=10"
```

### Search Customers

```bash
curl "http://localhost:8080/api/v1/customers/search?lastName=morgan"
```

### Filter Customers

```bash
curl "http://localhost:8080/api/v1/customers/filter?status=ACTIVE"
```

---

## Automated Testing

Finova follows a comprehensive, multi-layered testing strategy designed to validate individual components, API contracts, business rules, and complete backend workflows.

### Testing Architecture

```mermaid
flowchart TD
    Integration["Full Backend Integration Tests"]
    API["REST API Controller Tests"]
    Repository["Repository Integration Tests"]
    Unit["Service, Mapper and DTO Unit Tests"]

    Integration --> API
    API --> Repository
    Repository --> Unit
```

### Testing Technologies

| Testing Layer               | Technologies                     |
| --------------------------- | -------------------------------- |
| Unit Testing                | JUnit 5, Mockito, AssertJ        |
| DTO Validation              | Jakarta Bean Validation          |
| Controller Testing          | MockMvc, Mockito                 |
| API Contract Validation     | JSONPath, Hamcrest               |
| Repository Testing          | Spring Data JPA, Testcontainers  |
| Backend Integration Testing | Spring Boot, PostgreSQL, MockMvc |
| Database Validation         | PostgreSQL, Spring Data JPA      |
| Code Coverage               | JaCoCo                           |
| Browser E2E Testing         | Playwright (planned)             |
| Performance Testing         | k6 (planned)                     |

### Test Coverage Areas

- Positive and negative API scenarios
- Request and response validation
- HTTP status codes and response headers
- Boundary value analysis
- Customer business rule validation
- Duplicate resource prevention
- Database constraint validation
- Case-insensitive data handling
- Pagination and sorting
- Customer lifecycle transitions
- Optimistic locking and stale update prevention
- Database persistence verification
- Exception handling
- Regression testing
- Multi-step API workflows

### Run All Automated Tests

Ensure Docker is running before executing the test suite.

```bash
cd backend

./mvnw clean test
```

### Run Individual Test Classes

```bash
./mvnw test -Dtest=CustomerServiceImplTest
```

```bash
./mvnw test -Dtest=CustomerControllerTest
```

```bash
./mvnw test -Dtest=CustomerRepositoryTest
```

```bash
./mvnw test -Dtest=CustomerIntegrationTest
```

### Test Environment Isolation

Repository and backend integration tests use PostgreSQL Testcontainers to provision isolated database instances.

This approach provides:

- Real PostgreSQL database behavior
- Independent test environments
- Repeatable test execution
- Flyway migration verification
- Reduced dependency on shared test infrastructure

---

## Code Coverage

Code coverage is measured using JaCoCo.

### Customer Management Milestone

| Metric                                        | Coverage |
| --------------------------------------------- | -------- |
| Overall Instruction Coverage                  | 98%      |
| Overall Line Coverage                         | 98.2%    |
| Overall Branch Coverage                       | 93%      |
| Overall Method Coverage                       | 97%      |
| Customer Service Line Coverage                | 100%     |
| Customer Service Branch Coverage              | 90%      |
| Customer Controller Line Coverage             | 100%     |
| Customer Controller Branch Coverage           | 100%     |
| Customer Mapper Instruction Coverage          | 100%     |
| Global Exception Handler Instruction Coverage | 100%     |

These metrics represent the Customer Management milestone and will be updated as additional modules are implemented.

### Generate Coverage Report

From the backend directory:

```bash
./mvnw clean verify
```

The HTML report is generated at:

```text
backend/target/site/jacoco/index.html
```

Open the report on macOS:

```bash
open target/site/jacoco/index.html
```

### Coverage Quality Targets

| Metric                         | Target        |
| ------------------------------ | ------------- |
| Overall Line Coverage          | 85% or higher |
| Overall Branch Coverage        | 80% or higher |
| Business Service Line Coverage | 90% or higher |
| Controller Line Coverage       | 90% or higher |

Automated coverage quality gates will be introduced during CI/CD implementation.

---

## Error Handling

Finova uses centralized exception handling to provide consistent and structured API error responses.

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

Example error response:

```json
{
  "success": false,
  "status": 409,
  "errorCode": "DUPLICATE_RESOURCE",
  "message": "Customer email already exists",
  "path": "/api/v1/customers",
  "timestamp": "2026-12-03T12:00:00Z",
  "errors": {}
}
```

---

## Engineering Highlights

### Transaction Management

Spring transaction management ensures that customer operations maintain consistent database state.

### Optimistic Locking

JPA version management prevents outdated customer updates from overwriting newer changes.

### Database Migration Management

Flyway provides version-controlled and repeatable database schema migrations.

### API Design

REST APIs follow standardized response contracts, API versioning, HTTP status conventions, and request validation.

### Test Automation

Automated tests cover multiple application layers, including isolated unit tests, controller tests, database integration tests, and complete backend workflows.

### Infrastructure

Docker Compose provides a reproducible local PostgreSQL environment, while Testcontainers provisions isolated databases for automated testing.

---

## Authentication & Security

- JWT-based stateless authentication with HS256 signing.
- BCrypt password hashing.
- Role-based access control (CUSTOMER, BANKER, ADMIN).
- Resource-level authorization and customer data isolation.
- Refresh token rotation, reuse detection and session revocation.
- Password change with refresh token invalidation.
- User-scoped transaction idempotency.
- Database-level locking for financial transactions and authentication operations.
- Centralized authentication and authorization error handling.

## Automated Testing & Quality

| Metric                | Result |
| --------------------- | -----: |
| Total automated tests |    874 |
| Passed                |    874 |
| Failed                |      0 |
| Instruction coverage  | 95.68% |
| Line coverage         | 95.96% |
| Branch coverage       | 79.56% |
| Method coverage       | 95.21% |
| Class coverage        | 98.81% |

### Testing Strategy

- Unit testing using JUnit 5 and Mockito.
- REST API testing using Spring MockMvc.
- Database integration testing using PostgreSQL Testcontainers.
- End-to-end JWT authentication and authorization testing.
- Transaction concurrency and atomicity testing.
- Idempotency and duplicate transaction prevention testing.
- Code coverage reporting using JaCoCo.

### Run Backend Tests

```bash
cd backend
./mvnw clean verify
```

### Redis Caching and Resilience

- Integrated Redis 8 with Spring Boot Cache for customer profile caching.
- Implemented cache-aside caching with JSON serialization and a 60-second TTL.
- Implemented transaction-aware cache invalidation following successful database updates.
- Designed graceful degradation to PostgreSQL during Redis outages.
- Implemented failure-tolerant cache operations to protect database transaction outcomes.
- Automated cache hit, miss, expiration, invalidation, rollback, outage recovery and authorization testing using JUnit and Testcontainers.
- Maintained PostgreSQL as the authoritative data source for financial transactions and authorization decisions.

Coverage report: `backend/target/site/jacoco/index.html`

### Known Limitations

Finova is an educational banking simulation using synthetic data and simulated funds. It is not intended for real financial transactions. Additional authorization branch coverage and concurrent authentication testing are planned improvements.

## Development Roadmap

### Phase 1 — Project Foundation

- [x] GitHub repository initialization
- [x] Development environment configuration
- [x] Spring Boot backend setup
- [x] PostgreSQL integration
- [x] Docker Compose configuration
- [x] Flyway database migrations
- [x] Standardized API responses
- [x] Global exception handling
- [x] Application health monitoring

### Phase 2 — Core Banking Backend

- [x] Customer Management
- [x] Customer lifecycle management
- [x] Customer automated testing
- [x] Bank Account Management
- [x] Account number generation
- [ ] Deposits and withdrawals
- [ ] Atomic fund transfers
- [ ] Transaction history
- [ ] Transaction idempotency
- [ ] Financial statements

### Phase 3 — Security and Event Processing

- [ ] Spring Security integration
- [ ] JWT authentication
- [ ] Role-based authorization
- [ ] Audit logging
- [ ] Redis caching
- [ ] Kafka event processing
- [ ] Transaction notifications

### Phase 4 — Frontend Development

- [ ] React and TypeScript setup
- [ ] Customer management dashboard
- [ ] Account management dashboard
- [ ] Fund transfer interface
- [ ] Transaction history interface
- [ ] Financial analytics dashboard
- [ ] Responsive user interface

### Phase 5 — Quality Engineering

- [x] Unit testing framework
- [x] API controller testing
- [x] Repository integration testing
- [x] Full backend integration testing
- [x] JaCoCo coverage reporting
- [ ] API contract testing
- [ ] Playwright automation framework
- [ ] Browser end-to-end testing
- [ ] Cross-browser testing
- [ ] Performance and load testing
- [ ] Security testing

### Phase 6 — DevOps and Cloud

- [ ] Application Dockerization
- [ ] Jenkins CI/CD pipeline
- [ ] Automated regression execution
- [ ] Code coverage quality gates
- [ ] Static code analysis
- [ ] AWS deployment
- [ ] Application monitoring
- [ ] Centralized logging

---

## Disclaimer

Finova is an educational and portfolio project that simulates digital banking operations.

It does not process real financial transactions, connect to real banking systems, or store real customer information.

Authentication and authorization are currently under development. The application is intended for local development using synthetic data only.

---

## License

This project is licensed under the MIT License.

See the [LICENSE](LICENSE) file for details.
