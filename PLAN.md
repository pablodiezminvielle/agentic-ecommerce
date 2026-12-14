# Order Service Implementation Plan

## Architecture and Dependencies

Build one Maven module under `com.agenticecommerce.orders`:

```text
domain/                   Order, OrderLine, Money, OrderStatus, business rules
application/              CreateOrder, GetOrder, OrderRepository port
adapters/in/rest/         controller, DTOs, error handling
adapters/out/persistence/ JPA entities, repository, adapter, mapping
config/                   Spring wiring and runtime configuration
```

Dependencies point inward. Domain and application use no Spring or JPA types. Domain models, REST DTOs, and persistence entities remain separate. Use constructor injection and explicit Spring bean configuration where needed. `OrderRepository` is the only application port initially; add no interface for a single use case or mapper.

Use Java 21 and Spring Boot 3.5.16, whose managed dependencies include JUnit Jupiter 5.12.2 and Testcontainers 1.21.4. Add Spring Web, Data JPA, Validation, Actuator, Flyway Core, Flyway PostgreSQL, and PostgreSQL JDBC. For tests, add Spring Boot Starter Test, Spring Boot Testcontainers, and Testcontainers JUnit Jupiter and PostgreSQL. Let the Spring Boot parent manage dependency and plugin versions. JPA provides the persistence adapter; Flyway owns schema changes.

## Domain and Behavior

`Order` is the aggregate root. It contains a server-assigned UUID, required opaque `customerId`, `CREATED` status, `Instant createdAt`, stored ISO currency code, one or more `OrderLine` values, and a calculated total. Each line contains SKU, quantity, unit price (`Money`), and calculated line total. `Money` contains a `BigDecimal` amount and currency.

Enforce invariants in the domain **and** validate input at the REST boundary: customer ID must be nonblank and at most **100 characters**; SKU must be nonblank and at most **64 characters**; require 1–100 lines, quantities from 1–10,000, and nonnegative prices. Zero prices are valid.

New orders use one configured ISO currency, defaulting to USD. Support currencies with 0–3 minor digits. Reject nonzero digits beyond the currency's precision without rounding, and reject amounts or totals outside the database's `numeric(19,3)` range. Store currency with each order so changing the configuration does not alter historical orders. Tax, shipping, discounts, payment, inventory, cancellation, and customer validation are outside this increment.

The application creates an ID and timestamp, invokes domain creation and calculation, then saves through `OrderRepository`. The persistence adapter saves the order and all lines atomically in one transaction. Reading an order uses its stored currency.

## Persistence and REST Contract

Flyway creates:

| Table | Columns and constraints |
| --- | --- |
| `orders` | `id uuid` primary key; `customer_id varchar(100)` not null; `status varchar(20)` not null with a `CREATED` check; `currency char(3)` not null; `total numeric(19,3)` nonnegative and not null; `created_at timestamptz` not null |
| `order_lines` | `order_id uuid` referencing `orders`; positive `line_number`; `sku varchar(64)` not null; `quantity integer` from 1–10,000; nonnegative `unit_price` and `line_total numeric(19,3)`; primary key `(order_id, line_number)` |

Use separate JPA entities, Hibernate `ddl-auto=validate`, and `spring.jpa.open-in-view=false`. Use `postgres:17.12` in both Docker Compose and Testcontainers.

`POST /api/v1/orders` derives currency from configuration:

```json
{
  "customerId": "customer-123",
  "lines": [
    {"sku": "SKU-001", "quantity": 2, "unitPrice": 12.50},
    {"sku": "SKU-002", "quantity": 1, "unitPrice": 0.00}
  ]
}
```

Success returns `201 Created`, `Location: /api/v1/orders/{id}`, and:

```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "customerId": "customer-123",
  "status": "CREATED",
  "currency": "USD",
  "createdAt": "2026-12-14T12:00:00Z",
  "lines": [
    {"sku": "SKU-001", "quantity": 2, "unitPrice": 12.50, "lineTotal": 25.00},
    {"sku": "SKU-002", "quantity": 1, "unitPrice": 0.00, "lineTotal": 0.00}
  ],
  "total": 25.00
}
```

`GET /api/v1/orders/{id}` returns that representation with `200 OK`, or `404` when absent. Malformed JSON, invalid UUIDs, boundary validation failures, and domain invariant failures return `400`. Errors use RFC 9457 `application/problem+json` with `type`, `title`, `status`, `detail`, and `instance`; validation failures include an `errors` array of field paths and messages. Unexpected failures return `500` without internal details.

## Local Development and Acceptance

Bind the application to `127.0.0.1` by default and publish PostgreSQL as `127.0.0.1:5432:5432`. Expose only Actuator health without details. Include `.gitignore`, an English local configuration example, and English setup instructions. Commit no real credentials. Deployment settings may override the bind address and database connection. The first increment has no authentication; the caller-priced API is for trusted local access only.

Configure Maven Surefire for `*Test` and Failsafe for `*IT`, binding Failsafe's `integration-test` and `verify` goals so `mvn verify` runs both suites.

1. **Bootstrap:** Java 21 build and startup succeed; Flyway migrates a fresh Compose database; Hibernate schema validation passes.
2. **Domain and application:** Tests cover totals, zero prices, all bounds—including customer ID and SKU length—precision, overflow, save, retrieval, and missing orders.
3. **Persistence:** PostgreSQL Testcontainers tests verify atomic storage, retrieval, schema constraints, and historical currency preservation after configuration changes.
4. **REST and documentation:** HTTP tests verify the example contract, `201` and `Location`, `200`, `400`, `404`, and Problem Details. Document and run a create-then-read smoke test.

Final acceptance requires `mvn verify` to pass, the documented local flow to work against a fresh database, localhost-bound ports, and English code, comments, and documentation. Define `AGENTS.md` separately before application implementation.
