# Local deployment and cloud preparation

Use the existing root .env (POSTGRES_PASSWORD and JWT_SECRET). Stop host Spring Boot and Vite first. Run from repository root:

```sh
docker compose -f docker-compose.yml -f docker-compose.deploy.yml up -d --build
bash deployment/wait.sh
```

Open http://localhost:5173. Existing database volumes are retained. Never use `down -v` locally unless intentionally deleting data. To return to host development, stop the frontend and backend services using the same two compose files. The CI seed script is for fresh disposable CI databases only.

GitHub Actions integration runs all browsers, Pact and AI structural validation on an isolated stack. The existing CI workflow remains unchanged. CI reports can contain synthetic test data; never use production credentials.

Jenkinsfile requires a trusted agent with Java 21, Node 24, Docker, Maven wrapper support and JWT_SECRET/POSTGRES_PASSWORD supplied securely via Jenkins credentials/environment. It builds and tests images, but does not automatically deploy or publish them. Configure a local Jenkins pipeline from SCM and run on a dedicated agent; do not grant untrusted pull requests Docker access. No Jenkins server is provisioned by this package.

AWS target (not deployed): ECR images, ECS/Fargate backend and frontend, RDS PostgreSQL, ElastiCache Redis, MSK Kafka, Secrets Manager, CloudWatch and an HTTPS load balancer. Replace nginx upstream with private service discovery, configure TLS, restricted security groups, backups and IAM least privilege. This local single-broker configuration is not production-ready. AWS resources can incur charges; no provisioning commands or infrastructure are included. Estimate costs and approve budget before deployment.
