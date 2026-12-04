-- Sequence for generating unique 12-digit account numbers
CREATE SEQUENCE account_number_seq
    START WITH 100000000001
    INCREMENT BY 1
    MINVALUE 100000000001
    MAXVALUE 999999999999
    NO CYCLE;

-- Bank accounts table
CREATE TABLE accounts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    customer_id UUID NOT NULL,

    account_number VARCHAR(12) NOT NULL
        DEFAULT nextval('account_number_seq')::text,

    account_type VARCHAR(20) NOT NULL,

    balance NUMERIC(19, 2) NOT NULL DEFAULT 0.00,

    currency VARCHAR(3) NOT NULL DEFAULT 'USD',

    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT fk_accounts_customer
        FOREIGN KEY (customer_id)
        REFERENCES customers(id)
        ON DELETE RESTRICT,

    CONSTRAINT uk_accounts_account_number
        UNIQUE (account_number),

    CONSTRAINT chk_accounts_account_number
        CHECK (account_number ~ '^[0-9]{12}$'),

    CONSTRAINT chk_accounts_account_type
        CHECK (account_type IN ('CHECKING', 'SAVINGS')),

    CONSTRAINT chk_accounts_balance
        CHECK (balance >= 0),

    CONSTRAINT chk_accounts_currency
        CHECK (currency = 'USD'),

    CONSTRAINT chk_accounts_status
        CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),

    CONSTRAINT chk_accounts_closed_balance
        CHECK (status <> 'CLOSED' OR balance = 0),

    CONSTRAINT chk_accounts_version
        CHECK (version >= 0)
);

-- Associate the sequence with the account number column
ALTER SEQUENCE account_number_seq
    OWNED BY accounts.account_number;

-- Indexes for efficient account retrieval
CREATE INDEX idx_accounts_customer_id
    ON accounts (customer_id);

CREATE INDEX idx_accounts_status
    ON accounts (status);

CREATE INDEX idx_accounts_account_type
    ON accounts (account_type);