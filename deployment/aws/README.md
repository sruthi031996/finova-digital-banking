# Finova — proposed AWS deployment

Status: design and configuration templates only. No AWS resources provisioned; no cloud deployment or integration tests performed. Existing Docker Compose, Jenkins and GitHub Actions are unchanged. AWS services incur charges; do not provision merely to validate this package.

## Target architecture

```mermaid
flowchart TD
  U[Browser] --> A[HTTPS Application Load Balancer]
  A -->|Default route| F[ECS Fargate: React / Nginx]
  A -->|/api/*| B[ECS Fargate: Spring Boot]
  B --> R[RDS PostgreSQL]
  B --> C[ElastiCache Redis OSS]
  B --> K[MSK Kafka]
  S[Secrets Manager] -. ECS injection .-> B
  E[ECR] -. images .-> F
  E -. images .-> B
  F --> L[CloudWatch Logs]
  B --> L
```

## Configuration and prerequisites (future deployment only)

1. Choose region, account, domain and VPC spanning two availability zones. Public ALB, private ECS tasks and private data services. Configure HTTPS using ACM and DNS; redirect HTTP to HTTPS. Provide NAT or appropriate VPC endpoints for ECR, S3, Secrets Manager and CloudWatch access. Restrict security groups: ALB to frontend TCP 80/backend TCP 8080; backend to RDS 5432, Redis TLS port 6379 and MSK SCRAM listener 9096 (confirm actual broker port). No public database access.
2. Create RDS PostgreSQL 17 where supported, database finova_db and application user finova_user with appropriate schema privileges. Flyway runs on startup; for production separate migration privileges and coordinate migrations. Download the official RDS CA bundle for the selected region from AWS RDS documentation to deployment/aws/rds-ca.pem before building. Do not disable certificate verification.
3. Choose Redis OSS with transit encryption, authentication and cluster mode disabled (matches current single-endpoint client). Configure password and endpoint. Choose MSK provisioned with TLS and SASL/SCRAM enabled; associate an MSK-compatible Secrets Manager SCRAM secret (AmazonMSK_ prefix and customer-managed KMS key). Provision both finova.transactions.v1 and finova.transactions.v1.dlt with matching partition counts (3 suggested) and replication factor appropriate to broker count; grant application principal required topic/group permissions. Validate consumer retries, DLT and outbox delivery in cloud.
4. Create a separate application secret JSON in Secrets Manager with keys postgresPassword, jwtSecret, redisPassword and kafkaJaas. JWT secret is base64 of 32 random bytes, stable across backend replicas. kafkaJaas contains the full JAAS configuration for SCRAM-SHA-512, including the SCRAM username/password. Never commit actual values. ECS execution role needs ECR pull, CloudWatch log writes, scoped secretsmanager:GetSecretValue and kms:Decrypt where required. Application needs no AWS API permissions for this design. Create log groups with retention. Replace all placeholders in task templates privately; use Fargate Linux platform 1.4.0 or newer for JSON-key secret injection. Confirm resource sizing under load.
5. Build from repository root, only after CA bundle is available: `docker build --platform linux/amd64 -f deployment/aws/backend.Dockerfile -t finova-backend:local .` and `docker build --platform linux/amd64 -f deployment/aws/frontend.Dockerfile -t finova-frontend:local .`. Use a root Docker ignore file excluding secrets, Git metadata, dependencies and reports before these builds. Existing CI remains the test gate; future authorized release pipeline pushes immutable commit-tagged images to ECR and registers task revisions. Do not use long-lived AWS keys; prefer GitHub OIDC or an appropriately scoped Jenkins role.
6. Create ECS services with private networking and ALB IP target groups. Default ALB rule targets frontend, `/api/*` targets backend without rewriting paths. Health checks: frontend `/healthz`, backend `/actuator/health` (not exposed through public ALB routing). Configure desired counts, deployment rollback/circuit breaker and autoscaling after validation. Verify forwarded HTTPS handling and public origin. Keep JWT signing secret consistent across tasks and plan rotation.
7. Acceptance: verify health, login, staff account creation, deposit/withdrawal/transfer, ledger consistency, notification delivery, cache invalidation, authorization and idempotency. Run Playwright against a dedicated test deployment with synthetic data; adapt database assertions to private network access. Verify logs, backup/restore, rollback and TLS. Existing local and CI tests do not establish cloud readiness.

## Cost and limitations

ALB, ECS, RDS, ElastiCache, MSK, NAT, logs and storage may all incur charges even with low traffic. Estimate costs before provisioning; configure budget alerts (not hard spending caps). This package is not infrastructure-as-code and does not automatically provision services. Templates require real resource identifiers and cloud verification. No AWS deployment claim should appear on the resume; use 'designed AWS deployment architecture' instead.
