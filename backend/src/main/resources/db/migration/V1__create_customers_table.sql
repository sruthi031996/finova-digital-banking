
CREATE TABLE customers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    date_of_birth DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_customer_status
        CHECK (status IN ('ACTIVE', 'INACTIVE', 'SUSPENDED')),

    CONSTRAINT chk_customer_first_name
        CHECK (LENGTH(TRIM(first_name)) > 0),

    CONSTRAINT chk_customer_last_name
        CHECK (LENGTH(TRIM(last_name)) > 0),

    CONSTRAINT chk_customer_version
        CHECK (version >= 0)
);

-- Prevent duplicate emails regardless of case
CREATE UNIQUE INDEX uk_customers_email
    ON customers (LOWER(email));

-- Improve customer name searches
CREATE INDEX idx_customers_name
    ON customers (last_name, first_name);

-- Improve customer status filtering
CREATE INDEX idx_customers_status
    ON customers (status);
