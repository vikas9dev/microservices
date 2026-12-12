# Observability: Logs, Metrics and Traces

> [!NOTE]  
> 📖 **CONCEPT** — why microservices are hard to debug and watch, what observability and monitoring mean, the three pillars (metrics, logs, traces), and how a trace ID ties one request together.  
> ⬅️ Previous: [Bulkhead, Aspect Order and Docker Compose](../../07_resilience/10_resilience/05_Bulkhead_Aspect_Order_and_Docker_Compose.md)  
> ➡️ Next: [OpenTelemetry, Micrometer and Grafana LGTM](02_OpenTelemetry_Micrometer_and_Grafana_LGTM.md)

> 💡 **What the repo has.** This note is mostly theory. Where it shows code (sections 6 and 7), the code is the real code of this part: the log pattern in every `application.yml` and the `X-Trace-Id` filter in the gateway. The next notes add the tools step by step.

## Contents

1. [Challenge 8: Why Microservices Are Hard to Watch](#1--challenge-8-why-microservices-are-hard-to-watch)
2. [Observability vs Monitoring](#2--observability-vs-monitoring)
3. [The Three Pillars: Metrics, Logs, Traces](#3--the-three-pillars-metrics-logs-traces)
4. [The Hospital Analogy](#4--the-hospital-analogy)
5. [Why We Need Centralised Logging](#5--why-we-need-centralised-logging)
6. [Trace ID, Span ID and Tags](#6--trace-id-span-id-and-tags)
7. [The Trace ID in This Repo](#7--the-trace-id-in-this-repo)
8. [Life Without a Trace vs With a Trace](#8--life-without-a-trace-vs-with-a-trace)
9. [Key Takeaways](#9--key-takeaways)

---

## 1. 🚨 Challenge 8: Why Microservices Are Hard to Watch

So far the course solved seven challenges of microservices. Challenge 8 is **observability and monitoring**.

Before the definitions, look at the problems. In a monolith, each one is easy. In a microservice network, each one is hard.

| # | Question | Monolith | Microservices |
|---|---|---|---|
| 1 | How do we **debug** a request? | One application. You debug in one place | One request can travel through many services and containers. Where did it fail? |
| 2 | Where are the **logs**? | One application writes to one folder. You download the file and read it | Every service writes its own logs in its own container. A request can touch 20+ services. Checking each container by hand is slow and boring work |
| 3 | Which service is **slow**? | One process. A profiler shows the slow method | You must know how long the request spent in **each** service. Only then can you find the slow one |
| 4 | Are the services **healthy**? | One app to check | CPU (Central Processing Unit), memory and JVM (Java Virtual Machine) data for hundreds of containers |

### "We already have Actuator"

True. Spring Boot Actuator shows health and metrics for **one** service. But with hundreds of containers, you cannot open each Actuator endpoint one by one. We need:

- one **central place** that shows the health of all services, and
- **alerts and notifications** when a service behaves in an unusual way.

### Why alerts?

Nobody can watch dashboards 24 hours a day, 7 days a week. So the system must send an alert **by itself** when a service starts to behave badly. Then the team can act before a small problem becomes an outage.

```mermaid
flowchart LR
    P1["Debug one request<br/>across services"] --> S["Observability<br/>and monitoring"]
    P2["Logs spread over<br/>many containers"] --> S
    P3["Find the slow<br/>service"] --> S
    P4["Health of hundreds<br/>of containers"] --> S
    S --> A["Alerts when<br/>something is wrong"]

    classDef problem fill:#DC2626,stroke:#DC2626,color:#fff
    classDef solution fill:#059669,stroke:#059669,color:#fff
    classDef alert fill:#D97706,stroke:#D97706,color:#fff
    class P1,P2,P3,P4 problem
    class S solution
    class A alert
```

---

## 2. 🔭 Observability vs Monitoring

The course starts with a scenario. It is 2 AM. Your services start to return **500 errors** in production. Customers are angry. You do not know why, or where the errors come from.

Observability is the difference between **guessing** and **knowing**.

People often use the two words as if they mean the same thing. They do not.

| | Monitoring | Observability |
|---|---|---|
| In one line | Tells you **that** something is wrong | Lets you ask **why** it is wrong, and keep asking new questions without a redeploy |
| Purpose | Find and fix problems | Understand the internal state of the system |
| Goal question | "Is something broken?" | "How does this system really behave?" |
| Mindset | **Reactive.** You set an alarm and react when it fires | **Proactive.** You explore and understand the system before things break |
| Data | Metrics, logs, traces | The same metrics, logs, traces |
| What it does with the data | **Collects** the data, shows dashboards, raises alerts | **Understands** the data, finds the root cause |

The data is the same. The difference is **how** you use it.

### The smoke alarm

- A smoke alarm tells you one thing: something is wrong. That is **monitoring**.
- Being able to ask "which room? which chemical? since when?" is **observability**. It gives much deeper insight.

### The iceberg

Monitoring and observability are not enemies. **Monitoring is part of observability.**

```mermaid
flowchart TB
    M["Monitoring — the tip you see<br/>high CPU, error spikes, downtime"]
    O["Observability — the mass under the water<br/>why it happens: a hidden exception,<br/>a slow downstream service"]
    M --- O

    classDef tip fill:#0891B2,stroke:#0891B2,color:#fff
    classDef deep fill:#2563EB,stroke:#2563EB,color:#fff
    class M tip
    class O deep
```

- **Monitoring** shows the visible symptom, for example "error rate is high in accounts".
- **Observability** explains the cause, for example "a `NullPointerException` in one method" or "the cards call takes 3 seconds".

### Definition

> **Observability** is the ability to understand the **internal state** of a system **only by looking at its outputs**. In microservices, we get it by collecting and analysing **metrics, logs and traces**.

> 💡 In one line: **monitoring collects data and reacts to problems. Observability understands the data, so you find and fix the problem faster.**

---

## 3. 🏛️ The Three Pillars: Metrics, Logs, Traces

Observability stands on three pillars. Remember these three words. Every later note comes back to them.

| Pillar | What it is | Answers | Examples |
|---|---|---|---|
| **Metrics** | Numbers measured over time | "How much? How often?" | CPU usage, memory usage, response time, request count, error count |
| **Logs** | Separate events, each with a timestamp | "What happened?" | Errors, exceptions, unexpected events, "Calling loans service" |
| **Traces** | The journey of **one** request across services | "Where did the time go?" | gateway → accounts → loans → cards, with the time spent in each |

### Metrics

- Numbers that show the health and performance of a service.
- Good for **trends** and **thresholds**. Example: "alert me when CPU stays above 80%".
- They are cheap to store, because each one is only a number with a timestamp.

### Logs

A log entry usually has:

- a **timestamp** — when the event happened,
- a **message** — what happened,
- extra **context** — for example the thread, the class, or (later in this part) the trace ID.

Logs have **severity levels**:

| Level | Use |
|---|---|
| `TRACE` | Very detailed information. Least important |
| `DEBUG` | Details for developers |
| `INFO` | Normal events of the application |
| `WARN` | Something unexpected, but the app still works |
| `ERROR` | Something failed |

- In **development and test**, turn on `DEBUG` and `INFO` to see more.
- In **production**, log fewer levels (for example `INFO` and above, or only `WARN` and `ERROR`). This keeps the noise and the cost low.

> 💡 This repo sets `DEBUG` for its own packages, for learning. Each `application.yml` has, for example, `logging.level.com.knowprogram.accounts: DEBUG`.

### Traces

- A trace follows **one request** through every service it touches.
- It shows each hop and **how long** each hop took.
- This is how you find a **performance bottleneck**: the hop with the longest time.

> 💡 Each pillar alone is not enough. Metrics say "accounts is slow". The trace says "the slow part is the call to cards". The logs of that trace say "cards threw a timeout". Together they give the full picture.

---

## 4. 🏥 The Hospital Analogy

The course maps every idea of this part to a hospital. Keep this picture in mind for the whole part.

| Hospital | Observability | Why it fits |
|---|---|---|
| The **patient** | A **request** that flows through the system | It is the thing everyone wants to understand and treat |
| The **vitals monitor** next to the bed (heart rate, oxygen) | **Metrics** | Numbers read all the time. They show general health over time |
| The **medical chart** at the foot of the bed | **Logs** | A written record of single events: what happened, when, how |
| The **transfer log**: emergency → radiology → lab → back, each stop with a timestamp | **Distributed trace** | Shows which rooms the patient passed through and how long each stop took |
| The **one screen** the doctor looks at (vitals, chart and images together) | **Grafana** | The doctor does not run to each machine. One view shows everything |
| The **common standard** every hospital can read | **OpenTelemetry** | An open, vendor-neutral format for all telemetry data |

```mermaid
flowchart LR
    R["Request<br/>(patient)"] --> M["Metrics<br/>(vitals)"]
    R --> L["Logs<br/>(chart)"]
    R --> T["Traces<br/>(transfer log)"]
    M --> OT["OpenTelemetry<br/>(common standard)"]
    L --> OT
    T --> OT
    OT --> G["Grafana<br/>(one screen)"]

    classDef req fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef pillar fill:#0891B2,stroke:#0891B2,color:#fff
    classDef std fill:#D97706,stroke:#D97706,color:#fff
    classDef ui fill:#059669,stroke:#059669,color:#fff
    class R req
    class M,L,T pillar
    class OT std
    class G ui
```

> 💡 Telemetry is the data a system sends out about itself: metrics, logs and traces. OpenTelemetry and Grafana are the topic of the next note.

---

## 5. 📚 Why We Need Centralised Logging

"We always had logs. Why is this suddenly a big deal?"

### Monolith vs microservices

| Monolith | Microservices |
|---|---|
| One stack trace tells the whole story | One click can call many services. Each service is a separate JVM with its own log stream |
| One thread, one call stack, one log file | Services run in different containers, hosts, even cloud regions |
| Easy to follow one request | Logs are spread over many places |

In PeopleBank, one click on "fetch customer details" goes gateway → accounts → loans and cards. That is four services, so four separate log streams.

### Walk through the pain

A customer dashboard takes **4 seconds** to load. You start to investigate:

1. You open the **gateway** log. It only says the request was slow. It cannot even say if the delay was before or after it forwarded the call.
2. You open the **accounts** log. You find dozens of lines from many users at the same time. Which lines belong to **this** customer's click?
3. You do the same for **cards** and **loans**.
4. In production, each service runs **several instances** behind a load balancer. So you search (number of services × number of instances) files.
5. Each instance has a clock that is a little different from the others.

### The real blocker: correlation

The problem is **not** the number of log lines. The problem is **correlation**.

- A timestamp alone cannot prove that line 482 in `accounts.log` and line 17 in `cards.log` came from the **same** request.
- In real production traffic, hundreds of requests mix together every second.

What is missing is **one ID**:

- created **once**, at the gateway,
- carried through **every hop**,
- written on **every log line** of that request.

This ID is the **trace ID** (section 6).

In the hospital: a monolith is one patient in one ward with one chart. Microservices are a patient moved between four departments, and each department keeps paper notes with **no shared patient ID**. Hospitals fix this with one patient ID. We fix it with one trace ID.

### The solution: one central place for all logs

**Centralised logging** (log aggregation) sends the logs of **all** services to **one** place. There, you can index, search, filter and group them.

| Benefit | Why it helps |
|---|---|
| One source of truth | No need to log in to each server or container to read a file |
| Faster debugging | Search all services at once, for example by trace ID |
| Search, filter, visualise | Filter by service, level or time, across all services |
| Less work for developers and DevOps | One tool instead of many files |

### Do not build it yourself

Should each microservice have its own code that ships its logs somewhere? Writing that code by hand is a bad idea:

- It adds code that is not business logic.
- It takes developer time away from customer problems.
- It mixes two concerns in one service.

So we use **standard tools**. Common log tools in the industry are the EFK stack (Elasticsearch, Fluentd, Kibana), Graylog, Grafana Loki, Splunk and Datadog.

> 💡 **Older course version.** The older course used Grafana **Loki** for logs, with **Promtail** (later **Alloy**) as an agent. The agent read the log output of each container and pushed it to Loki. Metrics went to a separate **Prometheus** container that pulled `/actuator/prometheus` from each service. That was several containers and config files.
>
> **This part (and this repo)** uses **OpenTelemetry** instead. Each service sends its logs, metrics and traces itself, over OTLP (OpenTelemetry Protocol), to **one** container: `grafana/otel-lgtm`. No hand-written log shipping code: only dependencies, a logback appender, a small config class that installs it, and properties. Why the change: one standard format for all three pillars, and one container to run. Notes 2 and 3 show the setup.

---

## 6. 🆔 Trace ID, Span ID and Tags

### One trace, four spans

A **trace** is the whole journey of one request. A **span** is one piece of work inside it, with a start time and an end time.

This is the course's example: one call to `fetchCustomerDetails`, broken into four spans.

```text
                0    20    40    60    80   100  110 ms
gatewayserver   |=========================================|   0 – 110 ms
  accounts       |=====================================|       5 – 105 ms
    cards              |==================|                   20 –  70 ms
    loans                                 |===========|       70 – 100 ms
```

| Span | Start – end | Meaning |
|---|---|---|
| gatewayserver | 0 – 110 ms | The gateway is the entry and the exit point. So its span covers the whole request, end to end |
| accounts | 5 – 105 ms | Inside the gateway span |
| cards | 20 – 70 ms | Called by accounts |
| loans | 70 – 100 ms | Called by accounts, **after** cards |

Just by looking at the bars, you see the **shape** of the request: where the time went, and which call ran when. No search and no guessing.

**One trace ID ties all four spans together.** The course says this is exactly the view you see later in Grafana.

> 💡 **Course vs repo:** in the course picture, accounts calls cards first, then loans. In this repo, `CustomerServiceImpl` calls **loans first**, then cards. So in Grafana you see the loans span before the cards span.

### How the trace ID flows

```mermaid
flowchart LR
    C["Client"] --> G["gatewayserver<br/>creates trace ID<br/>span A"]
    G --> A["accounts<br/>same trace ID<br/>span B"]
    A --> L["loans<br/>same trace ID<br/>span C"]
    A --> CA["cards<br/>same trace ID<br/>span D"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class C client
    class G gw
    class A,L,CA svc
```

1. The client request reaches the **edge server** (the gateway), the first service in the network.
2. The gateway **creates a trace ID**.
3. The trace ID **stays the same** for the whole request: in the gateway log, the accounts log, the loans log and the cards log.
4. Each service has its **own span ID**. All the log lines that one service writes for this request share that span ID. In the course slide, both loans log lines share the span ID `9e5b7581`.

| | Trace ID | Span ID |
|---|---|---|
| Scope | The **whole journey** of one request | **One piece of work**, for example the work in one service |
| Same across | Every service, even 100 of them | The log lines written inside that piece of work |
| Use | Find **all** logs and spans of one request | Find the logs of one service for this request |

> 💡 The course keeps it simple: one span per service. In real OpenTelemetry, one service can create **more than one** span. For example, accounts can have one span for the incoming request and one more for each outgoing HTTP call. Note 3 shows this in Grafana.

### Tags

You can also add **metadata** to logs and spans with **tags**. In the course slide, each log line has the service name as a tag: `gatewayserver`, `accounts`, `loans`, `cards`. It is a small addition, but very useful when you filter later.

> 💡 In this repo, the service name comes from `management.opentelemetry.resource-attributes.service.name` in each `application.yml`. Every log, metric and span that the service sends carries it. Note 3 explains these properties.

---

## 7. 🔗 The Trace ID in This Repo

### The trace ID on every console log line

Every service's `application.yml` has this log pattern (accounts shown):

```yaml
logging:
  pattern:
    console: ${CONSOLE_LOG_PATTERN:%green(%d{HH:mm:ss.SSS}) %blue(%-5level) %red([%thread]) %yellow(%logger{15}) %magenta([traceId=%X{traceId:-},spanId=%X{spanId:-}]) - %cyan(%msg%n)}
```

| Part | Meaning |
|---|---|
| `%X{traceId:-}` | Reads `traceId` from the MDC (Mapped Diagnostic Context). The tracing library puts it there. `:-` prints nothing if it is missing |
| `%X{spanId:-}` | The same for the span ID |
| `${CONSOLE_LOG_PATTERN:...}` | An environment variable can replace the whole pattern. The text after `:` is the default |

So each console line has the shape `... [traceId=<trace id>,spanId=<span id>] - <message>`. Lines written outside a request (for example at startup) have empty values.

### The gateway sends the trace ID back to the client

The gateway adds the trace ID to every response as the `X-Trace-Id` header. A client, or the support team, can then search for this ID in Grafana.

```java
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

| Part | Why |
|---|---|
| `Tracer` (`io.micrometer.tracing`) | Gives the current span of the request |
| `beforeCommit(...)` | Adds the header just before the response is sent |
| `currentSpan.context().traceId()` | The trace ID of this request |

> 💡 **Course vs repo — the old correlation ID is gone.** In part 06, the gateway made its own ID: `RequestTraceFilter` put a UUID in the `peoplebank-correlation-id` header, and `ResponseTraceFilter` sent it back ([Cross-Cutting Concerns: Tracing](../../06_api_gateway_and_routing/09_api_gateway_and_routing/04_Cross_Cutting_Concerns_Tracing.md)). In this part, `FilterUtility`, `RequestTraceFilter` and `ResponseTraceFilter` are **deleted**. accounts, loans and cards no longer take `@RequestHeader("peoplebank-correlation-id")`. OpenTelemetry now creates the trace ID and passes it from service to service by itself.

---

## 8. ⚖️ Life Without a Trace vs With a Trace

| Task | ❌️ Without a trace | ✅ With a trace |
|---|---|---|
| Find a slow request | Search 4+ log files by an approximate time, and hope the clocks agree | One click in Grafana opens the exact request |
| Find which hop was slow | Guess: the network? a garbage collection pause? a slow database query? | The duration of each span shows the exact hop, in milliseconds |
| Link log lines across services | No shared key. Pure guesswork | The trace ID is on every log line, added automatically |
| At scale (many instances per service) | Dig through dozens of log streams by hand | The same one click, however many instances run |

This is what a trace ID gives us, and why observability matters.

### What comes next

| Note | Topic |
|---|---|
| 2 | OpenTelemetry, Micrometer, and the Grafana LGTM stack. LGTM = **L**oki (logs), **G**rafana (the screen), **T**empo (traces), **M**imir (metrics, the course's name for the M) |
| 3 | Add the dependencies and config to every service. See the first logs and traces in Grafana. Fix broken traces |
| 4 | Business metrics (counters) and debugging with traces |
| 5 | Grafana dashboards, alerts, and the whole part in Docker Compose |

---

## 9. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Challenge 8 | Microservices make four things hard: debug one request, find its logs, find the slow service, watch the health of all services |
| Actuator is not enough | It shows one service. We need one central place and automatic alerts |
| Monitoring | Tells you **that** something is wrong. Reactive. Collects data, shows dashboards, raises alerts |
| Observability | Lets you ask **why**, without a redeploy. Proactive. Understands the data. Monitoring is part of it (the tip of the iceberg) |
| Three pillars | **Metrics** = numbers over time (how much, how often). **Logs** = events with a timestamp (what happened). **Traces** = the journey of one request (where the time went) |
| Hospital analogy | Patient = request, vitals = metrics, chart = logs, transfer log = trace, one screen = Grafana, common standard = OpenTelemetry |
| Centralised logging | All logs in one searchable place. Use a standard tool, do not write your own log shipping code |
| The real problem | Not log volume but **correlation**: a timestamp cannot prove two lines belong to one request |
| Trace ID | Created once at the gateway, the same in every service, on every log line |
| Span ID | One piece of work (in the simple picture, one per service). Its log lines share it |
| This repo | Log pattern `[traceId=...,spanId=...]` in every service. The gateway returns `X-Trace-Id`. The part 06 `peoplebank-correlation-id` filters are deleted |

> 🎯 **Interview Tip:** "Monitoring tells me that something is broken. Observability lets me find out why. I collect three kinds of data: metrics for trends and alerts, logs for what happened, and traces for where the time went. The trace ID is the key. The gateway creates it once, every service puts it on its log lines, and the gateway returns it to the client as `X-Trace-Id`. With that one ID, I can open the full request in Grafana and see the logs of every service for it."
