-- Associate authenticated transactions with the initiating user.

ALTER TABLE transactions
ADD COLUMN initiated_by_user_id UUID;

-- Preserve the initiating user's identity.

ALTER TABLE transactions
ADD CONSTRAINT fk_transactions_initiated_by_user
FOREIGN KEY (initiated_by_user_id)
REFERENCES users(id)
ON DELETE RESTRICT;

-- Remove globally unique idempotency constraint.

ALTER TABLE transactions
DROP CONSTRAINT uk_transactions_idempotency_key;

-- Enforce idempotency uniqueness per authenticated user.

CREATE UNIQUE INDEX uq_transactions_user_idempotency
ON transactions (
    initiated_by_user_id,
    idempotency_key
)
WHERE initiated_by_user_id IS NOT NULL;

-- Preserve uniqueness for historical transactions created
-- before authentication was introduced.

CREATE UNIQUE INDEX uq_transactions_legacy_idempotency
ON transactions (idempotency_key)
WHERE initiated_by_user_id IS NULL;

-- Support queries by initiating user.

CREATE INDEX idx_transactions_initiated_by_user
ON transactions (initiated_by_user_id);