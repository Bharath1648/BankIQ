# BankIQ

BankIQ is a Java and React portfolio project for simulated banking operations. It uses fictitious customer data, simulated KYC references, and INR balances with no real monetary value.

The Spring Boot scaffold is present. Phase 2 defines the database and migration setup. Banking APIs, authentication, and the React interface are planned.

The local stack uses Java 17, the Maven wrapper, Spring Boot 4.2.0, and MySQL 8.0.46. Supply the local database password through the DB_PASSWORD environment variable. Before first startup with Flyway enabled, inspect the bankiq schema and stop if it contains any objects or Flyway history.

See [requirements](docs/REQUIREMENTS.md), [architecture](docs/ARCHITECTURE.md), and [database design](docs/DATABASE_DESIGN.md).
