# Cross-Cutting Concerns: Tracing and Logging with a Correlation ID

> [!NOTE]
> 🛠️ **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Custom Routing and Filters](03_Custom_Routing_and_Filters.md)  
> ➡️ Next: [Gateway Patterns and Docker Compose](05_Gateway_Patterns_and_Docker_Compose.md)

> 📝 Revision questions for this chapter: [08_API_Gateway_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/08_API_Gateway_QnA.md)

> 📂 **Code in this repo:** the three filters are in `gatewayserver/src/main/java/com/knowprogram/gatewayserver/filters/`. The accounts, loans and cards changes (sections 7 and 8) are in the same branch. The snippets in this note match that code.

## Contents

1. [The Goal: One ID for One Request](#1--the-goal-one-id-for-one-request)
2. [The Plan: Three Classes in the Gateway](#2--the-plan-three-classes-in-the-gateway)
3. [FilterUtility: the Shared Helper](#3--filterutility-the-shared-helper)
4. [RequestTraceFilter: the Pre-Filter](#4--requesttracefilter-the-pre-filter)
5. [ResponseTraceFilter: the Post-Filter](#5--responsetracefilter-the-post-filter)
6. [Turn On DEBUG Logs](#6--turn-on-debug-logs)
7. [Changes in accounts](#7--changes-in-accounts)
8. [Changes in loans and cards](#8--changes-in-loans-and-cards)
9. [Run and Test](#9--run-and-test)
10. [What Comes Later: Micrometer Tracing](#10--what-comes-later-micrometer-tracing)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 🧭 The Goal: One ID for One Request

One client call can touch many services. `GET /api/fetchCustomerDetails` goes from the gateway to accounts. Then accounts calls loans and cards. Each service writes its own log file.

When a customer reports a problem, we must find **their** request in four log files. Without a shared key, this is very hard.

The plan:

1. The gateway gets a request from outside. It creates a random **correlation ID**.
2. The gateway puts the ID in a request header: `peoplebank-correlation-id`.
3. Every service reads the header, logs the ID and sends it on to the next service.
4. The gateway also puts the same ID in the **response** header. So the client knows it too.

```mermaid
flowchart LR
    C["Client"] -->|"no ID"| G["gatewayserver<br/>8072<br/>creates the ID"]
    G -->|"peoplebank-correlation-id"| A["accounts<br/>8080"]
    A -->|"same header<br/>(HTTP client)"| L["loans<br/>8090"]
    A -->|"same header<br/>(HTTP client)"| K["cards<br/>9000"]
    G -.->|"ID in the<br/>response header"| C

    classDef edge fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef client fill:#D97706,stroke:#D97706,color:#fff
    class G edge
    class A,L,K svc
    class C client
```

**How it helps:** the client sends the ID with the support ticket. A developer searches all logs for that ID.

| Logs that contain the ID | What it tells the developer |
|---|---|
| gateway, accounts, loans, cards | The request reached every service. Look for a logic bug |
| gateway, accounts, loans — but **not** cards | The request never reached cards. Check the call from accounts to cards |
| gateway only | The request failed in the gateway or on the way to accounts |

> 💡 Logging, tracing, auditing and security are **cross-cutting concerns**. Every service needs them. The gateway is the edge server, so it is a good single place to start them.

---

## 2. 🗂️ The Plan: Three Classes in the Gateway

**Why a custom filter?** The built-in filters add **fixed** values. For example, `AddRequestHeader` and `AddResponseHeader` add the same value on every call. We need a **new random value per request**, and the same value on the response. No built-in filter does this, so we write our own.

Create a new package `com.knowprogram.gatewayserver.filters` in the gateway project (`gatewayserver/src/main/java/com/knowprogram/gatewayserver/filters/`). It holds three classes:

| Class | Type | Job |
|---|---|---|
| `FilterUtility` | `@Component` | Common code: header name, read the ID, set the ID on the request |
| `RequestTraceFilter` | `GlobalFilter`, `@Order(1)` | **Pre-filter.** Runs before routing. Creates the ID if it is missing |
| `ResponseTraceFilter` | `@Configuration` with a `GlobalFilter` `@Bean` | **Post-filter.** Runs after the response comes back. Copies the ID into the response header |

A **global filter** runs for **every** request that hits the gateway. A route filter (like `AddResponseHeader` in the previous note) runs only for one route.

### Spring Cloud Gateway is reactive

The gateway runs on the **reactive** stack (Spring WebFlux), not the Servlet stack. So the filter code uses reactive types:

| Type | Meaning |
|---|---|
| `ServerWebExchange` | Holds the current request **and** response |
| `GatewayFilterChain` | The list of filters still to run. `chain.filter(exchange)` calls the next one |
| `Mono<T>` | A reactive result with **0 or 1** item |
| `Flux<T>` | A reactive result with **0 to many** items |
| `Mono<Void>` | "Finished, with no value." A filter returns this |

---

## 3. 🧰 FilterUtility: the Shared Helper

Both filters need the header name and the same read/write code. So we put it in one helper class.

```java
package com.knowprogram.gatewayserver.filters;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import java.util.List;

@Component
public class FilterUtility {

    public static final String CORRELATION_ID = "peoplebank-correlation-id";

    public String getCorrelationId(HttpHeaders requestHeaders) {
        List<String> values = requestHeaders.get(CORRELATION_ID);
        if (values != null) {
            return values.stream()
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }

    public ServerWebExchange setRequestHeader(ServerWebExchange exchange, String name, String value) {
        return exchange.mutate()
                .request(exchange.getRequest()
                        .mutate()
                        .header(name, value)
                        .build())
                .build();
    }

    public ServerWebExchange setCorrelationId(ServerWebExchange exchange, String correlationId) {
        return setRequestHeader(exchange, CORRELATION_ID, correlationId);
    }
}
```

| Method | What it does |
|---|---|
| `getCorrelationId` | Returns the first value of the header, or `null` if the header is not there |
| `setRequestHeader` | Builds a **new** exchange with one extra request header |
| `setCorrelationId` | Calls `setRequestHeader` with our header name |

> ⚠️ The request in a `ServerWebExchange` is **read-only**. You cannot just add a header to it. You call `mutate()`, add the header, call `build()`, and use the **new** exchange from then on. If you ignore the return value, the header is lost.

> 💡 The course uses its own name for this header. This repo uses `peoplebank-correlation-id`. The name is only a string, but every service must use the **exact same** one.

---

## 4. ➡️ RequestTraceFilter: the Pre-Filter

This filter runs first, for every request. It checks for the header. If the header is missing, it creates an ID.

```java
package com.knowprogram.gatewayserver.filters;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Order(1)
@Component
public class RequestTraceFilter implements GlobalFilter {

    private static final Logger logger = LoggerFactory.getLogger(RequestTraceFilter.class);

    private final FilterUtility filterUtility;

    public RequestTraceFilter(FilterUtility filterUtility) {
        this.filterUtility = filterUtility;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        HttpHeaders requestHeaders = exchange.getRequest().getHeaders();
        if (isCorrelationIdPresent(requestHeaders)) {
            logger.debug("peoplebank-correlation-id found in RequestTraceFilter : {}",
                    filterUtility.getCorrelationId(requestHeaders));
        } else {
            String correlationId = generateCorrelationId();
            exchange = filterUtility.setCorrelationId(exchange, correlationId);
            logger.debug("peoplebank-correlation-id generated in RequestTraceFilter : {}", correlationId);
        }
        return chain.filter(exchange);
    }

    private boolean isCorrelationIdPresent(HttpHeaders requestHeaders) {
        return filterUtility.getCorrelationId(requestHeaders) != null;
    }

    private String generateCorrelationId() {
        return UUID.randomUUID().toString();
    }
}
```

Line by line:

| Part | Why |
|---|---|
| `@Component` | Makes the filter a Spring bean. The gateway only finds filters that are beans |
| `@Order(1)` | Sets the run order when there are many filters. A lower number runs earlier |
| `implements GlobalFilter` | The filter runs for **all** routes. We must override `filter(exchange, chain)` |
| `isCorrelationIdPresent(...)` | If the ID is already there, keep it. Do not make a new one |
| `UUID.randomUUID()` | Creates a random, unique value for the ID |
| `exchange = filterUtility.setCorrelationId(...)` | Replaces the exchange with the new one that has the header |
| `return chain.filter(exchange)` | Hands the (new) exchange to the next filter. Without it, the request stops here |

**Why check for an existing ID?** A request can pass through the gateway more than once, for example after an internal re-route. If we always made a new ID, we would overwrite the first one. Then the logs no longer join up.

> ⚠️ Always `return chain.filter(exchange)` with the **updated** exchange. If you pass the old one, the services never see the header.

---

## 5. ⬅️ ResponseTraceFilter: the Post-Filter

This class shows the **second way** to write a global filter. We do not implement the interface. We create a `@Bean` of type `GlobalFilter` inside a `@Configuration` class.

```java
package com.knowprogram.gatewayserver.filters;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import reactor.core.publisher.Mono;

@Configuration
public class ResponseTraceFilter {

    private static final Logger logger = LoggerFactory.getLogger(ResponseTraceFilter.class);

    private final FilterUtility filterUtility;

    public ResponseTraceFilter(FilterUtility filterUtility) {
        this.filterUtility = filterUtility;
    }

    @Bean
    public GlobalFilter postGlobalFilter() {
        return (exchange, chain) -> {
            return chain.filter(exchange).then(Mono.fromRunnable(() -> {
                HttpHeaders requestHeaders = exchange.getRequest().getHeaders();
                String correlationId = filterUtility.getCorrelationId(requestHeaders);
                logger.debug("Updated the correlation id to the outbound headers: {}", correlationId);
                exchange.getResponse()
                        .getHeaders()
                        .add(FilterUtility.CORRELATION_ID, correlationId);
            }));
        };
    }
}
```

| Part | Why |
|---|---|
| `@Bean GlobalFilter postGlobalFilter()` | Registers the lambda as a global filter. The method name can be anything |
| `(exchange, chain) -> ...` | The same two inputs as `filter(...)` in `RequestTraceFilter` |
| `chain.filter(exchange)` | Runs the rest of the chain. The request goes to the service |
| `.then(...)` | Runs the code inside **only after** the service has answered |
| `Mono.fromRunnable(...)` | Wraps plain code (no return value) as a `Mono` |
| `exchange.getRequest().getHeaders()` | Reads the ID that `RequestTraceFilter` put on the request |
| `exchange.getResponse().getHeaders().add(...)` | Adds the same ID to the response for the client |

> ✅ **Tested end to end.** With configserver, eurekaserver, accounts, loans, cards and the gateway running, a call to `/peoplebank/accounts/api/fetchCustomerDetails` returns the `peoplebank-correlation-id` header. The same ID shows up in the gateway, accounts, loans and cards logs. So the header added inside `.then(...)` does reach the client.

### Pre-filter vs post-filter

| | Pre-filter | Post-filter |
|---|---|---|
| Example | `RequestTraceFilter` | `ResponseTraceFilter` |
| Runs | Before the request goes to the service | After the response comes back |
| How | Code **before** `return chain.filter(exchange)` | Code inside `chain.filter(exchange).then(...)` |
| Works on | The request | The response |

> 💡 **Why the post-filter can read the ID.** `ResponseTraceFilter` has no `@Order`, so the gateway runs it **after** `RequestTraceFilter` (order 1). It gets the **new** exchange that already has the header. That is why it reads the ID from the **request** headers.

---

## 6. 📝 Turn On DEBUG Logs

All the log lines in the filters use `logger.debug(...)`. Spring Boot logs at `INFO` by default, so DEBUG lines do not show. Turn DEBUG on for our own package only.

In the gateway's `gatewayserver/src/main/resources/application.yml`:

```yaml
logging:
  level:
    com:
      knowprogram:
        gatewayserver: DEBUG
```

In accounts, loans and cards, add the same block to `<service>/src/main/resources/application.yml`, with their own package:

| Service | Property |
|---|---|
| gatewayserver | `logging.level.com.knowprogram.gatewayserver: DEBUG` |
| accounts | `logging.level.com.knowprogram.accounts: DEBUG` |
| loans | `logging.level.com.knowprogram.loans: DEBUG` |
| cards | `logging.level.com.knowprogram.cards: DEBUG` |

> ⚠️ The key must match the **real** package name. In the course demo, the instructor first wrote a wrong package name in this property. The logs stayed empty, and there was no error. If your DEBUG lines do not show, check this key first. Here the package is `com.knowprogram.<service>`.

---

## 7. 🏦 Changes in accounts

The gateway now sends the header. Each service must accept it, log it and pass it on.

We do not change every API. We change only `GET /api/fetchCustomerDetails`, because it is the one call that goes through accounts, loans **and** cards. You can repeat the same steps for other APIs.

> 📂 All paths below are under `accounts/src/main/java/com/knowprogram/accounts/`.

Five files change in accounts:

| File | Method | Change |
|---|---|---|
| `controller/CustomerController.java` | `fetchCustomerDetails` | New `@RequestHeader` parameter, a log line, pass the ID to the service |
| `service/ICustomerService.java` | `fetchCustomerDetails` | New `correlationId` parameter |
| `service/CustomerServiceImpl.java` | `fetchCustomerDetails` | New parameter, pass the ID to both HTTP service clients |
| `service/client/LoansClient.java` | `fetchLoanDetails` | New `@RequestHeader` parameter |
| `service/client/CardsClient.java` | `fetchCardDetails` | New `@RequestHeader` parameter |

### Step 1 — CustomerController

Before this change, the method had one parameter: the `@RequestParam` `mobileNumber`. Add a `@RequestHeader` parameter **before** it, add a logger, and pass the ID to the service.

```java
private static final Logger logger = LoggerFactory.getLogger(CustomerController.class);

@GetMapping("/fetchCustomerDetails")
public ResponseEntity<CustomerAllDetailsDto> fetchCustomerDetails(
        @RequestHeader("peoplebank-correlation-id") String correlationId,
        @RequestParam
        @Pattern(regexp = "(^$|[0-9]{10})", message = "Mobile Number must be 10 digits")
        String mobileNumber) {
    logger.debug("peoplebank-correlation-id found: {}", correlationId);
    CustomerAllDetailsDto customerAllDetailsDto =
            customerService.fetchCustomerDetails(mobileNumber, correlationId);
    return ResponseEntity.status(HttpStatus.OK).body(customerAllDetailsDto);
}
```

New imports: `org.slf4j.Logger`, `org.slf4j.LoggerFactory`, `org.springframework.web.bind.annotation.RequestHeader`.

`@RequestHeader("peoplebank-correlation-id")` reads one header out of all the request headers. Its value goes into `correlationId`. The name must be the same as `FilterUtility.CORRELATION_ID` in the gateway.

> ⚠️ `@RequestHeader` is **required** by default. If you call accounts directly on port 8080 without the header, you get `400 Bad Request`. Through the gateway the header is always there. Add the header by hand in Postman when you call a service directly.

### Step 2 — ICustomerService

```java
public interface ICustomerService {

    /**
     * @param mobileNumber  - Input Mobile Number
     * @param correlationId - Correlation ID value generated at the Edge server
     * @return Customer Details based on a given mobileNumber
     */
    CustomerAllDetailsDto fetchCustomerDetails(String mobileNumber, String correlationId);
}
```

### Step 3 — CustomerServiceImpl

Only the method signature and the two client calls change. The rest of the method stays the same.

```java
@Override
public CustomerAllDetailsDto fetchCustomerDetails(String mobileNumber, String correlationId) {
    // ... find customer and account, build customerAllDetailsDto (no change) ...

    ResponseEntity<LoansDto> loansDtoResponseEntity =
            loansClient.fetchLoanDetails(correlationId, mobileNumber);
    if (loansDtoResponseEntity.getBody() != null)
        customerAllDetailsDto.setLoansDto(loansDtoResponseEntity.getBody());

    ResponseEntity<CardsDto> cardsDtoResponseEntity =
            cardsClient.fetchCardDetails(correlationId, mobileNumber);
    if (cardsDtoResponseEntity.getBody() != null)
        customerAllDetailsDto.setCardsDto(cardsDtoResponseEntity.getBody());

    return customerAllDetailsDto;
}
```

### Step 4 — The two HTTP service clients

Add `@RequestHeader` as the **first** parameter of the `@GetExchange` method. The client then sends the value as an HTTP header on the call to loans or cards.

```java
@HttpExchange("/api")
public interface LoansClient {

    @GetExchange(value = "/fetch", accept = "application/json")
    ResponseEntity<LoansDto> fetchLoanDetails(
            @RequestHeader("peoplebank-correlation-id") String correlationId,
            @RequestParam String mobileNumber);
}
```

```java
@HttpExchange("/api")
public interface CardsClient {

    @GetExchange(value = "/fetch", accept = "application/json")
    ResponseEntity<CardsDto> fetchCardDetails(
            @RequestHeader("peoplebank-correlation-id") String correlationId,
            @RequestParam String mobileNumber);
}
```

---

## 8. 💳 Changes in loans and cards

An HTTP service client is a **contract**. It must match the real API on the other side. The clients now send a header, so the loans and cards controllers must accept it.

> 📂 Files: `loans/src/main/java/com/knowprogram/loans/controller/LoansController.java` and `cards/src/main/java/com/knowprogram/cards/controller/CardsController.java`.

### loans — `LoansController.fetchLoanDetails`

```java
private static final Logger logger = LoggerFactory.getLogger(LoansController.class);

@GetMapping("/fetch")
public ResponseEntity<LoansDto> fetchLoanDetails(
    @RequestHeader("peoplebank-correlation-id") String correlationId,
    @RequestParam
    @Pattern(regexp = "[0-9]{10}", message = "Mobile Number should be 10 digits")
    String mobileNumber) {
    logger.debug("peoplebank-correlation-id found: {}", correlationId);
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(loansService.fetchLoan(mobileNumber));
}
```

### cards — `CardsController.fetchCardDetails`

```java
private static final Logger logger = LoggerFactory.getLogger(CardsController.class);

@GetMapping("/fetch")
public ResponseEntity<CardsDto> fetchCardDetails(
    @RequestHeader("peoplebank-correlation-id") String correlationId,
    @RequestParam
    @Pattern(regexp = "(^$|[0-9]{10})", message = "Mobile number must be 10 digits")
    String mobileNumber) {
    logger.debug("peoplebank-correlation-id found: {}", correlationId);
    CardsDto cardsDto = cardsService.fetchCard(mobileNumber);
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(cardsDto);
}
```

> 💡 Copy the logger line carefully. If you paste it from `CardsController` into `LoansController`, change the class name to `LoansController.class`. Otherwise the logs show the wrong class.

The full path of the ID:

| Step | Where | What happens |
|---|---|---|
| 1 | gateway `RequestTraceFilter` | Creates the ID and adds the request header |
| 2 | accounts `CustomerController` | Reads the header, logs it, passes it to the service |
| 3 | accounts `CustomerServiceImpl` | Passes it to `LoansClient` and `CardsClient` |
| 4 | loans `LoansController` / cards `CardsController` | Reads the header and logs it |
| 5 | gateway `ResponseTraceFilter` | Copies the ID into the response header |

---

## 9. ▶️ Run and Test

1. Start configserver (8071) and eurekaserver (8070).
2. Start accounts, loans and cards.
3. Start the gateway (8072) **last**, so it gets the full service list from Eureka.
4. Clear the console of all four services. Then only the new log lines show, and they are easy to find.

> 💡 Like the course, the repo goes back to H2 in part 05 to save RAM. H2 keeps data in memory, so the data is lost on every restart. After you restart a service, create the test data again.

### Create data and fetch it through the gateway

Call the APIs through the gateway with the route prefix from the [previous note](03_Custom_Routing_and_Filters.md). This note assumes the prefix `/peoplebank/<service>`.

| Request | Expected |
|---|---|
| `POST http://localhost:8072/peoplebank/accounts/api/create` | `201` |
| `POST http://localhost:8072/peoplebank/loans/api/create?mobileNumber=<number>` | `201` |
| `POST http://localhost:8072/peoplebank/cards/api/create?mobileNumber=<number>` | `201` |
| `GET http://localhost:8072/peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=<number>` | `200` with customer, account, loan and card |

Every response now has a `peoplebank-correlation-id` header, also the `201` ones. Each request gets a new ID.

### Check the logs

Copy the ID from the `fetchCustomerDetails` response header. Search for it in each log:

| Service | Log lines with the ID |
|---|---|
| gatewayserver | 2 — "generated in RequestTraceFilter" and "Updated the correlation id to the outbound headers" |
| accounts | 1 — from `CustomerController` |
| loans | 1 — from `LoansController` |
| cards | 1 — from `CardsController` |

The message part of each line looks like this (the ID is an example):

```text
gatewayserver : peoplebank-correlation-id generated in RequestTraceFilter : 3f2a9c1e-7b4d-4e8a-9f10-2c6d8e5b7a41
accounts      : peoplebank-correlation-id found: 3f2a9c1e-7b4d-4e8a-9f10-2c6d8e5b7a41
loans         : peoplebank-correlation-id found: 3f2a9c1e-7b4d-4e8a-9f10-2c6d8e5b7a41
cards         : peoplebank-correlation-id found: 3f2a9c1e-7b4d-4e8a-9f10-2c6d8e5b7a41
gatewayserver : Updated the correlation id to the outbound headers: 3f2a9c1e-7b4d-4e8a-9f10-2c6d8e5b7a41
```

If one service has no line, the request did not reach it, or its DEBUG level is not set (see [section 6](#6--turn-on-debug-logs)).

### Optional: send your own ID

Add the header `peoplebank-correlation-id: test-123` to the request in Postman. Now the gateway does **not** make a new ID:

- The gateway logs "found in RequestTraceFilter : test-123", not "generated".
- The response header has `test-123`.
- accounts, loans and cards log `test-123`.

This tests the `if` branch of `RequestTraceFilter`.

### Common problems

| What you see | Likely cause | Fix |
|---|---|---|
| Response has the header, but no DEBUG lines in a service | Wrong package in `logging.level` | Use `com.knowprogram.<service>`, then rebuild and restart |
| `404` on `fetchCustomerDetails` right after a restart | H2 lost the data. DevTools restarts the service when you rebuild | Create the account, loan and card again |
| `400 Bad Request` when you call loans or cards directly | The controller now needs the header | Add `peoplebank-correlation-id` by hand, or call through the gateway |
| accounts fails to call loans or cards | The client and the controller do not match | Add `@RequestHeader` on both sides (sections 7 and 8) |

---

## 10. 🔭 What Comes Later: Micrometer Tracing

This note builds tracing **by hand**. It works, but it has limits:

| Limit of the manual way | Why it hurts |
|---|---|
| Every method needs a new parameter | Controller, service and HTTP service client all change for each API |
| Easy to forget one call | One missing `@RequestHeader` breaks the chain |
| Only an ID, no timing | You cannot see how long each service took |
| Log lines differ by service | Hard to search across all services in one tool |

In the **observability** part of this course, this manual code is replaced by **Micrometer Tracing** with **OpenTelemetry**. They create and pass a trace ID and span ID **automatically**. They add the IDs to every log line and send timing data to a tool such as Grafana Tempo. You will not write these filters again.

> 💡 The manual way is still worth learning. It shows what the automatic tools do for you: create an ID at the edge, pass it in a header, log it everywhere.

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Correlation ID | One random ID per client request, shared by every service, used to search the logs |
| Header name | `peoplebank-correlation-id` — the same string in gateway, accounts, loans and cards |
| Package | `com.knowprogram.gatewayserver.filters` holds `FilterUtility`, `RequestTraceFilter`, `ResponseTraceFilter` |
| `GlobalFilter` | Runs for every route. Write it as a class (`implements GlobalFilter`) or as a `@Bean` |
| `@Order(1)` | Controls the filter order. Lower runs first |
| Pre-filter | Code before `chain.filter(exchange)`. Works on the request |
| Post-filter | Code in `chain.filter(exchange).then(Mono.fromRunnable(...))`. Works on the response |
| `mutate()` | The request is read-only. Build a new exchange and pass **that** one on |
| Keep an existing ID | Do not overwrite an ID that is already there |
| Services | `@RequestHeader` in the controller, a new parameter in the service, `@RequestHeader` in each HTTP service client |
| Client contract | The client and the target controller must both have the header parameter |
| DEBUG logs | `logging.level.com.knowprogram.<service>: DEBUG`. A wrong package name gives no error, just no logs |
| In the repo | Filters in `gatewayserver/.../filters/`; header changes in `CustomerController`, `LoansClient`, `CardsClient`, `LoansController`, `CardsController` |
| Later | Micrometer Tracing + OpenTelemetry replace this manual code |

> 🎯 **Interview Tip:** "The gateway creates a correlation ID for each request and puts it in a header. Every service reads it, logs it and passes it on through the HTTP service clients. The gateway also returns it in the response. With one ID from a support ticket, we can follow a request through all the logs. In production I would use Micrometer Tracing with OpenTelemetry, which does this automatically."
