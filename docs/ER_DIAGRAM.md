# Database relationships

~~~mermaid
erDiagram
    USERS ||--o| CUSTOMERS : "has profile"
    USERS ||--o| EMPLOYEES : "has profile"
    CUSTOMERS ||--o{ KYC_RECORDS : submits
    USERS o|--o{ KYC_RECORDS : verifies
    CUSTOMERS ||--o{ ACCOUNTS : owns
    USERS ||--o{ ACCOUNTS : creates
    ACCOUNTS o|--o{ TRANSACTIONS : "source account"
    ACCOUNTS o|--o{ TRANSACTIONS : "destination account"
    USERS ||--o{ TRANSACTIONS : performs
    CUSTOMERS ||--o{ LOANS : requests
    USERS o|--o{ LOANS : reviews
    USERS o|--o{ LOANS : decides
    LOANS ||--o{ LOAN_REPAYMENTS : schedules
    TRANSACTIONS o|--o| LOAN_REPAYMENTS : settles
    CUSTOMERS ||--o{ SERVICE_REQUESTS : raises
    USERS o|--o{ SERVICE_REQUESTS : handles
    TRANSACTIONS ||--o{ FRAUD_ALERTS : triggers
    USERS o|--o{ FRAUD_ALERTS : reviews
    USERS ||--o{ NOTIFICATIONS : receives
    USERS o|--o{ AUDIT_LOGS : acts
~~~

A transaction's account links depend on its type. A transfer requires both links, a withdrawal requires a source, and a deposit requires a destination. Audit entity references are logical links across multiple feature tables.
