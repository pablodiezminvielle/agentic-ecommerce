# Order Service architecture

The service is one Maven module under `com.agenticecommerce.orders`. The diagrams below describe the implemented create and get operations.

## System context: runtime interactions

Arrows in this diagram show requests and database access at runtime.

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

The API accepts caller-supplied prices and is intended for trusted local use. PostgreSQL stores orders and their ordered lines; Flyway applies the schema at startup.

## Clean Architecture: source-code dependencies

Arrows in this diagram mean **source code depends on**. They do not show request flow or runtime calls. `OrderConfiguration` creates the use cases; Spring injects the persistence adapter through their repository port.

```mermaid
flowchart LR
    subgraph rest[adapters.in.rest]
        controller[OrderController, DTOs, error handler]
    end
    subgraph app[application]
        usecases[CreateOrder and GetOrder]
        port[OrderRepository port]
    end
    subgraph domain[domain]
        model[Order, OrderLine, Money, OrderStatus]
    end
    subgraph persistence[adapters.out.persistence]
        adapter[OrderPersistenceAdapter]
        jpa[JPA repositories and entities]
    end
    subgraph configuration[config]
        wiring[OrderConfiguration]
    end

    controller -->|depends on| usecases
    controller -->|maps from| model
    usecases -->|depends on| port
    usecases -->|creates and reads| model
    port -->|uses| model
    adapter -->|implements| port
    adapter -->|maps to and from| model
    adapter -->|uses| jpa
    wiring -->|constructs| usecases
    wiring -->|injects| port
    wiring -->|checks currency with| model
```

The domain uses only Java types. The REST request and response records, domain objects, and JPA entities are separate representations.

## Order creation: runtime sequence

Arrows in this diagram show calls and results at runtime. Validation at the REST boundary precedes the controller method; the domain checks its invariants again during creation.

```mermaid
sequenceDiagram
    actor Client as API client
    participant REST as REST adapter
    participant UseCase as CreateOrder
    participant Domain as Money, OrderLine, Order
    participant Adapter as OrderPersistenceAdapter
    participant DB as PostgreSQL

    Client->>REST: POST /api/v1/orders
    REST->>REST: Validate request fields and line bounds
    REST->>UseCase: execute(CreateOrderCommand)
    UseCase->>UseCase: Generate UUID and microsecond timestamp
    loop Each order line
        UseCase->>Domain: Money.of(unit price, configured currency)
        Domain->>Domain: Check precision and numeric range
        UseCase->>Domain: OrderLine.create(SKU, quantity, unit price)
        Domain->>Domain: Validate line and multiply price by quantity
    end
    UseCase->>Domain: Order.create(ID, customer ID, time, currency, lines)
    Domain->>Domain: Validate aggregate and sum line totals
    Domain-->>UseCase: Order with calculated total
    UseCase->>Adapter: save(order) via OrderRepository port
    Note over Adapter,DB: One transaction for the order and all lines
    Adapter->>DB: Persist order and numbered lines, then flush
    DB-->>Adapter: Write complete
    Adapter-->>UseCase: Save complete
    UseCase-->>REST: Created Order
    REST->>REST: Map domain order to response DTO
    REST-->>Client: 201 Created, Location, order JSON
```

Request and domain validation failures become `400` Problem Details responses. A failed persistence transaction rolls back the complete aggregate.

## Architecture decisions

- [ADR 0001: Inward dependencies in one module](adr/0001-clean-architecture.md)
- [ADR 0002: Persist the order aggregate atomically](adr/0002-transactional-persistence.md)
- [ADR 0003: Exact currency-aware monetary values](adr/0003-monetary-representation.md)
- [ADR 0004: Separate fast tests from PostgreSQL integration tests](adr/0004-testing-strategy.md)
