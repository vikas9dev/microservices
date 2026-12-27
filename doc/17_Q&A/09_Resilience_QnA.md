# Resilience — Q&A

**Resilience — Q&A** | Interview questions on cascading failures, the circuit breaker, fallbacks and timeouts, retry with backoff, rate limiting, the bulkhead, and how Resilience4j and Spring Cloud Gateway apply them.

- [1. Why Resilience & the Circuit Breaker](#why-resilience)
- [2. Circuit Breaker in the Gateway & Accounts](#cb-in-practice)
- [3. Retry](#retry-pattern)
- [4. Rate Limiter](#rate-limiter)
- [5. Bulkhead, Aspect Order & Docker Compose](#bulkhead-order)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Why Resilience & the Circuit Breaker](#why-resilience) | 6 |
| 2 | [Circuit Breaker in the Gateway & Accounts](#cb-in-practice) | 6 |
| 3 | [Retry](#retry-pattern) | 7 |
| 4 | [Rate Limiter](#rate-limiter) | 6 |
| 5 | [Bulkhead, Aspect Order & Docker Compose](#bulkhead-order) | 5 |
| | **Total** | **30** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [Why resilience and the circuit breaker](../07_resilience/10_resilience/01_Why_Resilience_and_Circuit_Breaker.md) · [Circuit breaker in the gateway and accounts](../07_resilience/10_resilience/02_Circuit_Breaker_in_Gateway_and_Accounts.md) · [Retry pattern](../07_resilience/10_resilience/03_Retry_Pattern.md) · [Rate limiter pattern](../07_resilience/10_resilience/04_Rate_Limiter_Pattern.md) · [Bulkhead, aspect order and Docker Compose](../07_resilience/10_resilience/05_Bulkhead_Aspect_Order_and_Docker_Compose.md)

---

<a id="why-resilience"></a>

## 1. Why Resilience & the Circuit Breaker

1. **🛡️ What is resilience in microservices, and which three questions must it answer? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Resilience** is the ability to survive hard times and come back to normal. Another name is **fault tolerance**.

Microservices face hard times every day:

- 🌐 The network is slow, or breaks for a few seconds.
- 📈 One service gets too many requests and answers slowly.
- 💥 One service is down for a short time.

A resilient system keeps working in these cases. One bad service must not bring down the others.

| # | Question | The idea | Patterns that help |
|---|---|---|---|
| 1 | How do we **stop cascading failures**? | A caller must not wait for a failing service and use up its own threads | Circuit breaker, timeout, bulkhead |
| 2 | How do we **fail gracefully**? | Return partial data or a default value. Do not fail the whole request | Fallback |
| 3 | How do we **self-heal**? | Give a slow service time to recover. Try again after a short fault | Retry, timeout, circuit breaker |

🔑 **Key Point:** you cannot prevent every failure. You can only limit how far it spreads and how long it lasts.

---

</details>

---

2. **🌊 What is a cascading failure? Walk through how one slow service breaks the whole chain. 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **cascading failure** starts in one service and spreads to every service that depends on it.

Take `GET /api/fetchCustomerDetails` in PeopleBank. The client calls the gateway (8072). The gateway calls accounts (8080). Accounts calls loans (8090) and cards (9000), then joins the answers.

Now cards becomes slow.

| Step | What happens |
|---|---|
| 1 | Cards normally answers in under 1 second. Now it takes 10 seconds, or never answers |
| 2 | In accounts, one thread waits for cards. It also holds memory for that call |
| 3 | Every new request does the same. Soon most accounts threads wait for cards |
| 4 | Accounts answers slowly too. The gateway now holds many open requests that wait for accounts |
| 5 | The gateway runs low on memory and connections |
| 6 | **Other** APIs through the gateway become slow, even ones that never call cards |

**Why it spreads:** a slow call is worse than a failed call. A failed call returns at once. A slow call holds a thread, a connection and memory for the whole wait.

**How to stop it:** put a **timeout** on every call and a **circuit breaker** on the failing service. Add a **bulkhead** for the threads and a **fallback** for the answer.

🔑 **Key Point:** the cause was one service. The effect reached accounts, the gateway and every client.

---

</details>

---

3. **⚡ What is the circuit breaker pattern, and what do you gain from it? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The name comes from the electric circuit breaker at home. When it finds a fault, it **trips** and opens the circuit. No current flows, so the devices stay safe.

The software **circuit breaker** sits in front of the remote calls to one service. It does three things:

1. 👀 It **watches** every call: success, failure or slow answer.
2. 🚫 When most calls fail, it **opens**. Every new call fails **at once**, without reaching the service.
3. 🧪 After a wait, it lets a **few test calls** through. If they work, normal traffic starts again.

| Benefit | In the PeopleBank example |
|---|---|
| ⚡ **Fail fast** | Accounts does not wait 10 seconds to learn that cards is down. It gets an error in under a second |
| 🛟 **Fail gracefully** | With a fallback, accounts still returns the customer, account and loan data |
| 🌱 **Recover smoothly** | Cards gets no traffic for a short time. That gives it room to recover |

Failing fast also protects **other** APIs. An API that needs only accounts and loans keeps working, because no accounts thread is stuck on cards.

📝 **Note:** a circuit breaker does not watch every call by default. You add it where a remote call can hurt you. Each breaker has a name.

⚠️ **Caution:** a timeout and a retry act on **one** call. A circuit breaker looks at **many** recent calls and stops **all** calls for a while.

🎯 **Interview Tip:** "A circuit breaker watches the recent calls to one dependency. When the failure rate crosses a threshold, it opens and fails fast, so callers do not hold threads. After a wait it sends a few test calls. If they work, it closes again."

---

</details>

---

4. **🔄 Explain the three states of a circuit breaker. What moves it from one state to the next? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```mermaid
flowchart LR
    CL["CLOSED<br/>all calls pass"] -->|"failure rate ≥ threshold"| OP["OPEN<br/>fail fast"]
    OP -->|"wait time is over"| HO["HALF_OPEN<br/>a few test calls"]
    HO -->|"test calls fail"| OP
    HO -->|"test calls work"| CL

    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    classDef mid fill:#D97706,stroke:#D97706,color:#fff
    class CL ok
    class OP bad
    class HO mid
```

| State | Calls reach the service? | What it watches | Next state |
|---|---|---|---|
| 🟢 **CLOSED** | All | The failure rate of recent calls | OPEN when the rate reaches the threshold |
| 🔴 **OPEN** | None. Fail fast | The wait time | HALF_OPEN when the wait is over |
| 🟡 **HALF_OPEN** | Only a few test calls | The result of the test calls | CLOSED if they work, OPEN if they fail |

- 🟢 **CLOSED** is the start state. It is like the electric breaker: a closed circuit lets the current pass.
- 🔴 In **OPEN**, the caller gets an error at once, or the fallback answer. In Resilience4j the error is `CallNotPermittedException`.
- 🟡 **HALF_OPEN** exists because OPEN must not last forever. If it did, the service would get no traffic even after it recovers.
- 🔁 The loop OPEN → HALF_OPEN → OPEN can repeat many times, until the service is healthy.

**Values in this repo:** the threshold is 50%. OPEN lasts 10 seconds. HALF_OPEN allows 2 test calls.

📝 **Note:** Resilience4j also has three special states: `DISABLED` (always allow), `FORCED_OPEN` (always reject) and `METRICS_ONLY` (only record). The breaker never enters them by itself. Code or an admin must switch to them.

🎯 **Interview Tip:** say why HALF_OPEN sends only a few calls. Full traffic at once could overload a service that has just recovered.

---

</details>

---

5. **📏 How does the breaker decide that "most calls fail"? Explain the sliding window and the failure rate. 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The breaker keeps a **sliding window**: the results of the most recent calls. When a new call ends, the oldest result drops out.

```text
failure rate = failed calls in the window / all calls in the window x 100
```

If the rate is **at or above** `failureRateThreshold`, the breaker opens.

The same block is in the gateway and in accounts (`application.yml`):

```yaml
resilience4j.circuitbreaker:
  configs:
    default:
      slidingWindowSize: 10                     # look at the last 10 calls
      permittedNumberOfCallsInHalfOpenState: 2  # test calls allowed in HALF_OPEN
      failureRateThreshold: 50                  # OPEN when 50% of those calls fail
      waitDurationInOpenState: 10000            # stay OPEN for 10 s, then HALF_OPEN
```

**Four details an interviewer may ask:**

1. **Minimum calls.** The breaker computes no rate until it has enough calls (`minimumNumberOfCalls`, default 100). A count-based window uses the smaller of that value and the window size. So here it decides after 10 calls. Before that, the actuator shows a failure rate of `-1.0%`.
2. **Slow calls.** A breaker can also open on **slow** calls, with `slowCallDurationThreshold` and `slowCallRateThreshold`. A service that answers in 30 seconds is as bad as one that fails.
3. **`default` vs one breaker.** `configs.default` applies to every breaker in the app. A block under `instances.<name>` sets values for one breaker only.
4. **Window type.** `slidingWindowType` is `COUNT_BASED` (the last N calls, the default) or `TIME_BASED` (the calls of the last N seconds). With little traffic, a count-based window can hold results that are minutes old. A time-based window forgets them.

⚠️ **Caution:** the repo values are small on purpose (10 calls, 10 seconds). They make each state change easy to see in a demo. In production you pick them from real traffic numbers.

---

</details>

---

6. **📚 What is Resilience4j, and why is Netflix Hystrix no longer used? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Netflix Hystrix | Resilience4j |
|---|---|---|
| Made by | Netflix | Open-source community |
| Status | **Maintenance mode since 2018**. No new development | Active. This repo uses version **2.4.0** |
| Design | Older, heavier | Lightweight, built for functional programming |
| Used in the course | ❌️ No | ✅ Yes |

Resilience4j says it was inspired by Hystrix. It filled the gap that Hystrix left.

**What it gives us:** circuit breaker, retry, rate limiter, bulkhead and time limiter. A fallback can be added to each of them.

📝 **Note:** fallback is **not** a separate module. You add it to another pattern. Two examples: `@Retry(name = "getBuildInfo", fallbackMethod = "getBuildInfoFallback")`, and `setFallbackUri(...)` on a gateway circuit breaker.

💡 **Pro Tip:** each pattern is a separate module, so you use only what you need. In Spring you set them up with annotations (`@Retry`, `@RateLimiter`, `@Bulkhead`) and with `resilience4j.*` properties.

---

</details>

---

<a id="cb-in-practice"></a>

## 2. Circuit Breaker in the Gateway & Accounts

1. **🧭 Where do you put a circuit breaker: at the gateway, inside the service, or both? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Both places work. They protect different things.

| | At the gateway | Inside the service |
|---|---|---|
| **Protects** | The gateway and the client from a slow service | The service's own threads from a slow dependency |
| **Scope** | One breaker per **route** | One breaker per **dependency** |
| **Fallback** | One general message for the whole request | Partial data. The service returns what it has |
| **Knows the business logic?** | ❌️ No | ✅ Yes |
| **In this repo** | `accountsCircuitBreaker` on `/peoplebank/accounts/**` | Breakers `loans` and `cards` on the accounts HTTP service clients |

**How they work together** for `fetchCustomerDetails`:

- 💳 Cards is down → the `cards` breaker in accounts opens → the client still gets account and loan data.
- 🏦 Accounts itself is down → the gateway breaker opens → the client gets a clean message, not a raw 503.

⚠️ **Caution:** a route-level breaker is coarse. One slow API in accounts can open the breaker for **every** accounts API on that route.

🔑 **Key Point:** put the breaker **close to the remote call** for the best fallback. Keep one at the edge for the case where the whole service is down.

---

</details>

---

2. **🛟 What is a fallback, and what makes a good one? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **fallback** is the plan B when a call fails or the breaker is OPEN.

| Fallback | Example |
|---|---|
| Default value | Return an empty list of recommendations |
| Cached value | Return the last known product price |
| Another source | Read from another database, or call a second provider |
| Partial data | Return the account without the loans |
| Clear message | "Please try after some time" |

**In this repo:**

- 🚪 **Gateway:** `setFallbackUri("forward:/contactSupport")`. `FallbackController` returns a support message.
- 🏦 **Accounts:** `LoansFallback` and `CardsFallback` return `null`. So `fetchCustomerDetails` answers with `"loansDto": null` and the rest of the data.

**Rules for a good fallback:**

1. ⚡ **Fast and local.** No new remote call that can fail in the same way.
2. 🪞 **Honest.** The client can see that data is missing. `loansDto: null` is honest. A fake loan with amount zero is not.
3. 💸 **Not for writes that must happen.** Never answer "payment done" from a fallback.
4. 📊 **Counted.** Put a metric or a log line on it. A silent fallback hides an outage.

💡 **Pro Tip:** think of a shopping home page. If the recommendation service is down, the page hides that section. The rest still works.

🎯 **Interview Tip:** "The exact plan B matters less than having one. For reads I return cached, default or partial data. For writes I fail with a clear error."

---

</details>

---

3. **⏱️ Why does every remote call need a timeout? Which timeouts does this project set? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Without a timeout, a caller waits as long as the slow service takes. The thread, the connection and the memory stay busy. This is how a cascading failure starts.

A short timeout also helps the **slow** service. The caller stops adding load, so the service gets room to recover.

| Timeout | It limits | In this repo |
|---|---|---|
| **Connect timeout** | The time to open the connection | Gateway: `connect-timeout: 1000` (ms) |
| **Response timeout** | The wait for the answer after the request is sent | Gateway: `response-timeout: 10s`. A learning value. Real projects often use 1 or 2 s |
| **Time limiter** | The whole call inside a circuit breaker | Gateway: `timeoutDuration: 4s`. Accounts: the 1 s default |

Both gateway HTTP values sit under `spring.cloud.gateway.server.webflux.httpclient`. They apply to every route.

**Which timeout fires first on each route:**

| Route | Circuit breaker? | Fires first | Client gets |
|---|---|---|---|
| `/peoplebank/accounts/**` | ✅ Yes | Time limiter, 4 s | Fallback message |
| `/peoplebank/loans/**` | ❌️ No | `response-timeout`, 10 s | 504 Gateway Timeout |
| `/peoplebank/cards/**` | ❌️ No | `response-timeout`, 10 s | 504 Gateway Timeout |

**How to pick the value:** start from the slow but normal case of the dependency, for example its p99 latency. Add some room. Too short gives false failures. Too long holds threads.

<details>
<summary><strong>🤔 Doubt: The caller timed out. Did the slow service stop its work?</strong></summary>

No. A timeout frees only the **caller**. The slow service does not know that nobody waits.

- The notes test this with the accounts breaker turned off. Loans takes 10 s. The gateway gives up after 4 s and returns its fallback. Accounts keeps waiting in the background.
- So **each layer needs its own timeout**. Accounts has one: the 1-second time limiter around its calls to loans and cards.
- For a write, the result is **unknown** after a timeout. The work may still finish. Check the state, or use an idempotency key, before you send it again.

---

</details>
<br/>

🎯 **Interview Tip:** "I never make a remote call without a connect timeout and a response timeout. And an outer timeout must be longer than everything that happens inside it, retries included."

---

</details>

---

4. **🔌 How do you add a circuit breaker to a Spring Cloud Gateway route, and what does the client see in each state? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Step 1 — the dependency.** The gateway runs on WebFlux, so it needs the **reactor** starter: `spring-cloud-starter-circuitbreaker-reactor-resilience4j`.

**Step 2 — the filter** on the accounts route in `GatewayserverApplication`:

```java
.route("accounts_route", p -> p
    .path("/peoplebank/accounts/**")
    .filters(f -> f
        .rewritePath("/peoplebank/accounts/(?<segment>.*)", "/${segment}")
        .addResponseHeader("X-Response-Time", LocalDateTime.now().toString())
        .circuitBreaker(config -> config
            .setName("accountsCircuitBreaker")
            .setFallbackUri("forward:/contactSupport")))
    .uri("lb://ACCOUNTS"))
```

**Step 3 — the settings** under `resilience4j.circuitbreaker.configs.default`: window 10, threshold 50%, OPEN for 10 s, 2 test calls.

**What the client sees** when accounts hangs and there is no fallback yet:

| What you do | Client gets | Breaker state |
|---|---|---|
| Send a few requests | **504 Gateway Timeout** each time | CLOSED. Failures grow |
| The failure rate reaches 50% | **503 Service Unavailable**, at once | **OPEN** |
| Wait 10 s, send once | 504. The test call times out | HALF_OPEN, then OPEN again |
| Accounts is healthy, wait 10 s, send again | **200 OK** | HALF_OPEN, then **CLOSED** |

- 🚫 The **503** comes from the breaker itself. In OPEN, the gateway does not call accounts at all.
- 🛟 With `setFallbackUri("forward:/contactSupport")`, the client gets the fallback message, not 504 or 503.
- 🔁 `forward:` stays **inside the gateway**. There is no new network call.

**Watch it with the actuator** on port 8072. `/actuator/circuitbreakers` shows the state and the failure rate. `/actuator/circuitbreakerevents` shows each SUCCESS, ERROR, NOT_PERMITTED and state change.

📝 **Note:** match the starter to the web stack. Spring MVC apps such as accounts use the one without `reactor`: `spring-cloud-starter-circuitbreaker-resilience4j`.

---

</details>

---

5. **🧩 How does accounts protect its calls to loans and cards? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Accounts calls loans and cards with **HTTP service clients** (`LoansClient`, `CardsClient`).

1. **Add the starter** `spring-cloud-starter-circuitbreaker-resilience4j`. No property turns it on. Spring wraps every HTTP service client call in a circuit breaker.
2. **One breaker per group.** The groups come from `@ImportHttpServices(group = "loans", types = LoansClient.class)`. The breakers are named `loans` and `cards`.
3. **Write one fallback class per group:**

```java
@Component
@HttpServiceFallback(value = LoansFallback.class, group = "loans")
public class LoansFallback {

    public ResponseEntity<LoansDto> fetchLoanDetails(String correlationId, String mobileNumber) {
        return null;
    }
}
```

4. **Check for `null`** in `CustomerServiceImpl`. The fallback returns `null`, so the code tests `loansDtoResponseEntity != null` before it calls `getBody()`.

| Rule | Detail |
|---|---|
| Method match | Same name and parameter types as the client method. Or the same with a leading `Throwable` |
| Visibility | The fallback class and its methods must be `public` |
| No match found | `NoFallbackAvailableException` |
| Turn it off | `spring.cloud.circuitbreaker.http-services.enabled: false` |
| Slow call | Spring Cloud adds a **time limiter**. With no setting, it is 1 second |

**Result when loans is down:** status 200 with the account and cards data, and `"loansDto": null`. After enough failures, the `loans` breaker goes OPEN. Later calls go straight to the fallback.

📝 **Note:** older course versions use OpenFeign: `@FeignClient(name = "loans", fallback = LoansFallback.class)` plus `spring.cloud.openfeign.circuitbreaker.enabled: true`. The idea is the same.

---

</details>

---

6. **🚫 Loans is healthy, but a "loan not found" 404 opens the circuit breaker. Why, and how do you fix it? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Why:** by default the breaker counts **every exception** as a failure.

- Loans answers **404** for a customer with no loan.
- `RestClient` turns the 404 into `HttpClientErrorException$NotFound`.
- The breaker records a failure. After enough of them, it goes OPEN.

The notes hit this after a restart. Loans uses an in-memory H2 database, so its data was gone. Both HALF_OPEN test calls got 404. The breaker went back to OPEN, although loans was running.

**The principle:** a breaker should count only signs that the **dependency is unhealthy**.

| Result | Is the dependency unhealthy? | Count as a failure? |
|---|---|---|
| Timeout, connection refused | ✅ Yes | ✅ Yes |
| 5xx (500, 503) | ✅ Yes | ✅ Yes |
| 404 "no loan for this customer" | ❌️ No. It is a business answer | ❌️ No |
| 400 bad input | ❌️ No. The caller is wrong | ❌️ No |

**The fix:** tell the breaker to ignore the exception.

```yaml
resilience4j.circuitbreaker:
  configs:
    default:
      ignoreExceptions:
        - org.springframework.web.client.HttpClientErrorException$NotFound
```

- An ignored exception counts as **neither** a success nor a failure.
- The opposite list is `recordExceptions`: count **only** these as failures.

📝 **Note:** the course does not do this, so the repo leaves it out.

🎯 **Interview Tip:** "A 4xx says the request is wrong. A 5xx or a timeout says the service is in trouble. Only the second kind should open a breaker."

---

</details>

---

<a id="retry-pattern"></a>

## 3. Retry

1. **🔁 What is the retry pattern, and what must you decide before you add it? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The **retry pattern** calls a failed operation again, a fixed number of times. It helps when the fault is **temporary**:

- 🌐 a short network problem,
- 🔄 a service instance that restarts,
- 🗄️ a database that is busy for a moment.

The first call fails. The second or third often works. The client never sees the error.

| Decision | Question | In this repo |
|---|---|---|
| **Retry count** | How many times do we try again? | Gateway: 3 retries. Accounts: 3 attempts in total |
| **Backoff** | How long do we wait between attempts? | Gateway: 100, 200, 400 ms. Accounts: 500, 1000 ms |
| **Which errors** | Every error, or only some? | Accounts retries only `TimeoutException` |
| **Idempotency** | Is it safe to run the call twice? | Only `GET` calls are retried |

⚠️ **Caution:** retry does not help with a bug or bad input. A `NullPointerException` fails the same way every time. A retry only adds load and delay.

🔑 **Key Point:** retries cost time. Worst case ≈ attempts × the timeout of one call + all backoff waits. In the notes, a hung loans call took about 41 s: 4 attempts × the 10 s `response-timeout`.

---

</details>

---

2. **⏳ Why use exponential backoff, and why add jitter? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **backoff strategy** decides the wait between two attempts.

| Strategy | Waits | Effect |
|---|---|---|
| No wait | 0, 0, 0 | Hits a weak service again at once. The worst choice |
| Fixed wait | 2 s, 2 s, 2 s | All clients retry at the same speed |
| **Exponential backoff** | 2 s, 4 s, 8 s | The service gets more time after each failure |
| **Exponential + jitter** | A random wait up to 2 s, 4 s, 8 s | The clients spread out |

**Exponential backoff:** each wait = the previous wait × a **factor**. A **maximum** caps the wait. Without a cap, 10 retries with factor 2 end in very long waits.

**Jitter** adds a random part to each wait. Here is why it matters:

1. A service fails at 10:00:00. 1,000 clients get an error at the same moment.
2. With plain backoff, all 1,000 retry together at 10:00:02, and again at 10:00:06.
3. The service gets its load in **waves**. Each wave can overload it again. This is the **thundering herd** problem.
4. With jitter, each client waits a different time. The load spreads out evenly.

**In this repo:**

| Place | Setting | Waits |
|---|---|---|
| Gateway, loans route | `setBackoff(Duration.ofMillis(100), Duration.ofMillis(1000), 2)` | 100, 200, 400 ms. Cap 1000 ms |
| Accounts, `@Retry` | `waitDuration: 500`, `enableExponentialBackoff: true`, `exponentialBackoffMultiplier: 2` | 500, 1000 ms |

Spring Cloud Gateway 5.1 computes wait number *n* as `firstBackoff × factor^n`, capped at `maxBackoff`.

📝 **Note:** the repo uses no jitter. Resilience4j has it: `enableRandomizedWait: true` with `randomizedWaitFactor`. Its cap is `exponentialMaxWaitDuration`.

🎯 **Interview Tip:** say the three parts together: "exponential backoff, with a cap, with jitter".

---

</details>

---

3. **🧾 What is idempotency, and why does retry depend on it? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

An **idempotent** operation gives the same end state, however many times you run it.

A retry may run an operation **twice**. So a retry is safe only for idempotent operations.

| HTTP method | Idempotent by the HTTP spec? | Safe to retry without a check? |
|---|---|---|
| `GET` | ✅ Yes. It only reads | ✅ Yes |
| `PUT` | ✅ Yes. "Set the record to this value" | ⚠️ Only if the code really works that way |
| `DELETE` | ✅ Yes. The record stays deleted | ⚠️ Usually. The course still leaves it out |
| `POST` | ❌️ No. A retry can create a second record | ❌️ No |
| `PATCH` | ❌️ No. "Add 10 to the balance" twice adds 20 | ❌️ No |

The spec is only a promise. Your code must keep it. So this repo is careful: the gateway retries **only `GET`** (`setMethods(HttpMethod.GET)`).

**How to make a `POST` safe to retry — the idempotency key:**

1. The client creates a unique key for the operation. It sends the key, for example in an `Idempotency-Key` header.
2. The server stores the key with the result.
3. A second request with the same key does **no** new work. The server returns the stored result.

<details>
<summary><strong>🤔 Doubt: A POST timed out. Did it fail?</strong></summary>

You cannot know. A timeout has three possible causes:

| What really happened | Is the record created? |
|---|---|
| The request never reached the server | ❌️ No |
| The server failed in the middle, and the transaction rolled back | ❌️ No |
| The server finished, but the response was lost or late | ✅ Yes |

A retry in the third case creates a **duplicate**. So for writes, use an idempotency key. Or read the state first, and then decide.

---

</details>
<br/>

⚠️ **Caution:** a retry on a non-idempotent API can give duplicate records or corrupt data. Check this first, every time.

---

</details>

---

4. **🌪️ What is a retry storm, and how do you prevent it? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **retry storm** happens when retries multiply the load on a service that is already weak.

1. A service slows down. Some calls time out.
2. Every caller retries. The service now gets **more** traffic than before.
3. More calls time out. More retries follow.
4. The service cannot recover, because the retries keep it overloaded.

**Retries multiply across layers.** Say three layers each make 3 attempts:

```text
client (3) x gateway (3) x service (3) = 27 calls to the database for 1 user request
```

| Defence | How it helps |
|---|---|
| **Retry in one layer only** | No multiplication. Pick the layer closest to the failure |
| **Backoff with jitter** | Spreads the retries over time |
| **Small attempt count** | 2 or 3 attempts. More attempts rarely help |
| **Retry only temporary errors** | No retry for a 4xx or a bug |
| **Circuit breaker** | When the service is really down, it stops all calls, retries included |
| **Retry budget** | Allow retries only up to a share of normal traffic, for example 10% |
| **Rate limiter** | The service rejects extra load early, with 429 |

🔑 **Key Point:** retry is for a **short** fault of **one** call. When **many** calls fail, more retries make it worse. Then the circuit breaker must take over.

🎯 **Interview Tip:** in a design round, name the one layer that retries. Say that the other layers do not.

---

</details>

---

5. **🤝 How do retry and the circuit breaker work together on the same call? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

They handle different faults:

| | Retry | Circuit breaker |
|---|---|---|
| Fault | Short. One call fails, the next works | Long. Most calls fail for seconds or minutes |
| Action | Call again | Stop calling |
| Looks at | One call | Many calls |

**Default order in Resilience4j:** Retry is the outer layer.

```text
Retry ( CircuitBreaker ( call ) )
```

- Each attempt goes **through** the breaker. So the breaker counts **every** failed attempt.
- A service that is really down fills the window fast. The breaker opens.
- After that, each attempt fails at once with `CallNotPermittedException`. No call reaches the service.

| Order | The breaker sees | Effect |
|---|---|---|
| Retry outside (the default) | Every attempt | It opens faster |
| Circuit breaker outside | One result per request, after all retries | It opens only when the retries did not help |

You change the order with `retryAspectOrder` and `circuitBreakerAspectOrder`.

⚠️ **Caution:** do not retry `CallNotPermittedException`. The breaker is OPEN, so the retry cannot work. Put it in the retry's `ignoreExceptions`. The call then goes straight to the fallback.

📝 **Note:** this repo does not put both on one method. Each API shows one pattern. The course calls it over-engineering to stack every pattern.

---

</details>

---

6. **⚙️ Gateway retry filter vs Resilience4j `@Retry`: how do they differ in this project? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Gateway** — a `retry` filter on the `loans_route`: `setRetries(3)`, `setMethods(HttpMethod.GET)` and `setBackoff(Duration.ofMillis(100), Duration.ofMillis(1000), 2)`.

**Accounts** — an annotation in `AccountsController`:

```java
@Retry(name = "getBuildInfo", fallbackMethod = "getBuildInfoFallback")
@GetMapping("/build-info")
public ResponseEntity<String> getBuildVersion() {
    logger.debug("getBuildVersion() method invoked");
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(environment.getProperty("build.version", "unknown"));
}

public ResponseEntity<String> getBuildInfoFallback(Throwable throwable) {
    logger.debug("getBuildInfoFallback() method invoked");
    return ResponseEntity
        .status(HttpStatus.OK)
        .body("0.9");
}
```

| | Gateway `retry` filter | Accounts `@Retry` |
|---|---|---|
| Scope | One route | One method |
| Count | `setRetries(3)` → **4** calls | `maxAttempts: 3` → **3** calls |
| Which errors | `setExceptions`, `setStatuses`, `setSeries` | `retryExceptions`, `ignoreExceptions` |
| Default trigger | Any 5xx status, `IOException`, a timeout | Every exception |
| Fallback | ❌️ No. The client gets the error | ✅ `fallbackMethod` |
| Code change in the service | None | Annotation + fallback + YAML |

**Fallback method rules:** same class, same return type, same parameters **plus** one `Throwable` at the end.

**Exception lists in the repo:** `retryExceptions` has only `java.util.concurrent.TimeoutException`. So any other exception is **not** retried. It goes straight to the fallback after one call.

⚠️ **Caution:** the counting differs. Gateway `setRetries(3)` means 1 + 3 calls. Resilience4j `maxAttempts: 3` means 3 calls in total.

---

</details>

---

7. **🪤 Accounts retries a call 3 times, but the client gets the gateway fallback. What went wrong? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**The setup:** `GET /peoplebank/accounts/api/build-info` goes through the gateway. In accounts, `getBuildVersion()` fails every time, so `@Retry` runs.

- ✅ **Expected:** `0.9` from `getBuildInfoFallback()`.
- ❌️ **Got:** the gateway message from `/contactSupport`.

**Why:** the accounts route has a circuit breaker. Spring Cloud adds a **time limiter** to it. Its default is about 1 second.

| Time spent in accounts | Value |
|---|---|
| Wait before retry 1 | 500 ms |
| Wait before retry 2 | 1000 ms |
| Total wait, before any work | 1500 ms |
| Gateway time limiter | ~1000 ms ❌️ too short |

The gateway stops waiting first. Its fallback answers before the accounts retry can finish.

**The fix**, in the gateway `application.yml`:

```yaml
resilience4j.timelimiter:
  configs:
    default:
      timeoutDuration: 4s
```

Now the request returns `0.9`. The accounts log shows 3 attempts, then the fallback.

🔑 **Key Point:** an outer timeout must be longer than **all** inner attempts and waits together. Here: 4 s > 500 ms + 1000 ms + the time of 3 calls.

⚠️ **Caution:** the course sets the 4 s in a Java `Customizer` bean that uses `CircuitBreakerConfig.ofDefaults()`. That bean **replaces** the YAML circuit breaker values with the library defaults (a window of 100 calls). In a live test of this repo, the breaker then stayed CLOSED after 12 failed calls. So the repo keeps the time limit in YAML.

🎯 **Interview Tip:** "When I add retries in a service, I check every timeout above it. If I do not, the caller gives up while the service still retries. That work is wasted."

---

</details>

---

<a id="rate-limiter"></a>

## 4. Rate Limiter

1. **🚦 What is rate limiting, and why do we need it? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The **rate limiter pattern** controls how many requests a client can send in a given time.

| Goal | What it means |
|---|---|
| 🛡️ Protect from overload | The service gets only the traffic it was sized for |
| 🚫 Stop abuse | A broken script or a DoS (Denial of Service) attack cannot flood the service |
| ⚖️ Fair use | One heavy user cannot take all the capacity |
| 💰 Control cost | You pay for normal load, not for an attack |

**Over the limit**, the server answers:

```text
HTTP/1.1 429 Too Many Requests
```

**A limit is always counted per key.** Each key has its own counter.

| Key | When to use it |
|---|---|
| User | Each logged-in user gets the same share |
| IP address | There is no login, but one machine must not flood you |
| Tenant | Each customer company gets its own quota |
| Tier | Basic 10, premium 100, enterprise 1,000 requests per second |
| Server | Protect the total capacity, for all callers together |

**Where to put it:** at the **gateway**. A rejected request then costs almost nothing. It never reaches a service.

---

</details>

---

2. **🪣 Explain the token bucket algorithm. 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Each key has its own **bucket** of tokens.

- ➕ Tokens are added at a fixed rate.
- 📦 The bucket has a maximum size.
- 🎟️ Each request must take tokens. If the bucket has too few, the request is rejected.

| Property of `RedisRateLimiter` | Meaning | Example |
|---|---|---|
| `replenishRate` | Tokens added **each second**. This is the steady rate | `100` |
| `burstCapacity` | The **most** tokens the bucket can hold | `200` |
| `requestedTokens` | Tokens **one request costs**. Default `1` | `1` |

**Why `burstCapacity` exists:** without a cap, an idle user collects tokens with no limit. Later that user could send millions of requests at once. The cap stops this.

| Goal | `replenishRate` | `burstCapacity` | `requestedTokens` | Result |
|---|---|---|---|---|
| Steady rate | 100 | 100 | 1 | 100 requests per second |
| Allow short bursts | 100 | 200 | 1 | Unused tokens carry over, up to 200 at once |
| One request per minute | 1 | 60 | 60 | 60 tokens build up in a minute. One request costs 60 |

**In this repo:** `new RedisRateLimiter(1, 1, 1)` on the cards route. Each user gets **1 request per second**.

⚠️ **Caution:** never set `burstCapacity` to `0`. The bucket can hold no token, so the limiter blocks **every** request.

🔑 **Key Point:** a token bucket allows **short bursts** but keeps the **average rate** fixed. Real traffic comes in bursts, so this fits well.

---

</details>

---

3. **⚖️ Compare the token bucket with the other rate limiting algorithms. 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Algorithm | How it works | Good | Bad |
|---|---|---|---|
| **Token bucket** | Tokens refill at a fixed rate. A request takes a token | Allows short bursts. Stores only two values per key | Two values to tune |
| **Leaky bucket** | Requests wait in a queue. They leave at a fixed rate | A smooth, constant output rate | A burst must wait. Old requests can become useless |
| **Fixed window counter** | One counter per clock window, for example per minute | Very simple. One counter per key | A burst at the edge of two windows can reach 2× the limit |
| **Sliding window log** | Stores the timestamp of every request | Exact | Memory grows with the number of requests |
| **Sliding window counter** | Mixes the counts of the current and the previous window | Smooth and small | An estimate, not exact |

**The edge problem of the fixed window:** the limit is 100 per minute. A client sends 100 requests at 10:00:59 and 100 more at 10:01:00. Both windows say "OK". But the service got 200 requests in 2 seconds.

**In this repo:**

| Place | Algorithm |
|---|---|
| Gateway `RedisRateLimiter` | Token bucket |
| Resilience4j `@RateLimiter` | A fixed quota per period: `limitForPeriod` calls in each `limitRefreshPeriod` |

🎯 **Interview Tip:** "Token bucket is my default. It is cheap, it allows bursts, and it keeps the average rate. I pick a sliding window when the limit must be exact, and a leaky bucket when the output must be smooth."

---

</details>

---

4. **💻 Write a thread-safe token bucket rate limiter in plain Java. 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**The idea:** do not run a background thread that adds tokens. Refill **lazily**. On each call, add the tokens for the time that passed since the last call.

```java
public class TokenBucket {

    private final long capacity;
    private final double tokensPerNano;
    private double tokens;
    private long lastRefillNanos;

    public TokenBucket(long capacity, long tokensPerSecond) {
        this.capacity = capacity;
        this.tokensPerNano = tokensPerSecond / 1_000_000_000.0;
        this.tokens = capacity;
        this.lastRefillNanos = System.nanoTime();
    }

    public synchronized boolean tryAcquire(int cost) {
        refill();
        if (tokens < cost) {
            return false;
        }
        tokens -= cost;
        return true;
    }

    private void refill() {
        long now = System.nanoTime();
        long elapsedNanos = now - lastRefillNanos;
        tokens = Math.min(capacity, tokens + elapsedNanos * tokensPerNano);
        lastRefillNanos = now;
    }
}
```

| Choice | Why |
|---|---|
| `synchronized` on `tryAcquire` | Refill, check and take must be **one atomic step**. Without the lock, two threads both see 1 token and both pass |
| `refill()` is `private` | It runs only while the lock is held |
| `System.nanoTime()` | It only moves forward. `System.currentTimeMillis()` can jump when someone changes the clock |
| `double tokens` | It keeps parts of a token between calls. So no token is lost at high call rates |
| `Math.min(capacity, ...)` | This is the burst capacity. An idle bucket never grows past it |
| The bucket starts full | The first burst is allowed |

**One bucket per user:**

```java
private final ConcurrentHashMap<String, TokenBucket> buckets = new ConcurrentHashMap<>();

public boolean allow(String user) {
    TokenBucket bucket = buckets.computeIfAbsent(user, key -> new TokenBucket(10, 5));
    return bucket.tryAcquire(1);
}
```

- 🔒 `computeIfAbsent` creates each bucket **once**, even when two threads race.
- 👥 The lock is per bucket. Two users never wait for each other.
- 🧹 In production, remove idle buckets. If you do not, the map grows with every new user.
- ⏱️ Cost: O(1) time per call, and O(1) memory per key.

<details>
<summary><strong>🤔 Doubt: The service runs on 5 instances. Does this limiter still work?</strong></summary>

No. Each instance has its own map. A user with a limit of 10 per second can get up to 50.

- Move the bucket to a shared store, such as **Redis**.
- Refill, check and take must still be **one atomic step**. Two instances can read "1 token left" at the same moment.
- So run the three steps as one **Lua script** in Redis. Redis runs a whole script before it runs any other command.
- Spring Cloud Gateway's `RedisRateLimiter` works this way.

---

</details>
<br/>

🎯 **Interview Tip:** name the race first: "check-then-act on shared state". Then write the lock. Then offer the two follow-ups yourself: per-user buckets, and many instances.

---

</details>

---

5. **🧱 How does Spring Cloud Gateway rate limit with Redis? Why Redis, and why a Lua script? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The `RequestRateLimiter` filter needs two parts:

| Part | Job | In this repo |
|---|---|---|
| **`KeyResolver`** | Returns the key for this request | The `user` header, or `anonymous` |
| **`RateLimiter`** | Counts per key and says allow or deny | `RedisRateLimiter(1, 1, 1)` |

```java
@Bean
public KeyResolver userKeyResolver() {
    return exchange -> Mono.justOrEmpty(exchange.getRequest().getHeaders().getFirst("user"))
        .defaultIfEmpty("anonymous");
}
```

**The flow for one request to `/peoplebank/cards/**`:**

1. The `KeyResolver` returns the key, for example `ram`.
2. The gateway runs one **Lua script** in Redis. The script refills the bucket, checks it and takes a token.
3. Token taken → the request goes to cards.
4. No token → **429 Too Many Requests** with an empty body.

Redis holds two keys per bucket: `request_rate_limiter.{cards_route.ram}.tokens` and the same with `.timestamp`. The name has the **route ID** and the user. So one user has a separate bucket on each route.

| Question | Answer |
|---|---|
| Why Redis? | All gateway instances share the same buckets. A counter in memory would give each instance its own limit |
| Why a Lua script? | Read, refill and write must be **atomic**. Without that, two instances both read "1 token" and both allow the request |
| What does the client see? | Headers such as `X-RateLimit-Remaining`, `X-RateLimit-Replenish-Rate` and `X-RateLimit-Burst-Capacity` |
| No `user` header? | All such requests share the `anonymous` bucket |

<details>
<summary><strong>🤔 Doubt: What happens when Redis is down?</strong></summary>

A rate limiter has two choices:

| Choice | Effect | Good for |
|---|---|---|
| **Fail open** | Allow the request without a limit check | Most APIs. The limiter must not cause an outage itself |
| **Fail closed** | Reject the request | APIs where one extra call is costly or unsafe |

`RedisRateLimiter` in Spring Cloud Gateway 5.1 **fails open**. On a Redis error, it logs the error and allows the request.

- Traffic keeps flowing, but the limit is off during that time. Set an alert on these errors.
- Each request may first wait for the Redis timeout (`spring.data.redis.timeout: 1s` here). So keep that value short.

---

</details>
<br/>

⚠️ **Caution:** a header as the key is fine for a demo. A client can send any `user` value and get a fresh bucket. In production, take the key from the logged-in user (the gateway's default `PrincipalNameKeyResolver` does this) or from the IP address.

---

</details>

---

6. **🏠 Gateway `RedisRateLimiter` vs Resilience4j `@RateLimiter`: when do you use which? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The Resilience4j limiter sits on one method, `getJavaVersion()` in `AccountsController`: `@RateLimiter(name = "getJavaVersion", fallbackMethod = "getJavaVersionFallback")`. Its settings:

```yaml
resilience4j.ratelimiter:
  configs:
    default:
      timeoutDuration: 1000     # a call waits up to 1 s for a permission
      limitRefreshPeriod: 5000  # permissions are renewed every 5 s
      limitForPeriod: 1         # 1 permission per period
```

| | Gateway `RedisRateLimiter` | Resilience4j `@RateLimiter` |
|---|---|---|
| Runs | In the gateway, as a route filter | Inside the service, around one method |
| The count lives | In **Redis** | In the memory of **each instance** |
| Shared across instances? | ✅ Yes | ❌️ No. 3 instances = 3× the limit |
| Limit per | A key: user, IP, tenant | All callers of that method together |
| Waits for a permission? | ❌️ No. It answers at once | ✅ Yes, up to `timeoutDuration` |
| When limited | **429**, empty body | `RequestNotPermitted`, or the fallback result |
| Extra infrastructure | A Redis server | None |

**Behaviour in this repo:**

- 1️⃣ The first call in a 5 s period returns the real `JAVA_HOME` value.
- 2️⃣ A quick second call waits up to 1 s for a permission. None comes, so the fallback returns `Java 25`.
- 🚫 Without a fallback, `RequestNotPermitted` reaches `GlobalExceptionHandler`. The client gets **500**.

**When to use which:** the gateway limiter for fair use per user, IP or plan, and to stop abuse early. `@RateLimiter` for a hard cap on one service, or to slow down a low-priority API.

💡 **Pro Tip:** a 500 for "too many requests" misleads the client. Without a fallback, map `RequestNotPermitted` to **429** in the exception handler. The repo does not do this.

---

</details>

---

<a id="bulkhead-order"></a>

## 5. Bulkhead, Aspect Order & Docker Compose

1. **🚢 What is the bulkhead pattern, and how is it different from a rate limiter? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **bulkhead** is a wall inside a ship. It splits the hull into compartments. If one fills with water, the others stay dry.

The software pattern does the same. It **isolates** the parts of a system. A heavy load in one part then cannot take all the resources.

**The problem:** accounts has a fast API (`myAccount`) and a slow one (`myCustomerDetails`, which calls loans and cards). Both share **one thread pool**.

| | Under heavy load |
|---|---|
| ❌️ Without a bulkhead | Slow `myCustomerDetails` calls take every thread. `myAccount` finds no free thread and stops too |
| ✅ With a bulkhead | `myCustomerDetails` can use only its own share. `myAccount` always has threads left |

| | Rate limiter | Bulkhead |
|---|---|---|
| Controls | **Rate**: requests in a **time window** | **Concurrency**: requests that run **at the same moment** |
| Example | 1 request every 5 seconds | 2 calls at the same time |
| Cares about time? | ✅ Yes | ❌️ No |
| Protects from | Too many requests over time | Slow calls that hold threads |

**In this repo:** `@Bulkhead(name = "getBuildInfo", fallbackMethod = "getBuildInfoFallback")` on the cards build-info API.

```yaml
resilience4j.bulkhead:
  configs:
    default:
      maxConcurrentCalls: 2  # at most 2 calls at the same time
      maxWaitDuration: 1     # a 3rd call waits only 1 ms, then gets the fallback
```

**Demo:** the method sleeps 6 seconds. A live test sent 4 calls at the same time. 2 calls answered after about 6 s. The other 2 got the fallback message at once.

📝 **Note:** Spring Cloud Gateway has **no** bulkhead filter. You add a bulkhead inside a service, with `@Bulkhead`.

🎯 **Interview Tip:** "A rate limiter counts requests over time. A bulkhead counts requests that run right now. I use a bulkhead when one slow API can take all the threads from the fast ones."

---

</details>

---

2. **🧵 Semaphore bulkhead vs thread pool bulkhead: what is the difference? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Semaphore (the default) | Thread pool |
|---|---|---|
| How it limits | Counts the calls that run right now | Runs the calls on its own fixed pool, with a queue |
| The call runs on | The **caller's** thread | A **separate** thread |
| Main settings | `maxConcurrentCalls`, `maxWaitDuration` | `maxThreadPoolSize`, `coreThreadPoolSize`, `queueCapacity` |
| Method style | Any method | Asynchronous. It returns a `CompletableFuture` |
| Cost | Very low | Extra threads and thread switches |
| Annotation | `@Bulkhead(name = "x")` | `@Bulkhead(name = "x", type = Bulkhead.Type.THREADPOOL)` |

**What each one gives you:**

- 🔢 **Semaphore:** it caps how many request threads one API can hold. The rest of the pool stays free. But a hung call still blocks its own caller thread.
- 🧵 **Thread pool:** full isolation. The caller's thread is free, because the work runs in another pool. You pay with more threads. Thread-local data, such as the logging context, does not move to the other pool by itself.

**When the bulkhead is full:** a new call waits up to `maxWaitDuration`. Then it is rejected with `BulkheadFullException`, or the fallback runs.

| Setting in the repo | Value | Meaning |
|---|---|---|
| `maxConcurrentCalls` | `2` | Only 2 calls run at the same moment. The library default is 25 |
| `maxWaitDuration` | `1` (ms) | A third call waits 1 ms, then gets the fallback |

💡 **Pro Tip:** 1 ms is a demo value. Keep the wait short in production too. A long wait blocks request threads again.

---

</details>

---

3. **🧅 Several Resilience4j annotations sit on one method. In what order do they run? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Each annotation is an **aspect** (AOP, Aspect-Oriented Programming). Each aspect is a layer that wraps the method.

**The default order:**

```text
Retry ( CircuitBreaker ( RateLimiter ( TimeLimiter ( Bulkhead ( method ) ) ) ) )
```

Read it from the outside in. A call passes Retry first, then CircuitBreaker, RateLimiter, TimeLimiter and Bulkhead. Only then does it reach your method.

- 🔁 **Retry is the outer layer.** When the whole chain fails, Retry runs the **whole** chain again.
- ⚡ So the circuit breaker counts **each** attempt, and the time limit is **per attempt**.
- 🚢 **Bulkhead is the inner layer.** It counts only the calls that really run.

**Change the order** with the `*AspectOrder` properties:

```yaml
resilience4j:
  circuitbreaker:
    circuitBreakerAspectOrder: 1
  retry:
    retryAspectOrder: 2
```

| Point | Detail |
|---|---|
| What the docs say | "Higher value = higher priority" |
| What Spring does | It sorts the aspects by value. The **smaller** value is the **outer** layer |
| The example above | CircuitBreaker (1) is now outside Retry (2). Retry makes all its attempts inside. The breaker sees only the final result |

⚠️ **Caution:** do not stack every pattern on one method. The course calls it over-engineering. Combinations that nobody tested can surprise you in production.

---

</details>

---

4. **🐳 What changes in Docker Compose for this part, and how do you test each pattern under load? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**What changes** (part 07, image tag `s10`):

| Change | Why |
|---|---|
| A new `redis` service (`redis:8`, port 6379) | The gateway rate limiter keeps its buckets in Redis |
| Healthcheck `redis-cli ping \| grep PONG` | Redis answers `PONG` when it is ready |
| Gateway `depends_on` gets `redis: condition: service_healthy` | The gateway starts only after Redis is ready |
| `SPRING_DATA_REDIS_HOST: redis` on the gateway | Inside a container, `localhost` is the container itself. `redis` is the Compose service name |
| `IMAGE_TAG=s10` in the `.env` files, `s10` in the six `pom.xml` files | An old tag runs an old image without the resilience code |

**How to test each pattern:**

| Pattern | How to trigger it | What you see |
|---|---|---|
| Gateway rate limiter | `hey -n 10 -c 2 http://localhost:8072/peoplebank/cards/api/contact-info` | One or two `200`. The rest `429` |
| Per-user bucket | The same command with `-H "user: ram"` | A separate bucket for `ram` |
| `@RateLimiter` | Call `/peoplebank/accounts/api/java-version` several times, fast | First the `JAVA_HOME` value, then `Java 25` |
| Bulkhead | 3 or 4 calls at the same time to `http://localhost:9000/api/build-info` | 2 answer after 6 s. The rest get the fallback at once |
| Gateway retry | Throw an exception in loans `/api/contact-info` | The loans log line appears 4 times |
| Circuit breaker | Stop accounts, or hold it with a breakpoint | The fallback message. `/actuator/circuitbreakers` shows OPEN |

**About `hey`:** it is a small load tool. `-n 10` sends 10 requests in total. `-c 2` uses 2 workers at the same time. Clicks in Postman are too slow for a limit of 1 request per second.

⚠️ **Caution:** test the bulkhead on port 9000 directly. Through the gateway, the cards rate limiter can answer 429 before the bulkhead sees the call.

📝 **Note:** always remove test code such as `throw new RuntimeException(...)` after the test. Never commit code that always fails.

---

</details>

---

5. **🗺️ A downstream service is slow and sometimes fails. Which resilience patterns do you apply, and in what order? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Pick each pattern by the problem it solves:

| Problem | Pattern | Where |
|---|---|---|
| A call can wait forever | **Timeout** | Every remote call |
| The service stays down for seconds or minutes | **Circuit breaker** | Close to the call |
| The user still needs an answer | **Fallback** | With the breaker or the retry |
| A short fault: one call fails, the next works | **Retry** with backoff and jitter | One layer only, idempotent calls only |
| One slow API takes all the threads | **Bulkhead** | Inside the service |
| Too many requests arrive | **Rate limiter** | At the gateway, per user |

```mermaid
flowchart LR
    C["Client"] --> G["Gateway<br/>rate limiter · timeout<br/>circuit breaker"]
    G --> A["accounts<br/>bulkhead · timeout<br/>circuit breaker"]
    A --> K["cards<br/>slow or failing"]
    G -.->|"breaker OPEN"| F1["Fallback<br/>clean message"]
    A -.->|"breaker OPEN"| F2["Fallback<br/>partial data"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#0891B2,stroke:#0891B2,color:#fff
    classDef svc fill:#D97706,stroke:#D97706,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    classDef fb fill:#059669,stroke:#059669,color:#fff
    class C client
    class G gw
    class A svc
    class K bad
    class F1,F2 fb
```

**The order I add them:**

1. ⏱️ **Timeout first.** Nothing else works without it. A breaker cannot count a call that never ends.
2. ⚡ **Circuit breaker with a fallback** on each remote dependency.
3. 🔁 **Retry** only where the call is idempotent, with a small count, in one layer.
4. 🚢 **Bulkhead** where a slow API shares threads with fast ones.
5. 🚦 **Rate limiter** at the edge, per user or per plan.
6. 📊 **Metrics and alerts:** breaker state, retry count, rejected calls, fallback count.

⚠️ **Caution:** every pattern adds settings, and the settings affect each other. A retry inside a short timeout is wasted. A fallback without a metric hides an outage. Use only what the API needs, and test the combination.

🎯 **Interview Tip:** "First a timeout, so no thread waits forever. Then a circuit breaker with a fallback, so I fail fast and still answer. Retry only for idempotent calls, with backoff and jitter. A bulkhead protects the thread pool, and a rate limiter at the gateway protects the whole system."

---

</details>

---
