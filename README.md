# Order Service

[![CI](https://github.com/pablodiezminvielle/agentic-ecommerce/actions/workflows/ci.yml/badge.svg)](https://github.com/pablodiezminvielle/agentic-ecommerce/actions/workflows/ci.yml)

The single-module Java 21 Spring Boot service exposes an order API backed by PostgreSQL. It is intended for trusted local use: requests are unauthenticated and callers supply prices.

## Requirements

- Java 21 and Maven 3.6.3 or newer
- Docker with Compose

## Run locally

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

`DB_USER` and `DB_PASSWORD` are exported by `set -a`; Spring Boot reads those and `DB_URL` from the environment. Set `SERVER_ADDRESS` separately if you need to override the default `127.0.0.1` application bind address. Set `ORDERS_CURRENCY` to an ISO currency code with 0–3 minor digits to change the currency for new orders; it defaults to `USD`. Existing orders retain their stored currency.

In another terminal, check the service:

```sh
curl -fsS http://127.0.0.1:8080/actuator/health
```

The response is `{"status":"UP"}`. Startup applies the Flyway migration and validates the JPA mappings against the database schema. The persistence adapter writes each order and its ordered lines in one transaction.

## Order API

`POST /api/v1/orders` accepts a customer ID and 1–100 lines. Customer IDs must be nonblank and at most 100 characters; SKUs must be nonblank and at most 64 characters. Quantities must be 1–10,000 and unit prices must be nonnegative. Prices must fit `numeric(19,3)` and the configured currency precision; totals must also fit `numeric(19,3)`. A successful request returns `201 Created`, a relative `Location` header, and the order with its ID, `CREATED` status, currency, creation time, lines, and calculated totals. Creation times have microsecond precision, matching PostgreSQL storage. `GET /api/v1/orders/{id}` returns the same representation or `404` if the order does not exist.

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

## Build and test

```sh
mvn test
mvn verify
```

`mvn test` runs `*Test` unit tests. `mvn verify` also runs `*IT` integration tests, including fresh PostgreSQL Testcontainers, migration, JPA schema validation, aggregate round trips, atomic rollback, database constraints, and HTTP API behavior. Docker must be available for `mvn verify`.
