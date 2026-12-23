CREATE TABLE transactions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    reference_number VARCHAR(40) NOT NULL UNIQUE,
    source_account_id BIGINT NULL,
    destination_account_id BIGINT NULL,
    transaction_type VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL,
    CONSTRAINT ck_transactions_1 CHECK (transaction_type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER')),
    amount DECIMAL(19,2) NOT NULL,
    status VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL,
    CONSTRAINT ck_transactions_2 CHECK (status IN ('SUCCESS', 'REJECTED', 'FAILED')),
    description VARCHAR(500),
    category VARCHAR(64),
    performed_by BIGINT NOT NULL,
    idempotency_key VARBINARY(128),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_transactions_source_account_id FOREIGN KEY (source_account_id) REFERENCES accounts (id),
    CONSTRAINT fk_transactions_destination_account_id FOREIGN KEY (destination_account_id) REFERENCES accounts (id),
    CONSTRAINT fk_transactions_performed_by FOREIGN KEY (performed_by) REFERENCES users (id),
    UNIQUE KEY uq_transactions_actor_key (performed_by, idempotency_key),
    KEY ix_transactions_source_time (source_account_id, created_at, id),
    KEY ix_transactions_destination_time (destination_account_id, created_at, id),
    CONSTRAINT ck_transactions_3 CHECK (amount > 0),
    CONSTRAINT ck_transactions_4 CHECK (idempotency_key IS NULL OR OCTET_LENGTH(idempotency_key) > 0),
    CONSTRAINT ck_transactions_5 CHECK (transaction_type <> 'TRANSFER' OR idempotency_key IS NOT NULL),
    CONSTRAINT ck_transactions_6 CHECK (
        (transaction_type = 'DEPOSIT' AND source_account_id IS NULL AND destination_account_id IS NOT NULL)
        OR (transaction_type = 'WITHDRAWAL' AND source_account_id IS NOT NULL AND destination_account_id IS NULL)
        OR (transaction_type = 'TRANSFER' AND source_account_id IS NOT NULL
            AND destination_account_id IS NOT NULL AND source_account_id <> destination_account_id)
    )
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
