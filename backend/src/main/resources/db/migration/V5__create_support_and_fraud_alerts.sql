CREATE TABLE service_requests (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    assigned_to BIGINT NULL,
    request_type VARCHAR(32) NOT NULL,
    subject VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    priority VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL DEFAULT 'NORMAL',
    CONSTRAINT ck_service_requests_1 CHECK (priority IN ('LOW', 'NORMAL', 'HIGH')),
    status VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL DEFAULT 'OPEN',
    CONSTRAINT ck_service_requests_2 CHECK (status IN ('OPEN', 'ASSIGNED', 'RESOLVED', 'CLOSED')),
    resolution TEXT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_service_requests_customer_id FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_service_requests_assigned_to FOREIGN KEY (assigned_to) REFERENCES users (id),
    KEY ix_requests_customer_time (customer_id, created_at, id),
    KEY ix_requests_assignee_queue (assigned_to, status, created_at, id),
    CONSTRAINT ck_service_requests_3 CHECK (status = 'OPEN' OR assigned_to IS NOT NULL),
    CONSTRAINT ck_service_requests_4 CHECK (status NOT IN ('RESOLVED', 'CLOSED') OR resolution IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE fraud_alerts (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    transaction_id BIGINT NOT NULL,
    rule_code VARCHAR(64) NOT NULL,
    risk_level VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL,
    CONSTRAINT ck_fraud_alerts_1 CHECK (risk_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL DEFAULT 'OPEN',
    CONSTRAINT ck_fraud_alerts_2 CHECK (status IN ('OPEN', 'REVIEWED', 'DISMISSED')),
    reviewed_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at DATETIME(6),
    CONSTRAINT fk_fraud_alerts_transaction_id FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT fk_fraud_alerts_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES users (id),
    UNIQUE KEY uq_fraud_transaction_rule (transaction_id, rule_code),
    KEY ix_fraud_queue (status, created_at, id),
    CONSTRAINT ck_fraud_alerts_3 CHECK (
        (status = 'OPEN' AND reviewed_by IS NULL AND reviewed_at IS NULL)
        OR (status <> 'OPEN' AND reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL AND reviewed_at >= created_at)
    )
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
