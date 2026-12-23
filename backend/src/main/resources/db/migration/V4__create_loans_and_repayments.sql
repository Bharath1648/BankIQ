CREATE TABLE loans (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    loan_type VARCHAR(32) NOT NULL,
    principal_amount DECIMAL(19,2) NOT NULL,
    annual_interest_rate DECIMAL(7,4) NOT NULL,
    tenure_months INT NOT NULL,
    emi_amount DECIMAL(19,2) NOT NULL,
    outstanding_principal DECIMAL(19,2) NOT NULL,
    status VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL DEFAULT 'APPLIED',
    CONSTRAINT ck_loans_1 CHECK (status IN ('APPLIED', 'REVIEWED', 'APPROVED', 'REJECTED', 'ACTIVE', 'REPAID')),
    reviewed_by BIGINT NULL,
    approved_by BIGINT NULL,
    remarks VARCHAR(500),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_loans_customer_id FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_loans_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES users (id),
    CONSTRAINT fk_loans_approved_by FOREIGN KEY (approved_by) REFERENCES users (id),
    KEY ix_loans_customer_time (customer_id, created_at, id),
    KEY ix_loans_queue (status, created_at, id),
    CONSTRAINT ck_loans_2 CHECK (principal_amount > 0 AND tenure_months > 0 AND annual_interest_rate >= 0 AND emi_amount > 0),
    CONSTRAINT ck_loans_3 CHECK (outstanding_principal BETWEEN 0 AND principal_amount),
    CONSTRAINT ck_loans_4 CHECK (status = 'APPLIED' OR reviewed_by IS NOT NULL),
    CONSTRAINT ck_loans_5 CHECK (status NOT IN ('APPROVED', 'REJECTED', 'ACTIVE', 'REPAID') OR approved_by IS NOT NULL),
    CONSTRAINT ck_loans_6 CHECK (status <> 'REPAID' OR outstanding_principal = 0)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE loan_repayments (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    loan_id BIGINT NOT NULL,
    transaction_id BIGINT NULL UNIQUE,
    amount DECIMAL(19,2) NOT NULL,
    principal_component DECIMAL(19,2) NOT NULL,
    interest_component DECIMAL(19,2) NOT NULL,
    due_date DATE NOT NULL,
    paid_at DATETIME(6),
    status VARCHAR(32) COLLATE utf8mb4_0900_as_cs NOT NULL DEFAULT 'SCHEDULED',
    CONSTRAINT ck_loan_repayments_1 CHECK (status IN ('SCHEDULED', 'OVERDUE', 'PAID')),
    CONSTRAINT fk_loan_repayments_loan_id FOREIGN KEY (loan_id) REFERENCES loans (id),
    CONSTRAINT fk_loan_repayments_transaction_id FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    KEY ix_repayments_loan_due (loan_id, due_date, id),
    CONSTRAINT ck_loan_repayments_2 CHECK (amount > 0 AND principal_component >= 0 AND interest_component >= 0
        AND amount = principal_component + interest_component),
    CONSTRAINT ck_loan_repayments_3 CHECK (
        (status = 'PAID' AND transaction_id IS NOT NULL AND paid_at IS NOT NULL)
        OR (status <> 'PAID' AND transaction_id IS NULL AND paid_at IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
