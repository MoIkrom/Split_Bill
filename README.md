# Split Bill API

A Spring Boot REST API for managing shared expenses in a group (a trip, a team lunch, a shared flat) and working out
who owes whom.

| | |
|---|---|
| **GitHub username** | `moikrom` |
| **service_charge_pct** | **6** (`"moikrom"` → 109+111+105+107+114+111+109 = 766, `766 % 10 = 6`) |
| **service_charge_amount** | 6 % of the group's total expenses, rounded half-up to 2 decimals |

Both fields are returned by every settlement response. They are computed in code from `app.github-username`
(`application.properties`) by `ServiceCharge` - nothing is hardcoded.

Stack: Java 17+ (bytecode level 17, Docker image runs on 21), Spring Boot 3.3, Maven. All money is `BigDecimal`.

## Build and run

**With Docker** (multi-stage build, listens on port **8080**):

```bash
docker build -t bill-splitter .
docker run --rm -p 8080:8080 bill-splitter
```

**With Maven** (needs JDK 17+ and Maven 3.9+):

```bash
mvn spring-boot:run          # http://localhost:8080
mvn test                     # unit + integration tests
mvn package && java -jar target/*.jar
```

## Endpoints

| Method | Path | Description |
|---|---|---|
| POST | `/api/groups` | Create a group with a name and participants |
| GET | `/api/groups/{groupId}` | Get a group |
| POST | `/api/groups/{groupId}/expenses` | Add an expense (who paid, how much, who it was for) |
| GET | `/api/groups/{groupId}/expenses` | List expenses |
| POST | `/api/groups/{groupId}/payments` | Record that someone paid back (part of) what they owe |
| GET | `/api/groups/{groupId}/payments` | List payments |
| GET | `/api/groups/{groupId}/settlement` | Balances + who should pay whom + service charge |
| GET | `/api/groups/{groupId}/activity` | Audit trail: everything that happened, oldest first |

JSON uses `snake_case` everywhere (`paid_by`, `split_type`, `service_charge_pct`, ...). Errors are RFC 7807
problem responses: `400` invalid input, `404` unknown group, `409` a payment that doesn't fit the outstanding debt.

## Example requests

The examples use `jq` to keep the group id in a variable; without it, copy the `id` from the first response.

```bash
# 1. Create a group
GROUP_ID=$(curl -s -X POST localhost:8080/api/groups \
  -H 'Content-Type: application/json' \
  -d '{"name": "Bali Trip", "participants": ["Alice", "Bob", "Carol"]}' | jq -r .id)

# 2. Get the group
curl -s localhost:8080/api/groups/$GROUP_ID

# 3. Add expenses - one per split type
#    EQUAL (default): split between everyone ...
curl -s -X POST localhost:8080/api/groups/$GROUP_ID/expenses \
  -H 'Content-Type: application/json' \
  -d '{"description": "Villa", "paid_by": "Alice", "amount": 300.00}'

#    ... or only between some people
curl -s -X POST localhost:8080/api/groups/$GROUP_ID/expenses \
  -H 'Content-Type: application/json' \
  -d '{"description": "Beer", "paid_by": "Bob", "amount": 40.00, "split_among": ["Bob", "Carol"]}'

#    PERCENTAGE: percentages must add up to 100
curl -s -X POST localhost:8080/api/groups/$GROUP_ID/expenses \
  -H 'Content-Type: application/json' \
  -d '{"description": "Dinner", "paid_by": "Carol", "amount": 100.00, "split_type": "PERCENTAGE",
       "splits": {"Alice": 50, "Bob": 30, "Carol": 20}}'

#    EXACT: amounts must add up to the expense amount
curl -s -X POST localhost:8080/api/groups/$GROUP_ID/expenses \
  -H 'Content-Type: application/json' \
  -d '{"description": "Taxi", "paid_by": "Bob", "amount": 50.00, "split_type": "EXACT",
       "splits": {"Alice": 10, "Bob": 15, "Carol": 25}}'

# 4. List expenses
curl -s localhost:8080/api/groups/$GROUP_ID/expenses

# 5. Settlement summary
curl -s localhost:8080/api/groups/$GROUP_ID/settlement

# 6. Record a payment (Bob pays Alice back)
curl -s -X POST localhost:8080/api/groups/$GROUP_ID/payments \
  -H 'Content-Type: application/json' \
  -d '{"from": "Bob", "to": "Alice", "amount": 50.00, "note": "bank transfer"}'

# 7. List payments
curl -s localhost:8080/api/groups/$GROUP_ID/payments

# 8. Audit trail
curl -s localhost:8080/api/groups/$GROUP_ID/activity
```

Settlement response for just the first three expenses (Villa, Beer, Dinner):

```json
{
  "group_id": "…",
  "total_spent": 440.00,
  "service_charge_pct": 6,
  "service_charge_amount": 26.40,
  "balances": { "Alice": 150.00, "Bob": -110.00, "Carol": -40.00 },
  "transfers": [
    { "from": "Bob",   "to": "Alice", "amount": 110.00 },
    { "from": "Carol", "to": "Alice", "amount": 40.00 }
  ],
  "summary": [ "Bob owes Alice 110.00", "Carol owes Alice 40.00" ]
}
```

`balances`: positive = still owed money, negative = still owes money. After Bob records a payment of 110.00,
the settlement only contains `Carol owes Alice 40.00`.

## Design decisions

- **Money is `BigDecimal` with scale 2 everywhere** - no `float`/`double`. Inputs with more than 2 decimals are rejected
  rather than silently rounded.
- **No lost cents.** Equal and percentage splits use the "largest remainder" method in exact `BigDecimal` arithmetic:
  everyone gets their share rounded down to the cent, and the leftover cents go to whoever lost the most to rounding
  (ties alphabetical, so output is deterministic). 100.00 split three ways is 33.34 / 33.33 / 33.33, and shares
  always add up to exactly the expense amount.
- **Three split strategies** (`EQUAL`, `PERCENTAGE`, `EXACT`), all validated: percentages must sum to 100, exact amounts
  must sum to the expense amount, everyone must be in the group, no mixing of fields from different strategies.
- **Settlement from net balances.** Each person's balance is what they paid minus what they owe (plus/minus recorded
  payments). Then a greedy pass matches the person who owes the most with the person who is owed the most. That gives at
  most *n − 1* transfers and collapses chains (A paid for B, B paid for C → just C pays A).
- **Payments** are recorded as adjustments to net balances, and the settlement is recomputed. A payment is rejected
  (`409`) if it exceeds what the payer still owes or what the receiver is still owed.
- **Audit trail.** Expenses and payments are immutable, append-only records with a creation timestamp (from an injected
  `Clock`, so it's testable). `/activity` merges them into one timeline.
- **Service charge is informational.** The assignment asks for the two fields in the settlement response; I did not add
  the charge to anyone's balance, so "who owes whom" is unaffected by it.
- **Structure.** The maths (`SplitCalculator`, `SettlementCalculator`, `ServiceCharge`) is plain Java with no Spring
  dependency, so it is easy to test. `GroupService` validates and stores, the controller only maps HTTP.
- **Storage** is in memory (`ConcurrentHashMap`) to keep the exercise self-contained. Writes that must be consistent
  (adding a payment after checking balances) are synchronised per group.

## Tests

`mvn test` runs:

- `SettlementCalculatorTest` - simple case, mutual debts cancelling, chain collapsing, payments and partial payments, and
  randomised scenarios checking that balances sum to zero, the suggested transfers settle everyone, and there are at most
  *n − 1* of them.
- `SplitCalculatorTest` - every split type, validation failures, and a randomised check that shares always sum to the total.
- `ServiceChargeTest` - the assignment's `johndoe47` example, `moikrom`, case-insensitivity, rounding.
- `SplitBillApiTest` - end-to-end through HTTP: settlement fields, all split types, payments (including `409` cases),
  activity log, and `400`/`404` handling.

## Limitations and what I'd do next

- In-memory storage: data is lost on restart (next step: Spring Data JPA behind `GroupService`).
- No authentication, and a single implicit currency.
- No way to correct a mistaken expense. Since records are append-only, the right fix is a reversing entry or a
  "voided" flag that keeps the audit trail intact.
- Greedy settlement does not always find the mathematically smallest number of transfers (see below).
- Expense categories with per-category summaries would be a small addition: a `category` on `Expense` and a group-by.

## Submission question

**What was the hardest design decision you made while building this, and what trade-off did you accept?**

The hardest decision was how to model payments. The "who pays whom" list is derived from net balances rather than stored
as fixed debts, so a payment can't be attached to one specific line of it; instead I record it as an adjustment to both
people's balances and recompute the settlement. The trade-off is that one payment can change the suggested transfers for
other people, and I had to restrict payments to at most what the payer still owes and the receiver is still owed so that
nobody's balance flips sign.
