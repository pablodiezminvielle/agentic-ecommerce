# Milestone 2 Specification: Domain and Application

**Proposed file:** `docs/specs/002-domain-and-application.md`

## Purpose and boundaries

Implement the domain and application behavior approved in `PLAN.md` within the existing single Maven module. Milestone 1 provides the schema and JPA entity shells. This milestone adds no persistence adapter, REST endpoint, Spring wiring, or schema change.

Dependencies remain inward: the domain uses only Java; application classes depend on the domain and one repository port, with no Spring or JPA types.

## Domain model and aggregate boundary

- **`Order`** is the aggregate root and the only entity. It has a server assigned `UUID`, opaque `customerId`, `CREATED` status, `Instant createdAt`, stored ISO currency code, 1–100 ordered lines, and a calculated total.
- **`OrderLine`** is an immutable value within the aggregate. It has a SKU, quantity, unit price, and calculated line total. It has no independent domain identity or lifecycle. Input order is preserved; a later persistence adapter will derive `line_number` from that order. Repeated SKUs are permitted.
- **`Money`** is an immutable value containing a `BigDecimal` amount and currency. Arithmetic requires matching currencies. Equality and `hashCode` use the currency and amount after accepted amounts have been normalized to the currency’s scale. `OrderStatus` contains `CREATED` for this increment.
- Customer IDs and SKUs remain strings. No wrapper types, general identifier hierarchy, or separate line repository are needed.
- Order creation and reconstruction defensively copy the supplied line collection. The aggregate exposes its lines through an unmodifiable view or immutable copy. Subsequent changes to a caller’s collection cannot change the order; callers cannot mutate its lines or totals.

### Invariants

- `customerId` is non-null, nonblank, and at most 100 characters; SKU is non-null, nonblank, and at most 64 characters. Both are preserved exactly as supplied, without trimming or external lookup.
- An order contains 1–100 non-null lines. Every quantity is an integer from 1 through 10,000.
- Unit prices are non-null and nonnegative; zero is valid. Every line uses the order currency. Line totals equal unit price × quantity; the order total equals the exact sum of line totals.
- IDs, timestamps, currency, lines, and calculated amounts cannot be null. Domain creation and reconstruction enforce these invariants before returning an `Order`. REST boundary validation in a later milestone will supplement these checks.

### Reconstruction of an existing order

The domain provides a reconstruction path for an already stored aggregate. It accepts the persisted UUID, customer ID, status, creation instant, currency, and lines in persisted line order. It uses those supplied historical values: it does not generate a new UUID or timestamp, apply the currency configured for new orders, or change the status. Only `CREATED` is valid under the currently approved model.

The reconstruction path also checks persisted line totals and order total against exact recalculation. Database scale 3 may add trailing zeroes; compare monetary values numerically after validating and normalizing them to the stored currency’s scale. Reject inconsistent or invalid stored data instead of silently correcting it. The future persistence adapter will read lines in `line_number` order and supply them to this domain path. This specification does not implement that adapter or mapping.

## Monetary and currency rules

- A new order uses one configured ISO currency, defaulting to USD when runtime configuration is added. The use case receives that currency as a constructor value; it does not read Spring configuration. Currency is stored on each order and used when reconstructing or reading it, so a later configuration change cannot reinterpret existing orders.
- Accept currencies whose Java ISO currency metadata specifies 0–3 minor digits. Reject unsupported codes or currencies outside that range when configuring the use case.
- Validate prices exactly with `BigDecimal`; never use floating point or rounding. Accept extra trailing zeroes, but reject any nonzero digit beyond the currency’s minor digits. Normalize valid domain amounts to that currency’s scale. Thus USD `1.2300` is valid and USD `1.231` is invalid; JPY `1.00` is valid and JPY `1.01` is invalid.
- Check each unit price, calculated line total, and order total against the nonnegative `numeric(19,3)` range: **0 through 9,999,999,999,999,999.999**. `BigDecimal` arithmetic itself does not overflow; values outside this storage range are invalid before a save is attempted. No intermediate rounding or silent truncation is allowed.

## Application contracts and flow

- `CreateOrder.execute(CreateOrderCommand)` accepts a customer ID and ordered line commands containing SKU, quantity, and `BigDecimal` unit price. It returns the created `Order`.
- `CreateOrder` receives `OrderRepository`, configured currency, `Clock`, and a standard Java UUID supplier through its constructor. It obtains one UUID and one `Instant`, creates and validates the aggregate, then calls `save` exactly once. Validation or calculation failure prevents the save. A future persistence adapter is responsible for saving the order and all lines atomically in one transaction.
- `GetOrder.execute(UUID id)` returns `Optional<Order>`. A null UUID throws `IllegalArgumentException`; a valid UUID absent from the repository returns `Optional.empty()`.
- The sole application port is `OrderRepository`, with `void save(Order order)` and `Optional<Order> findById(UUID id)`. `save` succeeds only when the whole aggregate is stored; it must not report a partially saved order. `findById` returns the complete aggregate, including lines in original order and its stored currency.
- Use cases are concrete classes. No use case interfaces, domain events, transaction port, clock port, or ID generator port are introduced.

### Failures

Invalid commands, aggregate values, or required null inputs fail with a clear `IllegalArgumentException`. A valid but missing order ID produces the normal empty result from `GetOrder`. Repository failures propagate to the caller; the application does not retry or disguise them. HTTP translation remains for the REST milestone: approved behavior is `400` for invalid input, `404` for an absent order, and a detail safe `500` for unexpected failures.

## Acceptance criteria and unit tests

1. **Creation:** Given valid customer and lines, when `CreateOrder` runs, then it returns a `CREATED` order with the supplied ID and instant, configured currency, preserved line order, exact line totals and order total, and passes that aggregate to `save` once.
2. **Reconstruction:** Given valid persisted values and lines supplied in line number order, when the aggregate is reconstructed, then it retains the original UUID, instant, `CREATED` status, stored currency, line order, and totals. An inconsistent persisted line total or order total fails reconstruction. Reconstruction does not invoke ID or time generation.
3. **Collection ownership:** Given a mutable input list, when an order is created or reconstructed and the caller later changes that list, then the order’s lines remain unchanged. Attempts to modify the collection exposed by the order fail; individual lines and monetary values cannot be mutated.
4. **Free orders:** Given zero unit prices, when an order is created, then zero line totals and a zero order total are valid.
5. **Bounds:** Test customer ID lengths 100 and 101, SKU lengths 64 and 65, line counts 0, 1, 100, and 101, and quantities 0, 1, 10,000, and 10,001. Test null and blank required values. Every invalid creation case fails before saving.
6. **Precision and equality:** Test valid and invalid fractional digits for representative currencies with 0, 2, and 3 minor digits, including trailing zeroes. Test currency mismatch in money arithmetic and unsupported configured currency precision. Test that numerically equivalent accepted amounts such as USD `1.2` and `1.200` produce equal `Money` values and equal hash codes after normalization; different amounts or currencies are unequal. No case rounds a nonzero fraction.
7. **Range:** Test the maximum representable amount and values just above it for unit price, line multiplication, and order sum. A creation failure leaves the repository untouched.
8. **Retrieval:** Given a stored order, when `GetOrder` runs, then it returns the complete order with its stored currency regardless of the currency configured for new orders. A null UUID throws `IllegalArgumentException` without calling the repository. A valid absent UUID returns empty. A repository failure propagates.
9. **Isolation and checks:** Domain and application tests use JUnit 5 and an in-memory fake or mock repository, fixed `Clock`, and deterministic UUID supplier. They require no Spring context or database. Run `mvn test`; run `mvn verify` before calling the eventual implementation complete, as required by `AGENTS.md`.

## Approval decisions and assumptions

Approval of this specification would confirm these resolutions of details left open by `PLAN.md`:

- Preserve customer IDs and SKUs verbatim; use Java `String.length()` for their limits. Do not trim, deduplicate SKUs, or validate them against external systems.
- Treat `OrderLine` as a value in input order, with its database line number assigned later by the adapter.
- Use Java `Currency` metadata for minor digits, `Clock` and a UUID supplier for deterministic tests, and `Optional<Order>` for a missing read.
- Normalize accepted monetary amounts to the currency’s minor digit scale while leaving database scale 3 as a persistence concern.
- Validate persisted monetary consistency during reconstruction rather than accepting or silently replacing inconsistent stored totals.

Tax, shipping, discounts, payment, inventory, cancellation, customer validation, authentication, REST behavior, persistence mapping, transactions, and infrastructure wiring remain outside Milestone 2.
