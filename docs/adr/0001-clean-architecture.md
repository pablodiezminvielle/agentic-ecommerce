# ADR 0001: Inward dependencies in one module

## Status

Implemented; documented retrospectively.

## Context

The initial service has create and get operations, HTTP transport, and PostgreSQL persistence. `PLAN.md` requires a single Maven module with domain rules independent of Spring and JPA.

## Decision

Keep `domain` Java only. Put `CreateOrder`, `GetOrder`, and the sole `OrderRepository` port in `application`. REST and persistence adapters depend inward on those packages; domain objects, REST DTOs, and JPA entities remain separate. `OrderConfiguration` constructs the concrete use cases and Spring injects the repository implementation. The plan explicitly avoids interfaces for single use cases and mappers.

## Alternatives

Retrospective comparisons, not recorded development deliberations: a controller calling JPA directly would need fewer mappings, while separate Maven modules could enforce boundaries at build time. Neither is implemented.

## Consequences and trade-offs

Business rules and use cases can be tested without Spring or a database, and persistence can change behind one port. Mapping between three representations adds code; a single module relies on discipline rather than module-level dependency enforcement. This boundary is useful for this service, not a universal requirement for small applications.
