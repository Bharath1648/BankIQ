# User roles

| Role | Planned permissions |
| --- | --- |
| CUSTOMER | Register publicly, manage own profile and KYC, view own accounts and transactions, transfer from own accounts, and access own loans, requests, statements, insights, and notifications. |
| EMPLOYEE | Handle onboarding and simulated KYC reviews, create accounts, process deposits and withdrawals, review loans and fraud alerts, and resolve assigned requests. |
| ADMIN | Create and manage employee users, manage account status subject to business rules, decide reviewed loans, and monitor audit, fraud, and analytics. |

The backend must check both role and resource ownership. Public registration always assigns CUSTOMER. Initial administrator provisioning belongs to the authentication phase and requires a secure provisioning process.
