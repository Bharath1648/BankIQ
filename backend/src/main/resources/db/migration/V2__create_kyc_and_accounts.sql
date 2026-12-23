CREATE TABLE kyc_records (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    document_type VARCHAR(32) NOT NULL,
    document_reference VARCHAR(128) NOT NULL,
    status VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL DEFAULT 'SUBMITTED',
    CONSTRAINT ck_kyc_records_1 CHECK (status IN ('SUBMITTED', 'VERIFIED', 'REJECTED')),
    verified_by BIGINT NULL,
    remarks VARCHAR(500),
    submitted_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    verified_at DATETIME(6),
    CONSTRAINT fk_kyc_records_customer_id FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_kyc_records_verified_by FOREIGN KEY (verified_by) REFERENCES users (id),
    KEY ix_kyc_customer_time (customer_id, submitted_at, id),
    KEY ix_kyc_queue (status, submitted_at, id),
    CONSTRAINT ck_kyc_records_2 CHECK (
        (status = 'SUBMITTED' AND verified_by IS NULL AND verified_at IS NULL)
        OR (status IN ('VERIFIED', 'REJECTED') AND verified_by IS NOT NULL
            AND verified_at IS NOT NULL AND verified_at >= submitted_at)
    )
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE accounts (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    account_number CHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    account_type VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL,
    CONSTRAINT ck_accounts_1 CHECK (account_type IN ('SAVINGS', 'CURRENT')),
    balance DECIMAL(19,2) NOT NULL DEFAULT 0.00,
    currency CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'INR',
    status VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT ck_accounts_2 CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_accounts_customer_id FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_accounts_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    KEY ix_accounts_customer_status (customer_id, status),
    CONSTRAINT ck_accounts_3 CHECK (account_number REGEXP '^[0-9]{12}$'),
    CONSTRAINT ck_accounts_4 CHECK (balance >= 0),
    CONSTRAINT ck_accounts_5 CHECK (currency = 'INR'),
    CONSTRAINT ck_accounts_6 CHECK (status <> 'CLOSED' OR balance = 0)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
