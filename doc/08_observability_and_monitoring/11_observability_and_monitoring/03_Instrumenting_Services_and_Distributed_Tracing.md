# Instrumenting Services and Distributed Tracing

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [OpenTelemetry, Micrometer and Grafana LGTM](02_OpenTelemetry_Micrometer_and_Grafana_LGTM.md)  
> ➡️ Next: [Business Metrics and Debugging with Traces](04_Business_Metrics_and_Debugging_with_Traces.md)

> 💡 **The repo has all this code.** Every service (`accounts`, `loans`, `cards`, `configserver`, `eurekaserver`, `gatewayserver`) has the new `pom.xml` dependencies, the `management.*` properties in `application.yml`, a `logback-spring.xml` and a `config/OpenTelemetryLoggingConfig.java`. The tracing fixes are in `gatewayserver/src/main/resources/application.yml` (`spring.reactor.context-propagation`), `accounts/.../config/HttpClientObservabilityConfig.java` and `gatewayserver/.../filters/` (`RequestLoggingFilter`, `TraceIdResponseFilter`).

## Contents

1. [The Plan: Four Steps in Every Service](#1--the-plan-four-steps-in-every-service)
2. [Step 1 — Three Dependencies](#2--step-1--three-dependencies)
3. [Step 2 — Properties in application.yml](#3--step-2--properties-in-applicationyml)
4. [Step 3 — logback-spring.xml](#4--step-3--logback-springxml)
5. [Step 4 — Connect the Appender to the SDK](#5--step-4--connect-the-appender-to-the-sdk)
6. [Add Useful Log Lines](#6--add-useful-log-lines)
7. [Remove the Correlation ID Filters](#7--remove-the-correlation-id-filters)
8. [First Run: Logs, Metrics and Traces in Grafana](#8--first-run-logs-metrics-and-traces-in-grafana)
9. [Two Defects, One Cause: Thread Hops](#9--two-defects-one-cause-thread-hops)
10. [Fix 1 — Gateway: Reactor Context Propagation](#10--fix-1--gateway-reactor-context-propagation)
11. [Fix 2 — Accounts: RestClient and the Circuit Breaker Threads](#11--fix-2--accounts-restclient-and-the-circuit-breaker-threads)
12. [The Full Trace After the Fix](#12--the-full-trace-after-the-fix)
13. [Repo Extra: The X-Trace-Id Response Header](#13--repo-extra-the-x-trace-id-response-header)
14. [Course vs Repo](#14--course-vs-repo)
15. [Key Takeaways](#15--key-takeaways)

---

## 1. 🧭 The Plan: Four Steps in Every Service

**One rule first:** make every change in **all six services** — accounts, loans, cards, gatewayserver, eurekaserver and configserver. Observability works only if every service sends its data. If accounts sends traces but loans does not, the trace stops when the request reaches loans.

The setup has four steps. The course shows them in accounts first, then repeats them in the other five services. Step 4 needs the OpenTelemetry SDK (Software Development Kit).

1. **Dependencies** in `pom.xml` — three libraries.
2. **Properties** in `application.yml` — where to send the data, the service name, sampling.
3. **`logback-spring.xml`** — every log line goes to the console and to OpenTelemetry.
4. **`OpenTelemetryLoggingConfig`** — connects the log appender to the SDK.

All data goes to the `grafana-lgtm` container from the previous note. LGTM means **L**oki (logs), **G**rafana (the UI), **T**empo (traces) and **M**imir (metrics). The services send the data with OTLP (OpenTelemetry Protocol).

---

## 2. 📦 Step 1 — Three Dependencies

Open `accounts/pom.xml`. Add three dependencies just after `spring-boot-starter-actuator`:

```xml
<!-- Observability: Micrometer + OpenTelemetry send traces, metrics and logs over OTLP. -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-opentelemetry</artifactId>
</dependency>
<!-- Logback appender that also sends every log line to the OTLP endpoint (Loki). -->
<dependency>
    <groupId>io.opentelemetry.instrumentation</groupId>
    <artifactId>opentelemetry-logback-appender-1.0</artifactId>
    <version>${opentelemetry-instrumentation.version}</version>
</dependency>
<!-- Needed by the appender. Boot does not manage it, so tie it to Boot's OpenTelemetry version. -->
<dependency>
    <groupId>io.opentelemetry</groupId>
    <artifactId>opentelemetry-api-incubator</artifactId>
    <version>${opentelemetry.version}-alpha</version>
</dependency>
```

### Versions

- `opentelemetry.version` is **not** defined in our `pom.xml`. Spring Boot 4.2.0 manages it (OpenTelemetry 1.68.0). So the incubator version becomes `1.68.0-alpha`. It always matches the OpenTelemetry API that Boot brings in.
- The appender is not managed by Boot. So the repo pins it in `<properties>`: `<opentelemetry-instrumentation.version>2.34.0-alpha</opentelemetry-instrumentation.version>`.

> ⚠️ These libraries release new versions often. A version that works with one Spring Boot version may fail with another. Use the versions in the repo together with Spring Boot 4.2.0 and Spring Cloud 2026.0.0.

The Jib image tag in all six `pom.xml` files is now `s11`:

```xml
<image>vikas9dev/${project.artifactId}:s11</image>
```

---

## 3. ⚙️ Step 2 — Properties in application.yml

Open `accounts/src/main/resources/application.yml`. Find the `management` key. Add these properties under it. In the repo they sit **before** `endpoints`:

```yaml
management:
  # Observability: send traces, logs and metrics to the OTLP endpoint (grafana-lgtm, port 4318).
  opentelemetry:
    resource-attributes:
      service.name: ${spring.application.name}
      deployment.environment: "development"
    logging:
      export:
        otlp:
          endpoint: http://localhost:4318/v1/logs
    tracing:
      export:
        otlp:
          endpoint: http://localhost:4318/v1/traces
  tracing:
    sampling:
      probability: 1.0   # trace every request (fine for learning, too much for prod)
  otlp:
    metrics:
      export:
        url: http://localhost:4318/v1/metrics
        step: 10s
  metrics:
    tags:
      application: ${spring.application.name}
```

> ⚠️ The indentation matters. If a key is one level off, the property is silently ignored. Compare your file with the repo.

### What each property does

| Property | Value | Why |
|---|---|---|
| `management.opentelemetry.resource-attributes.service.name` | `${spring.application.name}` | Every service "signs its name" on all data it sends. So Grafana can tell an accounts trace from a loans trace. |
| `management.opentelemetry.resource-attributes.deployment.environment` | `development` | Tags data by environment. Override it per environment, for example `production` or `qa`. |
| `management.opentelemetry.logging.export.otlp.endpoint` | `http://localhost:4318/v1/logs` | Where logs go |
| `management.opentelemetry.tracing.export.otlp.endpoint` | `http://localhost:4318/v1/traces` | Where traces go |
| `management.tracing.sampling.probability` | `1.0` | Trace 100% of requests. The default is `0.1` (10%). |
| `management.otlp.metrics.export.url` | `http://localhost:4318/v1/metrics` | Where metrics go |
| `management.otlp.metrics.export.step` | `10s` | Push metrics every 10 seconds |
| `management.metrics.tags.application` | `${spring.application.name}` | Adds an `application` tag to every metric, so you can filter metrics by service |

### Notes on the values

- **Endpoints:** all three use the base URL `http://localhost:4318` (OTLP over HTTP; port **4317** is OTLP over gRPC) and the standard paths `/v1/logs`, `/v1/traces`, `/v1/metrics`.
- **`step`:** logs and traces are sent when they are created. Metrics change slowly, so they are pushed on a fixed interval. Production apps often use 1 or 5 minutes.
- **Sampling 1.0:** in production you would not trace 100%. It costs storage and adds noise. Here we want to see every request while we learn.

### Why metrics sit under a different key

Logs and traces are under `management.opentelemetry`. Metrics are under `management.otlp.metrics`. This is not a typo:

```mermaid
flowchart LR
    APP["Service code"] --> SDK["OpenTelemetry SDK<br/>management.opentelemetry.*"]
    APP --> MR["Micrometer OTLP registry<br/>management.otlp.metrics.*"]
    SDK -->|"/v1/logs<br/>/v1/traces"| LGTM["grafana-lgtm<br/>port 4318"]
    MR -->|"/v1/metrics<br/>every 10s"| LGTM

    classDef app fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef otel fill:#0891B2,stroke:#0891B2,color:#fff
    classDef mic fill:#059669,stroke:#059669,color:#fff
    classDef back fill:#DC2626,stroke:#DC2626,color:#fff
    class APP app
    class SDK otel
    class MR mic
    class LGTM back
```

Logs and traces travel through the **OpenTelemetry SDK**. Metrics travel through **Micrometer's own OTLP registry**.

### The console log pattern

The `logging.pattern.console` property already exists. Add the trace id and span id after the logger name:

```yaml
logging:
  pattern:
    console: ${CONSOLE_LOG_PATTERN:%green(%d{HH:mm:ss.SSS}) %blue(%-5level) %red([%thread]) %yellow(%logger{15}) %magenta([traceId=%X{traceId:-},spanId=%X{spanId:-}]) - %cyan(%msg%n)}
```

- `%X{traceId:-}` reads the key `traceId` from the MDC (Mapped Diagnostic Context). The `:-` part prints an empty value when the key is missing.
- The same works for `spanId`. Without this change, the console does not show them.

---

## 4. 📝 Step 3 — logback-spring.xml

Spring Boot uses Logback for logging by default. To change how Logback behaves, add a file named `logback-spring.xml` under `src/main/resources`. The repo has the same file in all six services:

```xml
<configuration>
    <include resource="org/springframework/boot/logging/logback/defaults.xml"/>
    <include resource="org/springframework/boot/logging/logback/console-appender.xml"/>

    <!-- Sends each log line to OpenTelemetry as well as to the console.
         OpenTelemetryLoggingConfig connects it to the OpenTelemetry SDK once the app is ready. -->
    <appender name="OpenTelemetry" class="io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender">
        <mdcAttributesIncluded>*</mdcAttributesIncluded>
        <captureCodeAttributes>true</captureCodeAttributes>
    </appender>

    <root level="INFO">
        <appender-ref ref="CONSOLE"/>
        <appender-ref ref="OpenTelemetry"/>
    </root>
</configuration>
```

| Part | Meaning |
|---|---|
| The two `<include>` lines | Keep Spring Boot's default logging and its console appender. We add to the defaults. We do not replace them. |
| `<appender name="OpenTelemetry">` | A new appender. The name can be anything. The class comes from the `opentelemetry-logback-appender-1.0` dependency. |
| `mdcAttributesIncluded` = `*` | Copy **all** MDC entries into the exported log record |
| `captureCodeAttributes` = `true` | Record the class and method that wrote the log line |
| `<root>` with two `appender-ref` | Every log line goes to **two** places: the console and OTLP |

**Where does `CONSOLE` come from?** The included `console-appender.xml` defines an appender named `CONSOLE`. The `ref` must use that exact name.

> 💡 **The trace id in exported logs does not come from the MDC setting.** The appender reads the active OpenTelemetry context itself. It stamps the trace id and span id on every log record. So log-to-trace links always work. `mdcAttributesIncluded` only adds your own extra fields.

Your code does not change. You still call `logger.info`, `logger.debug` or `logger.error`.

---

## 5. 🔌 Step 4 — Connect the Appender to the SDK

Step 3 declares the appender. But the appender has no link to the OpenTelemetry SDK yet. The course compares it to a phone that is installed but not plugged into the line.

Create a `config` package under the base package. Add this class (the same class is in all six services):

```java
package com.knowprogram.accounts.config;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Logback creates the OpenTelemetry appender before Spring starts, so the appender has no
// OpenTelemetry SDK yet. When the app is ready, give it the SDK bean so logs go out over OTLP.
@Configuration
public class OpenTelemetryLoggingConfig {

    @Bean
    ApplicationListener<ApplicationReadyEvent> openTelemetryAppenderInstaller(OpenTelemetry openTelemetry) {
        return event -> OpenTelemetryAppender.install(openTelemetry);
    }
}
```

How it works:

1. Spring Boot builds the `OpenTelemetry` bean (the SDK). The bean method gets it as a parameter.
2. It returns a listener for `ApplicationReadyEvent`, which fires when the app has fully started. **Why wait?** The SDK must be fully built first.
3. The listener calls `OpenTelemetryAppender.install(openTelemetry)`. Now the appender hands log records to the SDK, and the SDK exports them to Loki.

> ⚠️ **If you skip this step, nothing fails loudly.** The app runs. Logs print to the console. But **no log line reaches Loki**, because the appender was never connected to the SDK. This is a silent failure.

---

## 6. 🪵 Add Useful Log Lines

Before we test, we need log lines to look at. Use **SLF4J** (Simple Logging Facade for Java) loggers: `org.slf4j.Logger` and `org.slf4j.LoggerFactory`. Spring Boot sends SLF4J calls to Logback. If you use another API, such as Java Util Logging, the log lines skip our Logback appender, and observability for logs does not work.

### accounts

`CustomerController.fetchCustomerDetails` logs at the start and the end:

```java
logger.info("Fetching customer details for mobileNumber: {}", mobileNumber);
CustomerAllDetailsDto customerAllDetailsDto = customerService.fetchCustomerDetails(mobileNumber);
logger.info("Successfully fetched customer details for mobileNumber: {}", mobileNumber);
```

`CustomerServiceImpl` logs around the calls to loans and cards:

```java
// No correlation id header any more: OpenTelemetry adds the trace context
// (traceparent header) to this call by itself.
logger.debug("Calling loans service for mobileNumber: {}", mobileNumber);
ResponseEntity<LoansDto> loansDtoResponseEntity = loansClient.fetchLoanDetails(mobileNumber);
// null when LoansFallback answered (loans is down or its circuit breaker is OPEN).
if (loansDtoResponseEntity != null) {
    customerAllDetailsDto.setLoansDto(loansDtoResponseEntity.getBody());
} else {
    logger.warn("Loans service call failed or fell back for mobileNumber: {}", mobileNumber);
}
```

The cards call has the same shape with `"Calling cards service ..."`.

Other classes get similar lines: `AccountsController` and `AccountService`, `LoansController`/`LoansService`, `CardsController`/`CardsService` (`info` in controllers, `debug`/`warn` in services). The gateway `FallbackController` logs a `warn`: `Circuit breaker fallback triggered, routing request to contactSupport`.

configserver and eurekaserver get no new log lines. They have no business logic.

> 💡 `debug` lines print because each service sets `logging.level.com.knowprogram.<service>: DEBUG` in `application.yml`.

### gatewayserver: RequestLoggingFilter

A new global filter logs every request when it enters the gateway and when it ends:

```java
// Logs each request when it enters the gateway and when it ends, with the time it took.
// Both log lines carry the traceId, so in Grafana they link to the trace of the request.
@Order(1)
@Component
public class RequestLoggingFilter implements GlobalFilter {

    private static final Logger logger = LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long startTimeMillis = System.currentTimeMillis();
        logger.info("Routing request {} {}", exchange.getRequest().getMethod(), exchange.getRequest().getURI());
        return chain.filter(exchange).doFinally(signalType -> {
            long durationMillis = System.currentTimeMillis() - startTimeMillis;
            logger.info("Completed request {} {} with status {} in {} ms",
                    exchange.getRequest().getMethod(), exchange.getRequest().getURI(),
                    exchange.getResponse().getStatusCode(), durationMillis);
        });
    }
}
```

It saves the start time and logs the method and URI. Then it calls the next filter. `doFinally` runs when the request is done and logs the status and the duration in ms.

---

## 7. 🧹 Remove the Correlation ID Filters

In part 06 we built our own tracing: a `peoplebank-correlation-id` header. Now OpenTelemetry does this job with a real trace id. So the hand-made code goes away.

**Deleted from the gateway:** `FilterUtility`, `RequestTraceFilter`, `ResponseTraceFilter`. **In accounts, loans and cards**, no method takes the header any more. A fallback method keeps the same parameters as its client method, so the fallbacks change too.

| File | Before (part 06) | Now |
|---|---|---|
| `CustomerController` | `@RequestHeader("peoplebank-correlation-id") String correlationId` parameter | Removed |
| `ICustomerService` | `fetchCustomerDetails(String mobileNumber, String correlationId)` | `fetchCustomerDetails(String mobileNumber)` |
| `LoansClient`, `CardsClient` | Header parameter + `mobileNumber` | `@RequestParam String mobileNumber` only |
| `LoansFallback`, `CardsFallback` | `(String correlationId, String mobileNumber)` | `(String mobileNumber)` |
| `LoansController`, `CardsController` | Header parameter + `debug` log of the id | Removed. An `info` log of the mobile number instead. |

> ⚠️ **Remove the header everywhere at once.** If loans still has `@RequestHeader("peoplebank-correlation-id")` but nobody sends that header, the request fails at runtime. A request header is required by default.

| | Correlation id (part 06) | OpenTelemetry trace id (part 08) |
|---|---|---|
| Who creates it | Our `RequestTraceFilter` (a UUID, Universally Unique Identifier) | The OpenTelemetry tracer |
| How it travels | Our own header, passed by hand in every client | The standard `traceparent` header, added by the instrumented HTTP client |
| Timing per service | ❌️ No | ✅ Spans with durations |
| Search in a UI | ❌️ Only by grepping logs | ✅ Tempo (traces) and Loki (logs) in Grafana |

---

## 8. 🔍 First Run: Logs, Metrics and Traces in Grafana

### Start everything

1. Make sure the `grafana-lgtm` container runs (previous note). If it does not, the services log many export errors at startup.
2. Start configserver, then eurekaserver, then accounts, loans, cards, and last gatewayserver.
3. The gateway also needs Redis (from the rate limiter in part 07). Start the Redis container, then restart the gateway.

At startup the services print the OTLP URLs they send data to. `traceId` and `spanId` are **empty** in startup lines: startup work is not part of a request, so no trace is active yet. A JDK 25 warning in every service can also be ignored.

### Create data

In Postman, call through the gateway (port 8072):

1. Create an account with mobile number `1234567890` → `201`.
2. Create a card and a loan for the same number.
3. Fetch customer details: `GET http://localhost:8072/peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=1234567890`.

Now the console log lines in gateway, accounts, loans and cards show `[traceId=...,spanId=...]`. Tracing and logging work locally.

### Metrics

Metrics were already there before this chapter: the actuator publishes them at `/actuator/metrics`. Micrometer's new job is to send them out over OTLP in a format that the metrics backend understands.

In Grafana (`http://localhost:3000`, login `admin`/`admin`, skip the password change), open **Drilldown → Metrics**:

- The data source is named **Prometheus**, not Mimir (the previous note explains why). Set the time range to the last 15 or 5 minutes for more detail.
- You see JVM (Java Virtual Machine) memory, threads, disk, database connection pool, HTTP client request metrics and more. Each panel says if the value is an average or a sum over all services.
- Use the **filter** to pick one service: the `application` label lists the names from `management.metrics.tags.application`. The deployment environment label shows `development`; with several environments you pick one here.

> 💡 As a developer, your job is to **send** the data. Building dashboards and alerts on top of it is usually the DevOps team's work. Notes 4 and 5 show a few examples.

### Logs

Open **Drilldown → Logs**. You see the logs of all six services in one place. The data source is **Loki**.

Click **Show logs** on a service to see only its logs, from **all instances** of that service. The gateway shows the `RequestLoggingFilter` lines, for example `Routing request GET ...`.

### Traces

To find one request, you need its trace id. Get it from a log line:

1. In Logs, open an accounts line such as `Successfully fetched customer details for mobileNumber: 1234567890`.
2. The log details show a trace id with a link. Click it. Grafana opens the trace with the **Tempo** data source.
3. You can also open **Drilldown → Traces** and search by trace id.

In the trace you see the gateway span and the accounts span (`fetchCustomerDetails`) with its time. From a span, a button opens the **related logs** of that request. For accounts it shows the controller and service log lines in order. The `scope name` field shows the class that wrote each line.

All log lines of the request **inside accounts** have the same span id (in the demo it started with `52E7`). So among thousands of lines, the trace id and span id find exactly the lines of one request.

### But two things are wrong

| # | What you see | Expected |
|---|---|---|
| 1 | Gateway log lines (from `RequestLoggingFilter`) have **no** trace id or span id | Every gateway line has a trace id |
| 2 | The trace stops at accounts. The calls to loans and cards are missing. | One trace: gateway → accounts → loans + cards |

The next sections fix both.

> 📜 **Older course version.** An earlier version of this course did not push logs and metrics. **Promtail** (later **Alloy**) read the container logs and sent them to a separate Loki. **Prometheus** pulled metrics from `/actuator/prometheus`, which needed `micrometer-registry-prometheus` and a scrape config. The new version pushes all three signals over OTLP to one `grafana/otel-lgtm` container. There is less to set up, and logs carry the trace id from the start.

---

## 9. 🏃 Two Defects, One Cause: Thread Hops

### Confirm defect 2 in the logs

In the accounts logs, find `Calling loans service for mobileNumber` and `Calling cards service for mobileNumber`. Both have the same trace id (in the demo it started with `29B1`). Now look at loans: `Fetching loan details for mobileNumber` has a **different** trace id (`1493...`). Cards also gets a new one. The downstream calls start brand-new, unrelated traces.

> 💡 Some accounts log lines come from the Eureka client in the background. They have no trace id. That is expected: they are not part of a request.

### The cause

The trace context (the current span and its trace id) lives in a **`ThreadLocal`**. A `ThreadLocal` belongs to **one thread**. When work moves to another thread, the new thread has its own empty `ThreadLocal`. The context does not move with the work unless someone copies it.

The course compares it to a **relay race**. The trace context is the baton. When the work passes to a new runner (thread), someone must pass the baton. Otherwise it falls, and the trace breaks.

```mermaid
flowchart LR
    T1["Thread A<br/>has trace context"] -->|"work moves,<br/>context NOT copied"| T2["Thread B<br/>empty ThreadLocal"]
    T2 --> X1["Log line without traceId<br/>(defect 1: gateway)"]
    T2 --> X2["HTTP call without traceparent<br/>new trace (defect 2: accounts)"]

    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    classDef hop fill:#D97706,stroke:#D97706,color:#fff
    class T1 ok
    class T2 hop
    class X1,X2 bad
```

| Defect | Where the thread hop happens |
|---|---|
| 1. Gateway logs have no trace id | Spring Cloud Gateway is reactive. Reactor moves one request across many worker threads. |
| 2. Accounts → loans/cards starts a new trace | The accounts circuit breaker runs the HTTP call on a thread from **its own pool** |

Both fixes do the same thing: copy the context across the thread boundary.

---

## 10. 🔧 Fix 1 — Gateway: Reactor Context Propagation

In a normal blocking app, one thread handles a request from start to end. The baton never changes hands.

A reactive pipeline is a chain of small operators. To stay non-blocking, Reactor switches worker threads between operators. The request may run on thread A, then B, then C. Each switch is a chance to drop the context. When `RequestLoggingFilter` writes its line, the current thread may not have the trace context. So the line has no trace id.

The fix is one property in `gatewayserver/src/main/resources/application.yml`. Put `reactor` directly under `spring` (not under `application`):

```yaml
spring:
  # Copy the trace context (traceId, spanId) across Reactor threads, so logs keep the traceId.
  reactor:
    context-propagation: auto
  application:
    name: "gatewayserver"
```

| Value | Behaviour |
|---|---|
| `limited` (default) | The context is restored only in the `tap` and `handle` Reactor operators |
| `auto` | The context is restored in **every** Reactor operator |

With `auto`, Reactor saves the trace context when one operator ends and restores it when the next one starts. In relay terms: every runner always passes the baton. Now the gateway log lines carry the trace id and show up in Tempo and Loki.

**Why did the gateway already forward the trace to accounts?** The forwarding uses operators that the `limited` mode covers. That is why accounts got the same trace id even before this fix. Only the gateway's own log lines lost it.

---

## 11. 🔧 Fix 2 — Accounts: RestClient and the Circuit Breaker Threads

This fix goes into **accounts only**. Accounts is the only service that calls other services (loans and cards). If another service calls other services in your project, add the same config there.

### How a trace crosses a service boundary

The trace id travels **inside the HTTP request, as a header** (`traceparent`). It is like a label on a package. Loans reads the label and continues the same trace. Two things must both be true:

1. The outgoing call must **add** the header.
2. The thread that makes the call must **have** the trace context to add.

The gateway already passes the context to accounts. So the request thread in accounts has it. Our job is to get it onto the calls to loans and cards.

Create `accounts/src/main/java/com/knowprogram/accounts/config/HttpClientObservabilityConfig.java`:

```java
package com.knowprogram.accounts.config;

import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.restclient.observation.ObservationRestClientCustomizer;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.observation.ClientRequestObservationConvention;
import org.springframework.http.client.observation.DefaultClientRequestObservationConvention;

import java.util.concurrent.Executors;

// Keeps one trace across accounts -> loans and accounts -> cards.
@Configuration
public class HttpClientObservabilityConfig {

    // Observe the RestClient behind the HTTP service clients (LoansClient, CardsClient).
    // Each call becomes a child span and sends the traceparent header to loans and cards.
    @Bean
    RestClientCustomizer tracingRestClientCustomizer(ObservationRegistry observationRegistry) {
        ClientRequestObservationConvention convention = new DefaultClientRequestObservationConvention();
        return new ObservationRestClientCustomizer(observationRegistry, convention);
    }

    // The circuit breaker runs each call on a thread from its own pool. Without this wrapper
    // that thread has no trace context, so the call to loans or cards starts a new trace.
    // ContextExecutorService copies the context (traceId, spanId, MDC) to the pool thread.
    @Bean
    Customizer<Resilience4JCircuitBreakerFactory> contextPropagatingExecutorCustomizer() {
        ContextSnapshotFactory snapshotFactory = ContextSnapshotFactory.builder().build();
        return factory -> factory.configureExecutorService(
                ContextExecutorService.wrap(Executors.newCachedThreadPool(), snapshotFactory));
    }
}
```

### Bean 1 — `RestClientCustomizer`

- `LoansClient` and `CardsClient` are HTTP service clients. A `RestClient` makes the real calls.
- `ObservationRestClientCustomizer` adds **observation** (tracing) to that `RestClient`. It takes the `ObservationRegistry` (which handles tracing data in Spring Boot) and a `DefaultClientRequestObservationConvention`.
- Result: each call to loans or cards becomes a **child span**, and the `traceparent` header goes with it.

The course says Spring Boot auto-configuration should do this one day. For now, we add the bean ourselves.

### Bean 2 — the circuit breaker executor (the real cause)

Bean 1 alone is not enough. The accounts HTTP clients are protected by a **blocking circuit breaker** (part 07). To apply its timeout, it does **not** run the call on the current thread. It hands the call to a **worker thread from its own pool**. That worker thread starts with no trace context. So Bean 1 has nothing to put in the header.

Bean 2 fixes the pool:

1. `ContextSnapshotFactory.builder().build()` creates a factory for context **snapshots**.
2. `ContextExecutorService.wrap(Executors.newCachedThreadPool(), snapshotFactory)` wraps a thread pool. Before a task moves to a pool thread, it takes a snapshot of the current context (trace id, span id, MDC). On the pool thread, it restores that snapshot while the task runs.
3. `factory.configureExecutorService(...)` tells `Resilience4JCircuitBreakerFactory` to use this wrapped pool.

This is the same idea as Fix 1, in a different place: teach the circuit breaker threads to pass the baton.

```mermaid
flowchart LR
    RT["accounts<br/>request thread<br/>(has context)"] --> CEX["ContextExecutorService<br/>snapshot → restore"]
    CEX --> PT["circuit breaker<br/>pool thread<br/>(context restored)"]
    PT --> RC["Observed RestClient<br/>child span + traceparent"]
    RC --> LN["loans 8090"]
    RC --> CD["cards 9000"]

    classDef req fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef fix fill:#D97706,stroke:#D97706,color:#fff
    classDef thr fill:#0891B2,stroke:#0891B2,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class RT req
    class CEX,RC fix
    class PT thr
    class LN,CD svc
```

> 💡 **The general lesson.** Distributed tracing does not survive every thread change by itself. A reactive pipeline, a circuit breaker, or any background executor moves work to a new thread. Copy the context across, or the trace breaks without any error. This is how `ThreadLocal` works. It is not a bug in the tools.

---

## 12. ✅ The Full Trace After the Fix

1. Build. Restart accounts (new beans), then restart the gateway (new property).
2. Accounts uses in-memory H2, so the restart lost the account. Create it again with `1234567890`. Loans and cards were not restarted, so their data is still there.
3. Call fetch customer details again → success.

In **Drilldown → Logs**, open a gateway line from `RequestLoggingFilter`. It now has a trace id. Click it. Tempo shows the whole trace:

| Span | Time in the demo | How to read it |
|---|---|---|
| gatewayserver | 379.34 ms | Total time of the request |
| accounts | 342 ms | Part of the gateway time. The gap (about 37 ms) is time spent in the gateway itself. |
| loans | 46 ms | Called from accounts |
| cards | 88 ms | Called from accounts |

With this view you can find the **slow** service (the bottleneck) and see **how far** a failed request got. The **Node graph** shows the path of the request. **Related logs** on a span show its log lines, for example from `CustomerController` in accounts.

> ✅ **Checked on this repo (Spring Boot 4.2.0, `grafana/otel-lgtm:0.43.0`).** One call to `fetchCustomerDetails` through the gateway gave:
> - **Tempo:** one trace with spans from 4 services: gatewayserver 2, accounts 3, loans 1, cards 1.
> - **Loki:** log lines with the same `trace_id` from the same 4 services (gateway 2, accounts 5, loans 1, cards 1).
> - **Accounts log:** the trace id also shows on the circuit breaker thread (`pool-8-thread-1`), so Fix 2 works.
> - **Response:** an `X-Trace-Id` header with the same id (section 13).
>
> **Tip:** right after startup, accounts may return `loansDto` and `cardsDto` as `null`, and its log shows "No servers available". The load balancer has not seen loans and cards in Eureka yet. Wait about 30 seconds and call again.

---

## 13. 🏷️ Repo Extra: The X-Trace-Id Response Header

The part-06 `ResponseTraceFilter` returned the correlation id to the client. That was useful: a user could quote the id to the support team. The repo keeps this feature with the **trace id**. `gatewayserver/.../filters/TraceIdResponseFilter.java`:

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

- `Tracer` and `Span` are Micrometer Tracing types (`io.micrometer.tracing`). The OpenTelemetry starter provides the `Tracer` bean.
- `beforeCommit` runs just before the response headers are sent.
- `tracer.currentSpan()` gives the active span. Its `context().traceId()` is the trace id. If there is no span, no header is added.

Use it: send any request through port 8072 and read the `X-Trace-Id` response header in Postman. Paste the value into **Drilldown → Traces** to open that exact request.

---

## 14. 🔀 Course vs Repo

| Topic | Course | Repo |
|---|---|---|
| Spring Boot | 4.1 | 4.2.0 (Spring Cloud 2026.0.0, Java 25) |
| Dependency versions | Versions written in the `pom.xml` | Appender: property `opentelemetry-instrumentation.version` = `2.34.0-alpha`. Incubator: `${opentelemetry.version}-alpha`, so it follows Boot's OpenTelemetry 1.68.0 |
| Service class names | `AccountsServiceImpl`, `LoanServiceImpl`, `CardServiceImpl` | `AccountService`, `LoansService`, `CardsService` (same log lines idea) |
| Trace id for the client | No header. The old correlation-id response header is deleted. | `TraceIdResponseFilter` adds `X-Trace-Id` to every gateway response |
| Startup empty trace id | Course links it to the appender being installed after startup | The console fields read the MDC. They are empty because no request (span) is active during startup. |

---

## 15. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Scope | Add the setup to **all six** services, or the trace breaks at the first service without it |
| Dependencies | `spring-boot-starter-opentelemetry` (traces + metrics), `opentelemetry-logback-appender-1.0` (logs with trace id), `opentelemetry-api-incubator` (appender helper) |
| Logs + traces config | `management.opentelemetry.logging.export.otlp.endpoint` and `...tracing.export.otlp.endpoint` → `http://localhost:4318/v1/logs` and `/v1/traces` |
| Metrics config | `management.otlp.metrics.export.url` → `/v1/metrics`, `step: 10s` (Micrometer's OTLP registry, not the OpenTelemetry SDK) |
| Identity + sampling | `resource-attributes`: `service.name`, `deployment.environment`. Metrics tag `application`. `management.tracing.sampling.probability: 1.0` (default `0.1`) |
| Appender install | `OpenTelemetryAppender.install(openTelemetry)` on `ApplicationReadyEvent`. Skip it and no log reaches Loki, with no error |
| Correlation id | Part-06 filters deleted. The OpenTelemetry trace id and `traceparent` header replace them |
| Root cause of broken traces | The context is in a `ThreadLocal`. A thread change drops it |
| Gateway fix | `spring.reactor.context-propagation: auto` |
| Accounts fix | `ObservationRestClientCustomizer` + circuit breaker pool wrapped with `ContextExecutorService.wrap(..., ContextSnapshotFactory)` |
| Repo extra | `X-Trace-Id` response header from `TraceIdResponseFilter` |

> 🎯 **Interview Tip:** "With Spring Boot 4, I add the OpenTelemetry starter for traces and metrics and the OpenTelemetry Logback appender for logs. Every service sends all three over OTLP, tagged with its service name. The tricky part is context propagation. The trace context lives in a `ThreadLocal`, so every thread change can break the trace. In our gateway I set `spring.reactor.context-propagation: auto`. In accounts, the circuit breaker ran HTTP calls on its own pool, so loans and cards started new traces. I wrapped that pool with `ContextExecutorService` and added an observed `RestClient`. After that, one trace showed the whole path with the time spent in each service."
