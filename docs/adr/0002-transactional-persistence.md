# ADR 0002: Persist the order aggregate atomically

## Status

Implemented; documented retrospectively.

## Context

An order is one aggregate containing ordered lines. A successful save must not leave a parent without all its lines. `PLAN.md` specifies PostgreSQL, JPA, Flyway migrations, and atomic persistence.

## Decision

`OrderPersistenceAdapter` implements `OrderRepository`. Its `@Transactional` `save` persists an `orders` row and numbered `order_lines` rows through `EntityManager`, then flushes. A failed write rolls back the transaction. A read-only transaction loads lines by ascending line number and reconstructs the domain aggregate, checking stored totals. Flyway owns the schema; Hibernate validates it rather than creating it.

## Alternatives

Retrospective comparisons, not recorded development deliberations: JPA cascades from an entity graph could reduce explicit `persist` calls; direct SQL could make statements more visible. Both would still need an aggregate transaction. Neither is implemented.

## Consequences and trade-offs

The transaction protects aggregate completeness, numbered rows preserve input order, and migration files make schema changes explicit. The adapter carries mapping and transaction code, saving requires multiple inserts, and reconstruction rejects inconsistent stored data instead of returning a partial order. PostgreSQL integration tests exercise rollback and database constraints.
