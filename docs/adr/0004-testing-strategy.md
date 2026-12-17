# ADR 0004: Separate fast tests from PostgreSQL integration tests

## Status

Implemented; documented retrospectively.

## Context

Domain arithmetic and use-case behavior need focused checks, while migration, transaction, JPA mapping, and HTTP behavior need a real database and Spring context. `PLAN.md` requires both unit and PostgreSQL Testcontainers coverage.

## Decision

JUnit 5 `*Test` classes exercise domain and application behavior without Spring or a database, using a fake repository and controlled time and IDs where needed. `*IT` classes use Spring Boot and PostgreSQL 17.12 Testcontainers for startup, persistence, historical currency, rollback, constraints, and REST contracts. Maven Surefire runs `*Test`; Failsafe runs `*IT` during `mvn verify`. CI runs `mvn verify`; README also documents a local create-then-read smoke test.

## Alternatives

Retrospective comparisons, not recorded development deliberations: testing all behavior through HTTP would reduce test styles but slow feedback and obscure failures; an in-memory database would be lighter but could miss PostgreSQL-specific behavior. Neither is the implemented strategy.

## Consequences and trade-offs

Focused tests give quick feedback, and integration tests cover the deployed database behavior and API contract. The full suite needs Docker, takes longer, and maintains both test layers. The smoke test adds a manual check of local startup and routing without replacing automated coverage.
