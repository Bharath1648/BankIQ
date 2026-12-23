# Database design

The bankiq schema uses InnoDB, utf8mb4, BIGINT generated identifiers, DECIMAL(19,2) for money, and INR accounts. Store timestamps as UTC with microsecond precision. Use UTC JDBC and Hibernate settings. In Java, use BigDecimal for money and a UTC-aware timestamp type for events.

| Migration | Tables |
| --- | --- |
| V1 | users, customers, employees |
| V2 | kyc_records, accounts |
| V3 | transactions |
| V4 | loans, loan_repayments |
| V5 | service_requests, fraud_alerts |
| V6 | notifications, audit_logs |

Normalize email and phone in future services. Restrict foreign key deletes. User-linked profiles are each unique, and services must enforce matching roles. Customers can have multiple KYC submissions. Reviewers and operational actors reference users, with permissions evaluated by the application.

Accounts start with zero balance. The schema enforces positive transaction amounts, valid account direction, distinct transfer accounts, and per-actor idempotency uniqueness. Transfer keys are mandatory. Loan and repayment amounts must satisfy domain checks. Index account transaction histories by account and timestamp and index operational queues by status or owner and time.

Transaction rows store terminal outcomes as described in [banking workflows](BANKING_WORKFLOWS.md). An audit event may refer to different entity types, so entity_type and entity_id form a logical reference. Audit records are append-only in the application. Record only necessary details and keep passwords, tokens, and KYC references out of audit data.

Inspect MySQL metadata before first startup with Flyway. Stop if the existing schema contains objects or migration history. Keep automatic baselining and Flyway clean disabled. Use Hibernate ddl-auto=none while schema work precedes entities, then validate once the corresponding mappings are in place. Add new migrations for future changes.
