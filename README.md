# Agentic E-commerce | Order Service

[![CI](https://github.com/pablodiezminvielle/agentic-ecommerce/actions/workflows/ci.yml/badge.svg)](https://github.com/pablodiezminvielle/agentic-ecommerce/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot 3.5](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL 17](https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white)

## Overview

Agentic E-commerce currently consists of one Order Service. It exercises domain modeling, exact monetary calculations, Clean Architecture boundaries, transactional persistence, schema migration, API contracts, and automated verification in a single-module Java service. The API is for trusted local use because callers supply prices and requests are unauthenticated.

## Implemented features

- Create an order with 1–100 ordered lines and retrieve it by server-assigned UUID. New orders have `CREATED` status and a server-generated creation time.
- Validate customer IDs, SKUs, quantities, and nonnegative prices at the REST boundary and in the domain. Calculate line and order totals using `BigDecimal`, without rounding invalid currency fractions.
- Configure the currency for new orders (`ORDERS_CURRENCY`, default `USD`) using ISO currencies with 0–3 minor digits. Persist each order's currency so later reads retain its original meaning.
- Persist the order and its lines atomically with JPA and PostgreSQL. Flyway owns the schema; Hibernate validates it on startup.
- Return `application/problem+json` for invalid requests and missing orders.

## Technology stack

Java 21, Spring Boot 3.5.16 (Web, Data JPA, Validation, Actuator), Maven, PostgreSQL 17.12, Flyway, JUnit 5, Testcontainers, Docker Compose, and GitHub Actions.

## Architecture

The single Maven module uses `com.agenticecommerce.orders` and keeps dependencies pointing inward. Domain models, REST DTOs, and JPA entities are separate.

This system context diagram shows runtime interactions:

```mermaid
flowchart LR
    client[API client]
    service[Order Service]
    database[(PostgreSQL)]

    client -->|"POST /api/v1/orders"| service
    client -->|"GET /api/v1/orders/{id}"| service
    service -->|"HTTP responses"| client
    service -->|"JPA reads and writes"| database
```

See [architecture documentation](docs/architecture.md) for source-code dependencies and the order creation sequence.
The [architecture decision records](docs/adr/) explain the implemented choices and their trade-offs.

| Package | Responsibility |
| --- | --- |
| `domain` | `Order` aggregate, order lines, money, status, and business invariants; Java only. |
| `application` | Create and get use cases plus the `OrderRepository` port; depends on the domain. |
| `adapters.in.rest` | HTTP endpoints, request validation, response mapping, and error handling. |
| `adapters.out.persistence` | JPA entities, mapping, and transactional implementation of the repository port. |
| `config` | Spring wiring for framework-independent use cases. |

## Local setup and execution

**Requirements:** Java 21, Maven 3.6.3 or newer, and Docker with Compose.

The defaults in `compose.yaml` and `application.yml` use clearly marked local-only credentials. The application and database bind to localhost by default. You can run both with the defaults:

```sh
docker compose up -d --wait
mvn spring-boot:run
```

To customize the database, copy `.env.example` to `.env` and edit `DB_NAME`, `DB_USER`, and `DB_PASSWORD`. Docker Compose reads `.env`, but `mvn spring-boot:run` does not. Export the same values for Spring Boot and set `DB_URL` to the matching database name before starting the service. For the shell-compatible format in `.env.example`, run:

```sh
cp .env.example .env
# Edit .env with local development values if needed.
set -a
. ./.env
set +a
export DB_URL="jdbc:postgresql://127.0.0.1:5432/${DB_NAME}"
docker compose up -d --wait
mvn spring-boot:run
```

Spring Boot reads the exported `DB_USER`, `DB_PASSWORD`, and `DB_URL`. Set `SERVER_ADDRESS` to override the default `127.0.0.1` application bind address. Set `ORDERS_CURRENCY` to an ISO currency code with 0–3 minor digits for new orders; it defaults to `USD`. Existing orders retain their stored currency.

In another terminal, check the service:

```sh
curl -fsS http://127.0.0.1:8080/actuator/health
```

The response is `{"status":"UP"}`. Startup applies the Flyway migration and validates JPA mappings against the database schema.

## API

| Endpoint | Result |
| --- | --- |
| `POST /api/v1/orders` | `201 Created`, a relative `Location` header, and the created order. |
| `GET /api/v1/orders/{id}` | `200 OK` with the order, or `404` if absent. |
| `GET /actuator/health` | Health status without details. |

`POST /api/v1/orders` accepts a nonblank customer ID of at most 100 characters and 1–100 lines. Each line requires a nonblank SKU of at most 64 characters, a quantity of 1–10,000, and a nonnegative unit price. Prices and totals must fit `numeric(19,3)`; prices must also obey the configured currency precision. Zero prices are valid. The response includes the ID, `CREATED` status, currency, creation time, lines, and calculated totals. Creation times use PostgreSQL's microsecond precision.

Example request to `POST /api/v1/orders`:

```json
{
  "customerId": "customer-123",
  "lines": [
    {"sku": "SKU-001", "quantity": 2, "unitPrice": 12.50},
    {"sku": "SKU-002", "quantity": 1, "unitPrice": 0.00}
  ]
}
```

Example success body (the ID and timestamp vary):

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

Run this create-then-read smoke test while the service is running:

```sh
location=$(curl -fsSi -X POST http://127.0.0.1:8080/api/v1/orders \
  -H 'Content-Type: application/json' \
  -d '{"customerId":"customer-123","lines":[{"sku":"SKU-001","quantity":2,"unitPrice":12.50},{"sku":"SKU-002","quantity":1,"unitPrice":0.00}]}' \
  | tr -d '\r' | sed -n 's/^Location: //p')
test -n "$location"
curl -fsS "http://127.0.0.1:8080$location"
```

The final response should contain `"status":"CREATED"`, `"currency":"USD"`, and `"total":25.00` with two lines. Invalid requests return `400`; absent orders return `404`. Errors use `application/problem+json` with `type`, `title`, `status`, `detail`, and `instance`. Boundary validation errors also include an `errors` array with field paths and messages. Unexpected server failures return `500` without internal details.

## Testing and CI

```sh
mvn test
mvn verify
```

`mvn test` runs `*Test` unit tests. `mvn verify` also runs `*IT` integration tests, including fresh PostgreSQL Testcontainers, migration, JPA schema validation, aggregate round trips, atomic rollback, database constraints, and HTTP API behavior. Docker must be available for `mvn verify`.

The GitHub Actions workflow runs `mvn -B -ntp verify` on pushes and pull requests to `main` with Java 21.

## Agentic Software Engineering workflow

See the [agentic workflow guide](docs/agentic-workflow.md) for the development process, evidence, case studies, and trade-offs.

OpenAI Codex was used during development with:

- **Plan Mode and Spec-Driven Development:** `PLAN.md` defines scope and acceptance criteria; `docs/specs/` records milestone-level decisions before implementation.
- **Repository instructions and reusable skills:** `AGENTS.md` sets architecture, testing, security, and Git boundaries. The reusable `java-persistence` Agent Skill guides JPA adapter work.
- **Review and reference checks:** Reviewer subagents provided independent review; MCP with Context7 supplied current library documentation during implementation.
- **Human approval gates:** Scope changes and Git write operations require approval. Changes are checked with focused tests and `mvn verify` before completion.

CI exposed a timestamp precision defect: Java `Instant` can contain nanoseconds, while PostgreSQL stores microseconds. The fix truncates creation times to microseconds; `CreateOrderTest.truncatesCreationTimeToPostgresMicrosecondPrecision` guards the behavior. These practices concern development, not autonomous behavior in the running service.

## Current limitations and roadmap

**Current limitations:** The service has only create and get operations and the `CREATED` state. Customer IDs are opaque, prices are supplied by callers, and there is no authentication. Local bindings and credentials make the current API suitable only for trusted local use; this is not a production-ready commerce system.

**Potential future directions, not implemented:** An Inventory Service, Kafka messaging with a Transactional Outbox, idempotent order creation, and broader observability would require separate design and approval. Public access would also require a security design and approval.
