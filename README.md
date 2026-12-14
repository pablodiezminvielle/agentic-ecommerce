# Order Service

Milestone 1 bootstraps the single-module Java 21 Spring Boot service. The order API is planned for a later milestone. This initial service exposes only Actuator health and requires a local PostgreSQL database. It is intended for trusted local use.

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

`DB_USER` and `DB_PASSWORD` are exported by `set -a`; Spring Boot reads those and `DB_URL` from the environment. Set `SERVER_ADDRESS` separately if you need to override the default `127.0.0.1` application bind address.

In another terminal, check the service:

```sh
curl -fsS http://127.0.0.1:8080/actuator/health
```

The response is `{"status":"UP"}`. Startup applies the Flyway migration and validates the JPA mappings against the database schema. There is no order endpoint yet, so the create-then-read smoke test belongs to the REST milestone.

## Build and test

```sh
mvn test
mvn verify
```

`mvn test` runs `*Test` unit tests. `mvn verify` also runs `*IT` integration tests, including a fresh PostgreSQL Testcontainer startup, migration, and JPA schema validation. Docker must be available for `mvn verify`.
