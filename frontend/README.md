# Finova Digital Banking — Frontend

A responsive digital banking application built with React and TypeScript, integrated with the Finova Spring Boot REST API.

## Technology Stack

- React 19 and TypeScript
- Vite
- Tailwind CSS and shadcn/ui
- TanStack Query
- React Router
- Axios
- React Hook Form and Zod
- Vitest and React Testing Library

## Features

- Customer registration and authentication
- JWT authentication and automatic token refresh
- Role-based customer and banker interfaces
- Account dashboard and balance visualization
- Deposits, withdrawals and internal transfers
- Idempotent transaction retries
- Transaction history and filtering
- Account statements with CSV export and printing
- Banker customer and account management
- Profile management and password changes

## Getting Started

Ensure the Finova backend is running on port 8080.

```bash
npm ci
npm run dev
```

Open http://localhost:5173.

## Automated Testing

```bash
npm run test
npm run test:coverage
npm run lint
npm run build
```

### Testing Baseline

| Metric             |     Result |
| ------------------ | ---------: |
| Automated tests    | 48 passing |
| Line coverage      |     86.39% |
| Branch coverage    |     76.39% |
| Statement coverage |     74.54% |
| Function coverage  |     64.53% |

The test suite covers authentication, authorization, API request construction, transaction validation, idempotency, account management and customer banking workflows.

## Engineering Highlights

- Route-based code splitting and lazy loading
- Server-state management with TanStack Query
- Schema-based form validation
- Reusable UI components
- Automated coverage quality gates
- Continuous integration with GitHub Actions

## Disclaimer

Finova is an educational banking simulation using fictional customer data and simulated funds.
