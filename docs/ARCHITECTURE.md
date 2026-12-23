# Architecture

BankIQ is a modular monolith. React presents the interface, Spring Boot exposes versioned REST endpoints under /api/v1/, and MySQL stores data through Spring Data JPA and Hibernate. Flyway owns schema changes.

~~~mermaid
flowchart TD
  A[React and external CSS] -->|HTTP JSON| B[Spring Boot REST APIs]
  B --> C[Feature services]
  C --> D[Spring Data JPA and Hibernate]
  D --> E[(MySQL bankiq)]
  F[Flyway] --> E
~~~

Organize backend code under com.bankiq by feature: auth, user, customer, account, transaction, loan, support, fraud, analytics, notification, statement, audit, security, common, and config. Place controllers, services, entities, repositories, DTOs, and enums within the feature where needed. The service layer owns authorization, ownership checks, and transaction boundaries.

For financial writes, lock affected accounts in ascending ID order and recheck status and balance after acquiring locks. Use the database uniqueness constraint to resolve concurrent idempotency claims. If a write loses the uniqueness race, roll it back before checking the stored outcome in a fresh transaction.
