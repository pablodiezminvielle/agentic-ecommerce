# ADR 0003: Exact currency-aware monetary values

## Status

Implemented; documented retrospectively.

## Context

Callers provide unit prices. Line multiplication and order sums must be exact, fit PostgreSQL `numeric(19,3)`, and retain their meaning when the configured currency for new orders changes. The domain and application specification records the scale and reconstruction rules.

## Decision

`Money` holds `BigDecimal` and Java `Currency`. It accepts currencies with 0–3 minor digits, normalizes accepted values to that scale with `RoundingMode.UNNECESSARY`, and rejects negative amounts, excess nonzero fractions, currency mismatches, and values beyond the `numeric(19,3)` range. `OrderLine` multiplies prices; `Order` sums line totals. The configured currency applies to new orders, while each persisted order stores its currency and reconstruction checks stored totals.

## Alternatives

Retrospective comparisons, not recorded development deliberations: integer minor units could provide exact arithmetic but would need currency-dependent scaling and range handling; floating point would be simpler but unsuitable for these exact price rules. Neither is implemented.

## Consequences and trade-offs

Totals avoid silent rounding, trailing zeroes are accepted when numerically valid, and historical orders retain their currency. The design limits supported currencies to at most three minor digits and monetary values to the database column range. Currency metadata and exact-scale validation add rules callers must satisfy.
