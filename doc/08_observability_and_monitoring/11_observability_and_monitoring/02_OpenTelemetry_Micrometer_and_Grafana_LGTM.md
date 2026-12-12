# OpenTelemetry, Micrometer and Grafana LGTM

> [!NOTE]
> 📖 **CONCEPT** — the building blocks, then the backend that stores the data.  
> ⬅️ Previous: [Observability: Logs, Metrics and Traces](01_Observability_Logs_Metrics_and_Traces.md)  
> ➡️ Next: [Instrumenting Services and Distributed Tracing](03_Instrumenting_Services_and_Distributed_Tracing.md)

> 💡 **The repo has all this code.** The dependencies are in each service's `pom.xml` (`spring-boot-starter-opentelemetry` and the OpenTelemetry Logback appender). The OTLP endpoints are in each service's `src/main/resources/application.yml` under `management`. The backend is the `grafana-lgtm` service in `docker-compose/compose.yml`. The next note walks through the code step by step.

## Contents

1. [What Telemetry Means](#1--what-telemetry-means)
2. [OpenTelemetry and OTLP](#2--opentelemetry-and-otlp)
3. [Micrometer: SLF4J for Metrics](#3--micrometer-slf4j-for-metrics)
4. [Micrometer and OpenTelemetry Are Layers, Not Rivals](#4--micrometer-and-opentelemetry-are-layers-not-rivals)
5. [Who Produces and Who Exports Each Signal](#5--who-produces-and-who-exports-each-signal)
6. [The Observability Pipeline](#6--the-observability-pipeline)
7. [The Grafana LGTM Stack](#7--the-grafana-lgtm-stack)
8. [Prometheus vs Mimir](#8--prometheus-vs-mimir)
9. [Run the Whole Backend in One Container](#9--run-the-whole-backend-in-one-container)
10. [Course vs Repo](#10--course-vs-repo)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 📡 What Telemetry Means

Start with the same 2 AM problem from the previous note. The accounts service is slow. Is the cause a call to loans or cards? And if it is, which instance?

If no data comes out of your services, you can only guess, restart and hope. Remember the rule of this section: **you cannot fix what you cannot see.**

To see inside a service, we need **telemetry**.

> **Telemetry** is the automatic collection of data from a system. The data is sent to another place, so you can understand the system from the outside.

Two key words: **automatic** and **from the outside**.

| Part of the word | Greek meaning |
|---|---|
| *tele* | remote, far away |
| *metron* | measure |

So telemetry means "measuring something from a distance". The idea comes from rockets. Engineers cannot climb onto a flying rocket. The rocket sends its readings back to mission control, so the people on the ground know what is happening.

| Rocket world | Microservices world |
|---|---|
| The rocket | Your microservices |
| Mission control | You, looking at a dashboard |
| Readings sent by radio | Logs, metrics and traces sent over the network |

Each service keeps reporting its own health and behaviour. You watch everything from one dashboard. You do not log in to the servers where the containers run.

---

## 2. 🌐 OpenTelemetry and OTLP

### The problem: vendor lock-in

In the past, every monitoring tool wanted the data in its own format. So you wrote code for one tool. When you moved to another tool, you removed that code and started again. This is **vendor lock-in**.

### The answer: OpenTelemetry

**OpenTelemetry** (short name **OTel**) is an open-source, vendor-neutral standard to produce and send telemetry data.

| Fact | Detail |
|---|---|
| Who backs it | The CNCF (Cloud Native Computing Foundation), the same foundation behind Kubernetes |
| What it covers | All three pillars: logs, metrics and traces |
| Languages | SDKs for many languages: Java, C++, Python, Rust, Ruby, JavaScript, Go and more |
| Collector | The **OpenTelemetry Collector** receives, processes and exports telemetry data. It does not depend on any vendor |
| Vendors | A long list of backends accept OpenTelemetry data. Grafana is one of them, and we use it in this course |

### OTLP: the shared protocol

OTel defines one wire protocol: **OTLP (OpenTelemetry Protocol)**. OTLP says how telemetry data travels over the network.

| OTLP over | Usual port |
|---|---|
| gRPC | `4317` |
| HTTP | `4318` |

> 💡 **Easy way to remember:** OTLP is to observability data what HTTP is to the web. It is a shared language that every side agrees on.

Because of OTLP, two good things happen:

1. **Your Spring Boot service** does not care which product receives its data.
2. **The backend product** (for example Grafana) does not care which app produced the data.

So today you can send the data to Grafana. Tomorrow you can send it to another product. You change an endpoint URL, not your code. This is why the whole industry moved to OTel.

---

## 3. 📏 Micrometer: SLF4J for Metrics

If you write Spring code, you must know **Micrometer**. The short way to explain it:

> **Micrometer is like SLF4J, but for metrics.**

Remember what SLF4J does. You write log statements against the SLF4J API. SLF4J does not care if Logback or Log4j does the real work. Micrometer uses the same idea for numbers. It is a **vendor-neutral facade**. You write the measurement code once, and it can report to many monitoring systems.

| Feature | What it means |
|---|---|
| Metrics library for JVM apps | Built into Spring Boot. Spring Boot Actuator is built on top of Micrometer |
| Dimensional metrics | Each metric carries tags. You can split one metric by URI, by status, by instance and more |
| Micrometer Tracing | A sibling project. It handles distributed traces (trace id and span id) |
| Almost free | Add Actuator, and dozens of production metrics are ready with no code from you |

"Numbers" here means metrics like CPU usage, memory and disk space. Examples of the free metrics:

- JVM memory
- HTTP request latency
- Database connection pool
- Cache hits

### Why Spring leans on Micrometer

| Reason | Detail |
|---|---|
| Out of the box | Rich metrics with almost no code |
| Dimensional | Tag every metric, then query it from any angle |
| No lock-in | Change the monitoring backend without touching your code |
| Already there | The whole Spring ecosystem uses it. It is not extra work |

> 💡 Micrometer existed long before OpenTelemetry.

---

## 4. 🧱 Micrometer and OpenTelemetry Are Layers, Not Rivals

A common question: *"OpenTelemetry already handles all three pillars. Why do we still need Micrometer? Are we doing the same job twice?"*

No. They are **two layers** that do **two different jobs**:

| Layer | Job |
|---|---|
| **Micrometer** | The API your code (and Spring) speaks |
| **OpenTelemetry + OTLP** | The delivery layer that sends the data to a backend |

It is the same pattern as logging:

```mermaid
flowchart TB
    subgraph LOG["Logging"]
        S["SLF4J<br/>facade (API)"] --> LB["Logback<br/>engine"]
    end
    subgraph OBS["Observability"]
        M["Micrometer<br/>facade (API)"] --> OT["OpenTelemetry + OTLP<br/>delivery"]
    end

    classDef api fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef engine fill:#0891B2,stroke:#0891B2,color:#fff
    class S,M api
    class LB,OT engine
```

- You write code against SLF4J. You can swap Logback with no change to your log statements.
- You write code against Micrometer. You can change the delivery under it with no rewrite.

### Why not drop Micrometer and use only the OpenTelemetry Java SDK?

Because then you lose **all of Spring Boot's built-in metrics**. Every free metric from section 3 comes from Micrometer. So Spring keeps both:

- **Micrometer** = the front door your code knocks on.
- **OpenTelemetry** = the delivery truck that takes the data to the backend.

---

## 5. 🚚 Who Produces and Who Exports Each Signal

Now connect this to a real Spring Boot service. For each signal, ask two questions: who **creates** it, and how does it **leave** the service?

| Signal | Who creates it | Who exports it | OTLP endpoint (in this repo) |
|---|---|---|---|
| **Traces** | Micrometer Observation and Tracing API (trace id, span id) | OpenTelemetry SDK | `http://localhost:4318/v1/traces` |
| **Metrics** | Micrometer `MeterRegistry` (JVM, HTTP timings, data source, Resilience4j) | Micrometer's own **OTLP registry**. Not the OpenTelemetry SDK | `http://localhost:4318/v1/metrics` |
| **Logs** | Logback (normal log events) | OpenTelemetry **Logback appender** → OpenTelemetry SDK | `http://localhost:4318/v1/logs` |

```mermaid
flowchart LR
    MT["Micrometer Tracing<br/>trace id, span id"] --> SDK["OpenTelemetry SDK"]
    LB["Logback log events"] --> APP["OTel Logback<br/>appender"] --> SDK
    MR["Micrometer<br/>MeterRegistry"] --> REG["Micrometer<br/>OTLP registry"]
    SDK -->|"OTLP"| P["Port 4318"]
    REG -->|"OTLP"| P

    classDef micro fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef otel fill:#0891B2,stroke:#0891B2,color:#fff
    classDef log fill:#D97706,stroke:#D97706,color:#fff
    classDef out fill:#059669,stroke:#059669,color:#fff
    class MT,MR,REG micro
    class SDK,APP otel
    class LB log
    class P out
```

Points to remember:

- **Traces and logs** are exported by the OpenTelemetry SDK.
- **Metrics are the odd one out.** Micrometer exports them itself. It still uses OTLP, because OTLP is the standard every backend expects.
- The **Logback appender** takes each log event, adds the trace data (trace id and span id) to it, and hands it to the OpenTelemetry SDK.
- **Different producers, one exit.** All three signals leave the service in the same language (OTLP) on the same port (`4318`).

### What this looks like in the repo

One starter brings most of the pieces. In Spring Boot 4.2.0, `spring-boot-starter-opentelemetry` pulls in (among others):

| Library | Role from the table above |
|---|---|
| `micrometer-tracing-bridge-otel` | Connects Micrometer Tracing to the OpenTelemetry SDK |
| `opentelemetry-exporter-otlp` | The OpenTelemetry SDK's OTLP exporter (traces, logs) |
| `micrometer-registry-otlp` | Micrometer's own OTLP registry (metrics) |

The Logback appender is a separate dependency: `io.opentelemetry.instrumentation:opentelemetry-logback-appender-1.0` (version `2.34.0-alpha`).

The three endpoints sit in `application.yml` of every service:

```yaml
management:
  opentelemetry:
    logging:
      export:
        otlp:
          endpoint: http://localhost:4318/v1/logs
    tracing:
      export:
        otlp:
          endpoint: http://localhost:4318/v1/traces
  otlp:
    metrics:
      export:
        url: http://localhost:4318/v1/metrics
        step: 10s
```

Look at the property names. They match the table:

- Logs and traces sit under `management.opentelemetry` (the OpenTelemetry SDK exports them).
- Metrics sit under `management.otlp.metrics` (Micrometer exports them). `step: 10s` means Micrometer pushes the metrics every 10 seconds.

> 💡 The full config, the Logback file and the appender setup are in the next note.

---

## 6. 🔀 The Observability Pipeline

So far we looked at one side: how the service **produces** and **exports** data. But the data must go somewhere. It must be stored, searched and shown on dashboards.

Think of observability as a pipeline:

```mermaid
flowchart LR
    A["Spring Boot service<br/>produces telemetry"] -->|"push"| T["Transport<br/>OTel + OTLP"]
    T --> B["Backend<br/>stores the data"]
    B --> D["Dashboard<br/>a person looks at it"]

    classDef app fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef tr fill:#0891B2,stroke:#0891B2,color:#fff
    classDef be fill:#059669,stroke:#059669,color:#fff
    classDef ui fill:#D97706,stroke:#D97706,color:#fff
    class A app
    class T tr
    class B be
    class D ui
```

> ⚠️ **Remember the direction.** Your services **push** the data to the backend. The backend **never** reaches out to your services. The backend only receives, stores and shows.

The question for the rest of this note: **what is the backend in the middle?**

---

## 7. 🗄️ The Grafana LGTM Stack

**Grafana** is a company and a product family focused on observability. On grafana.com, under **Open Source**, you see many products. Four of them matter here.

**LGTM** is a popular observability backend stack built by Grafana. Each letter is one tool:

| Letter | Tool | Job |
|---|---|---|
| **L** | **Loki** | Log aggregation. Logs from all services and all instances land in one central place, and you search them there |
| **G** | **Grafana** | The UI. Query the data, build dashboards and set alerts |
| **T** | **Tempo** | Distributed tracing backend. It stores the trace ids and span ids and shows how one request moved across many services |
| **M** | **Mimir** | Long-term storage for metrics. Compatible with Prometheus (see section 8) |

So **LGTM = Loki, Grafana, Tempo, Mimir**.

- Loki, Tempo and Mimir are only **storage backends**.
- Grafana is the **face** of the stack. Without it, you cannot see the stored data.

### Why three stores and not one?

The three signals have different shapes:

| Signal | Shape of the data |
|---|---|
| Logs | Text |
| Metrics | Numbers with tags |
| Traces | The path of one request across services |

Different formats need different storage. Also, in real enterprise apps the data volume is very high. One product cannot handle high volume in many formats. So the Grafana ecosystem has one store per signal.

```mermaid
flowchart LR
    S["Services<br/>(OTLP push)"] --> L["Loki<br/>logs"]
    S --> T["Tempo<br/>traces"]
    S --> M["Mimir / Prometheus<br/>metrics"]
    L --> G["Grafana UI"]
    T --> G
    M --> G

    classDef svc fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef store fill:#0891B2,stroke:#0891B2,color:#fff
    classDef ui fill:#D97706,stroke:#D97706,color:#fff
    class S svc
    class L,T,M store
    class G ui
```

---

## 8. 📊 Prometheus vs Mimir

The course says M stands for **Mimir**. But when you open Grafana, the metrics data source is called **Prometheus**. Why?

| | Prometheus | Mimir |
|---|---|---|
| What it is | The classic open-source metrics tool. One of the earliest CNCF projects, right after Kubernetes | A metrics backend built by Grafana for very large scale |
| Picture | One hard-working librarian in one room | A big international library |
| Runs as | A single instance, data on local disk | Horizontally scalable and highly available |
| History kept | Not built to keep data for years | Long-term storage |
| Best for | One app, a small setup, your laptop | Hundreds of services, many teams, months or years of data |
| Query language | **PromQL** | The same **PromQL**, the same metric format |

They are **not rivals**. Same metrics, same queries, different scale. If you know Prometheus, you already know how to query Mimir.

### Why do we need PromQL if OTel is already a standard?

OTel standardises the **data** and the **protocol**. It does not give you a way to **query** metrics.

Metrics are numbers with tags. To search them and build dashboards, you need a query language. Prometheus brought **PromQL**, long before OpenTelemetry existed. Mimir uses the same PromQL. Without a Prometheus-style store, you cannot search metrics or build dashboards on them.

> 💡 **What our container really runs:** the `grafana/otel-lgtm` image stores metrics in **Prometheus**, not Mimir. That is why the data source in Grafana is named Prometheus. In production, a team may run Mimir instead. Your PromQL queries stay the same.

---

## 9. 🐳 Run the Whole Backend in One Container

You do not install four tools one by one. Grafana ships all of them in **one Docker image**: `grafana/otel-lgtm`. The image has the full backend plus the Grafana UI.

### The ports

| Port | Used for |
|---|---|
| `3000` | Grafana UI. Log in here to see dashboards and telemetry |
| `4317` | OTLP over **gRPC** |
| `4318` | OTLP over **HTTP**. All our services use this one |

Inside the container, an **OpenTelemetry Collector** listens on `4317` and `4318`. It receives everything the services push and sends each signal to the right store:

```mermaid
flowchart LR
    APP["accounts, loans, cards,<br/>gateway, config, eureka"] -->|"OTLP HTTP 4318"| C["OTel Collector"]
    subgraph LGTM["grafana-lgtm container"]
        C --> L["Loki"]
        C --> T["Tempo"]
        C --> P["Prometheus"]
        G["Grafana :3000"]
    end
    L --> G
    T --> G
    P --> G

    classDef app fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef col fill:#DC2626,stroke:#DC2626,color:#fff
    classDef store fill:#0891B2,stroke:#0891B2,color:#fff
    classDef ui fill:#D97706,stroke:#D97706,color:#fff
    class APP app
    class C col
    class L,T,P store
    class G ui
```

### Start it

The course runs the image with a `docker run` command. For example:

```bash
docker run -d --name grafana-lgtm \
  -p 3000:3000 -p 4317:4317 -p 4318:4318 \
  grafana/otel-lgtm:0.43.0
```

In this repo, the same container is the `grafana-lgtm` service in `docker-compose/compose.yml`:

```yaml
    # Grafana LGTM in one container: an OpenTelemetry Collector (OTLP on 4317 gRPC and 4318 HTTP)
    # that stores logs in Loki, traces in Tempo and metrics in Prometheus, plus Grafana on 3000
    # (login admin / admin) with those three data sources already set up.
    grafana-lgtm:
        image: grafana/otel-lgtm:0.43.0
        container_name: grafana-lgtm
        ports:
            - "3000:3000"
            - "4317:4317"
            - "4318:4318"
        volumes:
            - grafana-lgtm-data:/data
        extends:
            file: common-config.yml
            service: network-deploy-service
```

- The named volume `grafana-lgtm-data` keeps the stored data when the container is recreated.
- When you run the services on your machine (from the IDE), they use `http://localhost:4318/...` from `application.yml`.
- Inside Docker Compose, `common-config.yml` points every service to the container by name:

```yaml
  microservice-base-config:
    environment:
      MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT: http://grafana-lgtm:4318/v1/traces
      MANAGEMENT_OPENTELEMETRY_LOGGING_EXPORT_OTLP_ENDPOINT: http://grafana-lgtm:4318/v1/logs
      MANAGEMENT_OTLP_METRICS_EXPORT_URL: http://grafana-lgtm:4318/v1/metrics
```

> 💡 The full Docker Compose demo is in note 5.

### First look at Grafana

1. Open `http://localhost:3000`.
2. Click **Sign in**. Use the default login: user `admin`, password `admin`.
3. Grafana asks you to change the password. You can skip it for local work.
4. In the main menu, open **Drilldown**. It has **Metrics**, **Logs** and **Traces**.

At this point all three are **empty**. No service sends data yet. The next note changes the services, so they push their telemetry into this container.

### One container is for learning only

| Setup | Who uses it | Shape |
|---|---|---|
| `grafana/otel-lgtm` (all in one) | Local development and learning | One container |
| Production | A DevOps or platform team sets it up | A Loki cluster, a Tempo cluster and Mimir for metrics. Each one scales on its own |

In real enterprise projects, the DevOps or platform team owns the observability backend. As a developer, you make the services send good data to it.

---

## 10. 🔁 Course vs Repo

| Topic | Course | This repo |
|---|---|---|
| Spring Boot version | 4.1 | 4.2.0 (it manages OpenTelemetry 1.68.0) |
| How the backend starts | A `docker run` command in a terminal | The `grafana-lgtm` service in `docker-compose/compose.yml`, image pinned to `grafana/otel-lgtm:0.43.0`, with a named volume |
| What "M" stores | The slides say Mimir | The container stores metrics in Prometheus. Grafana shows a Prometheus data source. Same PromQL |

> [!NOTE]
> 🕰️ **Older course version.** The old version of this section ran **separate containers**: Loki for logs, Promtail (later replaced by Grafana **Alloy**) to read container logs and forward them to Loki, Prometheus for metrics, and Grafana for the UI. Each service added `micrometer-registry-prometheus` and exposed `/actuator/prometheus`. A `prometheus.yml` file listed every service, and Prometheus **pulled** (scraped) the metrics every few seconds.  
> **What changed:** now one `grafana/otel-lgtm` container holds the whole backend. Every service **pushes** logs, metrics and traces over one protocol (OTLP) to one port (`4318`). There is no scrape list to keep up to date, no log agent to run, and the traces live in the same stack.  
> **Why:** OpenTelemetry is now the common standard, and Spring Boot 4 supports it with one starter. One protocol and one container mean much less setup, and no lock-in to one vendor's format.

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Telemetry | Automatic collection of data from a system, sent out so you can understand it from the outside. "Measuring from a distance" |
| OpenTelemetry (OTel) | Open-source, vendor-neutral, CNCF-backed standard for logs, metrics and traces. Ends vendor lock-in |
| OTLP | OpenTelemetry Protocol. Port `4317` for gRPC, `4318` for HTTP. "The HTTP of observability data" |
| Micrometer | "SLF4J for metrics". A vendor-neutral facade. Actuator is built on it. Dimensional metrics (tags). Micrometer Tracing handles traces |
| Micrometer + OTel | Layers, not rivals. Micrometer = the API (front door). OpenTelemetry = the delivery (truck). Dropping Micrometer loses all of Spring Boot's built-in metrics |
| Who exports what | Traces and logs: OpenTelemetry SDK. Metrics: Micrometer's own OTLP registry. All three: OTLP on port `4318` |
| Repo config | `management.opentelemetry.{tracing,logging}.export.otlp.endpoint` and `management.otlp.metrics.export.url` (`step: 10s`) |
| Pipeline direction | Services **push**. The backend never pulls from them |
| LGTM | Loki (logs), Grafana (UI), Tempo (traces), Mimir (metrics). One store per signal, because the data shapes differ |
| Prometheus vs Mimir | Same PromQL, same format, different scale. Prometheus = one instance. Mimir = scalable, long-term. Our container runs Prometheus |
| Local backend | `grafana/otel-lgtm:0.43.0`: one container with an OTel Collector, Loki, Tempo, Prometheus and Grafana on `3000` (admin/admin) |
| Production | Separate, independently scaled clusters, owned by a DevOps or platform team |

> 🎯 **Interview Tip:** "In Spring Boot, Micrometer is the API and OpenTelemetry is the delivery. Micrometer Tracing creates the spans, and the OpenTelemetry SDK exports traces and logs. Micrometer's OTLP registry exports the metrics. All three go out over OTLP, so the backend is easy to swap. Locally I use the Grafana LGTM stack: Loki for logs, Tempo for traces, and Prometheus or Mimir for metrics, with Grafana on top."
