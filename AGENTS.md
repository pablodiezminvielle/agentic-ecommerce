# Agent Instructions

## Project context

Agentic E-commerce Platform starts as a single Order Service. Read `PLAN.md` before implementation; it defines the approved scope, contracts, and acceptance criteria. Keep this file focused on working rules rather than repeating that plan.

## Architecture and code

- Use Java 21, Spring Boot, Maven, PostgreSQL, and the single-module package structure in `PLAN.md`.
- Keep dependencies pointing inward: adapters depend on application and domain; application depends on domain; domain depends only on Java.
- Keep domain models separate from REST DTOs and JPA entities. Enforce business invariants in the domain even when the REST boundary also validates input.
- Use constructor injection. Wire framework-independent application classes through explicit Spring configuration where needed.
- Prefer clear names, small methods, immutable values where practical, and standard Java APIs. Add interfaces only for a real boundary or multiple required implementations.
- Use Flyway for schema changes; do not rely on Hibernate to create or update tables.

## Testing and validation

- Write JUnit 5 tests for domain and application behavior, REST contract tests, and PostgreSQL Testcontainers tests for persistence.
- Test business rules and failure cases, especially money precision, bounds, atomic persistence, and historical currency.
- Use `mvn test` for focused feedback and `mvn verify` before reporting an implementation complete. `mvn verify` must run both unit and integration tests.
- Once the project is scaffolded, use Docker Compose for local PostgreSQL and run the documented create-then-read smoke test when changing startup, persistence, or API behavior.
- Report which checks ran and any checks that could not run.

## Documentation and Git

- Write all code, comments, test names, commit messages, and documentation in English.
- Update documentation when commands, configuration, API behavior, or operational assumptions change. Keep examples executable and free of real credentials.
- Keep commits focused and use Conventional Commit messages such as `feat:`, `fix:`, `test:`, or `docs:`. Do not rewrite shared history or discard existing work.
- After completing an implementation, propose an accurate Conventional Commit message in the final implementation summary alongside the validation results.
- Do not stage, commit, or push changes without explicit user approval.

## Agent workflow and boundaries

- Inspect relevant files and `PLAN.md` before changing code. Make the smallest coherent change for the authorized task, then validate it.
- Do not begin application implementation until the user explicitly authorizes it after `AGENTS.md` is agreed.
- Ask before expanding the approved functional scope, adding major dependencies or infrastructure, deploying, accessing production data, or taking destructive or irreversible actions.
- Do not introduce extra services, Kafka, Kubernetes, an API gateway, generic frameworks, or speculative abstractions for this initial increment.

## Security

- Keep local services bound to localhost by default and expose only the planned Actuator endpoints.
- Never commit secrets, real credentials, or private customer data. Use environment-based configuration and clearly marked local development values.
- Treat the unauthenticated, caller-priced API as trusted-local only; do not make it publicly reachable without a separate security design and approval.
