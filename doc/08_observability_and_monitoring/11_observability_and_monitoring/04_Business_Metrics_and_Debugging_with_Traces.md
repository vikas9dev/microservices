# Business Metrics and Debugging with Traces

> [!NOTE]  
> 📖 **CONCEPT + PROCESS** — custom business metrics with a Micrometer `MeterRegistry` counter in accounts, cards and loans, then how to find one failed request by its trace id.  
> ⬅️ Previous: [Instrumenting Services and Distributed Tracing](03_Instrumenting_Services_and_Distributed_Tracing.md)  
> ➡️ Next: [Grafana Dashboards, Alerting and Docker Compose](05_Grafana_Dashboards_Alerting_and_Docker_Compose.md)

> 💡 **The repo has all this code.** The counters are in `accounts/.../service/AccountService.java`, `cards/.../service/CardsService.java` and `loans/.../service/LoansService.java`. The trace id filter is `gatewayserver/.../filters/TraceIdResponseFilter.java`.

## Contents

1. [Free Metrics vs Business Metrics](#1--free-metrics-vs-business-metrics)
2. [MeterRegistry and the Counter](#2--meterregistry-and-the-counter)
3. [Dimensional Metrics with Tags](#3--dimensional-metrics-with-tags)
4. [The Counter in AccountService](#4--the-counter-in-accountservice)
5. [Cards and Loans Use the Same Pattern](#5--cards-and-loans-use-the-same-pattern)
6. [Check the Metrics in the Actuator and Grafana](#6--check-the-metrics-in-the-actuator-and-grafana)
7. [The Debugging Problem](#7--the-debugging-problem)
8. [TraceIdResponseFilter in the Gateway](#8--traceidresponsefilter-in-the-gateway)
9. [Debug a Request with the Trace Id](#9--debug-a-request-with-the-trace-id)
10. [Course vs Repo](#10--course-vs-repo)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 💼 Free Metrics vs Business Metrics

So far, every metric came **for free**. Spring Boot and Micrometer create them with no code from us:

- JVM (Java Virtual Machine) memory and threads
- HTTP request count and timings
- database connection pool use

These are **technical** numbers. They cannot answer **business** questions like these:

- How many accounts did we create today?
- How many loans were updated this hour?
- How many cards were deleted this week?

No framework can know these numbers. Only our code knows what "create an account" means. So we record them ourselves, with **custom metrics**.

| Kind | Who creates it | Example |
|---|---|---|
| Technical metric | Spring Boot + Micrometer, automatically | `http.server.requests`, `jvm.memory.used` |
| Business metric | Our code, with `MeterRegistry` | `accounts.operations` with `operation=created` |

---

## 2. 📒 MeterRegistry and the Counter

### MeterRegistry

`MeterRegistry` (package `io.micrometer.core.instrument`) is the central place where every metric of the application is written down. Think of it as one notebook for all metrics.

- Spring Boot already creates a `MeterRegistry` bean. We do not build it. We only ask for it.
- Micrometer is a **facade** (one API over many metric systems). Whatever we write into the registry goes out with the built-in metrics.
- In this repo, metrics leave the service over OTLP (OpenTelemetry Protocol). They are pushed to `management.otlp.metrics.export.url` every `step: 10s` (set in note 3).

So a new counter needs **no extra wiring**. It appears in Grafana next to the built-in metrics.

```mermaid
flowchart LR
    S["AccountService<br/>counter().increment()"] --> R["MeterRegistry<br/>(Spring bean)"]
    R -->|"OTLP push<br/>every 10 s"| L["grafana-lgtm<br/>:4318/v1/metrics"]
    L --> P["Metrics store<br/>(Prometheus data source)"]
    P --> G["Grafana<br/>accounts_operations_total"]

    classDef code fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef reg fill:#0891B2,stroke:#0891B2,color:#fff
    classDef wire fill:#D97706,stroke:#D97706,color:#fff
    classDef store fill:#059669,stroke:#059669,color:#fff
    classDef ui fill:#2563EB,stroke:#2563EB,color:#fff
    class S code
    class R reg
    class L wire
    class P store
    class G ui
```

> 💡 **LGTM** = Loki (logs), Grafana (UI), Tempo (traces), Mimir (metrics). The course says the M is Mimir, a long-term store that speaks the Prometheus language. In Grafana the metrics data source is named **Prometheus**, and you query it with PromQL (Prometheus Query Language).

### The counter

A **counter** is the simplest metric. It is a number that **only goes up**. It never goes down.

```java
meterRegistry.counter("accounts.operations", "operation", "created").increment();
```

| Part | Meaning |
|---|---|
| `"accounts.operations"` | The metric name. Lowercase words joined by dots. This is Micrometer's naming style |
| `"operation", "created"` | One **tag**: key `operation`, value `created`. Tags come as key-value pairs, so the count of these arguments is always even |
| `.increment()` | Adds 1 to the counter |

Micrometer changes the dot name into the format each backend wants. For a Prometheus-style store, `accounts.operations` becomes `accounts_operations_total` (counters get the `_total` suffix).

### "Do we create a new counter on every call?"

No. Micrometer finds a counter by its **name plus its tags**.

1. The first call with `accounts.operations` + `operation=created` creates the counter.
2. Every later call with the same name and tags returns **the same counter**.
3. `increment()` then adds 1 to it.

So calling `meterRegistry.counter(...)` inside the method on every request is safe and normal. You do not need to store the counter in a field.

---

## 3. 🏷️ Dimensional Metrics with Tags

Why not three metrics, like `accounts.created`, `accounts.updated` and `accounts.deleted`?

Because **one metric with a tag** is more flexible. This is called a **dimensional metric**: one name, split by a dimension (here, `operation`).

| Question in Grafana | One metric + tag | Three separate metrics |
|---|---|---|
| Total of all operations | Sum over `operation` | Add three metrics by hand |
| Created vs updated vs deleted, side by side | Group by `operation` | Three queries |
| Only deletions | Filter `operation="deleted"` | Pick one metric |
| A new operation later (for example `closed`) | Just a new tag value | A new metric name |

Think of a spreadsheet. Instead of three sheets, you keep one sheet with a column called `operation`. Then you can group, filter and total that column any way you like.

> ⚠️ **Keep tag values few and fixed.** `operation` has only three values. Never put a mobile number or an account number in a tag. Each new value creates a new time series, and the metrics store grows without limit (this is called high cardinality).

The repo also adds one tag to **every** metric of a service, from `application.yml`:

```yaml
management:
  metrics:
    tags:
      application: ${spring.application.name}
```

So `accounts_operations_total` also carries `application="accounts"`. The Grafana dashboard filters by this tag (see note 5).

---

## 4. 🏦 The Counter in AccountService

`AccountService` uses Lombok `@RequiredArgsConstructor`. So one new `final` field is enough. Spring injects the registry through the constructor.

```java
@Service
@RequiredArgsConstructor
public class AccountService {

    private static final Logger logger = LoggerFactory.getLogger(AccountService.class);

    private final AccountRepository accountRepository;

    private final CustomerRepository customerRepository;

    // Business metric: counter "accounts.operations" with tag operation=created/updated/deleted.
    // It goes to Prometheus (Mimir) over OTLP, so Grafana can chart how many accounts change.
    private final MeterRegistry meterRegistry;
```

### Create

The counter goes up **only after** the account is saved:

```java
public void createAccount(CustomerDTO customerDTO) {
    Customer customer = CustomerMapper.mapToCustomer(customerDTO, new Customer());
    Optional<Customer> optionalCustomer = customerRepository.findByMobileNumber(customer.getMobileNumber());
    if (optionalCustomer.isPresent()) {
        logger.warn("Customer already registered with mobileNumber: {}", customer.getMobileNumber());
        throw new CustomerAlreadyExistsException(
            "Customer already exists with mobile number " + customer.getMobileNumber());
    }
    Customer savedCustomer = customerRepository.save(customer);
    Account newAccount = accountRepository.save(createNewAccount(savedCustomer));
    logger.debug("Created new account with accountNumber: {} for customerId: {}",
        newAccount.getAccountNumber(), savedCustomer.getCustomerId());
    meterRegistry.counter("accounts.operations", "operation", "created").increment();
}
```

If the customer already exists, the method throws. The counter line never runs.

### Update — the repo difference

```java
public boolean updateAccount(CustomerDTO customerDTO) {
    boolean isUpdated = false;
    AccountDTO accountDTO = customerDTO.getAccountDTO();
    if (accountDTO != null) {
        logger.debug("Updating account with accountNumber: {}", accountDTO.getAccountNumber());
        Account account = accountRepository.findById(accountDTO.getAccountNumber())
            .orElseThrow(() -> new ResourceNotFoundException("Account",
                "accountNumber",
                String.valueOf(accountDTO.getAccountNumber())));
        AccountMapper.mapToAccount(accountDTO, account);
        account = accountRepository.save(account);

        Long customerId = account.getCustomerId();
        Customer customer = customerRepository.findById(customerId)
            .orElseThrow(() -> new ResourceNotFoundException("Customer", "customerId", String.valueOf(customerId)));
        CustomerMapper.mapToCustomer(customerDTO, customer);
        customerRepository.save(customer);
        isUpdated = true;
        // The course counts every update call; here only a real update is counted.
        meterRegistry.counter("accounts.operations", "operation", "updated").increment();
    }
    return isUpdated;
}
```

> 💡 **Course vs repo:** the course puts the counter line just before `return isUpdated;`. Then a request with no `accountDTO` still counts as "updated", even though nothing changed and the API answers 500. The repo puts the line **inside** the `if`, right after `isUpdated = true;`. So the counter goes up only when an update really happened.

### Delete

```java
public boolean deleteAccount(String mobileNumber) {
    Customer customer = customerRepository.findByMobileNumber(mobileNumber)
        .orElseThrow(() -> new ResourceNotFoundException("Customer", "mobileNumber", mobileNumber));
    accountRepository.deleteByCustomerId(customer.getCustomerId());
    customerRepository.deleteById(customer.getCustomerId());
    logger.debug("Deleted account and customer records for customerId: {}", customer.getCustomerId());
    meterRegistry.counter("accounts.operations", "operation", "deleted").increment();
    return true;
}
```

### The rule: count only success

| Place of `increment()` | Result |
|---|---|
| After the save or delete | ✅ Counts only real, successful operations |
| At the top of the method | ❌️ Counts failed attempts too. The number is wrong |
| Before `return` when the method can return `false` | ❌️ Counts calls that did nothing (the course's update case) |

A metric that counts failures as success gives the business a wrong number. Always place the `increment()` on purpose.

---

## 5. 💳 Cards and Loans Use the Same Pattern

Only the **metric name** changes. The tag key and the three tag values stay the same.

| Service | Class | Metric name | Tag values |
|---|---|---|---|
| accounts | `AccountService` | `accounts.operations` | `created`, `updated`, `deleted` |
| cards | `CardsService` | `cards.operations` | `created`, `updated`, `deleted` |
| loans | `LoansService` | `loans.operations` | `created`, `updated`, `deleted` |

Each class gets the same field:

```java
// Business metric: counter "cards.operations" with tag operation=created/updated/deleted.
private final MeterRegistry meterRegistry;
```

Cards, create (loans is the same with `loans.operations`):

```java
public void createCard(String mobileNumber) {
    Optional<Cards> optionalCards = cardsRepository.findByMobileNumber(mobileNumber);
    if (optionalCards.isPresent()) {
        logger.warn("Card already registered with mobileNumber: {}", mobileNumber);
        throw new CardAlreadyExistsException("Card already registered with given mobileNumber " + mobileNumber);
    }
    Cards newCard = cardsRepository.save(createNewCard(mobileNumber));
    logger.debug("Created new card with cardNumber: {} for mobileNumber: {}",
        newCard.getCardNumber(), mobileNumber);
    meterRegistry.counter("cards.operations", "operation", "created").increment();
}
```

Loans, update:

```java
public Boolean updateLoan(LoansDto loansDto) {
    Loans loans = loansRepository.findByMobileNumber(loansDto.getMobileNumber())
        .orElseThrow(() -> new ResourceNotFoundException("Loan", "mobileNumber", loansDto.getMobileNumber()));
    LoansMapper.mapToLoans(loansDto, loans);
    loansRepository.save(loans);
    logger.debug("Updated loan with loanNumber: {}", loansDto.getLoanNumber());
    meterRegistry.counter("loans.operations", "operation", "updated").increment();
    return true;
}
```

In cards and loans, update and delete either throw `ResourceNotFoundException` or succeed. So a counter line after the save is already "success only". No extra `if` is needed.

> 💡 **Why the same pattern everywhere?** When every service uses `<service>.operations` + `operation=<verb>`, dashboards are easy to predict and easy to build. The dashboard in note 5 has three panels built the same way.

---

## 6. 🔍 Check the Metrics in the Actuator and Grafana

### The demo

1. Build and restart accounts, cards and loans. Then restart the gateway.
2. The databases are in-memory (H2), so the restart clears all data.
3. Create one account, one card and one loan for `1234567890`.
4. Create the same three again for a second mobile number.

Now each `created` counter should be **2**.

### Step 1 — the Actuator

Every service exposes all Actuator endpoints (`management.endpoints.web.exposure.include: "*"`).

| Service | URL |
|---|---|
| accounts | `http://localhost:8080/actuator/metrics/accounts.operations` |
| loans | `http://localhost:8090/actuator/metrics/loans.operations` |
| cards | `http://localhost:9000/actuator/metrics/cards.operations` |

Tip: open `/actuator/metrics` first and search for `accounts` to see the name. In the demo, each response shows the tag `operation` with the value `created`, and a count of **2**.

### Step 2 — Grafana Metrics Drilldown

In Grafana, go to **Drilldown → Metrics** and open `accounts_operations`.

The graph does **not** show 2. It shows a tiny number like `0.004`. This confuses almost everyone the first time.

| What you see | What it means |
|---|---|
| `0.004` on the graph | A **rate**, not the total |
| Legend "sum of rate" | The view wraps the counter in the PromQL `rate()` function |
| `c/s` on the axis | Counts per second |

So the graph shows **how fast** accounts were created per second. Two accounts in a few minutes is a very small rate. The metric is fine.

To see the plain total, query the counter directly, or build your own panel. The dashboard in note 5 does this:

```promql
sum by (operation) (max_over_time(accounts_operations_total{application=~"$app"}[30s]))
```

> ⚠️ **Custom metric not in the list?** The Drilldown page loads metrics in parts (the demo showed 147 loaded at first). Scroll to the bottom and load the rest. Then `cards_operations_total` and `loans_operations_total` appear too.

> 📜 **Older course version.** The old version pulled metrics. Each service added `micrometer-registry-prometheus` and exposed `/actuator/prometheus`. A separate Prometheus container scraped that endpoint on a schedule from its own config file. Now each service **pushes** its metrics over OTLP to the single `grafana-lgtm` container every 10 s. There is no scrape config and no Prometheus container to run. The `MeterRegistry` code is the same in both versions.

---

## 7. 🪡 The Debugging Problem

A real support case:

1. A user clicks a button in the PeopleBank app. Something fails.
2. The user calls support: "Your app is broken."
3. Support asks: "When? What did you click? What was the error?"
4. The user says: "I don't know. It just failed."

Now the developer must find **one failed request out of thousands**. It went through the gateway, accounts, loans and cards. This is a needle in a haystack.

We already have the answer: the **trace id**. Every request gets a unique trace id from OpenTelemetry (note 3). It is in every log line (`[traceId=...,spanId=...]`) and in every span.

**The idea:** give the trace id back to the client, in a response header. Then:

- the app (or the user) copies the trace id into the support ticket;
- the developer pastes it into Grafana;
- Grafana shows the exact request, every service it touched and every log line.

We do not search for the needle any more. The needle tells us where it is.

```mermaid
flowchart LR
    U["Client<br/>gets X-Trace-Id"] --> T["Support ticket<br/>with the trace id"]
    T --> D["Developer"]
    D --> TR["Grafana Traces<br/>search by trace id"]
    TR --> SP["All spans<br/>gateway, accounts, ..."]
    SP --> LG["Related logs<br/>same traceId"]

    classDef user fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef ticket fill:#D97706,stroke:#D97706,color:#fff
    classDef dev fill:#0891B2,stroke:#0891B2,color:#fff
    classDef grafana fill:#059669,stroke:#059669,color:#fff
    class U user
    class T ticket
    class D dev
    class TR,SP,LG grafana
```

> 💡 The trace id **replaces** the hand-made correlation id of part 06. The old `RequestTraceFilter`, `ResponseTraceFilter` and `FilterUtility` (header `peoplebank-correlation-id`) are deleted. The services no longer read that header. OpenTelemetry creates the id and sends it to the next service by itself (the `traceparent` header).

---

## 8. 🧩 TraceIdResponseFilter in the Gateway

Where should the header be added? In the **gateway**. Every request goes in and out through it. We write the code once, and it works for every route.

```java
// Adds the traceId of the request to the response as the X-Trace-Id header.
// A client (or the support team) can search for this id in Grafana (Tempo and Loki).
// It replaces the old peoplebank-correlation-id filters: OpenTelemetry now creates the id.
@Component
public class TraceIdResponseFilter implements GlobalFilter {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    private final Tracer tracer;

    public TraceIdResponseFilter(Tracer tracer) {
        this.tracer = tracer;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        exchange.getResponse().beforeCommit(() -> {
            Span currentSpan = tracer.currentSpan();
            if (currentSpan != null) {
                exchange.getResponse().getHeaders().add(TRACE_ID_HEADER, currentSpan.context().traceId());
            }
            return Mono.empty();
        });
        return chain.filter(exchange);
    }
}
```

`Tracer` and `Span` come from `io.micrometer.tracing`.

### Line by line

| Code | What it does |
|---|---|
| `@Component` + `implements GlobalFilter` | A global filter runs for **every** request through the gateway, on every route |
| `X-Trace-Id` | The header name. The `X-` prefix is a common style for custom, non-standard headers |
| `Tracer tracer` (constructor) | Our access point to the current tracing data. We ask it: "What is the trace id right now?" |
| `return chain.filter(exchange)` | Passes the request to the next filter, and then to accounts, cards or loans |
| `beforeCommit(...)` | Registers a callback. It runs just before the response is sent |
| `tracer.currentSpan()` | The span of the current unit of work. It carries the trace context |
| `if (currentSpan != null)` | Never assume a span exists. See below |
| `currentSpan.context().traceId()` | The trace id value for the header |
| `return Mono.empty()` | "My work is done." See below |

### Why `beforeCommit`? A timing problem

When the filter starts, the request has not gone downstream yet. The real response does not exist yet. We want to add the header **later**, at the right moment.

- **Committing** a response means it is final. Its headers are sent to the client.
- After the commit, headers are **locked**. You cannot add or change one.
- `beforeCommit` runs our code at the last possible moment: the response exists, and the headers are not locked yet.

Think of the post office: "Before you seal this envelope, stick one more label on it." We do not seal it now. We leave an instruction for later.

### Why the null check?

The repo uses `management.tracing.sampling.probability: 1.0`, so every request is traced. In production you often use a lower value, like `0.1` or `0.2`. Then many requests have no trace data. With no span, the filter adds nothing, and the response goes out unchanged.

### Why `Mono.empty()`?

`beforeCommit` expects a `Mono` back, not plain code.

- A `Mono` is a reactive container for work that gives **at most one** result, maybe later.
- Adding a header is instant. There is no async work to wait for.
- `Mono.empty()` completes at once with no value. It means: "Nothing to report. Carry on."

### Why no `@Order`?

The code runs just before the commit, after the whole chain has finished. So the order of this filter among the others does not matter. The default order is fine.

> 💡 The other gateway filter, `RequestLoggingFilter` (note 3), **does** have `@Order(1)`. It logs "Routing request ..." at the start and "Completed request ... with status ... in ... ms" at the end. Both lines carry the trace id.

---

## 9. 🕵️ Debug a Request with the Trace Id

### A successful request

Call through the gateway:

```text
GET http://localhost:8072/peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=1234567890
```

The body is the normal customer details. The new part is in the **response headers**:

```text
X-Trace-Id: <32 hex characters>
```

Search the console logs for that value. The same trace id is in the log lines of:

- the gateway
- accounts
- loans
- cards

**In Grafana:**

1. Open **Traces** and search for the trace id.
2. Grafana shows the full request path: every service the request touched, with the time spent in each.
3. Click **related logs** to see every log line of this request, from all services.

### A failed request

Now send an 11-digit mobile number to the same API. The `@Pattern` check on `mobileNumber` fails. The response still has an `X-Trace-Id` header.

Search for that trace id in Grafana Traces:

- The trace shows spans in the **gateway and accounts only**.
- There is **no** span for loans or cards.
- So the developer knows at once: the request failed inside accounts and never reached loans or cards.

> 💡 **Course vs repo:** in the course demo, this call returns `500 Internal Server Error` with the validation message. The course's global exception handler also logs a warn line, and that line shows under the trace. In this repo, `GlobalExceptionHandler` has a handler for `ConstraintViolationException`. It returns **400 Bad Request** with `{"mobileNumber": "Mobile Number must be 10 digits"}`, and it does not log. The gateway's `RequestLoggingFilter` lines are still linked to the trace. The "Completed request" line shows the 400 status.

### Good habit

Always send the trace id back to the client. When a user reports a problem, they share one id, and the developer goes straight to the right request.

| Without the trace id | With the trace id |
|---|---|
| "It failed sometime this morning" | One exact id |
| Search the logs of 4 services by time and guess | One search in Grafana |
| No proof of which service failed | The trace shows where the request stopped |

---

## 10. 🔁 Course vs Repo

| Topic | Course | This repo |
|---|---|---|
| Service class names | `AccountsServiceImpl`, `CardsServiceImpl`, `LoansServiceImpl` | `AccountService`, `CardsService`, `LoansService` (no interface) |
| Field injection | A `MeterRegistry` field set by a constructor | The same: a `final` field, constructor from Lombok `@RequiredArgsConstructor` |
| "updated" counter in accounts | Just before `return isUpdated;`, so every update call counts | Inside the `if`, after `isUpdated = true;`. Only a real update counts |
| Spring Boot | 4.1 | 4.2.0 |
| 11-digit mobile number | `500` with the validation message, and a warn log from the exception handler | `400 Bad Request` from the `ConstraintViolationException` handler, with no log line. The gateway's request log lines show the status |
| Correlation id | Replaced by the trace id | The same. The part-06 filters and the `peoplebank-correlation-id` header are deleted |
| `TraceIdResponseFilter` | `beforeCommit` + `Tracer`, no `@Order` | The same code |

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Business metrics | Free metrics are technical. Business numbers (accounts created, loans updated) need custom code |
| `MeterRegistry` | A Spring bean from Micrometer. Inject it; do not build it. What you record goes out over OTLP with the other metrics |
| Counter | Only goes up. `meterRegistry.counter(name, tagKey, tagValue).increment()` |
| Same name + same tags | Returns the same counter. Calling `counter(...)` per request is safe |
| Dimensional metric | One name (`accounts.operations`), one tag (`operation`). Group, filter or total in Grafana |
| Tag values | Few and fixed. Never an id or a mobile number (high cardinality) |
| Where to increment | Only after success. The repo counts "updated" only on a real update |
| Name in Prometheus | `accounts.operations` becomes `accounts_operations_total` |
| `0.004` in Drilldown | A per-second rate (`rate()`, `c/s`), not the total |
| Trace id to the client | `TraceIdResponseFilter` adds `X-Trace-Id` in the gateway, for every route |
| `beforeCommit` | Runs just before the headers are sent and locked |
| Null check on the span | With sampling below 1.0, a request may have no span |
| Debugging | Paste the trace id into Grafana Traces. See every service the request touched, then its related logs |
| Correlation id | The part-06 `peoplebank-correlation-id` filters are gone. The trace id does the job |

> 🎯 **Interview Tip:** "For business metrics I inject Micrometer's `MeterRegistry` and use one counter per domain, like `accounts.operations`, with a tag such as `operation=created`. I increment it only after the operation succeeds, and I keep tag values few, so cardinality stays low. For debugging, the gateway returns the OpenTelemetry trace id in an `X-Trace-Id` header. Support puts that id in the ticket, and I search for it in Tempo to see the whole request path and its logs in one place."
