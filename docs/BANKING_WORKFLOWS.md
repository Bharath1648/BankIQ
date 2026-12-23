# Banking workflows

1. A customer registers, completes a profile, and submits a fictitious KYC reference. An employee reviews the submission.
2. An employee selects a verified customer and account type, generates a unique 12-digit account number, creates an active account with a zero balance, and records an audit.
3. For deposits and withdrawals, the service validates employee permissions, account status, and amount. Withdrawals also check available funds under lock.
4. For transfers, the service verifies ownership, idempotency, account status, amount, and funds, then evaluates fraud rules. A successful transfer debits and credits the accounts and records the transaction and audit in one commit. Success notifications follow the commit.
5. Loan requests go through eligibility estimation, employee review, and an admin decision before simulated repayment. Support requests progress from creation to assignment, resolution, and closure.
6. Authorized staff review fraud alerts. Analytics use existing transaction data, and statements query authorized account history by date range.

## Transaction outcomes

A request moves from validation to one terminal persisted outcome: SUCCESS, REJECTED, or FAILED. SUCCESS means balances and the required audit committed. REJECTED covers a business denial such as a fraud block. FAILED records a processing failure after rollback when a structurally valid transaction record can be written. A terminal row is immutable. Requests lacking valid account references or amounts can be recorded in the audit trail instead.

Commit fraud-blocked transactions and alerts together without changing balances. Persist failure details in a separate transaction after the financial operation rolls back. Completed idempotency keys replay the stored outcome for identical inputs and conflict when the accounts, type, or amount differ.
