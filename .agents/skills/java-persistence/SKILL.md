---
name: java-persistence
description: Implement or revise Spring Data JPA persistence adapters for Clean Architecture Java services, including aggregate mapping, transactions, and Testcontainers integration tests.
---

# Java persistence adapters

Apply this skill when a service persists domain aggregates through a Spring Data JPA adapter. Follow the service's existing ports, schema ownership, and conventions.

- Keep JPA entities, Spring Data repositories, and mapping in the outbound adapter. Expose domain models through the application port; never pass entities or lazy proxies across it.
- Map the complete aggregate in both directions. Persist stable identity, ordered children, value objects, and historical values needed to reconstruct it. Rehydrate through a domain path that enforces invariants without treating a loaded aggregate as a new one. Do not derive persisted historical data from current configuration.
- Make one aggregate write atomic, including its children. Put the transaction boundary around the full operation that must succeed or roll back; keep Spring transaction annotations outside framework-independent domain and application code. Load required relationships within the read transaction or fetch them explicitly before mapping.
- Let migrations own schema changes. Align entity columns, relationships, constraints, and numeric precision with the migrated schema; do not rely on JPA schema generation to repair differences.
- Test the adapter against the service's actual database engine with Testcontainers and migrations. Cover aggregate round trips, child ordering, rollback or atomicity on failure, database constraints, and stored historical values. Test through the adapter or port, then clear the persistence context before reads so tests cannot pass from cached entities.
