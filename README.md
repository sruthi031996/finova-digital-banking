# finova-digital-banking

A full-stack fintech platform designed for secure account management, atomic fund transfers, event-driven transaction processing, and financial analytics using Java, Spring Boot, React, and PostgreSQL.
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-green)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-blue)
![Line Coverage](https://img.shields.io/badge/Line%20Coverage-98.2%25-brightgreen)
![Branch Coverage](https://img.shields.io/badge/Branch%20Coverage-93%25-brightgreen)
![License](https://img.shields.io/badge/License-MIT-blue)

## Implemented Features

### Customer Management

- Customer onboarding and profile management
- RESTful APIs with standardized response contracts
- Request validation using Jakarta Bean Validation
- Case-insensitive email uniqueness
- Customer search, filtering, pagination and sorting
- Customer lifecycle and status management
- Optimistic locking for stale update prevention
- Centralized exception handling
- PostgreSQL persistence with Flyway schema migrations

## Backend Architecture

```mermaid
flowchart TD
    Client[API Client] --> Controller[REST Controller]
    Controller --> Service[Service Layer]
    Service --> Repository[Spring Data JPA]
    Repository --> Database[(PostgreSQL)]
    Service --> Mapper[DTO Mapper]
    Controller --> Exception[Global Exception Handler]
```

## Automated Testing

Finova follows a multi-layered testing strategy.

| Testing Layer       | Technologies                    |
| ------------------- | ------------------------------- |
| Unit Testing        | JUnit 5, Mockito, AssertJ       |
| DTO Validation      | Jakarta Bean Validation         |
| API Testing         | MockMvc, JSONPath, Hamcrest     |
| Repository Testing  | Spring Data JPA, Testcontainers |
| Integration Testing | Spring Boot, PostgreSQL         |
| Code Coverage       | JaCoCo                          |

Run all automated tests:

```bash
cd backend
./mvnw clean test
```

Generate code coverage:

```bash
./mvnw clean verify
```

Coverage report:

backend/target/site/jacoco/index.html

## API Documentation

- [Customer Management API](docs/api/customer-api.md)

## Development Roadmap

- [x] Project initialization
- [x] Spring Boot backend setup
- [x] PostgreSQL and Docker integration
- [x] Flyway database migrations
- [x] Customer Management module
- [x] Customer automated testing
- [ ] Bank Account Management
- [ ] Banking Transactions
- [ ] Authentication and Authorization
- [ ] Audit Logging
- [ ] Redis Caching
- [ ] Kafka Event Processing
- [ ] React Frontend
- [ ] Playwright End-to-End Testing
- [ ] Performance Testing
- [ ] Jenkins CI/CD
- [ ] AWS Deployment
