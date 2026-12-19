# Local demonstration

Use synthetic accounts only. Start the Docker stack as described in the root README. Register a synthetic staff candidate through the UI, using a unique email and a strong password. In a local development database only, promote that user to BANKER (replace the example email with the registered email):

```bash
docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U finova_user -d finova_db <<'SQL'
BEGIN;
INSERT INTO user_roles(user_id,role_id)
SELECT u.id,r.id FROM users u CROSS JOIN roles r
WHERE u.email='demo-banker@example.test' AND r.name='BANKER'
ON CONFLICT DO NOTHING;
DELETE FROM user_roles WHERE user_id=(SELECT id FROM users WHERE email='demo-banker@example.test')
AND role_id=(SELECT id FROM roles WHERE name='CUSTOMER');
COMMIT;
SQL
```

Sign out and sign back in. Register another synthetic customer, then use the banker interface to find that customer and open checking and savings accounts. Sign in as the customer, deposit $100, transfer $25 to savings, withdraw $10 from checking and verify checking $65 and savings $25. Generate statements and inspect notifications. This is a suggested demo sequence, not a newly executed test.

Do not expose credentials, JWTs, personal data or real banking information in screenshots or recordings.
