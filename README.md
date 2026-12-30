# wallet-ledger-spring

A digital wallet backend. Customers hold wallets in several currencies (TRY, EUR, USD), top them
up, transfer money to each other and withdraw. Every movement is recorded in a **double-entry
ledger**, and a wallet's balance is always explainable from its ledger entries.

This is a portfolio project that shows production-style Java for a fintech backend: API only, no
frontend, no real money and no real identity provider.

**Stack:** Java 21 · Spring Boot 3 (Web, Validation, Data JPA, Security, Actuator) · PostgreSQL 16
with Flyway · Apache Kafka · Redis · Gradle (Kotlin DSL) · JUnit 5, Mockito, Testcontainers,
ArchUnit · MapStruct · springdoc-openapi · Docker Compose · GitHub Actions

## Run it

You need Docker. Nothing else has to be installed.

```bash
docker compose up --build
```

This starts PostgreSQL, Redis, Kafka and the application on <http://localhost:8080>. The
infrastructure is also published on host ports 15432 (PostgreSQL), 16379 (Redis) and 29092
(Kafka), chosen so they do not clash with locally installed services. With those containers
running you can also start the application from an IDE or with
`./gradlew bootRun --args=--spring.profiles.active=dev`; the defaults in `application.yml` point
at these ports.

| What                | Where                                              |
| ------------------- | -------------------------------------------------- |
| Swagger UI          | <http://localhost:8080/swagger-ui.html>            |
| OpenAPI document    | <http://localhost:8080/v3/api-docs>                |
| Health / readiness  | <http://localhost:8080/actuator/health/readiness>  |
| Metrics (admin)     | <http://localhost:8080/actuator/prometheus>        |

### Try it

Compose runs the app with the `dev` profile, which enables a **dev-only** token endpoint in place
of an identity provider. The examples use `curl` and `jq`.

```bash
BASE=http://localhost:8080

# 1. Get an admin token and create two customers
ADMIN=$(curl -s $BASE/dev/token -H 'Content-Type: application/json' \
  -d '{"subject":"admin","roles":["ADMIN"]}' | jq -r .accessToken)

ALICE=$(curl -s $BASE/api/v1/customers -H "Authorization: Bearer $ADMIN" \
  -H 'Content-Type: application/json' \
  -d '{"fullName":"Alice Example","email":"alice@example.test"}' | jq -r .id)
BOB=$(curl -s $BASE/api/v1/customers -H "Authorization: Bearer $ADMIN" \
  -H 'Content-Type: application/json' \
  -d '{"fullName":"Bob Example","email":"bob@example.test"}' | jq -r .id)

# 2. Customer tokens: the subject is the customer id
ALICE_TOKEN=$(curl -s $BASE/dev/token -H 'Content-Type: application/json' \
  -d "{\"subject\":\"$ALICE\",\"roles\":[\"CUSTOMER\"]}" | jq -r .accessToken)
BOB_TOKEN=$(curl -s $BASE/dev/token -H 'Content-Type: application/json' \
  -d "{\"subject\":\"$BOB\",\"roles\":[\"CUSTOMER\"]}" | jq -r .accessToken)

# 3. Each opens a EUR wallet; Alice tops hers up
ALICE_WALLET=$(curl -s $BASE/api/v1/customers/$ALICE/wallets -H "Authorization: Bearer $ALICE_TOKEN" \
  -H 'Content-Type: application/json' -d '{"currency":"EUR"}' | jq -r .id)
BOB_WALLET=$(curl -s $BASE/api/v1/customers/$BOB/wallets -H "Authorization: Bearer $BOB_TOKEN" \
  -H 'Content-Type: application/json' -d '{"currency":"EUR"}' | jq -r .id)

curl -s $BASE/api/v1/top-ups -H "Authorization: Bearer $ALICE_TOKEN" \
  -H 'Content-Type: application/json' \
  -d "{\"walletId\":\"$ALICE_WALLET\",\"amount\":100.00,\"currency\":\"EUR\"}"

# 4. Transfer. Run this twice: the second call returns the same transfer and moves nothing.
curl -si $BASE/api/v1/transfers -H "Authorization: Bearer $ALICE_TOKEN" \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: demo-transfer-1' \
  -d "{\"sourceWalletId\":\"$ALICE_WALLET\",\"targetWalletId\":\"$BOB_WALLET\",\"amount\":40.00,\"currency\":\"EUR\"}"

# 5. History (cursor paginated) and the Kafka-fed daily statement
curl -s "$BASE/api/v1/wallets/$ALICE_WALLET/transactions?limit=10" -H "Authorization: Bearer $ALICE_TOKEN"
curl -s "$BASE/api/v1/wallets/$ALICE_WALLET/statements" -H "Authorization: Bearer $ALICE_TOKEN"
```

## API overview

All endpoints are under `/api/v1`, require a bearer JWT and answer errors as RFC 7807 problem
details (`application/problem+json`) with a stable `code` and the request's `correlationId`.

| Method | Path                                    | Who            | Purpose                                   |
| ------ | --------------------------------------- | -------------- | ----------------------------------------- |
| POST   | `/customers`                            | admin          | Register a customer                       |
| GET    | `/customers/{id}`                       | owner, admin   | Read a customer                           |
| POST   | `/customers/{id}/wallets`               | owner, admin   | Open a wallet (one per currency)          |
| GET    | `/customers/{id}/wallets`               | owner, admin   | List wallets                              |
| GET    | `/wallets/{id}`                         | owner, admin   | Wallet with balance                       |
| GET    | `/wallets/{id}/transactions`            | owner, admin   | History, newest first, `cursor` + `limit` |
| GET    | `/wallets/{id}/statements`              | owner, admin   | Daily statements (read model)             |
| POST   | `/top-ups`                              | owner          | Money in                                  |
| POST   | `/withdrawals`                          | owner          | Money out                                 |
| POST   | `/transfers`                            | owner          | Transfer; requires `Idempotency-Key`      |
| GET    | `/transfers/{id}`                       | initiator, admin | Read a transfer                         |
| POST   | `/transfers/{id}/reversal`              | admin          | Reverse with compensating entries         |
| POST   | `/admin/reconciliation`                 | admin          | Run the reconciliation check now          |

## Architecture

The code is hexagonal (ports and adapters). Dependencies point inwards only, and ArchUnit tests
fail the build if they do not.

```
io.github.akuthan.walletledger
├── domain        Money, Wallet, LedgerTransaction, Transfer, events. Plain Java, no Spring.
├── application   Use cases (port.in), what they need from outside (port.out), services.
├── adapters
│   ├── web             REST controllers, DTOs, problem details, JWT security
│   ├── persistence     JPA entities and repositories, outbox, read-model SQL
│   ├── messaging       Outbox relay (producer) and statement projection (consumer)
│   ├── redis           Idempotency keys, rate limiter
│   ├── observability   Micrometer metrics
│   └── scheduling      Reconciliation job
└── config        Typed configuration properties and wiring
```

### A transfer, from request to Kafka event

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as TransferController
    participant Svc as TransferService
    participant Redis
    participant Tx as TransferExecutor
    participant DB as PostgreSQL
    participant Relay as OutboxRelay
    participant Kafka
    participant Proj as Statement projection

    Client->>API: POST /api/v1/transfers (JWT, Idempotency-Key)
    API->>Svc: transfer(command)
    Svc->>Redis: SET key PENDING NX EX 60
    alt key already completed
        Redis-->>Svc: DONE:transferId
        Svc-->>Client: 200 original result (Idempotent-Replayed: true)
    else key acquired
        Svc->>Tx: execute(command)
        rect rgb(235, 245, 255)
            note over Tx,DB: one database transaction
            Tx->>DB: lock customer row, then both wallet rows in id order
            Tx->>DB: check ownership, daily limits, funds
            Tx->>DB: INSERT ledger_transaction + DEBIT and CREDIT entries
            Tx->>DB: UPDATE wallet balances
            Tx->>DB: INSERT transfer (COMPLETED)
            Tx->>DB: INSERT outbox_event (TransferCompleted)
            DB-->>Tx: COMMIT (deferred trigger verifies debits = credits)
        end
        Svc->>Redis: SET key DONE:transferId EX 24h
        Svc-->>Client: 201 Created
    end

    loop every 500 ms
        Relay->>DB: SELECT unpublished ... FOR UPDATE SKIP LOCKED
        Relay->>Kafka: send(key = transferId, headers: event-id, event-type)
        Kafka-->>Relay: ack
        Relay->>DB: UPDATE outbox_event SET published_at
    end

    Kafka->>Proj: TransferCompleted (at-least-once)
    Proj->>DB: INSERT processed_event ON CONFLICT DO NOTHING
    alt first delivery
        Proj->>DB: upsert daily_statement (source out, target in)
    else duplicate
        Proj-->>Kafka: skip
    end
```

## Design decisions

### Double-entry ledger

Every movement is a `LedgerTransaction` made of at least two immutable `LedgerEntry` rows whose
debits equal their credits.

- Each wallet has its own ledger account. Wallets are liabilities of the platform, so a **credit
  increases** a wallet balance and a **debit decreases** it.
- Each currency has one **settlement account** that stands for money outside the platform. A
  top-up debits settlement and credits the wallet; a withdrawal does the opposite. That is why the
  whole ledger always sums to zero.
- The rule is enforced three times, on purpose:
  1. **Domain:** a `LedgerTransaction` cannot be constructed unless it balances.
  2. **Database:** a deferred constraint trigger re-checks debits = credits at commit, and
     `BEFORE UPDATE OR DELETE` triggers make ledger rows append-only. A bug or a manual SQL session
     cannot bypass the application rules.
  3. **After the fact:** the hourly reconciliation job re-verifies every transaction and compares
     each stored wallet balance with the balance derived from its entries, then logs and exposes
     mismatches as a metric (`wallet.reconciliation.mismatches`).
- `wallet.balance` is a cached projection of the ledger, kept so that reading a balance and
  checking funds does not have to sum entries. It carries a `CHECK (balance >= 0)`.
- Money is a `Money` value object: `BigDecimal` with the currency's scale plus an ISO 4217 code.
  Amounts with too many decimals are rejected, never rounded. Columns are `NUMERIC(19, 2)`.
- A **reversal** never edits anything. It posts a new `REVERSAL` transaction with every direction
  flipped, linked to the same transfer, and moves the transfer to `REVERSED`. If the recipient no
  longer has the money, the reversal is refused rather than overdrawing them.

### Locking strategy

Two simultaneous transfers from the same wallet must not both pass the funds check.

- Transfers use **pessimistic row locks** (`SELECT ... FOR UPDATE`). The loser of the race waits,
  then sees the updated balance and is rejected cleanly. Optimistic locking would work too, but
  under contention it turns into retries; for "check balance, then debit" waiting is simpler and
  predictable.
- **Fixed lock order** prevents deadlocks: first the initiating customer row, then (for reversals)
  the transfer row, then the wallet rows in **ascending id order**, whatever the direction of the
  transfer. A transfer A to B and a transfer B to A therefore lock in the same order.
- The customer row lock also serializes one customer's transfers, which makes the daily limit
  check (count and sum of today's transfers) race-free across that customer's wallets.
- Proof: `ConcurrentTransferIntegrationTest` fires 16 parallel transfers of 30.00 at a wallet
  holding 100.00 on a real PostgreSQL and asserts exactly three succeed; a second test runs 24
  opposing transfers at once and asserts none deadlock.

### Idempotency

`POST /transfers` requires an `Idempotency-Key` header, scoped to the calling customer.

- **Redis** is the fast path. `SET NX` claims the key atomically across instances. While the
  request runs the value is `PENDING` with a short TTL (so a crashed request cannot block the key
  forever); a concurrent duplicate gets `409 request-in-progress`. Afterwards the value is
  `DONE:<transferId>` for 24 hours.
- **PostgreSQL** is the source of truth. `transfer` has `UNIQUE (initiator_customer_id,
  idempotency_key)`, and the service looks the key up there too. If Redis loses the key, a replay
  is still answered from the database and money still cannot move twice.
- A replay returns the original result, including business rejections: a transfer that failed for
  insufficient funds is stored as `FAILED` and replays as the same `422`.
- The same key with a **different payload** is a client bug and is answered with
  `422 idempotency-key-reuse`.
- The key is marked done only after the database transaction has committed; if execution throws,
  the key is released so the client can retry.

### Transactional outbox

Publishing to Kafka inside a database transaction is not atomic: either can succeed without the
other.

- Use cases call `DomainEventPublisher.publish(event)`, which only **inserts a row into
  `outbox_event` in the same transaction** as the ledger entries. It demands an existing
  transaction (`Propagation.MANDATORY`).
- A separate `OutboxRelay` polls unpublished rows with `FOR UPDATE SKIP LOCKED` (several instances
  can run side by side), sends them to Kafka keyed by aggregate id, waits for the broker's
  acknowledgement and only then sets `published_at`.
- That gives **at-least-once** delivery, so consumers must be idempotent. The statement projection
  inserts the event id into `processed_event` in the same transaction as the read-model update; a
  redelivered message hits the primary key and is skipped.
- Trade-off: polling adds up to one poll interval of latency and the read model is eventually
  consistent. Change data capture would remove the polling but adds infrastructure.

### Other choices worth knowing

- **Sealed types** model closed sets: `TransferState` (each state carries only the data that
  exists in it), `DomainEvent`, `IdempotencyState` and the exception hierarchies. The HTTP error
  mapping is an exhaustive `switch`, so a new exception type does not compile until it has a
  status code.
- **Authorization** is split: coarse rules (role per endpoint) in the security configuration,
  ownership rules ("only your own wallets") in the use cases, where they cannot be forgotten by a
  new controller.
- **Daily limits** (`wallet.limits.*`) cap the number and the total amount of completed outgoing
  transfers per customer per UTC day. Rejected attempts do not count.
- **Observability:** JSON logs (ECS format) with a `correlationId` per request (taken from
  `X-Correlation-Id` or generated, echoed in the response and in every problem body); Micrometer
  counters and a timer for transfers by outcome, currency and reason; liveness and readiness
  probes (readiness includes database and Redis).
- **Rate limiting:** a fixed-window counter in Redis per authenticated subject (or IP), answered
  with `429` and `Retry-After`.

## Configuration

Everything is set through `application.yml` and environment variables. The repository contains
only example values for a local setup.

| Property                             | Default            | Meaning                                    |
| ------------------------------------ | ------------------ | ------------------------------------------ |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | local example    | PostgreSQL connection                      |
| `REDIS_HOST`, `REDIS_PORT`           | `localhost`, 16379 | Redis                                      |
| `KAFKA_BOOTSTRAP_SERVERS`            | `localhost:29092`  | Kafka                                      |
| `wallet.limits.daily-transfer-count` | 20                 | Completed transfers per customer per day   |
| `wallet.limits.daily-transfer-amount.<CUR>` | per currency | Total transferred per customer per day    |
| `wallet.idempotency.result-ttl`      | 24h                | How long Redis remembers a finished key    |
| `wallet.rate-limit.requests-per-minute` | 120             | API calls per caller per minute            |
| `wallet.outbox.poll-interval-ms`     | 500                | Outbox relay polling interval              |
| `wallet.reconciliation.cron`         | hourly             | Reconciliation schedule                    |

Outside the `dev` profile there is no token endpoint and no signing key. Point the service at a
real issuer with `spring.security.oauth2.resourceserver.jwt.jwk-set-uri`; tokens need a `sub`
(the customer id) and a `roles` claim (`CUSTOMER`, `ADMIN`).

## Tests

```bash
./gradlew build          # compile, Spotless check, all tests
./gradlew test           # tests only
./gradlew spotlessApply  # fix formatting
```

Requirements: JDK 21 and a running Docker daemon. Integration tests start PostgreSQL, Kafka and
Redis with Testcontainers; nothing is mocked at that level.

| Concern                                   | Test                                             |
| ----------------------------------------- | ------------------------------------------------ |
| Double-entry invariant                    | `LedgerTransactionTest`, `LedgerIntegrityIntegrationTest` |
| Idempotent replay                         | `TransferApiIntegrationTest`, `TransferServiceTest` |
| Concurrent overdraw attempt, deadlocks    | `ConcurrentTransferIntegrationTest`              |
| Reversal with compensating entries        | `TransferReversalIntegrationTest`                |
| Daily limit                               | `DailyLimitIntegrationTest`, `DailyLimitPolicyTest` |
| Outbox publishing, duplicate Kafka message | `OutboxIntegrationTest`                         |
| Access to another customer's wallet denied | `AccessControlIntegrationTest`                  |
| Reconciliation                            | `ReconciliationIntegrationTest`                  |
| Cursor pagination                         | `TransactionHistoryIntegrationTest`              |
| Hexagonal layering                        | `ArchitectureTest` (ArchUnit)                    |

CI (GitHub Actions) runs the Spotless check, the build and all tests on every pull request.

## Notes for readers coming from C#/.NET

| Spring / Java                                   | ASP.NET Core / .NET                              | Notes |
| ----------------------------------------------- | ------------------------------------------------ | ----- |
| Spring DI: `@Service`, `@Component`, `@Bean`, constructor injection | Built-in DI: `services.AddScoped<>()`, constructor injection | Spring finds beans by classpath scanning and annotations instead of explicit registration in `Program.cs`. Beans are singletons by default; there is no per-request scope by default as with `AddScoped`. `@Configuration` classes with `@Bean` methods are the closest thing to registration code. |
| `@ConfigurationProperties` records              | `IOptions<T>` bound from `appsettings.json`      | `application.yml` plays the role of `appsettings.json`; profiles (`application-dev.yml`) match `appsettings.Development.json`. |
| JPA / Hibernate, Spring Data repositories       | EF Core, `DbContext`, `DbSet<T>`                 | The `EntityManager` is the `DbContext` (unit of work, change tracking, first-level cache). JPQL replaces LINQ and is checked at startup, not at compile time. Spring Data derives queries from method names. Here the JPA entities are separate classes from the domain model, where EF Core projects often map the domain types directly. |
| Flyway SQL migrations                           | EF Core migrations                               | Hand-written, versioned SQL files rather than generated C# migration classes; Hibernate only validates the schema. |
| `@Transactional`                                | `TransactionScope` / `DbContext.Database.BeginTransaction()` | Declarative and proxy-based: the transaction starts when the method is called *through the Spring bean* and commits when it returns, rolling back on unchecked exceptions. Calling a `@Transactional` method from the same class bypasses the proxy, which is why `TransferService` delegates to a separate `TransferExecutor`. Like an ambient `TransactionScope`, it propagates to everything called inside. |
| Spring Security filter chain, `SecurityFilterChain` bean | Authentication/authorization middleware, `AddAuthentication().AddJwtBearer()`, policies | Both are a pipeline in front of the controllers. `oauth2ResourceServer().jwt()` is `AddJwtBearer()`; `hasRole("ADMIN")` on a request matcher is `[Authorize(Roles = "Admin")]` or a policy. `JwtAuthenticationToken` in a controller is the `ClaimsPrincipal` (`User`). |
| `@RestController`, `@RequestBody`, `@Valid`     | `[ApiController]`, `[FromBody]`, data annotations | Bean Validation annotations (`@NotNull`, `@Positive`) are the data annotations. `ProblemDetail` + `@RestControllerAdvice` correspond to `ProblemDetails` + exception-handling middleware. |
| Java `record`                                   | C# `record`                                      | Same idea. Java records are always immutable and have no `with` expression, hence methods like `wallet.credit(...)` that return a new instance. |
| Sealed interfaces + pattern-matching `switch`   | Closed class hierarchies + `switch` expressions  | Java checks exhaustiveness over the permitted subtypes at compile time. |
| `Optional<T>`                                   | Nullable reference types (`T?`)                  | Java has no compiler-enforced nullability, so absence is made explicit in return types. |
| `@Scheduled`, `@KafkaListener`                  | `BackgroundService` / `IHostedService`           | The outbox relay and the consumer would be hosted services in .NET. |
| Actuator, Micrometer                            | Health checks, `System.Diagnostics.Metrics` / OpenTelemetry | `/actuator/health/readiness` corresponds to `MapHealthChecks("/health/ready")`. |
| MapStruct                                       | Mapperly / AutoMapper                            | MapStruct generates plain mapping code at compile time (like Mapperly), no reflection at runtime. |
| Gradle (`build.gradle.kts`)                     | MSBuild (`.csproj`) + NuGet                      | `./gradlew build` is `dotnet build` + `dotnet test`; the wrapper pins the build tool version. |
| Testcontainers, ArchUnit                        | Testcontainers for .NET, NetArchTest             | Same approach in both ecosystems. |

## What is deliberately left out

- Cross-currency transfers and FX: source and target wallet must have the same currency.
- A real identity provider, customer self-registration and KYC.
- Real payment rails: top-ups and withdrawals post against an internal settlement account.
- Fees, holds/authorizations, scheduled transfers, partial reversals.
- Idempotency keys for top-ups and withdrawals (only transfers have them).
- Kafka dead-letter topic, schema registry, and outbox cleanup of published rows.
- Distributed tracing and dashboards.
