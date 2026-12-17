# Agentic Software Engineering workflow

This project uses coding agents to help plan, implement, review, and validate a single Order Service. The workflow below is a guide, not a claim that every change followed every step. The service itself does not run agents.

## How work moves

```mermaid
flowchart LR
    A["Human defines scope"] --> B["Plan or focused spec"]
    B --> C["Agent implements"]
    C --> D["Tests and independent review"]
    D --> I{"Issues found?"}
    I -->|"Yes"| E["Revise from feedback"]
    E --> D
    I -->|"No"| F{"Human approval to commit and push?"}
    F -->|"Changes requested"| E
    F -->|"Approved"| G["Commit"]
    G --> H["Push"]
    H --> J["CI verification"]
    J --> K{"CI passed?"}
    K -->|"Failure"| E
    K -->|"Success"| L["Completed"]
```

- **Plan Mode and specs.** [PLAN.md](../PLAN.md) sets the approved architecture, API contract, boundaries, and acceptance criteria. The milestone [domain and application spec](specs/002-domain-and-application.md) resolves details such as aggregate reconstruction, monetary precision, and test cases before that implementation. Use a focused spec when a change has meaningful design choices; a small correction may need only a short plan and a regression test.
- **Repository instructions.** [AGENTS.md](../AGENTS.md) tells agents to read the plan, preserve inward dependencies, test at the appropriate layers, and report validation. It also sets scope, security, and Git boundaries. These instructions make expectations available to each agent working in the repository.
- **Reusable skills.** The [java-persistence skill](../.agents/skills/java-persistence/SKILL.md) captures a repeatable approach for JPA adapters: keep entities behind the application port, write an aggregate atomically, reconstruct historical values, let migrations own the schema, and test against PostgreSQL with Testcontainers. A skill guides a task; the project's plan and code still determine the specific design.
- **Independent review and references.** The [README](../README.md) reports reviewer subagents and MCP with Context7 for current library documentation. A reviewer can look for missed invariants or persistence behavior, while documentation checks can resolve library API questions. The repository does not contain transcripts that establish which review comments or Context7 responses led to a particular change, so those interactions are reported practices rather than independently verified events.
- **Human approval.** [AGENTS.md](../AGENTS.md) requires explicit authorization before initial application implementation and before staging, committing, or pushing. It also says to ask before expanding the approved functional scope, adding major dependencies or infrastructure, deploying, accessing production data, or taking destructive or irreversible actions. The agent prepares a reviewable change and validation results for these decisions.
- **Testing and feedback.** The plan and agent instructions call for focused JUnit tests, REST contract tests, PostgreSQL Testcontainers tests, `mvn test` for focused feedback, and `mvn verify` before an implementation is reported complete. The [CI workflow](../.github/workflows/ci.yml) runs `mvn -B -ntp verify` with Java 21 on pushes and pull requests to `main`. CI is another feedback loop, not a substitute for reviewing the behavior and scope.

## Case studies

### Duplicate order ID: preserve the existing aggregate

Saving a second order with an existing UUID could alter the stored aggregate. The issue was identified during an independent agent-assisted code review. The review transcript is not included in the repository. The [persistence adapter](../src/main/java/com/agenticecommerce/orders/adapters/out/persistence/OrderPersistenceAdapter.java) added in commit `773ca64` uses `EntityManager.persist` for the order and each line, then flushes within one transaction. This is insert-only behavior: a duplicate primary key fails instead of updating an existing order. The [integration test](../src/test/java/com/agenticecommerce/orders/adapters/out/persistence/OrderPersistenceAdapterIT.java) `rejectsDuplicateOrderIdWithoutChangingStoredAggregate` submits a second aggregate with different customer, timestamp, and lines, expects failure, then checks that the original values and two lines remain. The code and test verify the implemented safeguard, though the commit does not show a separate pre-fix version.

### Timestamp precision: CI feedback into a regression test

The README reports that GitHub Actions exposed a timestamp precision defect. The CI configuration confirms the `mvn verify` gate, but the repository does not retain the failing run's output. Java `Instant` can carry nanoseconds while PostgreSQL stores timestamps to microseconds; an immediate response and a later database read could therefore disagree. Commit `63e27bc` changed [CreateOrder](../src/main/java/com/agenticecommerce/orders/application/CreateOrder.java) to truncate the generated instant to microseconds before creating and saving the order. It added [CreateOrderTest](../src/test/java/com/agenticecommerce/orders/application/CreateOrderTest.java) method `truncatesCreationTimeToPostgresMicrosecondPrecision`, which supplies a nanosecond timestamp and checks both the returned and saved value. This keeps the observable creation time aligned with storage precision.

## Limits and trade-offs

Planning should match the risk and ambiguity of the change; a full milestone spec for every edit would add overhead. Independent review costs time and can still miss defects, so its findings need code-level checks and human judgment. MCP documentation can help with current APIs, but it cannot establish this project's intended behavior. Tests and CI catch specific failures, not every design or security mistake. Human reviewers remain responsible for scope, trade-offs, and approval of consequential actions. No productivity or defect-rate claim follows from these repository artifacts.
