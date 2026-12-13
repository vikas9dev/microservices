# Circuit Breaker in the Gateway and Accounts

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Why Resilience and the Circuit Breaker](01_Why_Resilience_and_Circuit_Breaker.md)  
> ➡️ Next: [Retry Pattern](03_Retry_Pattern.md)

> 💡 **The repo has all this code.** The gateway parts are in `gatewayserver/.../GatewayserverApplication.java`, `gatewayserver/.../controller/FallbackController.java` and `gatewayserver/src/main/resources/application.yml`. The accounts parts are in `accounts/.../service/client/` (`LoansFallback`, `CardsFallback`), `accounts/.../service/CustomerServiceImpl.java` and `accounts/src/main/resources/application.yml`.

## Contents

1. [Where We Add the Circuit Breaker](#1--where-we-add-the-circuit-breaker)
2. [Step 1 — Gateway: Add the Dependency](#2--step-1--gateway-add-the-dependency)
3. [Step 2 — Gateway: Add the circuitBreaker Filter](#3--step-2--gateway-add-the-circuitbreaker-filter)
4. [Step 3 — Gateway: Configure Resilience4j](#4--step-3--gateway-configure-resilience4j)
5. [Step 4 — Watch the States in the Actuator](#5--step-4--watch-the-states-in-the-actuator)
6. [Step 5 — Gateway: Add a Fallback](#6--step-5--gateway-add-a-fallback)
7. [Step 6 — Accounts: Add the Dependency and Config](#7--step-6--accounts-add-the-dependency-and-config)
8. [Step 7 — Accounts: Fallback Classes](#8--step-7--accounts-fallback-classes)
9. [How Spring Picks the Fallback Method](#9--how-spring-picks-the-fallback-method)
10. [Step 8 — Accounts: Null Checks in the Service](#10--step-8--accounts-null-checks-in-the-service)
11. [Step 9 — Accounts Demo: Stop Loans](#11--step-9--accounts-demo-stop-loans)
12. [Course vs Repo](#12--course-vs-repo)
13. [HTTP Timeouts in the Gateway](#13--http-timeouts-in-the-gateway)
14. [Key Takeaways](#14--key-takeaways)

---

## 1. 🧭 Where We Add the Circuit Breaker

The previous note explained the circuit breaker and its three states. Now we add it to the code in **two places**:

| Place | What it protects | Library |
|---|---|---|
| **Gateway server** (edge server) | Every request on the accounts route | `spring-cloud-starter-circuitbreaker-reactor-resilience4j` (reactive) |
| **Accounts service** | The calls from accounts to loans and cards | `spring-cloud-starter-circuitbreaker-resilience4j` (servlet) |

In real projects, a client may ask for the circuit breaker at the edge server only. Other teams also add it inside each service. We do both, so you see both ways.

```mermaid
flowchart LR
    C["Client"] --> G["Gateway 8072<br/>accountsCircuitBreaker"]
    G --> A["accounts 8080<br/>circuit breaker on<br/>HTTP service clients"]
    A --> L["loans 8090"]
    A --> K["cards 9000"]
    G -.->|"fallback"| F["/contactSupport"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#0891B2,stroke:#0891B2,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    classDef fb fill:#D97706,stroke:#D97706,color:#fff
    class C client
    class G gw
    class A,L,K svc
    class F fb
```

> 💡 In this note, only the **accounts** route in the gateway gets a circuit breaker. The loans route gets a retry and the cards route gets a rate limiter in later notes.

---

## 2. 🛠️ Step 1 — Gateway: Add the Dependency

Open `gatewayserver/pom.xml`. Add this dependency after the Eureka client dependency:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-circuitbreaker-reactor-resilience4j</artifactId>
</dependency>
```

Why the **reactor** version? Spring Cloud Gateway runs on Spring WebFlux and Project Reactor. So it needs the reactive circuit breaker.

> 💡 The Spring Cloud Gateway reference shows the same dependency. Look under **GatewayFilter Factories → CircuitBreaker GatewayFilter Factory**.

The gateway already has `spring-boot-starter-actuator`. We need it later to see the circuit breaker state.

---

## 3. 🔌 Step 2 — Gateway: Add the circuitBreaker Filter

Open `GatewayserverApplication`. The accounts route already has `rewritePath` and `addResponseHeader`. Chain one more filter: `circuitBreaker`.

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

At this step, write only `setName(...)`. We add `setFallbackUri(...)` in Step 5. The code above is the final code in the repo.

| Part | Meaning |
|---|---|
| `.circuitBreaker(config -> ...)` | A built-in gateway filter. It wraps every call on this route in a circuit breaker. |
| `config` | The filter's config object. The lambda is a `Consumer` of it. |
| `.setName("accountsCircuitBreaker")` | The name of this circuit breaker. An app can have many, so each one needs a name. |
| `.setFallbackUri("forward:/contactSupport")` | Where to go when the call fails or the breaker is OPEN (Step 5). |

> 💡 The name is your choice. We use `accountsCircuitBreaker` because it guards the accounts route.

---

## 4. ⚙️ Step 3 — Gateway: Configure Resilience4j

Add these properties to `gatewayserver/src/main/resources/application.yml`, at the root level:

```yaml
resilience4j.circuitbreaker:
  configs:
    default:
      slidingWindowSize: 10
      permittedNumberOfCallsInHalfOpenState: 2
      failureRateThreshold: 50
      waitDurationInOpenState: 10000
```

| Property | Value | Meaning |
|---|---|---|
| `slidingWindowSize` | `10` | Look at the last 10 calls before it decides to stay CLOSED or go OPEN. |
| `permittedNumberOfCallsInHalfOpenState` | `2` | In HALF_OPEN, let 2 test calls through. Their result decides the next state. |
| `failureRateThreshold` | `50` | 50%. If half or more of the calls fail, go from CLOSED to OPEN. |
| `waitDurationInOpenState` | `10000` | Stay OPEN for 10 000 ms (10 s), then go to HALF_OPEN. |

> 💡 A plain number here means **milliseconds**. You do not need to write `ms`.

> 💡 `default` means: these values apply to **every** circuit breaker in this app. To give one breaker its own values, add a block under `resilience4j.circuitbreaker.instances.<name>` (for example `accountsCircuitBreaker`).

Where do these property names come from? From the Resilience4j website, page **Spring Boot → Getting Started**. It lists many more circuit breaker properties.

---

## 5. 🧪 Step 4 — Watch the States in the Actuator

### Start the services

Build, then start in this order:

1. configserver (8071) — every other app reads its config.
2. eurekaserver (8070) — every app registers with it.
3. accounts (8080).
4. gatewayserver (8072).

Leave loans and cards off. This demo uses accounts only.

### The two actuator endpoints

| URL | Shows |
|---|---|
| `http://localhost:8072/actuator/circuitbreakers` | Each circuit breaker: state, failure rate, buffered calls, failed calls |
| `http://localhost:8072/actuator/circuitbreakerevents` | Every event: SUCCESS, ERROR, state changes |
| `http://localhost:8072/actuator/circuitbreakerevents/accountsCircuitBreaker` | Events of one circuit breaker only |

Open `/actuator/circuitbreakers` first. The list is **empty**. That is expected. The breaker exists, but no request went through it yet.

### Happy path

Send this request through the gateway:

```text
GET http://localhost:8072/peoplebank/accounts/api/contact-info
```

You get the contact info. Refresh `/actuator/circuitbreakers`:

- `accountsCircuitBreaker` is there, state **CLOSED**.
- `failureRate` and `slowCallRate` are `-1.0%`. That means "not enough data yet".
- `failedCalls` and `slowCalls` are `0`.

Send the request two more times. Now `bufferedCalls` is `3`. The events page shows three **SUCCESS** events. So the breaker watches every call on the accounts route.

### Make accounts slow

Put a **breakpoint** in `getContactInfo()` of `AccountsController`. Do not release it. Now every request reaches accounts but never gets an answer.

| What you do | What the client gets | Breaker state |
|---|---|---|
| Send once | **504 Gateway Timeout** after a short wait | CLOSED (only 1 failed call) |
| Send many times | 504 again and again | CLOSED, failures grow |
| Failure rate reaches 50% | **503 Service Unavailable**: "Upstream service is temporarily unavailable" | **OPEN** |
| Wait more than 10 s, send once | 504 (the test call times out) | **HALF_OPEN**, then back to **OPEN** |
| Remove the breakpoint, wait 10 s, send many times | **200 OK** | HALF_OPEN, then **CLOSED** |

The 503 comes from the **circuit breaker itself**. In OPEN state, the gateway does not call accounts at all. The events page shows a "failure rate exceeded" event, then **NOT_PERMITTED** events.

```mermaid
flowchart LR
    CL["CLOSED<br/>calls go through"] -->|"failure rate ≥ 50%"| OP["OPEN<br/>503, no calls"]
    OP -->|"after 10 s"| HO["HALF_OPEN<br/>2 test calls"]
    HO -->|"test calls fail"| OP
    HO -->|"test calls succeed"| CL

    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    classDef mid fill:#D97706,stroke:#D97706,color:#fff
    class CL ok
    class OP bad
    class HO mid
```

### What do we gain?

In OPEN state, the gateway stops wasting threads on a failing service. It answers at once. So the gateway's threads and resources are not blocked for a long time.

---

## 6. 🛟 Step 5 — Gateway: Add a Fallback

Right now a failure gives the client a raw error: 504 or 503. A UI should not see these. A **fallback** sends a clear business message instead.

### Create the fallback controller

In the gateway, create the package `controller` and the class `FallbackController`:

```java
package com.knowprogram.gatewayserver.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

// The accounts route forwards here when its circuit breaker is OPEN or the call fails.
@RestController
public class FallbackController {

    @RequestMapping("/contactSupport")
    public Mono<String> contactSupport() {
        return Mono.just("An error occurred. Please try after some time or contact support team!!!");
    }
}
```

| Detail | Why |
|---|---|
| `Mono<String>` | The gateway runs on Spring Reactive. So the method wraps the string in a `Mono` with `Mono.just(...)`. |
| `@RequestMapping` (no HTTP method) | It matches every HTTP method. So a failed `POST /api/create` can also reach the fallback. |
| Path `/contactSupport` | No class-level prefix. It must match the path in `setFallbackUri`. |

In real projects the fallback can do more. For example: send an email to the support team, or return a default response.

### Connect it to the circuit breaker

Add `.setFallbackUri("forward:/contactSupport")` after `setName` (the code in Step 2 already shows it).

`forward:` means: on failure, forward the request **inside the gateway** to `/contactSupport`. There is no new network call.

### Test it

1. Build and restart the gateway. The old events are gone, because the gateway restarted.
2. Send `GET /peoplebank/accounts/api/contact-info`. You get **200**. The fallback does not run on success.
3. Put the breakpoint in `AccountsController` again. Send the request.
4. Now Postman shows the fallback message. No 504, no 503.
5. Remove the breakpoint. Send again. You get the real answer.

The client never sees what happens behind the scenes. It only sees a clean message.

---

## 7. 🏦 Step 6 — Accounts: Add the Dependency and Config

The accounts API `fetchCustomerDetails` calls **loans** and **cards**. If one of them is slow or down, the problem spreads to accounts, and then to the gateway. Let us add a circuit breaker inside accounts too.

Accounts calls loans and cards with **HTTP service clients** (`LoansClient`, `CardsClient`). These clients work with the circuit breaker with almost no setup.

### Add the dependency

In `accounts/pom.xml`, add this after the Eureka client:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-circuitbreaker-resilience4j</artifactId>
</dependency>
```

This is the gateway dependency **without** `reactor`. Why two starters? The two apps handle a request in different ways, so each needs a different kind of circuit breaker.

| | Gateway | Accounts |
|---|---|---|
| Web stack | WebFlux on Netty (reactive) | Spring MVC on Tomcat (servlet) |
| How a request runs | No thread waits. The work is a `Mono`/`Flux` pipeline that a few event-loop threads run | One thread per request. The thread waits until loans or cards answers |
| What the breaker wraps | A `Mono` (a result that comes later) | A normal method call (`RestClient`, the default for HTTP service clients) |
| Starter | `spring-cloud-starter-circuitbreaker-reactor-resilience4j` | `spring-cloud-starter-circuitbreaker-resilience4j` |
| Bean it creates | `ReactiveResilience4JCircuitBreakerFactory` | `Resilience4JCircuitBreakerFactory` |

- The gateway's `circuitBreaker` filter needs a **reactive** factory. It counts a failure when the `Mono` ends with an error or a timeout. Only the reactor starter gives this factory.
- Accounts makes **blocking** calls. The plain factory runs the call, then records a success or a failure. The reactor version would only add Project Reactor, and accounts would never use it.

> 💡 **Rule:** match the starter to the web stack. WebFlux or `WebClient` → `…-reactor-resilience4j`. Spring MVC or `RestClient` → `…-resilience4j`.

### Add the same properties

Copy the same `resilience4j.circuitbreaker` block from the gateway (Step 3) into `accounts/src/main/resources/application.yml`. The values are the same:

```yaml
# Circuit breaker for the HTTP service clients (groups "loans" and "cards").
# Used by LoansFallback and CardsFallback.
resilience4j.circuitbreaker:
  configs:
    default:
      slidingWindowSize: 10                     # look at the last 10 calls
      permittedNumberOfCallsInHalfOpenState: 2  # test calls allowed in HALF_OPEN
      failureRateThreshold: 50                  # OPEN when 50% of those calls fail
      waitDurationInOpenState: 10000            # stay OPEN for 10 s, then HALF_OPEN
```

### No "enable" property

That is all. Once the dependency is on the classpath, Spring wraps **every** call of the HTTP service clients in a circuit breaker. You do not set any property to turn it on.

| Property | Default | Effect |
|---|---|---|
| `spring.cloud.circuitbreaker.http-services.enabled` | `true` | Set it to `false` to turn the circuit breaker **off** for HTTP service clients. |

The client groups come from `AccountsApplication`:

```java
@ImportHttpServices(group = "loans", types = LoansClient.class)
@ImportHttpServices(group = "cards", types = CardsClient.class)
```

Spring makes one circuit breaker for each HTTP service group. The circuit breaker gets the **group name**: `loans` and `cards`. A live test of this repo confirmed both names in `/actuator/circuitbreakers`.

### Test it: turn the circuit breaker off

To see what happens **without** the circuit breaker, turn it off in `accounts/src/main/resources/application.yml`:

```yaml
spring:
  cloud:
    circuitbreaker:
      http-services:
        enabled: false
```

1. Start accounts and the gateway. Do **not** start loans.
2. Create a customer for mobile number `1234567890` (`POST /api/create` in accounts).
3. Call:

   ```text
   GET http://localhost:8072/peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=1234567890
   ```

You get this output:

```json
{
    "apiPath": "uri=/api/fetchCustomerDetails",
    "errorCode": "500 INTERNAL_SERVER_ERROR",
    "errorMessage": "No instances available for loans",
    "errorTime": "2026-12-13T09:29:21.961970034"
}
```

- Loans is not registered in Eureka, so the load balancer finds no instance for `loans`.
- No circuit breaker and no fallback stand in front of the call. The error goes up to `GlobalExceptionHandler`, which returns **500**.
- The whole request fails, even though the account data is there. This is the problem the fallback classes in Step 7 solve.

Remove the property again (or set it to `true`) before the next step.

### What if loans is running but slow, or does not answer?

"No instances available" is the easy case: it fails at once. A loans instance that is **registered but does not answer** is worse. The result depends on whether the circuit breaker is on.

**Circuit breaker OFF** (`enabled: false`):

| What loans does | What accounts does | What the client gets |
|---|---|---|
| **Slow**, for example 10 s, then it answers | Its thread waits the full 10 s. This repo sets no connect or read timeout for the HTTP service clients | After **4 s**, the gateway's time limiter on the accounts route fires. The client gets the gateway fallback (`/contactSupport`). Accounts keeps waiting in the background |
| **Hung**: the process is alive but never answers (deadlock, breakpoint, long GC pause) | The connection opens, because the operating system accepts it. Then the thread waits with no limit | The same gateway fallback after 4 s. The accounts thread may never come back |
| **Crashed**, but still in the Eureka cache (it can take up to about 90 s to drop out) | The connection is refused at once | **500** from `GlobalExceptionHandler`, with a "Connection refused" error message |

The gateway hides the problem from the client, but accounts still suffers. Each slow call holds one thread. With enough requests, accounts runs out of threads. This is how a cascading failure starts.

**Circuit breaker ON** (the default, with the fallback classes from Step 7):

| What loans does | What the client gets |
|---|---|
| Slow or hung | After **1 s**, the call counts as failed. `LoansFallback` answers: **200** with `loansDto: null` |
| Crashed (connection refused) | At once: **200** with `loansDto: null` |
| Fails again and again | The breaker goes **OPEN**. Later calls go straight to the fallback and do not call loans at all |

Where does the 1 s come from? Spring Cloud's blocking circuit breaker (`Resilience4JCircuitBreaker`) wraps each call in a Resilience4j **time limiter**. Accounts has no `resilience4j.timelimiter` block, so the Resilience4j default applies: `Duration.ofSeconds(1)`. This time limiter is what protects the accounts threads. Without it, the breaker would count the failure only after the slow call ends.

> 💡 To see the slow case, put a breakpoint in the loans `fetch` method and call `fetchCustomerDetails`. With the breaker on, the answer comes back after about 1 s with `loansDto: null`.

---

## 8. 🧩 Step 7 — Accounts: Fallback Classes

Without a fallback, what happens when loans is down? The error goes to accounts, then to the gateway. The gateway's own circuit breaker then returns its fallback message. So the client gets **nothing** useful, not even the account data.

That is a bad user experience. If only cards is down, we should still return the account and loans data. For cards we can return `null`, default data, or cached data.

Create two classes in the same package as the clients, `com.knowprogram.accounts.service.client`.

### LoansFallback

```java
package com.knowprogram.accounts.service.client;

import com.knowprogram.accounts.dto.LoansDto;
import org.springframework.cloud.client.circuitbreaker.httpservice.HttpServiceFallback;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

// Fallback for the "loans" HTTP service group. When the loans call fails, or its circuit
// breaker is OPEN, Spring calls the method here with the same name and parameters.
// Returning null lets fetchCustomerDetails() still answer with account data only.
@Component
@HttpServiceFallback(value = LoansFallback.class, group = "loans")
public class LoansFallback {

    public ResponseEntity<LoansDto> fetchLoanDetails(String correlationId, String mobileNumber) {
        return null;
    }
}
```

### CardsFallback

`CardsFallback` is the same, with three changes: `group = "cards"`, the method `fetchCardDetails(String correlationId, String mobileNumber)`, and the return type `ResponseEntity<CardsDto>`.

| Part | Meaning |
|---|---|
| `@Component` | Makes the class a Spring bean. Spring finds fallback classes among the beans that carry `@HttpServiceFallback`. |
| `@HttpServiceFallback` | From `org.springframework.cloud.client.circuitbreaker.httpservice` (Spring Cloud Commons). It comes with the circuit breaker dependency. |
| `value = LoansFallback.class` | The class that holds the fallback methods. |
| `group = "loans"` | The HTTP service group. It must match the `group` in `@ImportHttpServices`. |
| `public` method, same signature | Same name, same parameter types and same return type as the client method. |

Compare it with `fetchLoanDetails` in `LoansClient`: same name, same two `String` parameters, same return type. The fallback gets the same arguments the client got. Here it returns `null`. Your project can return cached or default data instead.

---

## 9. 🔍 How Spring Picks the Fallback Method

When a call fails, Spring looks for a method in the fallback class. It uses the **name** and the **parameter types** of the client method.

| Order | Spring looks for | Example for `fetchLoanDetails` |
|---|---|---|
| 1 | Same name, same parameter types | `fetchLoanDetails(String, String)` |
| 2 | Same name, a `Throwable` first, then the same parameter types | `fetchLoanDetails(Throwable, String, String)` |
| — | Neither found | `NoFallbackAvailableException` |

Use form 2 when you want to see the error. For example, to log it:

```java
public ResponseEntity<LoansDto> fetchLoanDetails(Throwable cause, String correlationId,
        String mobileNumber) {
    // log the error here, for example with an SLF4J logger
    System.out.println("Loans call failed: " + cause.getMessage());
    return null;
}
```

> ⚠️ This example is not in the repo. The repo uses form 1. If both forms exist, Spring uses form 1.

> ⚠️ The fallback class and its methods must be `public`.

---

## 10. 🛡️ Step 8 — Accounts: Null Checks in the Service

The fallback returns `null`. Old code called `getBody()` on the result every time. On `null`, that throws a `NullPointerException`. So `CustomerServiceImpl` now checks for `null` first:

```java
ResponseEntity<LoansDto> loansDtoResponseEntity =
        loansClient.fetchLoanDetails(correlationId, mobileNumber);
// null when LoansFallback answered (loans is down or its circuit breaker is OPEN).
if (loansDtoResponseEntity != null) {
    customerAllDetailsDto.setLoansDto(loansDtoResponseEntity.getBody());
}

ResponseEntity<CardsDto> cardsDtoResponseEntity =
        cardsClient.fetchCardDetails(correlationId, mobileNumber);
// null when CardsFallback answered.
if (cardsDtoResponseEntity != null) {
    customerAllDetailsDto.setCardsDto(cardsDtoResponseEntity.getBody());
}
```

If a fallback answered, `loansDto` or `cardsDto` stays `null`. The account data is always there.

---

## 11. 🧪 Step 9 — Accounts Demo: Stop Loans

### Start everything

1. Restart accounts (many changes).
2. Start loans and cards.
3. Restart the gateway, so it gets the latest list from Eureka.

### Happy path

1. Create an account, a card and a loan for mobile number `1234567890`.
2. Call:

   ```text
   GET http://localhost:8072/peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=1234567890
   ```

   You do not need to send `peoplebank-correlation-id`. The gateway's `RequestTraceFilter` adds it when it is missing.
3. You get all the data: account, loans and cards.

Open the **accounts** actuator this time (port 8080, not 8072):

```text
http://localhost:8080/actuator/circuitbreakers
http://localhost:8080/actuator/circuitbreakerevents
```

Before the first `fetchCustomerDetails` call, the list is empty. After it, you see **two** circuit breakers, one for the loans group and one for the cards group. Both are **CLOSED**. The events page shows two SUCCESS events, one for each. The two circuit breakers are named `loans` and `cards`, the group names.

### Stop loans

Stop the loans service. Call `fetchCustomerDetails` again:

```json
{
    "name": "...",
    "email": "...",
    "mobileNumber": "1234567890",
    "accountDTO": { "...": "..." },
    "loansDto": null,
    "cardsDto": { "...": "..." }
}
```

You still get the account and cards data. `loansDto` is `null`. That `null` comes from `LoansFallback`.

Send a few more times. The loans circuit breaker crosses its failure threshold and goes **OPEN**. The events page shows "failure rate exceeded" for loans.

### Stop cards too

Stop cards. Call again. Now both `loansDto` and `cardsDto` are `null`, but the account data is still there. After a few more calls, the cards breaker is OPEN too. Accounts no longer waits on either service.

### Bring them back

1. Start loans and cards again.
2. Wait more than 10 s. The breakers go to HALF_OPEN.
3. Loans and cards use H2 (in-memory). Their data is gone after the restart. Create the card and loan again.
4. Send `fetchCustomerDetails` a few times. The data comes back, and both breakers go to **CLOSED**.

> ⚠️ Create the loan and card **before** you call `fetchCustomerDetails`. Loans and cards use an in-memory H2 database, so the restart deleted their data. Until you create it again, they answer 404 for this mobile number. A 404 ("Loan not found") also counts as a failure: `RestClient` turns it into `HttpClientErrorException$NotFound`, and the breaker counts every exception. If the 2 HALF_OPEN test calls get 404, the breaker goes back to **OPEN**, even though loans and cards are running. `/actuator/circuitbreakerevents` then shows `ERROR ... 404 ... Loan not found`, followed by `HALF_OPEN to OPEN`. To fix it, create the data, wait 10 s, and call again.

> 💡 **Design point.** "This customer has no loan" is a business answer. It does not mean loans is broken. In a real project, tell the breaker not to count it, with `ignoreExceptions` in `resilience4j.circuitbreaker`:
>
> ```yaml
> resilience4j.circuitbreaker:
>   configs:
>     default:
>       ignoreExceptions:
>         - org.springframework.web.client.HttpClientErrorException$NotFound
> ```
>
> An ignored exception counts as neither a success nor a failure. The course does not do this, so the repo leaves it out.

> 💡 Think of a shopping home page. It shows banners, discounts, products and recommendations. If the recommendation service is down, the page still works. It just hides that section. Our fallbacks do the same: the client still gets a useful answer.

---

## 12. ⚖️ Course vs Repo

| Topic | Older course version (Spring Boot 3) | This repo (Spring Boot 4.2, Spring Cloud 2026.0) |
|---|---|---|
| Client | OpenFeign: `@FeignClient(name = "loans", fallback = LoansFallback.class)` | HTTP service client: `LoansClient` with `@HttpExchange`, grouped by `@ImportHttpServices` |
| Fallback class | `implements LoansFeignClient`, methods with `@Override` | Plain class with `@HttpServiceFallback(value = ..., group = ...)`, methods matched by name and parameter types |
| Turn it on | `spring.cloud.openfeign.circuitbreaker.enabled: true` | Nothing. On by default. `spring.cloud.circuitbreaker.http-services.enabled: false` turns it off |

---

## 13. ⏱️ HTTP Timeouts in the Gateway

### The problem

Call the loans contact-info API through the gateway:

```text
GET http://localhost:8072/peoplebank/loans/api/contact-info
```

It answers at once. Now put a breakpoint in `getContactInfo()` of `LoansController` and do not release it. Send again.

- Postman just waits. With no timeout, it waits for minutes. In the course demo, the answer came only after about 1 minute 38 seconds, when the breakpoint was released.
- A thread on the **gateway** waits for loans.
- A thread on **loans** waits for the method to return.

So threads, memory and other resources are tied up. Nobody knows if the answer will ever come.

### Why accounts did not wait

Do the same with the accounts contact-info API. Postman gets an answer **at once**: the fallback message. Why?

The accounts route has the `circuitBreaker` filter. The circuit breaker has its own **time limiter**. The Resilience4j default is **1 second**. After that, the call counts as failed and the fallback runs.

The loans and cards routes have **no circuit breaker**. So we set timeouts ourselves.

### Configure the timeouts

Add `httpclient` under `spring.cloud.gateway.server.webflux` in the gateway's `application.yml`, next to `discovery`:

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          discovery:
            locator:
              enabled: false
              lowerCaseServiceId: true
          # HTTP timeouts for every route. Without them, a slow service keeps the
          # gateway thread waiting with no limit.
          httpclient:
            connect-timeout: 1000   # ms to open the connection
            response-timeout: 10s   # max wait for the response
```

| Property | Value | Meaning |
|---|---|---|
| `connect-timeout` | `1000` (ms) | How long the gateway waits to **open a connection** to the service. A network problem can make this slow. After 1 s, the gateway drops the request. |
| `response-timeout` | `10s` | How long the gateway waits for the **response** after it sends the request. |

> ⚠️ The Spring Cloud Gateway docs page for HTTP timeouts shows the old path, without `server.webflux`. Use the full path above: `spring.cloud.gateway.server.webflux.httpclient.*`.

> 💡 **Why 10 s?** In real projects, the response timeout is often 1 or 2 seconds. Locally we run many apps and containers. A slow laptop can make a call take 3 or 4 seconds. 10 s leaves enough room. The course uses 10 s, and so does the repo. (An older version of these notes used `2s`.)

### Test it

Build and restart the gateway. Call the loans contact-info API with the breakpoint on. Now Postman gets **504 Gateway Timeout** after about **10 seconds**.

### Which timeout wins on each route

These settings are **global**. They apply to every route. On the accounts route, the circuit breaker's time limiter is shorter, so it fires first.

| Route | Circuit breaker? | Timeout that fires first | Client gets |
|---|---|---|---|
| `/peoplebank/accounts/**` | Yes | Time limiter: 1 s default, **4 s** in the repo's final code | Fallback message |
| `/peoplebank/loans/**` | No | `response-timeout` 10 s | 504 Gateway Timeout |
| `/peoplebank/cards/**` | No | `response-timeout` 10 s | 504 Gateway Timeout |

### The 4-second time limiter

The course says it will show later how to change the 1-second default. The repo sets it in the gateway's `application.yml`:

```yaml
resilience4j.timelimiter:
  configs:
    default:
      timeoutDuration: 4s
```

A call on the accounts route that takes longer than 4 s fails and goes to the fallback. The course uses a Java `Customizer` bean for this. The repo does not, because that bean also replaces the circuit breaker settings in YAML. The [retry note](03_Retry_Pattern.md) explains both points.

### Per-route timeouts

Sometimes one route needs its own timeout. Put `connect-timeout` and `response-timeout` in the route's **metadata** (the `metadata` key in YAML, or `.metadata(...)` in the Java route). A per-route `response-timeout` of `-1` turns off the response timeout for that route.

> ⚠️ Per-route timeouts are not in the repo. All routes use the global values.

---

## 14. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Gateway dependency | `spring-cloud-starter-circuitbreaker-reactor-resilience4j` (reactive, because the gateway runs on WebFlux) |
| Gateway filter | `.circuitBreaker(config -> config.setName("accountsCircuitBreaker").setFallbackUri("forward:/contactSupport"))` on the accounts route |
| Properties | `resilience4j.circuitbreaker.configs.default`: window 10, 2 calls in HALF_OPEN, 50% threshold, 10 000 ms OPEN |
| Actuator | `/actuator/circuitbreakers` (state) and `/actuator/circuitbreakerevents` (events) |
| Demo states | Breakpoint in accounts → 504s → OPEN gives 503 → after 10 s HALF_OPEN → success brings CLOSED |
| Gateway fallback | `FallbackController`, `@RequestMapping("/contactSupport")`, returns `Mono<String>` |
| Accounts dependency | `spring-cloud-starter-circuitbreaker-resilience4j` (servlet). On by default for HTTP service clients |
| Turn off | `spring.cloud.circuitbreaker.http-services.enabled: false` |
| Accounts fallbacks | `@Component` + `@HttpServiceFallback(value = LoansFallback.class, group = "loans")`, same for cards |
| Method match | Same name and parameter types. Or a leading `Throwable` parameter. Must be `public` |
| Null checks | `CustomerServiceImpl` checks the `ResponseEntity` for `null` before `getBody()` |
| Demo result | Loans down → account + cards data, `loansDto: null` |
| HTTP timeouts | `spring.cloud.gateway.server.webflux.httpclient.connect-timeout: 1000`, `response-timeout: 10s` |
| Timeout per route | Accounts: time limiter (4 s in the repo). Loans and cards: 10 s response timeout, then 504 |

> 🎯 **Interview Tip:** "I add the circuit breaker in two places. At the gateway, the `circuitBreaker` filter guards a route and forwards to a fallback controller when the breaker is OPEN or the call times out. Inside a service, the HTTP service clients get a circuit breaker for free once the Resilience4j starter is present. An `@HttpServiceFallback` class returns `null` or default data, so the API still returns partial data. For routes without a circuit breaker, I always set the gateway's connect and response timeouts, so no thread waits forever."
