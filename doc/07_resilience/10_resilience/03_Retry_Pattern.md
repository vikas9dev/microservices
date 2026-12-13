# Retry Pattern

> [!NOTE]  
> 📖 **CONCEPT + PROCESS** — what the retry pattern is, then the steps to add it in the gateway (loans route) and inside the accounts service.  
> ⬅️ Previous: [Circuit Breaker in the Gateway and Accounts](02_Circuit_Breaker_in_Gateway_and_Accounts.md)  
> ➡️ Next: [Rate Limiter Pattern](04_Rate_Limiter_Pattern.md)

> 💡 **The repo has all this code.** The gateway retry is in `gatewayserver/src/main/java/com/knowprogram/gatewayserver/GatewayserverApplication.java` (the `loans_route`). The accounts retry is `@Retry` in `accounts/src/main/java/com/knowprogram/accounts/controller/AccountsController.java`, with its settings in `accounts/src/main/resources/application.yml`. The demo log line is in `loans/src/main/java/com/knowprogram/loans/controller/LoansController.java`.

## Contents

1. [What the Retry Pattern Is](#1--what-the-retry-pattern-is)
2. [Four Decisions Before You Retry](#2--four-decisions-before-you-retry)
3. [Backoff: Fixed Wait vs Exponential Wait](#3--backoff-fixed-wait-vs-exponential-wait)
4. [Step 1 — Add a Retry Filter to the Loans Route](#4--step-1--add-a-retry-filter-to-the-loans-route)
5. [Step 2 — Test the Gateway Retry](#5--step-2--test-the-gateway-retry)
6. [Step 3 — Add Retry Inside Accounts](#6--step-3--add-retry-inside-accounts)
7. [Step 4 — Configure the Retry in application.yml](#7--step-4--configure-the-retry-in-applicationyml)
8. [The Gateway Time Limiter Trap](#8--the-gateway-time-limiter-trap)
9. [Step 5 — Choose Which Exceptions to Retry](#9--step-5--choose-which-exceptions-to-retry)
10. [Gateway Retry vs Resilience4j Retry](#10--gateway-retry-vs-resilience4j-retry)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 🧭 What the Retry Pattern Is

The **retry pattern** calls a failed operation again, a fixed number of times.

It helps when a service is failing **for a short time only**. Some examples:

- A short network problem between two services.
- A service instance that restarts.
- A database that is busy for a moment.

In these cases the first call fails, but the second or third call often works. The client never sees the error.

| Without retry | With retry |
|---|---|
| One network problem → the client gets an error | The service calls again → the client often gets a normal answer |
| A person must try again by hand | The retry happens on its own, with no manual action |

> 💡 Retry helps only with **temporary** faults. If the error comes from a bug or bad input, every attempt fails the same way. Retry then only adds load and delay.

---

## 2. 🧩 Four Decisions Before You Retry

Before you add retry, decide four things.

| Decision | Question | Example in this repo |
|---|---|---|
| **Retry count** | How many times do we try again? 3, 5 or 10? It depends on your business logic. | Gateway: 3 retries. Accounts: 3 attempts in total |
| **Backoff** | How long do we wait between attempts? | Gateway: 100 ms, 200 ms, 400 ms. Accounts: 500 ms, 1000 ms |
| **Which errors** | Do we retry on every error, or only on some exceptions or status codes? | Accounts retries only `TimeoutException` |
| **Idempotency** | Is it safe to run this operation more than once? | Only `GET` calls are retried |

### Retry only idempotent operations

An **idempotent** operation gives the same result, with no side effect, however many times you call it.

| HTTP (HyperText Transfer Protocol) method | Safe to retry? | Why |
|---|---|---|
| `GET` | ✅ Yes | It only reads data. Calling it again changes nothing |
| `POST` | ❌️ No | A retry can create a second record |
| `PUT` / `PATCH` | ❌️ No (not by default) | A retry can update the record more than once |
| `DELETE` | ⚠️ Usually fine | The course still leaves it out. A wrong condition in an SQL (Structured Query Language) query, run again, can do real damage |

> ⚠️ If you retry a non-idempotent API (Application Programming Interface), you can get duplicate records or corrupt data. Check this first, every time.

### Retry with other patterns

You can combine retry with the **circuit breaker**. The retries run first. If calls keep failing after their retries, the circuit breaker opens and stops more calls. The course shows how several patterns work together in a later lecture.

---

## 3. ⏱️ Backoff: Fixed Wait vs Exponential Wait

A **backoff strategy** decides the wait between two attempts.

| Strategy | Wait between attempts | Problem or benefit |
|---|---|---|
| Simple retry (fixed wait) | Always the same: 2 s, 2 s, 2 s | Many clients retry at the same speed. This can overload a service that is already weak |
| **Exponential backoff** | Grows each time: 2 s, 4 s, 8 s | The service and the network get more time to recover. Each retry has a better chance to work |

With exponential backoff, each wait = the previous wait × a **factor** (the multiplier). A **maximum backoff** puts a limit on the wait. Without it, 10 retries with factor 2 would end in very long waits.

> 💡 The course recommends a backoff strategy every time you use the retry pattern.

---

## 4. 🛠️ Step 1 — Add a Retry Filter to the Loans Route

The accounts route already has a circuit breaker (previous note). Now add a **retry filter** to the **loans** route.

Spring Cloud Gateway has a few `retry(...)` methods. One takes only the number of retries. We need more settings, so we use the one that takes a lambda with the full `RetryConfig`.

Add it after the `addResponseHeader` filter, in `GatewayserverApplication`:

```java
import org.springframework.http.HttpMethod;

import java.time.Duration;

// inside peopleBankRouteConfig(...)

.route("loans_route", p -> p
    .path("/peoplebank/loans/**")
    .filters(f -> f
        .rewritePath("/peoplebank/loans/(?<segment>.*)", "/${segment}")
        .addResponseHeader("X-Response-Time", LocalDateTime.now().toString())
        .retry(retryConfig -> retryConfig
            .setRetries(3)
            // Retry only GET: it reads data, so calling it again is safe (idempotent).
            .setMethods(HttpMethod.GET)
            // firstBackoff 100 ms, maxBackoff 1000 ms, factor 2: waits 100, 200, 400 ms.
            // Gateway 5.1 computes each wait as firstBackoff x factor^n, capped at maxBackoff.
            // The course passes a 4th argument (basedOnPreviousValue); 5.1 no longer has it.
            .setBackoff(Duration.ofMillis(100), Duration.ofMillis(1000), 2)))
    .uri("lb://LOANS"))
```

### What each setting does

| Call | Value | Meaning |
|---|---|---|
| `setRetries(3)` | 3 | Retry a failed call 3 times. With the first call, that is **4 attempts** |
| `setMethods(HttpMethod.GET)` | `GET` | Only `GET` requests are retried. You can pass more methods, but only add idempotent ones |
| `setBackoff(...)` 1st argument | `firstBackoff` = 100 ms | Wait before the first retry |
| `setBackoff(...)` 2nd argument | `maxBackoff` = 1000 ms | No wait is ever longer than 1 second |
| `setBackoff(...)` 3rd argument | `factor` = 2 | The multiplier for exponential growth |

### The waits

Spring Cloud Gateway 5.1 computes wait number *n* (starting at 0) as `firstBackoff × factor^n`, capped at `maxBackoff`.

| Retry | Formula | Wait |
|---|---|---|
| 1st | 100 × 2⁰ | 100 ms |
| 2nd | 100 × 2¹ | 200 ms |
| 3rd | 100 × 2² | 400 ms |
| (a 5th retry, if we had one) | 100 × 2⁴ = 1600 | capped to 1000 ms |

> ⚠️ **Course vs repo:** the course calls `setBackoff(Duration.ofMillis(100), Duration.ofMillis(1000), 2, true)`. The 4th argument is `basedOnPreviousValue`: `true` means "multiply the previous wait, not the first one". Spring Cloud Gateway 5.1 (Spring Cloud 2026.0.0) has only the 3-argument `setBackoff(firstBackoff, maxBackoff, factor)`. So the repo passes 3 arguments. The waits are still 100 ms, 200 ms, 400 ms.

### Defaults of the gateway RetryConfig

If you do not call a setter, the gateway uses these defaults (from the 5.1 jar):

| Setting | Default |
|---|---|
| `retries` | 3 |
| `methods` | `GET` |
| `series` | `SERVER_ERROR` (any 5xx status) |
| `exceptions` | `IOException` and the gateway's `TimeoutException` |

The default `series` explains the demo in the next step. A service that throws an exception answers with status 500. That is a 5xx status, so the gateway retries it.

> 💡 You can narrow the rule with `setExceptions(...)` (retry only on these exceptions) and `setStatuses(...)` (retry only on these status codes, like 500 or 503). The gateway has **no "ignore" list**, only these "retry on" lists.

---

## 5. 🧪 Step 2 — Test the Gateway Retry

To count the calls, the loans controller logs one line each time `/api/contact-info` runs:

```java
@GetMapping("/contact-info")
public ResponseEntity<ContactDto> getContactInfo() {
    logger.debug("Invoked Loans contact-info API");
    // To see the gateway retry, throw new RuntimeException() here: the gateway
    // calls this API 4 times (1 + 3 retries) before it gives up.
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(contactDto);
}
```

Build, then restart loans and the gateway. Send the request through the gateway:

```text
GET http://localhost:8072/peoplebank/loans/api/contact-info
```

### Demo A — throw an exception

For the test only, make the method fail:

```java
@GetMapping("/contact-info")
public ResponseEntity<ContactDto> getContactInfo() {
    logger.debug("Invoked Loans contact-info API");
    throw new RuntimeException("Error occurred");
    // return ResponseEntity
    //     .status(HttpStatus.OK)
    //     .body(contactDto);
}
```

The `return` must be commented out. Code after a `throw` never runs, so the compiler gives an error.

The response comes back fast. The loans console shows the log line **4 times**:

```log
c.k.loans.controller.LoansController     : Invoked Loans contact-info API
c.k.loans.controller.LoansController     : Invoked Loans contact-info API
c.k.loans.controller.LoansController     : Invoked Loans contact-info API
c.k.loans.controller.LoansController     : Invoked Loans contact-info API
```

That is 1 original call + 3 retries. The client did nothing extra. The gateway made the extra attempts by itself.

```mermaid
flowchart LR
    A1["Attempt 1<br/>original call"] -->|"fails · wait 100 ms"| A2["Attempt 2<br/>retry 1"]
    A2 -->|"fails · wait 200 ms"| A3["Attempt 3<br/>retry 2"]
    A3 -->|"fails · wait 400 ms"| A4["Attempt 4<br/>retry 3"]
    A1 -->|"success"| OK["200 OK<br/>to client"]
    A4 -->|"still fails"| ERR["Error<br/>to client"]

    classDef attempt fill:#0891B2,stroke:#0891B2,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class A1,A2,A3,A4 attempt
    class OK ok
    class ERR bad
```

Any attempt that succeeds ends the loop with `200 OK`. The arrow from attempt 1 shows one case.

> ⚠️ Roll back the `throw` after the test. Never commit code that always throws an exception.

### Demo B — a slow service (a timeout)

The course first tests with a **breakpoint** in `getContactInfo()`. The breakpoint holds the request, so loans does not answer.

- Postman gets a **Gateway Timeout** after about **41 seconds**.
- Why 41 s? The gateway `response-timeout` is 10 s. A timeout is retried too. So 4 attempts × 10 s ≈ 40 s, plus the backoff waits.
- When the breakpoint is released, a socket exception appears. The thread was held too long. This comes from the breakpoint, not from the retry pattern.

To see the 4 log lines with a breakpoint, the course lowers `response-timeout` to 1 s for the test. Then it sets it back to 10 s.

> ⚠️ **The timeout trap.** Retries multiply the time a client can wait. Worst case ≈ (retries + 1) × `response-timeout` + all backoff waits. Keep this in mind when you pick both numbers.

The repo keeps the values from the previous note, in the gateway `application.yml`:

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          httpclient:
            connect-timeout: 1000   # ms to open the connection
            response-timeout: 10s   # max wait for the response
```

---

## 6. 🛠️ Step 3 — Add Retry Inside Accounts

Sometimes you want the retry **inside a microservice**, not in the gateway. The big benefit: Resilience4j retry supports a **fallback method**. The gateway retry filter has no fallback.

We use the `/api/build-info` API in `AccountsController`. It is a `GET` and only returns the build version, so it is safe to retry.

The `@Retry` annotation comes from Resilience4j. The accounts service already has the starter from the circuit breaker note:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-circuitbreaker-resilience4j</artifactId>
</dependency>
```

The code in `AccountsController`:

```java
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// inside AccountsController

private static final Logger logger = LoggerFactory.getLogger(AccountsController.class);

// Retry: up to 3 attempts (see resilience4j.retry in application.yml). If every attempt
// fails, getBuildInfoFallback() answers instead of an error.
@Retry(name = "getBuildInfo", fallbackMethod = "getBuildInfoFallback")
@GetMapping("/build-info")
public ResponseEntity<String> getBuildVersion() {
    logger.debug("getBuildVersion() method invoked");
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(environment.getProperty("build.version", "unknown"));
}

// Same return type as getBuildVersion(), plus a Throwable parameter for the cause.
public ResponseEntity<String> getBuildInfoFallback(Throwable throwable) {
    logger.debug("getBuildInfoFallback() method invoked");
    return ResponseEntity
        .status(HttpStatus.OK)
        .body("0.9");
}
```

| Part | Meaning |
|---|---|
| `name = "getBuildInfo"` | The name of this retry instance. Settings under `instances.getBuildInfo` apply only to it |
| `fallbackMethod = "getBuildInfoFallback"` | The method to call when **all** attempts fail |
| `"0.9"` | A placeholder version. The client gets this instead of an error |
| The two log lines | They show how many times each method runs |

### Rules for the fallback method

| Rule | In our code |
|---|---|
| Same return type as the original method | Both return `ResponseEntity<String>` |
| Same parameters as the original, **plus** one `Throwable` at the end | The original has none, so the fallback has only `Throwable throwable` |
| In the **same class** as the original method | Both are in `AccountsController` |

So if the original method had 2 parameters, the fallback would have 3: the same 2, plus the `Throwable`.

> 💡 The fallback runs only **after the last attempt fails**. With 3 attempts, it runs after the 3rd failure. It also runs at once for an exception that is not retried (section 9).

---

## 7. ⚙️ Step 4 — Configure the Retry in application.yml

Add the retry settings under the circuit breaker settings, in the accounts `application.yml`:

```yaml
# Retry for @Retry methods (getBuildInfo).
resilience4j.retry:
  configs:
    default:
      maxAttempts: 3                    # first call + 2 retries
      waitDuration: 500                 # wait 500 ms before the first retry
      enableExponentialBackoff: true
      exponentialBackoffMultiplier: 2   # 500 ms, then 1000 ms

      # ignoreExceptions:
        # - java.lang.NullPointerException  # a bug: retrying does not help
        
      # retryExceptions:
        # - java.util.concurrent.TimeoutException
```

| Property | Value | Meaning |
|---|---|---|
| `maxAttempts` | 3 | **Total** attempts, the first call included. So 2 retries |
| `waitDuration` | 500 | Wait 500 ms before the first retry |
| `enableExponentialBackoff` | `true` | The wait grows after each retry |
| `exponentialBackoffMultiplier` | 2 | Waits are 500 ms, then 1000 ms |
| `ignoreExceptions` | `NullPointerException` | Never retry this exception (section 9) |
| `retryExceptions` | `TimeoutException` | Retry **only** this exception (section 9) |

### `configs.default` vs `instances.<name>`

| Key | Applies to |
|---|---|
| `resilience4j.retry.configs.default` | Every retry instance in this service |
| `resilience4j.retry.instances.getBuildInfo` | Only the instance named `getBuildInfo` |

The Resilience4j docs (the Spring Boot "Getting Started" page) show `instances.backendA` and `instances.backendB`. Use your own instance name in place of `backendA`. An `instances` entry overrides `default` for that one instance.

> ⚠️ **Gateway vs Resilience4j counting.** Gateway `setRetries(3)` = 1 + 3 = **4** calls. Resilience4j `maxAttempts: 3` = **3** calls, the first call included. This difference often confuses people.

---

## 8. ⚠️ The Gateway Time Limiter Trap

The course tests the accounts retry **through the gateway**:

```text
GET http://localhost:8072/peoplebank/accounts/api/build-info
```

For the test, `getBuildVersion()` throws a `NullPointerException` every time. (This is before section 9, when every exception is still retried.)

**Result:** the client does **not** get `0.9`. It gets the gateway circuit breaker fallback (`forward:/contactSupport`):

```text
An error occurred. Please try after some time or contact support team!!!
```

### Why

The accounts route in the gateway has a circuit breaker. Spring Cloud Circuit Breaker adds a **time limiter** to it. A time limiter is another Resilience4j pattern. It sets the longest time to wait for an operation. Its default is about **1 second**.

| Time spent in accounts | Value |
|---|---|
| Wait before retry 1 | 500 ms |
| Wait before retry 2 | 1000 ms |
| Total wait, before any work | 1500 ms |
| Gateway time limiter | ~1000 ms ❌️ too short |

The gateway stops waiting first, so its fallback answers before the accounts retry can finish.

### Two fixes

1. Lower the retry `waitDuration`, for example to 100 ms.
2. Raise the gateway time limiter. The course and the repo do this.

The course does this with a Java `Customizer` bean. The repo does it in the gateway's `application.yml` instead:

```yaml
# Time limit for every gateway circuit breaker: a call slower than 4 s counts as a
# failure and goes to the fallback (/contactSupport for accounts).
resilience4j.timelimiter:
  configs:
    default:
      timeoutDuration: 4s
```

| Part | Meaning |
|---|---|
| `resilience4j.timelimiter` | Settings for the Resilience4j time limiter |
| `configs.default` | The default for **every** circuit breaker in the gateway, so also `accountsCircuitBreaker` |
| `timeoutDuration: 4s` | Waits up to 4 seconds before it calls the operation a failure |

> ⚠️ **Course vs repo: why not the course's `Customizer` bean.** The course adds this bean:
>
> ```java
> @Bean
> public Customizer<ReactiveResilience4JCircuitBreakerFactory> defaultCustomizer() {
>     return factory -> factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
>         .circuitBreakerConfig(CircuitBreakerConfig.ofDefaults())
>         .timeLimiterConfig(TimeLimiterConfig.custom().timeoutDuration(Duration.ofSeconds(4)).build())
>         .build());
> }
> ```
>
> `CircuitBreakerConfig.ofDefaults()` **replaces** the `resilience4j.circuitbreaker` values in `application.yml` with the Resilience4j defaults. The default sliding window is 100 calls, and no failure rate exists before 100 calls. A live test of this repo showed it: with accounts stopped, 12 failed calls left `accountsCircuitBreaker` **CLOSED** with failure rate `-1.0%`. After the bean was removed and the time limit moved to YAML, the breaker went **OPEN** after 10 failed calls. A test with `timeoutDuration: 1ms` also proved that the gateway reads the YAML time limit.

After this change, the same request returns `0.9` after a few seconds. The accounts console shows:

```log
getBuildVersion() method invoked
getBuildVersion() method invoked
getBuildVersion() method invoked
getBuildInfoFallback() method invoked
```

3 attempts, then the fallback.

> 💡 **Rule:** an outer timeout must be longer than all the inner retries together. Here: 4 s > 500 ms + 1000 ms + the time of 3 calls.

---

## 9. 🎛️ Step 5 — Choose Which Exceptions to Retry

With no exception lists, Resilience4j retries **every** exception. That is not always right.

### `ignoreExceptions` — do not retry these

A `NullPointerException` comes from a bug or bad input. The same input gives the same exception every time. A retry only wastes attempts.

```yaml
      ignoreExceptions:
        - java.lang.NullPointerException
```

- Write the **fully qualified** class name, with the package.
- Each `-` line is one list item. Add more lines for more exceptions.

**Demo result** (the method throws `NullPointerException`; restart accounts, then the gateway): the client gets `0.9`. The console shows only 2 lines:

```log
getBuildVersion() method invoked
getBuildInfoFallback() method invoked
```

So there is **no retry**, but the **fallback still runs**.

### `retryExceptions` — retry only these

This is the opposite rule. List the exceptions to retry. Resilience4j then ignores every other exception.

```yaml
      retryExceptions:
        - java.util.concurrent.TimeoutException
```

For the demo, the method throws `TimeoutException`. It is a checked exception, so the method needs a `throws` clause:

```java
import java.util.concurrent.TimeoutException;

// inside AccountsController (test code only)

@Retry(name = "getBuildInfo", fallbackMethod = "getBuildInfoFallback")
@GetMapping("/build-info")
public ResponseEntity<String> getBuildVersion() throws TimeoutException {
    logger.debug("getBuildVersion() method invoked");
    throw new TimeoutException();
}
```

**Demo result:** 4 log lines. 3 come from the original method (retried), and the last one comes from the fallback.

### The two lists together

| Property | Meaning | When to use |
|---|---|---|
| `ignoreExceptions` | Retry everything **except** these | A few exceptions are never worth a retry |
| `retryExceptions` | Retry **only** these | Only a few exceptions are temporary |

The course says: if you set `retryExceptions`, you do not need `ignoreExceptions`. They are two sides of the same rule. Pick the one that fits.

> ⚠️ **In this repo**, `retryExceptions` has only `TimeoutException`. So **any other exception is not retried**: `NullPointerException`, `RuntimeException`, all of them. They go straight to the fallback after one call. The `ignoreExceptions` line for `NullPointerException` is still there from the earlier demo, but `retryExceptions` alone already gives the same result.

The decision for one call to `getBuildVersion()`:

```mermaid
flowchart TD
    C["Call getBuildVersion()"] --> Q1{"Exception?"}
    Q1 -->|"no"| OK["Return the<br/>build version"]
    Q1 -->|"yes"| Q2{"In retryExceptions<br/>and not ignored?"}
    Q2 -->|"no"| FB["getBuildInfoFallback()<br/>returns 0.9"]
    Q2 -->|"yes"| Q3{"Attempts left?<br/>max 3"}
    Q3 -->|"yes"| W["Wait 500 ms,<br/>then 1000 ms"]
    W --> C
    Q3 -->|"no"| FB

    classDef attempt fill:#0891B2,stroke:#0891B2,color:#fff
    classDef dec fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef wait fill:#D97706,stroke:#D97706,color:#fff
    classDef fb fill:#DC2626,stroke:#DC2626,color:#fff
    class C attempt
    class Q1,Q2,Q3 dec
    class OK ok
    class W wait
    class FB fb
```

---

## 10. ⚖️ Gateway Retry vs Resilience4j Retry

| | Gateway (`retry` filter) | Accounts (`@Retry`) |
|---|---|---|
| Where | One route (`loans_route`) | One method (`getBuildVersion()`) |
| Library | Spring Cloud Gateway `RetryGatewayFilterFactory` | Resilience4j |
| Count setting | `setRetries(3)` → **4** calls | `maxAttempts: 3` → **3** calls |
| Backoff | `setBackoff(100 ms, 1000 ms, 2)` → 100, 200, 400 ms | `waitDuration: 500`, multiplier 2 → 500, 1000 ms |
| Which errors | `setExceptions(...)`, `setStatuses(...)`, `setSeries(...)` | `retryExceptions`, `ignoreExceptions` |
| "Ignore" list | ❌️ No | ✅ `ignoreExceptions` |
| Fallback | ❌️ No. The client gets the error | ✅ `fallbackMethod` |
| Method filter | `setMethods(HttpMethod.GET)` | You choose which method gets the annotation |
| Code change in the service | None | Annotation + fallback + yml |

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| What | Call a failed operation again. It helps with **temporary** faults like a short network problem |
| Four decisions | Retry count, backoff, which errors, and idempotency |
| Idempotency | Retry only safe operations. Here, only `GET` |
| Backoff | Exponential: wait × factor each time, capped by a maximum |
| Gateway retry | `.retry(...)` on `loans_route`: `setRetries(3)`, `setMethods(HttpMethod.GET)`, `setBackoff(100 ms, 1000 ms, 2)` |
| Gateway waits | `firstBackoff × factor^n` capped at `maxBackoff` → 100, 200, 400 ms |
| Course vs repo | Course: 4-argument `setBackoff(..., 2, true)`. Gateway 5.1 has only the 3-argument form |
| Gateway demo | `RuntimeException` in loans `/api/contact-info` → the log line appears 4 times (1 + 3) |
| Timeout + retry | A hanging call took ~41 s: 4 attempts × 10 s `response-timeout` |
| Accounts retry | `@Retry(name = "getBuildInfo", fallbackMethod = "getBuildInfoFallback")` |
| Fallback rules | Same return type, same parameters + `Throwable`, same class |
| Counting | Gateway `setRetries(3)` = 4 calls. Resilience4j `maxAttempts: 3` = 3 calls |
| Time limiter trap | 500 + 1000 ms of waits > the ~1 s gateway time limiter → the gateway fallback answered. Fix: `resilience4j.timelimiter.configs.default.timeoutDuration: 4s` in the gateway YAML (not the course's `Customizer` bean, which hides the YAML circuit breaker settings) |
| Exception lists | `ignoreExceptions` → no retry, fallback still runs. `retryExceptions` → only those are retried |
| This repo | `retryExceptions` has only `TimeoutException`, so every other exception goes straight to the fallback |

> 🎯 **Interview Tip:** "I use retry only for temporary faults and only on idempotent calls, like `GET`. I always add exponential backoff with a cap. I also check the outer timeouts: retries multiply the wait, so the caller's timeout must be longer than all retries together. In Resilience4j I list `retryExceptions`, so a bug like a `NullPointerException` is not retried and goes straight to the fallback."
