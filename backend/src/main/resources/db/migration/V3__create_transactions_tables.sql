-- ==========================================
-- Transaction Reference Number Sequence
-- ==========================================

CREATE SEQUENCE transaction_reference_seq
    START WITH 100000000001
    INCREMENT BY 1
    MINVALUE 100000000001
    MAXVALUE 999999999999
    NO CYCLE;


-- ==========================================
-- Transactions Table
-- ==========================================

CREATE TABLE transactions (

    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    reference_number VARCHAR(15) NOT NULL
        DEFAULT (
            'TXN' || nextval(
                'transaction_reference_seq'
            )::text
        ),

    transaction_type VARCHAR(20) NOT NULL,

    source_account_id UUID,

    destination_account_id UUID,

    amount NUMERIC(19, 2) NOT NULL,

    currency VARCHAR(3) NOT NULL DEFAULT 'USD',

    status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED',

    description VARCHAR(255),

    idempotency_key UUID NOT NULL,

    request_hash VARCHAR(64) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_transactions_source_account
        FOREIGN KEY (source_account_id)
        REFERENCES accounts(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_transactions_destination_account
        FOREIGN KEY (destination_account_id)
        REFERENCES accounts(id)
        ON DELETE RESTRICT,

    CONSTRAINT uk_transactions_reference_number
        UNIQUE (reference_number),

    CONSTRAINT uk_transactions_idempotency_key
        UNIQUE (idempotency_key),

    CONSTRAINT chk_transactions_reference_number
        CHECK (
            reference_number ~ '^TXN[0-9]{12}$'
        ),

    CONSTRAINT chk_transactions_type
        CHECK (
            transaction_type IN (
                'DEPOSIT',
                'WITHDRAWAL',
                'TRANSFER'
            )
        ),

    CONSTRAINT chk_transactions_amount
        CHECK (amount > 0),

    CONSTRAINT chk_transactions_currency
        CHECK (currency = 'USD'),

    CONSTRAINT chk_transactions_status
        CHECK (status = 'COMPLETED'),

    CONSTRAINT chk_transactions_request_hash
        CHECK (
            request_hash ~ '^[a-f0-9]{64}$'
        ),

    CONSTRAINT chk_transactions_account_relationship
        CHECK (

            (
                transaction_type = 'DEPOSIT'
                AND source_account_id IS NULL
                AND destination_account_id IS NOT NULL
            )

            OR

            (
                transaction_type = 'WITHDRAWAL'
                AND source_account_id IS NOT NULL
                AND destination_account_id IS NULL
            )

            OR

            (
                transaction_type = 'TRANSFER'
                AND source_account_id IS NOT NULL
                AND destination_account_id IS NOT NULL
                AND source_account_id <>
                    destination_account_id
            )
        )
);


ALTER SEQUENCE transaction_reference_seq
    OWNED BY transactions.reference_number;


-- ==========================================
-- Transaction Entries Table
-- ==========================================

CREATE TABLE transaction_entries (

    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    transaction_id UUID NOT NULL,

    account_id UUID NOT NULL,

    entry_type VARCHAR(10) NOT NULL,

    amount NUMERIC(19, 2) NOT NULL,

    balance_before NUMERIC(19, 2) NOT NULL,

    balance_after NUMERIC(19, 2) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_entries_transaction
        FOREIGN KEY (transaction_id)
        REFERENCES transactions(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_entries_account
        FOREIGN KEY (account_id)
        REFERENCES accounts(id)
        ON DELETE RESTRICT,

    CONSTRAINT uk_entries_transaction_account
        UNIQUE (transaction_id, account_id),

    CONSTRAINT chk_entries_type
        CHECK (
            entry_type IN ('DEBIT', 'CREDIT')
        ),

    CONSTRAINT chk_entries_amount
        CHECK (amount > 0),

    CONSTRAINT chk_entries_balance_before
        CHECK (balance_before >= 0),

    CONSTRAINT chk_entries_balance_after
        CHECK (balance_after >= 0),

    CONSTRAINT chk_entries_balance_calculation
        CHECK (

            (
                entry_type = 'CREDIT'
                AND balance_after =
                    balance_before + amount
            )

            OR

            (
                entry_type = 'DEBIT'
                AND balance_after =
                    balance_before - amount
            )
        )
);


-- ==========================================
-- Transaction Indexes
-- ==========================================

CREATE INDEX idx_transactions_source_account
    ON transactions (source_account_id);

CREATE INDEX idx_transactions_destination_account
    ON transactions (destination_account_id);

CREATE INDEX idx_transactions_type_created_at
    ON transactions (
        transaction_type,
        created_at DESC
    );

CREATE INDEX idx_transactions_created_at
    ON transactions (created_at DESC);


-- ==========================================
-- Transaction Entry Indexes
-- ==========================================

CREATE INDEX idx_entries_account_created_at
    ON transaction_entries (
        account_id,
        created_at DESC,
        id DESC
    );