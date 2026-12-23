# Testing BankIQ

## Isolated MySQL registration tests

`RegistrationMySqlTests` uses the `test` profile and the local `bankiq_test` schema. The existing application smoke test uses the normal development datasource and checks startup without creating records. The registration integration tests commit or roll back their own transactions. Cleanup removes only records associated with the generated fixture emails.

### Configure the account through SQLTools

1. Connect as a local MySQL administrator. Before creating or reusing the schema, check whether it already exists and inspect it for unexpected objects or business data.
2. If the schema is absent, create it with `CREATE DATABASE bankiq_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;`.
3. Run the following statements after replacing the password placeholder locally. The escaped underscore confines this grant to the intended schema on the local server with `partial_revokes=OFF`.

~~~sql
CREATE USER 'bankiq_test_runner'@'localhost' IDENTIFIED BY '<your unique local test password>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, REFERENCES
    ON `bankiq\_test`.* TO 'bankiq_test_runner'@'localhost';
SHOW GRANTS FOR 'bankiq_test_runner'@'localhost';
~~~

Use an account with no other grants or roles. Keep password values out of saved SQL, source control, and shared logs.

### Run the tests

Set `TEST_DB_USERNAME` and `TEST_DB_PASSWORD` in the PowerShell process that launches Maven. For example:

~~~powershell
$env:TEST_DB_USERNAME = 'bankiq_test_runner'
$testCredential = Get-Credential -UserName $env:TEST_DB_USERNAME -Message 'Enter the local MySQL test password'
if (-not $testCredential) { throw 'Test credentials were not supplied.' }
$env:TEST_DB_PASSWORD = $testCredential.GetNetworkCredential().Password
Remove-Variable testCredential
~~~

The integration test generates its own ephemeral signing key. The full suite also runs the existing development startup smoke test, which requires `DB_PASSWORD` and `JWT_SECRET` in that process. Run from `backend/`:

~~~powershell
mvn clean compile
mvn test
mvn verify
git diff --check
~~~

To run just the database-writing suite, use `mvn "-Dtest=RegistrationMySqlTests" test`. Maven Surefire discovers the class. If `TEST_DB_USERNAME` is missing, the class is skipped. A configured username requires a test password.

The pre-migration guard checks `SELECT DATABASE()`, verifies the account's schema-scoped grants, and rejects unexpected table sets or migration history. The suite checks for preexisting business data before generating fixtures. Hibernate validates mappings and Flyway migration clean and automatic baselining are disabled. Keep this schema dedicated to the suite.

## Step 3.8 verification

The confirmed Maven clean verify run succeeded. Surefire reports 94 tests passed, with zero failures, errors, or skips. This includes all seven MySQL registration integration tests covering persistence, audit creation, duplicate checks, transaction rollback, and concurrent registrations. The successful registration test also confirms that registration creates no account or KYC record.

A read-only development database check found 13 tables. Users, customers, accounts, KYC records, and audit logs each contained zero rows. The user, customer, and audit counts, all six successful Flyway history entries and their checksums, and the six migration file hashes matched the original Step 3.8 baseline.

Git excludes local SQLTools session files, VS Code workspace settings, and local environment files. Datasource passwords and the JWT signing secret are supplied through environment variables.
