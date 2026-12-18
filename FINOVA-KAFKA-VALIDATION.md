# Kafka and notification completion

Apply from repository root. Run backend `./mvnw clean verify` and frontend `npm run lint`, `npm run test:coverage`, `npm run build`. Restart backend with `FINOVA_KAFKA_ENABLED=true`. Log in as customer, open Notifications, mark an item read, reload panel and check unread count. Verify another customer cannot PATCH that notification (404).

The DLT uses three partitions and replication factor one for local development. Invalid events go directly to DLT; other listener failures retry three times before recovery. Both consumer groups may independently dead-letter the same event. No automatic DLT replay is implemented.

The included integration test checks actual PostgreSQL duplicate protection, not broker delivery. To check broker recovery manually, publish malformed JSON to the transaction topic in the local synthetic environment and inspect the DLT. Do not do this against production. Existing outage verification remains manual.
