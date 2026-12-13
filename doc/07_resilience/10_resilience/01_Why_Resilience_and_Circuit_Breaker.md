# Why Resilience and the Circuit Breaker

> [!NOTE]  
> 📖 **CONCEPT** — why microservices must be resilient, how one slow service can break the whole chain, and how the circuit breaker pattern stops it.  
> ⬅️ Previous: [Gateway Patterns and Docker Compose](../../06_api_gateway_and_routing/09_api_gateway_and_routing/05_Gateway_Patterns_and_Docker_Compose.md)  
> ➡️ Next: [Circuit Breaker in the Gateway and Accounts](02_Circuit_Breaker_in_Gateway_and_Accounts.md)

> 💡 **The repo has all the code for this chapter.** This note is the theory. Section 8 shows where each pattern lives, and the next four notes build them step by step.

## Contents

1. [What Resilience Means](#1--what-resilience-means)
2. [The Cascading Failure Story](#2--the-cascading-failure-story)
3. [Three Questions Resilience Must Answer](#3--three-questions-resilience-must-answer)
4. [Resilience4j vs Netflix Hystrix](#4--resilience4j-vs-netflix-hystrix)
5. [The Circuit Breaker Idea](#5--the-circuit-breaker-idea)
6. [The Three States: CLOSED, OPEN, HALF_OPEN](#6--the-three-states-closed-open-half_open)
7. [The Sliding Window and the Failure Rate](#7--the-sliding-window-and-the-failure-rate)
8. [What We Build in This Chapter](#8--what-we-build-in-this-chapter)
9. [Key Takeaways](#9--key-takeaways)

---

## 1. 🛡️ What Resilience Means

**Resilience** is the ability to survive hard times and come back to normal.

People did this after COVID. Life became hard for a while, then it went back to normal.

Microservices face hard times every day:

- the network is slow or breaks for a few seconds,
- one service gets too many requests and answers slowly,
- one service is down for a short time.

A **resilient** microservice keeps working in these cases. One bad service must not bring down the whole system.

| Not resilient | Resilient |
|---|---|
| One slow service makes every caller slow | Callers stop waiting and answer quickly |
| One failed service makes the whole request fail | The request returns partial data or a default value |
| A short glitch needs a person to restart things | The system recovers on its own |

> 💡 Another name for this is **fault tolerance**: the system keeps working even when some part of it has a fault.

---

## 2. 🌊 The Cascading Failure Story

Recall the `fetchCustomerDetails` API (Application Programming Interface) in accounts (`GET /api/fetchCustomerDetails`). It returns everything about one customer: the customer, the account, the loans and the cards.

The normal flow:

1. The client calls the gateway (the **edge server**) on port 8072.
2. The gateway sends the request to accounts.
3. Accounts has only the customer and account data. It calls loans and cards for the rest.
4. Accounts joins the three answers and sends one response back through the gateway.

Now assume cards has a problem. Maybe it is overloaded, maybe the network to it is slow.

```mermaid
flowchart LR
    C["Client"] --> G["Gateway<br/>threads waiting"]
    G --> A["accounts<br/>threads waiting"]
    A --> L["loans<br/>OK"]
    A --> K["cards<br/>slow: 10 s or no answer"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef wait fill:#D97706,stroke:#D97706,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class C client
    class G,A wait
    class L ok
    class K bad
```

What happens step by step:

| Step | What happens |
|---|---|
| 1 | Normally cards answers in less than 1 second. Now it takes 10 seconds, or never answers |
| 2 | In accounts, one thread waits for cards. It also holds memory and CPU (Central Processing Unit) for that call |
| 3 | Every new request does the same. Soon many accounts threads wait for cards |
| 4 | Accounts now answers slowly too. So the gateway threads wait for accounts |
| 5 | The gateway runs out of threads and memory |
| 6 | **Other** APIs that pass through the gateway also become slow, even ones that never call cards |

This is a **cascading failure**. The problem in one service spreads, like a wave, to every service that depends on it.

> ⚠️ The cause was only one service (cards). But the effect reached accounts, the gateway and every client. Resilience patterns exist to stop this spread.

The pattern that stops this exact problem is the **circuit breaker** (Section 5).

---

## 3. ❓ Three Questions Resilience Must Answer

| # | Question | The idea | Patterns that help |
|---|---|---|---|
| 1 | How do we **stop cascading failures**? | When one service is failing or slow, its callers must not wait for it and use up their threads | Circuit breaker, timeouts, bulkhead |
| 2 | How do we **fail gracefully**? | If cards is down, still return the account and loan data. Do not fail the whole request | Fallback |
| 3 | How do we make services **self-healing**? | Give a slow service time to recover. Try again for short glitches | Retry, timeouts, circuit breaker |

### A fallback can be many things

A **fallback** is the plan B when a call fails. The exact plan does not matter. What matters is that you have one. Examples:

- return a **default value**,
- return a value from a **cache**,
- call **another service**,
- read the data from **another database**.

### Why a quick timeout helps the slow service

This sounds strange at first, but a short timeout helps the service that is struggling:

- A long wait keeps threads and memory busy in the caller.
- A **quick timeout** frees them.
- The caller also stops adding load to the slow service. This gives it room to recover.

And a **retry** (2 or 3 more tries) often works, because many problems last only a moment.

---

## 4. 📚 Resilience4j vs Netflix Hystrix

In the Java world, two libraries matter here.

| | Netflix Hystrix | Resilience4j |
|---|---|---|
| Who made it | Netflix | Open-source community |
| Status | **Maintenance mode since 2018**. No new development | Active. This repo uses version **2.4.0** |
| Design | Older, heavier | Lightweight, built for functional programming |
| Can normal (non-functional) code use it? | Yes | Yes |
| Used in this course | ❌️ No | ✅ Yes |

Resilience4j says it was **inspired by Netflix Hystrix** but designed for functional programming. It filled the gap that Hystrix left.

### The patterns Resilience4j gives us

| Pattern | One-line summary |
|---|---|
| **Circuit breaker** | Stop calling a service that keeps failing. Fail fast instead |
| **Fallback** | Run a plan B when a call fails |
| **Retry** | Call again when a call fails for a short time |
| **Rate limiter** | Limit how many calls a service gets in a time period |
| **Bulkhead** | Limit how many calls run **at the same time**, so one part cannot use up all threads |
| **Time limiter** | Stop waiting for a call after a set time |

The core modules on the Resilience4j website are: circuit breaker, bulkhead, rate limiter, retry, time limiter and cache.

> 💡 **Fallback is not a separate core module.** You add it to the other patterns. For example `@Retry(..., fallbackMethod = "...")` or `setFallbackUri(...)` on a gateway circuit breaker. In this course we skip the cache module.

> 💡 The Resilience4j website still shows the "Getting Started" guide for Spring Boot 2 and 3. The same ideas and properties work in Spring Boot 4. This repo uses Spring Boot **4.2.0** and Spring Cloud **2026.0.0**.

Docs: [resilience4j.readme.io](https://resilience4j.readme.io/)

---

## 5. ⚡ The Circuit Breaker Idea

### Start with the electric circuit breaker

Every house has a circuit breaker. It is a safety device.

- When it finds a fault (a short circuit or too much current), it **trips**: it opens the circuit.
- No current flows to the bulbs and other devices.
- So the bulb is safe. Without the breaker, the extra current would reach the bulb and damage it.

<img src="img/01-circuit-breaker.jpg" alt="A two-pole home circuit breaker with yellow switches, mounted on a metal DIN rail" width="320">

> 🖼️ *A home circuit breaker. When it trips, the switch drops down and the circuit opens.* Source: [Circuit breaker 2 pole on DIN rail](https://commons.wikimedia.org/wiki/File:Circuit_breaker_2_pole_on_DIN_rail.JPG) by Kae, Wikimedia Commons · License: [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0)

### The same idea in software

In a distributed system, services make **remote calls** to each other. These calls can fail for many reasons:

- a short (transient) fault,
- a slow network,
- a timeout,
- a service with too much work,
- a service that is down for a short time.

Most of these problems **fix themselves** after a short time. A slow service does not stay slow forever. A network problem is usually temporary.

Go back to the typical scenario from Section 2. Many clients call `/fetchCustomerDetails` through the gateway. Accounts calls loans and cards, and cards has a problem:

```mermaid
flowchart LR
    U1["Client 1"] <--> G["Edge server /<br/>API Gateway"]
    U2["Client 2"] <--> G
    U3["Client 3"] <--> G
    G <-->|"/fetchCustomerDetails"| A["accounts"]
    A <--> L["loans<br/>OK"]
    A <--> K["⚠️ cards<br/>slow or failing"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#2563EB,stroke:#2563EB,color:#fff
    classDef caller fill:#BE123C,stroke:#BE123C,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class U1,U2,U3 client
    class G gw
    class A caller
    class L ok
    class K bad
```

Without protection, accounts keeps calling cards and waits each time. This is how the cascading failure starts.

The software circuit breaker sits in front of the calls to one service (say cards) and does three things:

1. It **watches** every call to cards.
2. If most calls fail or are too slow, it **opens**. Now every new call fails **at once**, without reaching cards.
3. After a wait, it lets a **few test calls** through. If they work, it allows all traffic again. If they fail, it stays open a bit longer.

```mermaid
flowchart LR
    A["accounts"] --> CB{"Circuit<br/>breaker"}
    CB -->|"CLOSED:<br/>call goes through"| K["cards"]
    CB -->|"OPEN:<br/>fail fast"| F["Fallback<br/>or quick error"]

    classDef caller fill:#0891B2,stroke:#0891B2,color:#fff
    classDef cb fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#DC2626,stroke:#DC2626,color:#fff
    classDef fb fill:#059669,stroke:#059669,color:#fff
    class A caller
    class CB cb
    class K svc
    class F fb
```

### The three main benefits

| Benefit | What it means in our example |
|---|---|
| **Fail fast** | Accounts does not wait 10 seconds to learn that cards is down. It gets an error in under a second |
| **Fail gracefully** | With a fallback, accounts can still return the customer, account and loan data |
| **Recover smoothly** | Cards gets no traffic for a short time (for example 30 or 90 seconds). That gives it time to recover. Network problems often clear in that time too |

Failing fast also protects **other** APIs. An API that needs only accounts and loans keeps working, because accounts threads are not stuck on cards.

---

## 6. 🔄 The Three States: CLOSED, OPEN, HALF_OPEN

A circuit breaker does **not** watch every service by default. You add it where you need it. Once added, it controls the traffic with three states.

```mermaid
stateDiagram-v2
    direction LR
    [*] --> CLOSED: app starts
    CLOSED --> OPEN: ① failure rate >= threshold
    OPEN --> HALF_OPEN: ② wait time is over
    HALF_OPEN --> OPEN: ③ test calls - failure rate >= threshold
    HALF_OPEN --> CLOSED: ③ test calls - failure rate < threshold

    classDef closed fill:#059669,stroke:#059669,color:#fff
    classDef open fill:#DC2626,stroke:#DC2626,color:#fff
    classDef half fill:#D97706,stroke:#D97706,color:#fff
    class CLOSED closed
    class OPEN open
    class HALF_OPEN half
```

The numbers show the usual order: ① CLOSED → OPEN, ② OPEN → HALF_OPEN, ③ HALF_OPEN → CLOSED or back to OPEN.

### CLOSED — normal work

- The circuit breaker starts in **CLOSED** when the application starts.
- It lets **all** requests through.
- Same as the electric breaker: a closed circuit lets the current pass.
- While closed, it **watches** every call: success, failure, or slow answer.
- When the failure rate reaches the **threshold** (for example 50%), it moves to **OPEN**.

### OPEN — fail fast

- No request goes to the real service.
- Every call fails at once. The caller gets an error, or the fallback answer.
- So the callers do not wait, and the failure does not spread.
- It stays OPEN for a set **wait time**. The lecture example is 90 seconds. Our repo uses 10 seconds.
- Then it moves to **HALF_OPEN**.

> ⚠️ OPEN is not forever. If it stayed open, the service would never get traffic again, even after it recovers.

### HALF_OPEN — test the service

- It lets only a **few test calls** through. The lecture example is 10 or 20. Our repo uses 2.
- If too many of those fail (at or above the threshold), it goes back to **OPEN** and waits again.
- If most of them work, it goes back to **CLOSED**. Normal traffic starts again.

The loop OPEN → HALF_OPEN → OPEN can repeat many times, until the service is healthy.

| State | Calls reach the service? | What it watches for | Next state |
|---|---|---|---|
| CLOSED | All | Failure rate of recent calls | OPEN when the rate reaches the threshold |
| OPEN | None (fail fast) | The wait time | HALF_OPEN when the wait is over |
| HALF_OPEN | Only a few test calls | The result of the test calls | CLOSED if they work, OPEN if they fail |

> 💡 It sounds complex, but we do not write this logic. Resilience4j and Spring Cloud do it. We only set a few properties (next section).

> 💡 Resilience4j also has three **special** states: `DISABLED` (always allow calls), `FORCED_OPEN` (always reject calls) and `METRICS_ONLY` (only record results). The breaker never moves into them by itself. Code or an admin must switch to them. Normal traffic uses only the three states above.

---

## 7. 📏 The Sliding Window and the Failure Rate

How does the breaker decide that "most calls fail"? It keeps a **sliding window**: the results of the most recent calls. When a new call ends, the oldest result drops out.

From those results it computes the **failure rate**:

```
failure rate = failed calls in the window / all calls in the window x 100
```

If the failure rate is **at or above** `failureRateThreshold`, the breaker opens.

### The real values in this repo

The same `default` config is in **both** `gatewayserver/src/main/resources/application.yml` and `accounts/src/main/resources/application.yml`:

```yaml
resilience4j.circuitbreaker:
  configs:
    default:
      slidingWindowSize: 10                     # look at the last 10 calls
      permittedNumberOfCallsInHalfOpenState: 2  # test calls allowed in HALF_OPEN
      failureRateThreshold: 50                  # OPEN when 50% of those calls fail
      waitDurationInOpenState: 10000            # stay OPEN for 10 s, then HALF_OPEN
```

| Property | Value | Meaning |
|---|---|---|
| `slidingWindowSize` | `10` | Judge the failure rate from the last 10 calls |
| `failureRateThreshold` | `50` | Open the breaker when 50% or more of the calls failed |
| `waitDurationInOpenState` | `10000` | Stay OPEN for 10,000 ms (10 seconds), then go to HALF_OPEN |
| `permittedNumberOfCallsInHalfOpenState` | `2` | In HALF_OPEN, let 2 test calls through |

A short example with these values:

1. Cards goes down. Calls from accounts to cards start to fail.
2. Once the window has enough failed calls to reach 50%, the breaker goes to **OPEN**.
3. For 10 seconds, every call fails fast. Accounts gets the fallback answer.
4. After 10 seconds: **HALF_OPEN**. Two test calls go to cards.
5. Cards is still down, so both fail. The breaker goes back to **OPEN** for 10 more seconds.
6. Cards comes back. The next two test calls work. The breaker goes to **CLOSED**.

> 💡 `configs.default` applies to **every** circuit breaker in that application. To set values for only one breaker, use its name instead of `default`. For example `accountsCircuitBreaker` in the gateway.

> 💡 The values are small on purpose (10 calls, 10 seconds), so you can see every state change in a demo. In production you would pick them from real traffic numbers.

In the gateway, `application.yml` also sets a **4-second time limiter** (`resilience4j.timelimiter`) for every gateway circuit breaker. A call slower than 4 seconds counts as a failure. The next note explains it.

---

## 8. 🗺️ What We Build in This Chapter

The repo uses one pattern (or more) in five places.

```mermaid
flowchart LR
    C["Client"] --> G["Gateway 8072<br/>circuit breaker, retry,<br/>rate limiter"]
    G --> A["accounts 8080<br/>circuit breaker, retry,<br/>rate limiter"]
    G --> L["loans 8090"]
    G --> K["cards 9000"]
    G -.-> R["Redis 6379<br/>rate limiter buckets"]
    A --> L
    A --> K

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef store fill:#DC2626,stroke:#DC2626,color:#fff
    class C client
    class G gw
    class A,L,K svc
    class R store
```

| Pattern | Where it lives | Key code | Note |
|---|---|---|---|
| Circuit breaker + fallback | Gateway, accounts route (`/peoplebank/accounts/**`) | `.circuitBreaker(...)` named `accountsCircuitBreaker`, `setFallbackUri("forward:/contactSupport")` in `GatewayserverApplication`; `FallbackController` answers `/contactSupport` | [02](02_Circuit_Breaker_in_Gateway_and_Accounts.md) |
| Time limiter (4 s) | Gateway, all circuit breakers | `resilience4j.timelimiter.configs.default.timeoutDuration: 4s` in the gateway `application.yml` | [02](02_Circuit_Breaker_in_Gateway_and_Accounts.md) |
| Circuit breaker + fallback | Accounts, HTTP (Hypertext Transfer Protocol) service clients to loans and cards | `LoansFallback` and `CardsFallback` with `@HttpServiceFallback(value = ..., group = "loans" / "cards")`. `CustomerServiceImpl` checks for `null` | [02](02_Circuit_Breaker_in_Gateway_and_Accounts.md) |
| Retry | Gateway, loans route (`/peoplebank/loans/**`) | `.retry(...)`: 3 retries, only `GET`, backoff 100 ms → max 1000 ms, factor 2 | [03](03_Retry_Pattern.md) |
| Retry + fallback | Accounts controller, `GET /api/build-info` | `@Retry(name = "getBuildInfo", fallbackMethod = "getBuildInfoFallback")`. The fallback returns `"0.9"` | [03](03_Retry_Pattern.md) |
| Rate limiter | Gateway, cards route (`/peoplebank/cards/**`) | `.requestRateLimiter(...)` with `RedisRateLimiter(1, 1, 1)` and `userKeyResolver` (header `user`, else `anonymous`) | [04](04_Rate_Limiter_Pattern.md) |
| Rate limiter + fallback | Accounts controller, `GET /api/java-version` | `@RateLimiter(name = "getJavaVersion", fallbackMethod = "getJavaVersionFallback")`. The fallback returns `"Java 25"` | [04](04_Rate_Limiter_Pattern.md) |
| Bulkhead | cards, build-info API | `@Bulkhead(name = "getBuildInfo")`, at most 2 calls at the same time | [05](05_Bulkhead_Aspect_Order_and_Docker_Compose.md) |

The dependencies:

| Module | Starter | Why this one |
|---|---|---|
| `gatewayserver` | `spring-cloud-starter-circuitbreaker-reactor-resilience4j` | The gateway is reactive (WebFlux), so it needs the **reactor** version |
| `gatewayserver` | `spring-boot-starter-data-redis-reactive` | The rate limiter keeps its token buckets in Redis |
| `accounts` | `spring-cloud-starter-circuitbreaker-resilience4j` | Accounts is a normal (servlet) app |
| `cards` | `spring-cloud-starter-circuitbreaker-resilience4j` + `resilience4j-bulkhead` | The starter does not bring the bulkhead module |

> 💡 Accounts calls loans and cards with HTTP service clients, not OpenFeign. The differences are in [note 02 §12](02_Circuit_Breaker_in_Gateway_and_Accounts.md#12--course-vs-repo).

---

## 9. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Resilience | The ability to survive network problems, slow services and short outages, and come back to normal |
| Cascading failure | One slow service (cards) makes its callers (accounts, gateway) wait and run out of threads. Then every API is slow |
| Three questions | Stop cascading failures, fail gracefully with a fallback, make services self-healing |
| Fallback | Plan B: default value, cache, another service or another database |
| Hystrix | Netflix library, in maintenance mode since 2018 |
| Resilience4j | Lightweight, built for functional programming. Circuit breaker, retry, rate limiter, bulkhead, time limiter, cache. Fallback is added on top |
| Circuit breaker | Watches calls to one service. Fails fast when most of them fail, then tests the service again |
| CLOSED | All calls pass. The breaker counts failures |
| OPEN | No call passes. Fail fast for `waitDurationInOpenState` (10 s here) |
| HALF_OPEN | A few test calls pass (2 here). Success → CLOSED, failure → OPEN |
| Repo settings | `slidingWindowSize: 10`, `failureRateThreshold: 50`, `waitDurationInOpenState: 10000`, `permittedNumberOfCallsInHalfOpenState: 2` |
| Where | Gateway: circuit breaker (accounts), retry (loans), rate limiter (cards). Accounts: circuit breaker (HTTP service clients), retry and rate limiter (controller) |

> 🎯 **Interview Tip:** "A circuit breaker stops a cascading failure. It watches the last N calls to a service. When the failure rate reaches the threshold, it opens and fails fast, so callers do not hold threads. After a wait it goes half-open and sends a few test calls. If they work, it closes again. In our project the breaker on accounts in the gateway uses a window of 10 calls, a 50% threshold and a 10-second open wait."
