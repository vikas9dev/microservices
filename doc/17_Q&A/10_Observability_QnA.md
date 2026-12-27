# Observability and Monitoring — Q&A

**Observability and Monitoring — Q&A** | Interview questions on monitoring vs observability, the three signals (logs, metrics, traces), OpenTelemetry and Micrometer, distributed tracing and log correlation, business metrics, dashboards, alerting, and the Grafana LGTM stack in Docker Compose.

- [1. Observability, Monitoring and the Three Signals](#observability-basics)
- [2. OpenTelemetry, Micrometer and Grafana LGTM](#otel-micrometer-lgtm)
- [3. Distributed Tracing and Log Correlation](#distributed-tracing)
- [4. Business Metrics and Debugging with Traces](#business-metrics-debugging)
- [5. Dashboards, Alerting and Docker Compose](#dashboards-alerting-compose)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Observability, Monitoring and the Three Signals](#observability-basics) | 3 |
| 2 | [OpenTelemetry, Micrometer and Grafana LGTM](#otel-micrometer-lgtm) | 4 |
| 3 | [Distributed Tracing and Log Correlation](#distributed-tracing) | 5 |
| 4 | [Business Metrics and Debugging with Traces](#business-metrics-debugging) | 3 |
| 5 | [Dashboards, Alerting and Docker Compose](#dashboards-alerting-compose) | 3 |
| | **Total** | **18** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [Observability: logs, metrics and traces](../08_observability_and_monitoring/11_observability_and_monitoring/01_Observability_Logs_Metrics_and_Traces.md) · [OpenTelemetry, Micrometer and Grafana LGTM](../08_observability_and_monitoring/11_observability_and_monitoring/02_OpenTelemetry_Micrometer_and_Grafana_LGTM.md) · [Instrumenting services and distributed tracing](../08_observability_and_monitoring/11_observability_and_monitoring/03_Instrumenting_Services_and_Distributed_Tracing.md) · [Business metrics and debugging with traces](../08_observability_and_monitoring/11_observability_and_monitoring/04_Business_Metrics_and_Debugging_with_Traces.md) · [Grafana dashboards, alerting and Docker Compose](../08_observability_and_monitoring/11_observability_and_monitoring/05_Grafana_Dashboards_Alerting_and_Docker_Compose.md)

---

<a id="observability-basics"></a>

## 1. Observability, Monitoring and the Three Signals

1. **🔭 What is the difference between monitoring and observability? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Both use the same data: metrics, logs and traces. The difference is **how** you use the data.

| | Monitoring | Observability |
|---|---|---|
| **In one line** | Tells you **that** something is wrong | Lets you find out **why** it is wrong |
| **Questions** | Questions you planned for: "Is the error rate above 1%?" | New questions you did not plan for: "Why are only these users slow?" |
| **Tools** | Dashboards and alerts on known numbers | Metrics, logs and traces that you explore together |
| **Mindset** | Reactive. An alarm fires and you react | Proactive. You study how the system behaves |

- 🚨 A smoke alarm is **monitoring**. It says only "there is smoke".
- 🔎 Asking "which room? since when? what is burning?" is **observability**.
- 🧊 Monitoring is **part of** observability. Monitoring shows the symptom. Observability explains the cause.

**Definition:** observability is the ability to understand the **internal state** of a system only from its **outputs**.

🔑 **Key Point:** an observable system answers a new question **without a new deploy**. You do not add a log line and release again to find the cause.

🎯 **Interview Tip:** "Monitoring tells me that something is broken. Observability lets me ask why. I need both: alerts to tell me about the problem, then traces and logs to find the cause."

---

</details>

---

2. **🏛️ What are the three pillars of observability? Which question does each one answer? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Signal | What it is | Question it answers | Cost |
|---|---|---|---|
| 📈 **Metrics** | Numbers measured over time | "How much? How often? Is it getting worse?" | Low. One number per time step |
| 📜 **Logs** | Single events, each with a timestamp | "What exactly happened?" | High at volume. Every event is stored |
| 🧵 **Traces** | The path of **one** request across services | "Where did the time go? Where did it fail?" | Medium to high. Usually sampled |

**How they work together in one incident:**

1. A **metric** alert fires: the error rate of accounts is high. You know **that** something is wrong.
2. A **trace** of one failed request shows the bad hop: the call to cards. You know **where**.
3. The **logs** of that trace show a timeout exception in cards. You know **why**.

**Strong and weak points:**

- 📈 Metrics are cheap and good for alerts. But they have no detail about one request.
- 📜 Logs have full detail. But they are hard to connect across services.
- 🧵 Traces connect the services. But they cost more, so teams keep only a sample.

🔑 **Key Point:** no single signal is enough. The **trace ID** links the three: it is on the spans and on every log line.

📝 **Note:** in this repo, every PeopleBank service sends all three signals to one `grafana/otel-lgtm` container. Loki stores the logs, Tempo the traces and Prometheus the metrics.

---

</details>

---

3. **📊 What are the main metric types? Why do we use percentiles and not averages for latency? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Type | Behaviour | Example | How to read it |
|---|---|---|---|
| **Counter** | Only goes up. Starts at 0 again after a restart | Requests served, accounts created | Use the **rate** per second, not the raw total |
| **Gauge** | The current value. Goes up and down | Heap used, live threads, queue size | Read the value as it is |
| **Timer** | Counts events and adds up their time | HTTP request latency | Rate and average. Percentiles if buckets are on |
| **Histogram** | Sorts values into buckets | Latency buckets, response size | Percentiles such as p95 and p99 |

**What a percentile means:** p99 = 2 s means 99% of requests finish within 2 seconds. The other 1% are slower.

**Why an average is not enough.** Take 100 requests. 95 take 100 ms. 5 take 4 s.

| Measure | Value | What it tells you |
|---|---|---|
| Average | 295 ms | "Looks fine" |
| p50 (median) | 100 ms | The typical user is fast |
| p99 | 4 s | Some users wait 40 times longer |

- 👥 The slow requests are real users. Often they are the users with the most data.
- 🔁 One page can call many services. So a user meets a slow call more often than 1% of the time.
- 🎯 Set latency targets on percentiles. For example: "p99 under 500 ms".

📝 **Note:** the repo's Grafana dashboard shows the **average** latency (the sum divided by the count). That is fine for learning. Real alerts need percentiles.

<details>
<summary><strong>🤔 Doubt: Each instance reports its own p99. Can I average them?</strong></summary>

No. You cannot average percentiles.

- The average ignores how many requests each instance served.
- An instance with 10 requests then counts as much as one with 10,000.

The correct way:

1. Each instance exports **histogram buckets**: how many requests were under 100 ms, under 500 ms and so on.
2. The metrics store **adds the buckets** of all instances.
3. It computes the percentile from the summed buckets.

In PromQL it looks like this (the metric name is only an example):

```promql
histogram_quantile(0.99, sum by (le) (rate(http_request_duration_seconds_bucket[5m])))
```

---

</details>
<br/>

---

</details>

---

<a id="otel-micrometer-lgtm"></a>

## 2. OpenTelemetry, Micrometer and Grafana LGTM

1. **🌐 What is OpenTelemetry? Explain the API, the SDK, OTLP and the Collector. 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**OpenTelemetry (OTel)** is an open-source, vendor-neutral standard to **produce and send** telemetry: logs, metrics and traces. It is a CNCF (Cloud Native Computing Foundation) project.

**The problem it solves:** vendor lock-in. Before OTel, each monitoring tool wanted its own agent and its own data format. A move to another tool meant new code.

| Part | What it is | Job |
|---|---|---|
| **API** | The interfaces that code and libraries call | Create spans, metrics and log records. Does nothing without an SDK |
| **SDK** | The implementation inside your process | Sampling, batching, resource attributes such as `service.name`, export |
| **OTLP** | The wire protocol | Carries all three signals. gRPC on port `4317`, HTTP on port `4318` |
| **Collector** | A separate process between the apps and the backends | Receive, process (batch, filter, sample), then export to one or more backends |

```mermaid
flowchart LR
    APP["Spring Boot services<br/>OTel API + SDK"] -->|"OTLP<br/>4317 gRPC / 4318 HTTP"| COL["OTel Collector<br/>receive, process, export"]
    COL --> L["Loki<br/>logs"]
    COL --> T["Tempo<br/>traces"]
    COL --> P["Prometheus<br/>metrics"]
    L --> G["Grafana<br/>:3000"]
    T --> G
    P --> G

    classDef app fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef col fill:#DC2626,stroke:#DC2626,color:#fff
    classDef store fill:#0891B2,stroke:#0891B2,color:#fff
    classDef ui fill:#D97706,stroke:#D97706,color:#fff
    class APP app
    class COL col
    class L,T,P store
    class G ui
```

**Why put a Collector in the middle?**

- 🔌 Apps know one address. To add or change a backend, you change the Collector config. No app is deployed again.
- 📦 Batching and retries run outside the app.
- 🧹 It can drop sensitive fields before the data leaves your network.
- 🎲 It can do tail sampling (see section 3).

🔑 **Key Point:** OTel does **not** store or show data. A backend does that: Tempo, Loki, Prometheus or a paid product.

📝 **Note:** in this repo, the Collector runs **inside** the `grafana/otel-lgtm` container. The services use OTLP over HTTP on port `4318`.

🎯 **Interview Tip:** "OpenTelemetry is the standard to produce and ship telemetry. It is not a backend. Because every side speaks OTLP, I change the backend with config, not with code."

---

</details>

---

2. **📏 What is Micrometer? Why does Spring Boot use both Micrometer and OpenTelemetry? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Micrometer is like SLF4J, but for metrics.** It is a vendor-neutral facade. You record a number once, and it can go to many monitoring systems.

- 📦 Spring Boot Actuator is built on Micrometer.
- 🎁 It gives many metrics with no code: JVM memory, HTTP timings, connection pool.
- 🧵 **Micrometer Tracing** is a sibling project. It creates trace IDs and span IDs.

**They are two layers, not rivals:**

| Layer | Job |
|---|---|
| **Micrometer** | The API that your code and Spring call |
| **OpenTelemetry + OTLP** | The delivery to the backend |

**Who creates and who exports each signal:**

| Signal | Who creates it | Who exports it | Property in this repo |
|---|---|---|---|
| Traces | Micrometer Tracing | OpenTelemetry SDK | `management.opentelemetry.tracing.export.otlp.endpoint` |
| Logs | Logback | OpenTelemetry Logback appender, then the SDK | `management.opentelemetry.logging.export.otlp.endpoint` |
| Metrics | Micrometer `MeterRegistry` | Micrometer's own OTLP registry | `management.otlp.metrics.export.url` |

- 🚪 Different producers, one exit. All three signals leave over OTLP on port `4318`.
- ⏱️ `step: 10s` means Micrometer pushes the metrics every 10 seconds.
- 📦 One starter brings most of it: `spring-boot-starter-opentelemetry`. The Logback appender is a separate dependency.

**Why not use only the OpenTelemetry SDK?** Then you lose all of Spring Boot's built-in metrics. They are written against Micrometer.

📝 **Note:** this answer is specific to Spring Boot. The idea behind it is general: keep the API in your code apart from the delivery.

---

</details>

---

3. **🚚 Push or pull: how do metrics reach the backend? Compare OTLP push with Prometheus scraping. 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Pull (Prometheus scrape) | Push (OTLP) |
|---|---|---|
| **Who starts the call** | The backend calls each service, for example `/actuator/prometheus` | Each service calls the backend |
| **What the backend must know** | Every target: a scrape list or service discovery | Nothing. Each service knows one endpoint |
| **"Is the service down?"** | Free. A failed scrape shows it (the `up` metric) | Not free. You must alert on **missing data** |
| **Short-lived jobs** | The job may end before the next scrape | Works well. The job pushes before it exits |
| **Network** | The backend must reach every instance | Only outgoing calls from the services |
| **Load control** | The backend sets the pace | Many clients can flood the backend. A Collector batches and buffers |
| **Signals** | Metrics only | Logs, metrics and traces on one protocol |

**In this course:**

- 🕰️ The older course version used **pull**. Each service added `micrometer-registry-prometheus`. A `prometheus.yml` file listed every service.
- 🚀 This repo uses **push**. Each service sends its metrics every 10 seconds to `http://localhost:4318/v1/metrics`.

⚠️ **Caution:** with push, a dead service sends nothing, and nothing fails. The demo alert of this course handles this. It counts the services that sent `jvm_threads_live` in the last 30 seconds. It fires when the count is not 6. It also treats "no data" as an alert.

🎯 **Interview Tip:** do not call one model better. Pull gives a free health check and central control. Push is simpler for the services and works for all three signals. Say which one fits the case.

---

</details>

---

4. **🗄️ What is the Grafana LGTM stack? Why does it have one store per signal? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Letter | Tool | Stores | Shape of the data | Query language |
|---|---|---|---|---|
| **L** | **Loki** | Logs | Text lines | LogQL |
| **G** | **Grafana** | Nothing. It is the UI: dashboards, search, alerts | — | — |
| **T** | **Tempo** | Traces | A tree of spans for one request | TraceQL |
| **M** | **Mimir** | Metrics, long-term | Numbers with labels, over time | PromQL |

**Why three stores and not one?** The signals have different shapes. A different shape needs a different index and a different storage layout. The volume is also very high, so each store scales by itself.

**Prometheus vs Mimir:** the same PromQL and the same metric format, at a different scale.

- 📗 **Prometheus** runs as one instance with data on local disk. It is not built to keep years of data.
- 📚 **Mimir** runs on many nodes. It scales out, is highly available, and keeps data long-term.

**Local vs production:**

- 🧪 **Local:** one container, `grafana/otel-lgtm`. It holds a Collector, Loki, Tempo, Prometheus and Grafana.
- 🏭 **Production:** separate clusters for logs, traces and metrics. A platform team owns them.

📝 **Note:** the course says M is Mimir. The `grafana/otel-lgtm` image stores metrics in **Prometheus**. So the data source in Grafana is named Prometheus. Your PromQL queries stay the same.

---

</details>

---

<a id="distributed-tracing"></a>

## 3. Distributed Tracing and Log Correlation

1. **🆔 What are a trace and a span? What do the trace ID and the span ID identify? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- 🧵 A **trace** is the whole journey of **one** request. It is a tree of spans.
- 📏 A **span** is one unit of work inside the trace. It has a name, a start time, an end time, a parent span and attributes.

Example: one call to `fetchCustomerDetails` in PeopleBank (the times are only an example).

```text
                0    20    40    60    80   100  110 ms
gatewayserver   |=========================================|   0 – 110 ms
  accounts       |=====================================|       5 – 105 ms
    loans              |==================|                   20 –  70 ms
    cards                                 |===========|       70 – 100 ms
```

| | Trace ID | Span ID |
|---|---|---|
| **Identifies** | One whole request | One unit of work inside it |
| **Created** | Once, by the first service (here the gateway) | By each service, for each unit of work |
| **Same across** | Every service the request touches | Only the log lines inside that unit of work |
| **Size** | 32 hex characters | 16 hex characters |

**How to read the picture:**

- ⏱️ The longest bar under a parent is the bottleneck.
- 🕳️ Parent time that no child covers is work done **inside** the parent.
- 🛑 The last span shows how far a failed request got.

**Good to know:**

- 🌳 Each span stores its **parent span ID**. That is how the backend builds the tree.
- 🔢 One service can create several spans: one for the incoming request and one for each outgoing call.
- 🏷️ Attributes such as `service.name` let you filter spans later.

📝 **Note:** in this repo, one `fetchCustomerDetails` call gives one trace with spans from four services: gatewayserver, accounts, loans and cards.

---

</details>

---

2. **🔗 How does the trace context travel from one service to the next? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- 🏠 **Inside one service**, the current span lives in a `ThreadLocal`.
- 🌐 **Between services**, it travels as a **request header**. The standard is W3C Trace Context, with the `traceparent` header.

```text
traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01
```

| Field | Example | Meaning |
|---|---|---|
| Version | `00` | Format version |
| Trace ID | `4bf9...4736` (32 hex) | The same for the whole request |
| Parent span ID | `00f0...02b7` (16 hex) | The span of the caller |
| Trace flags | `01` | `01` = this trace is sampled |

```mermaid
sequenceDiagram
    participant C as Client
    participant G as gatewayserver 8072
    participant A as accounts 8080
    participant L as loans 8090
    C->>G: GET fetchCustomerDetails, no traceparent
    Note over G: Creates trace ID T1 and its own span
    G->>A: traceparent with T1 and the gateway span
    Note over A: Same trace ID T1, new child span
    A->>L: traceparent with T1 and the accounts span
    Note over L: Same trace ID T1, new child span
    L-->>A: 200 OK
    A-->>G: 200 OK
    G-->>C: 200 OK with X-Trace-Id T1
```

1. The request reaches the gateway with no `traceparent`. The gateway creates the trace ID and the first span.
2. The instrumented HTTP client **injects** the header into the outgoing call.
3. accounts **extracts** the header. It creates a child span with the **same** trace ID.
4. accounts injects the header into its calls to loans and cards.
5. Each service exports its own spans. The backend joins them by trace ID.

🔑 **Key Point:** every service on the path must take part. One service that does not forward the header splits the trace in two.

- 📨 Messaging works the same way. The context travels in the **message headers**.
- 🔀 Both sides must use the same format. B3 is an older format from Zipkin.

<details>
<summary><strong>🤔 Doubt: Is a trace ID the same as a correlation ID?</strong></summary>

A correlation ID is any ID that links the log lines of one request. A trace ID does the same job, and more.

| | Hand-made correlation ID (part 06 of this repo) | OpenTelemetry trace ID |
|---|---|---|
| **Who creates it** | Our own gateway filter (a UUID) | The tracer |
| **How it travels** | Our own header, passed by hand in every client | The standard `traceparent` header, added by the HTTP client |
| **Timing per service** | ❌️ No | ✅ Spans with durations |
| **Search in a UI** | ❌️ Only by searching the logs | ✅ Tempo for traces, Loki for logs |

So this part deletes the `peoplebank-correlation-id` filters. The trace ID replaces them.

---

</details>
<br/>

---

</details>

---

3. **🧵 A trace stops in the middle, or a downstream service starts a new trace. What causes this, and how do you fix it? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Root cause in most cases:** the trace context lives in a `ThreadLocal`. A `ThreadLocal` belongs to **one** thread. When work moves to another thread, the new thread has no context, unless someone copies it. Nothing fails. The trace just breaks.

**Two real cases from this repo:**

| Symptom | Where the thread changes | Fix |
|---|---|---|
| Gateway log lines had **no** trace ID | The gateway is reactive. Reactor moves one request across worker threads | `spring.reactor.context-propagation: auto` |
| loans and cards started **new** traces | The accounts circuit breaker runs the HTTP call on its own thread pool | Wrap the pool with `ContextExecutorService`, and observe the `RestClient` |

Fix 1 is one property in the gateway `application.yml`. Fix 2 is a bean in accounts (`HttpClientObservabilityConfig`):

```java
@Bean
Customizer<Resilience4JCircuitBreakerFactory> contextPropagatingExecutorCustomizer() {
    ContextSnapshotFactory snapshotFactory = ContextSnapshotFactory.builder().build();
    return factory -> factory.configureExecutorService(
            ContextExecutorService.wrap(Executors.newCachedThreadPool(), snapshotFactory));
}
```

- 📸 The wrapper takes a **snapshot** of the context on the calling thread.
- ♻️ It **restores** the snapshot on the pool thread while the task runs.
- 🔭 A second bean, `ObservationRestClientCustomizer`, makes the `RestClient` create a child span and send `traceparent`.

**Other usual causes:**

- 🚫 One service on the path has no tracing setup.
- 🧵 `@Async` methods, `CompletableFuture` and your own executors. It is the same thread change.
- ✂️ A proxy or an HTTP client that drops the `traceparent` header.
- 📨 A message queue, when the context is not put in the message headers.

**How to confirm it:** compare the trace ID in the caller's log line with the callee's log line. If they differ, the context is lost between the two.

💡 **Pro Tip:** tracing does not survive every thread change by itself. A reactive pipeline, a circuit breaker and a background executor all move work to a new thread. Copy the context each time.

---

</details>

---

4. **🪵 How does the trace ID get into every log line? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

There are two places: the console, and the central log store.

**1. Console logs: through the MDC**

- 🗺️ The MDC (Mapped Diagnostic Context) is a small map kept per thread. Logback can print its values.
- ✍️ When a span starts, the tracing library puts `traceId` and `spanId` into the MDC.
- 🖨️ The log pattern prints them. This part is in `logging.pattern.console` of every service:

```text
%magenta([traceId=%X{traceId:-},spanId=%X{spanId:-}])
```

`%X{traceId:-}` reads the key from the MDC. The `:-` part prints nothing when the key is missing.

**2. Exported logs: through the OpenTelemetry Logback appender**

- 📄 `logback-spring.xml` adds an appender named `OpenTelemetry` next to `CONSOLE`. So each line goes to two places.
- 🏷️ The appender reads the active OpenTelemetry context. It stamps the trace ID and span ID on each log record.
- 🔌 A config class (`OpenTelemetryLoggingConfig`) connects the appender to the SDK. It calls `OpenTelemetryAppender.install(openTelemetry)` on `ApplicationReadyEvent`.

| Where | What you see | Use |
|---|---|---|
| Console | `[traceId=...,spanId=...]` on each line | Search the local logs |
| Loki | A trace ID field on each record | Click it to open the trace in Tempo. From a span, open its related logs |

⚠️ **Caution:** if you skip the `install` call, nothing fails. The app runs and the console shows logs. But **no log line reaches Loki**. It is a silent failure.

- 🌅 Startup lines have an empty trace ID. No request is active, so no span exists. This is normal.
- 🧰 Use SLF4J loggers. Lines from another logging API skip the Logback appender.

---

</details>

---

5. **🎲 What is trace sampling? Compare head sampling and tail sampling. 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Sampling** means you keep only a part of the traces.

**Why:** at high traffic, storing every trace costs a lot of network and storage. Most traces are healthy and look the same.

| | Head sampling | Tail sampling |
|---|---|---|
| **When is the decision made** | At the **start** of the trace, in the first service | At the **end**, after all spans arrived |
| **Where** | In the SDK inside each app | In the Collector |
| **Rule** | A fixed share, for example 10% | By result: keep all errors, all slow traces, and a small share of the rest |
| **Cost** | Very low | Higher. The Collector holds every span in memory until the trace ends |
| **Weak point** | It can drop the one trace with the rare error | All spans of one trace must reach the same Collector instance |

- 🚩 With head sampling, the decision travels in the trace flags of `traceparent`. In the usual setup, the later services follow it. So a trace is kept whole or dropped whole.
- ⚙️ This repo traces every request: `management.tracing.sampling.probability: 1.0`. The Spring Boot default is `0.1` (10%).
- 🏭 Production does not keep 100%. It uses a low head rate, or tail sampling that keeps errors and slow requests.

🎯 **Interview Tip:** "Head sampling is cheap but blind. It decides before it knows the result. Tail sampling keeps the interesting traces, but the Collector must buffer whole traces."

<details>
<summary><strong>🤔 Doubt: With 10% sampling, do I also lose 90% of my metrics and logs?</strong></summary>

No. Sampling applies to **traces** only.

- 📈 Metrics still count **every** request. So rates and percentiles stay correct.
- 📜 Logs are still written for every request.
- 🧵 Only the spans of the dropped traces are not stored.

So you alert on metrics. You use the sampled traces as examples to find the cause.

---

</details>
<br/>

---

</details>

---

<a id="business-metrics-debugging"></a>

## 4. Business Metrics and Debugging with Traces

1. **💼 How do you add a business metric in Spring Boot? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The free metrics are **technical**: JVM memory, HTTP timings, connection pool. No framework knows what "an account was created" means. So you record business numbers in your own code.

Inject the `MeterRegistry` bean and use a **counter**. This is `AccountService` in accounts:

```java
public void createAccount(CustomerDTO customerDTO) {
    // ... check for a duplicate, then save the customer and the account ...
    meterRegistry.counter("accounts.operations", "operation", "created").increment();
}
```

| Design choice | Why |
|---|---|
| One metric with a tag: `operation` = `created`, `updated` or `deleted` | A **dimensional** metric. You sum, group or filter in one query. A new operation is only a new tag value |
| Increment **after** the save | Count only success. A line at the top of the method counts failed attempts too |
| Call `counter(...)` on each request | Safe. The same name and tags return the same counter |
| The same pattern in every service | `accounts.operations`, `cards.operations`, `loans.operations`. Dashboards are easy to build |

- 🏷️ In the Prometheus store, the name becomes `accounts_operations_total`.
- 🚚 No extra wiring. The counter goes out with all other metrics every 10 seconds.
- 🔍 Check it locally: `http://localhost:8080/actuator/metrics/accounts.operations`.

<details>
<summary><strong>🤔 Doubt: I created 2 accounts, but the Grafana graph shows 0.004. Is the counter broken?</strong></summary>

No. The Drilldown view wraps the counter in the PromQL `rate()` function.

- 📉 `rate()` shows how fast the counter grows, per second.
- 🐢 Two accounts in a few minutes is a very small rate.

**Why is the rate the usual view?** A counter starts at 0 again when the service restarts. So the raw total is not stable. `rate()` handles these resets.

To see the plain total, query the counter directly:

```promql
accounts_operations_total
```

---

</details>
<br/>

---

</details>

---

2. **💥 What is high cardinality in metrics? Why is it dangerous? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Cardinality** is the number of different time series. Each unique mix of metric name and tag values is **one** time series.

**The maths:**

- ✅ `accounts.operations` with the tag `operation` has 3 values. That is 3 series.
- ❌️ Add a tag `mobileNumber` with 1 million customers. Now it is up to 3 million series for one metric.

| Good tag (few fixed values) | Bad tag (no upper limit) |
|---|---|
| `operation`: created, updated, deleted | Mobile number, account number, user ID |
| HTTP method, status code | Trace ID, request ID |
| URI **template**: `/api/users/{id}` | Raw URL with the ID: `/api/users/8731` |
| Service, environment, region | Email, timestamp, error message text |

**What breaks:**

- 🧠 The metrics store keeps every series in memory and in its index. Memory grows without limit.
- 🐢 Queries and dashboards get slow.
- 💸 Paid backends often bill per series.

**Where do the per-request details go?** Into **logs** and **span attributes**. They are built for this kind of data.

🔑 **Key Point:** metrics answer "how many". Traces and logs answer "which one". Do not ask a metric to do both.

🎯 **Interview Tip:** when you design a metric in an interview, name the tags and say why each one has few values. It shows you have run a metrics store in production.

---

</details>

---

3. **🕵️ A user reports one slow or failed request. How do you find the cause? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```mermaid
flowchart LR
    H["X-Trace-Id<br/>from the response"] --> T["Tempo<br/>open the trace"]
    T --> S["Find the longest<br/>or failed span"]
    S --> LG["Loki<br/>related logs"]
    LG --> M["Metrics<br/>one request or a trend?"]
    M --> F["Fix and<br/>check again"]

    classDef id fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef trace fill:#0891B2,stroke:#0891B2,color:#fff
    classDef log fill:#D97706,stroke:#D97706,color:#fff
    classDef metric fill:#059669,stroke:#059669,color:#fff
    classDef fix fill:#DC2626,stroke:#DC2626,color:#fff
    class H id
    class T,S trace
    class LG log
    class M metric
    class F fix
```

1. **Get the trace ID.** The gateway returns it in the `X-Trace-Id` response header. The client puts it in the support ticket.
2. **Open the trace.** In Grafana, search the ID under Traces (Tempo).
3. **Read the spans.** Which span is the longest? Where does the trace stop? Which span has an error?
4. **Open the related logs** of that span (Loki). Look for the exception or the warning.
5. **Check the metrics.** Is it one bad request, or a trend? Look at latency, error rate, JVM memory and the connection pool of that service.
6. **Fix it,** then check a new trace.

**Slow request, numbers from the course demo:** gatewayserver 379 ms, accounts 342 ms, loans 46 ms, cards 88 ms.

- 🕳️ The gateway itself used about 37 ms (379 − 342).
- 🔎 loans and cards together used 134 ms. So most of the time is inside accounts, not in its calls.

**Failed request:** send an 11-digit mobile number. The trace has spans in the gateway and accounts only. So the request failed in accounts and never reached loans or cards.

**No trace ID in the ticket?** Search the logs by time and by a value in the message, such as the mobile number. Take the trace ID from that log line. Then go on from step 2.

📝 **Note:** in this repo, a gateway global filter (`TraceIdResponseFilter`) adds the header. It reads the trace ID from the current span. It uses `beforeCommit`, so the header is added just before the response headers are sent and locked.

🎯 **Interview Tip:** "I do not search the logs of each service by time. I start from the trace ID, find the slow or failed span, then read only the logs of that span."

---

</details>

---

<a id="dashboards-alerting-compose"></a>

## 5. Dashboards, Alerting and Docker Compose

1. **🚦 Which metrics belong on a service dashboard? Explain RED, USE and the four golden signals. 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Method | Use it for | Signals |
|---|---|---|
| **RED** | Request-driven services (APIs) | **R**ate, **E**rrors, **D**uration |
| **USE** | Resources: CPU, memory, disk, pools | **U**tilization, **S**aturation, **E**rrors |
| **Four golden signals** | User-facing systems | Latency, traffic, errors, saturation |

- 🔁 They overlap. The golden signals are RED plus saturation.
- 🚰 **Saturation** means how full a resource is: a full thread pool, a full queue, a full heap.

**The repo's "PeopleBank Microservices" dashboard, mapped to the signals:**

| Signal | Panels |
|---|---|
| Rate (traffic) | Total Request Rate, Request Rate by Service |
| Errors | Error Rate, Non-2xx Responses by Service & Outcome |
| Duration (latency) | Avg Latency, Avg Latency by Service |
| Saturation | Heap Memory Used, Process CPU Usage, Live JVM Threads, Bulkhead Available Concurrent Calls |
| Dependencies | Circuit Breaker State |
| Business | Accounts, Cards and Loans: Created/Updated/Deleted |

**Good dashboard habits:**

- 🔝 The top row answers one question: "Are users fine right now?"
- 🔽 The details come below: per service, per endpoint, JVM.
- 🎛️ A variable filters every panel. The repo uses `$app` for the service name.
- 📁 Keep the dashboard JSON in Git. The repo file is `grafana/dashboards/peoplebank-microservices-dashboard.json`.

🎯 **Interview Tip:** "For every service I start with RED: request rate, error rate and latency percentiles. Then I add saturation for its resources, and one or two business numbers."

---

</details>

---

2. **🔔 How do you design good alerts? What does "alert on symptoms, not causes" mean? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Symptom | Cause |
|---|---|---|
| **What it is** | What the **user** feels | An internal state |
| **Examples** | High error rate, slow responses, service down | High CPU, one instance restarted, long GC pause |
| **Where it goes** | An alert that calls a person | A dashboard, for diagnosis |

**Why symptoms?**

- 🙂 A cause is often harmless. CPU at 90% with happy users needs no call at night.
- 🕸️ There are too many possible causes. A symptom alert also catches a cause you never thought of.

| Rule | Why |
|---|---|
| Every alert needs an action | An alert that nobody acts on teaches the team to ignore alerts |
| Use a pending period ("true for 5 minutes") | A short spike should not call anyone |
| Alert on rates and percentiles | One error is normal at scale. A rising error rate is not |
| Set a severity | Some alerts call a person at night. Others can wait for the morning |
| Decide what "no data" means | With push, silence can mean the service is dead |
| Send a "resolved" message | The team knows the problem is over |
| Link a dashboard or a runbook | The first step is faster |

**In Grafana, an alert has two parts:**

- 📬 A **contact point**: who gets the message, and how (email, Slack, webhook).
- 📐 An **alert rule**: a query, a condition, an evaluation interval and a pending period.

**The demo rule in this course:** fire when fewer than six services report metrics.

```promql
count(count by (application) (max_over_time(jvm_threads_live{application=~"accounts|cards|configserver|eurekaserver|gatewayserver|loans"}[30s])))
```

- ⚙️ Condition: the result is not equal to 6. "No data" also counts as an alert.
- ⏱️ The demo checks every 10 seconds and repeats the message every 10 seconds. That is only for the demo. The default repeat interval is 4 hours.

⚠️ **Caution:** this rule is fine for a demo. In production, a service runs several instances, and one dead instance may not hurt users. So also alert on the error rate and the latency at the gateway.

---

</details>

---

3. **🐳 How does this repo wire observability in Docker Compose? What do you check when Grafana shows no data? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

One container holds the whole backend: `grafana-lgtm`, image `grafana/otel-lgtm:0.43.0`. It has an OpenTelemetry Collector, Loki, Tempo, Prometheus and Grafana.

| Item | Value |
|---|---|
| Port `3000` | Grafana UI (login `admin` / `admin`) |
| Port `4317` | OTLP over gRPC |
| Port `4318` | OTLP over HTTP. All six services use it |
| Volume | `grafana-lgtm-data:/data` keeps dashboards, alerts and stored data |
| Image tag of the services | `s11` |

Every service gets three environment variables from `microservice-base-config` in `common-config.yml`:

```yaml
environment:
  MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT: http://grafana-lgtm:4318/v1/traces
  MANAGEMENT_OPENTELEMETRY_LOGGING_EXPORT_OTLP_ENDPOINT: http://grafana-lgtm:4318/v1/logs
  MANAGEMENT_OTLP_METRICS_EXPORT_URL: http://grafana-lgtm:4318/v1/metrics
```

- 🏠 Inside a container, `localhost` is the container itself. So the services use the service name `grafana-lgtm`.
- 🥇 An environment variable wins over `application.yml`. The same image works in the IDE and in Docker.
- ⏳ The services do not wait for `grafana-lgtm` in `depends_on`. They start anyway. Their telemetry cannot arrive until it is up.
- 🗑️ `docker compose down` keeps the volume. `docker compose down -v` deletes it, with your dashboards and alerts.

**Grafana shows no data. What to check:**

| Symptom | Likely cause |
|---|---|
| Nothing from a service in Docker | The endpoint still points to `localhost:4318` |
| Metrics and traces arrive, but no logs | The appender was never installed (`OpenTelemetryAppender.install`) |
| A property seems to be ignored | Wrong indentation under `management` in `application.yml` |
| A new counter value is missing | Wait for the 10-second export step. Check the time range |
| Dashboards are gone after a restart | No volume, or `down -v` was used |
| Export errors at startup | `grafana-lgtm` is not running yet |

📝 **Note:** one container is for local learning. In production, a platform team runs separate clusters for logs, traces and metrics.

---

</details>

---
