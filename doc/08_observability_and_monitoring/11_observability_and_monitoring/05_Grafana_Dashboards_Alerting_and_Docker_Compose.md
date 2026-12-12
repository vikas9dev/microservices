# Grafana Dashboards, Alerting and Docker Compose

> [!NOTE]  
> 📖 **PROCESS + DEMO** — build a Grafana dashboard by hand, import the repo's ready-made dashboard, send alerts when a service goes down, then run all services and Grafana LGTM in Docker Compose.  
> ⬅️ Previous: [Business Metrics and Debugging with Traces](04_Business_Metrics_and_Debugging_with_Traces.md)  
> ➡️ Next: [Microservices Security and OAuth2 Basics](../../09_security/12_microservices_security/01_Microservices_Security_and_OAuth2_Basics.md)

> 💡 **What the repo has.** The dashboard JSON is in `grafana/dashboards/peoplebank-microservices-dashboard.json`. The Compose files (`docker-compose/compose.yml` and `common-config.yml`) have the `grafana-lgtm` service (LGTM = Loki, Grafana, Tempo, Mimir) and the OTLP (OpenTelemetry Protocol) endpoints. The hand-built dashboard and the alerts (sections 2, 5 and 6) live only inside Grafana. They are not files in the repo.

## Contents

1. [Why Dashboards and Alerts](#1--why-dashboards-and-alerts)
2. [Build a Custom Dashboard](#2--build-a-custom-dashboard)
3. [Import the PeopleBank Microservices Dashboard](#3--import-the-peoplebank-microservices-dashboard)
4. [Inside the Dashboard JSON](#4--inside-the-dashboard-json)
5. [Grafana Alerting: Contact Point and Alert Rule](#5--grafana-alerting-contact-point-and-alert-rule)
6. [The Alert in Action](#6--the-alert-in-action)
7. [Plan: Everything in Docker Compose](#7--plan-everything-in-docker-compose)
8. [Image Tag s11 and the grafana-lgtm Service](#8--image-tag-s11-and-the-grafana-lgtm-service)
9. [OTLP Endpoints in common-config.yml](#9--otlp-endpoints-in-common-configyml)
10. [Run and Test in Docker](#10--run-and-test-in-docker)
11. [Course vs Repo](#11--course-vs-repo)
12. [Key Takeaways](#12--key-takeaways)

---

## 1. 📊 Why Dashboards and Alerts

Our services now push a lot of data into Grafana. The Metrics page alone lists hundreds of metrics. There are many logs and traces too.

Most of the time, a team needs only a few important numbers. So we build two things on top of the data:

| Tool | What it does | Who uses it |
|---|---|---|
| **Dashboard** | Shows the important metrics and logs on one page | The operations team, to spot problems early |
| **Alert** | Watches a metric and sends a message when it looks bad | Everyone. Nobody has to watch the screen all day |

A dashboard alone is not enough. A person cannot look at it every minute, 24 hours a day. People also make mistakes. An alert does the watching for them.

> 💡 In real projects, the DevOps or platform team usually builds dashboards and alerts. A developer should still know how they work. Then you can explain them to a team that is new to microservices.

---

## 2. 🧱 Build a Custom Dashboard

A Grafana dashboard has three levels:

| Level | What it is | Example in the demo |
|---|---|---|
| Dashboard | The whole page | "My PeopleBank Monitoring Dashboard" |
| Row | A group of panels with a title | "Technical Metrics", "Business Metrics" |
| Panel | One chart or number, with one query | "Live Threads" |

### Step 1 — Create the dashboard and a row

1. Open the Grafana home page and go to **Dashboards**. Grafana has some built-in dashboards. Ignore them.
2. Click **New → New dashboard**, then **Save**. Give it a name and save it in the **Dashboards** folder.
3. Open the dashboard and click **Edit**. You can add a row, a tab or a panel.
4. Add a **row** with the name `Technical Metrics`.

### Step 2 — Panel "Live Threads" (Stat)

1. Inside the row, click **Add panel**. Name it `Live Threads`.
2. Click **Edit visualization** and pick **Stat**. It shows "No data" until you add a query.
3. Pick the data source **Prometheus**. Metrics come from Actuator and Micrometer, so they are in the metrics store.
4. Open the **Metrics browser**. It lists every metric that the store has.
5. Select `jvm_threads_live`. Do not select any label. Click **Use query**.

The query is PromQL (Prometheus Query Language). Grafana runs it and shows the number of live threads for each service.

```promql
jvm_threads_live
```

The metrics browser also shows labels. The `application` label has the values accounts, cards, configserver, eurekaserver, gatewayserver and loans. If you pick `application = accounts`, the panel shows only accounts. The demo picks no label, so it shows all services.

### Step 3 — Panel "Heap Memory Used (accounts)" (Gauge)

This panel shows only the heap memory of accounts.

1. Add a second panel to the same row. Name it `Heap Memory Used (accounts)`.
2. Pick the visualization **Gauge** and the data source **Prometheus**.
3. In the metrics browser, pick `jvm_memory_used_bytes`.
4. Pick the label `application = accounts` and the label `area = heap`. Click **Use query**.

```promql
jvm_memory_used_bytes{application="accounts", area="heap"}
```

First comes the metric name. The label filters go inside curly braces, separated by commas. JVM (Java Virtual Machine) memory is split into heap and non-heap. Objects live in the heap.

The gauge shows one value for each heap area of the garbage collector: G1 Eden Space, G1 Old Gen and G1 Survivor Space.

### Step 4 — Row "Business Metrics", panel "Account Operations Count" (Stat)

The previous note added business counters. Now we show one of them.

1. Add a new row `Business Metrics`.
2. Add a panel `Account Operations Count`, visualization **Stat**, data source **Prometheus**.
3. Pick the metric `accounts_operations_total` and click **Use query**.

```promql
accounts_operations_total
```

The Micrometer counter `accounts.operations` becomes `accounts_operations_total` in the metrics store. Only accounts has this metric.

In the course, the panel showed **2**, because two accounts were created so far. Then the course created one more account in Postman.

> ⚠️ **The new value does not show at once.** Two things can hide it:
> - Metrics are sent every **10 seconds** (`management.otlp.metrics.export.step: 10s`). Wait about 20 seconds.
> - Check the **time range** at the top. Pick "Last 15 minutes" or "Last 30 minutes", then refresh.
>
> Also click **Save** after you add a panel. In the course, the first business panel was lost because the dashboard was not saved.

### Step 5 — Share the dashboard

The **Share** button can share the dashboard **internally** or **externally** (a link for people outside, for example clients). For an external link, you choose if people can change the time range, and you can pause or revoke the access. You can also share a snapshot.

---

## 3. 📥 Import the PeopleBank Microservices Dashboard

You do not always need to build a dashboard from scratch. You can import one.

### Option A — A community dashboard

The Grafana website has a **dashboards** page with many dashboards built by the community. Each one has a JSON (JavaScript Object Notation) file to download and an ID.

1. In Grafana, go to **Dashboards → New → Import dashboard**.
2. Paste the dashboard ID and click **Load**, then **Import**.

The course imports a random one. It shows no data, because it is for another product, so the course deletes it. Look in the community page first: if a dashboard fits your needs, reuse it.

### Option B — The repo's JSON file

Most projects keep their dashboard JSON in Git. To change the dashboard, someone edits the JSON and uploads it again. Every user in the organization then sees the same dashboard. Nobody builds their own copy by hand.

This repo has one file: `grafana/dashboards/peoplebank-microservices-dashboard.json`.

1. Open Grafana at `http://localhost:3000` (login `admin` / `admin`).
2. Go to **Dashboards → New → Import dashboard**.
3. Upload the JSON file, or paste its content into the text box. Click **Load**.
4. The name "PeopleBank Microservices" comes from the JSON. Save it in the **Dashboards** folder.
5. The dashboard asks for two data sources. Pick **Prometheus** for metrics and **Loki** for logs.
6. Click **Import**.

### What the dashboard shows

| Row | Panels |
|---|---|
| 🏦 Fleet Overview | Services Reporting (6 when all run), Total Request Rate, Error Rate, Avg Latency |
| 🚦 Traffic & Latency | Request Rate by Service, Avg Latency by Service, Non-2xx Responses by Service & Outcome, Top 10 Endpoints by Traffic |
| 💼 Business Metrics | Accounts, Cards and Loans: Created/Updated/Deleted |
| 🧠 JVM & Resources | Heap Memory Used, Process CPU Usage, Live JVM Threads |
| 🛡️ Resilience4j | Circuit Breaker State (closed, half_open, open), Bulkhead Available Concurrent Calls |
| 📜 Logs | Log Volume by Level, Live Logs (includes traceId / spanId) |

Demo notes from the course:

- The bulkhead panel showed **no data**, because no bulkhead test ran yet.
- In Log Volume by Level, each level has its own colour. With "Last 1 hour", debug and warning logs also appeared.
- In Live Logs, click a log line from the business code. It shows its trace id and span id.
- To see how a panel is built, open its menu and click **Edit**. You see the title, the data source and the PromQL query.

> 💡 **Repo note on the "updated" counter.** In this repo, `AccountService` counts `updated` only when an update really happened. The course counts every update call. So the Business Metrics panels can show a smaller "updated" number than the course.

---

## 4. 🗂️ Inside the Dashboard JSON

You do not need to learn every field. Grafana is a big topic of its own. Know the main parts:

| Field | Value in the repo | Meaning |
|---|---|---|
| `__inputs` | `DS_PROMETHEUS` (label "Prometheus/Mimir"), `DS_LOKI` | The data sources the dashboard needs. Each one becomes a dropdown on import |
| `__requires` | Grafana, Prometheus, Loki, panel types | The Grafana parts the dashboard needs |
| `uid`, `title` | `peoplebank-microservices`, `PeopleBank Microservices` | The id and the name |
| `tags` | `peoplebank`, `microservices`, `spring-boot`, `opentelemetry` | Tags for search |
| `refresh` | `10s` | The dashboard reloads every 10 seconds. You can change it, for example to 30 s or 1 min |
| `time` | `now-6h` to `now` | The default time range |
| `templating` | `app` and `search` | Dashboard variables (below) |
| `panels` | The rows and panels | Each panel has a type, a title and its query |

### The two variables

| Variable | Type | Used for |
|---|---|---|
| `$app` | Query: `label_values(jvm_threads_live, application)`. Multi-select, with "All" | Filters every panel by service |
| `$search` | Text box | Filters the Live Logs panel by text |

This is the "Services Reporting" query. It counts how many services sent `jvm_threads_live` in the last 30 seconds:

```promql
count(count by (application) (max_over_time(jvm_threads_live{application=~"$app"}[30s])))
```

And this is the Live Logs query. It is LogQL (the Loki query language), not PromQL:

```logql
{service_name=~"$app", service_name!~"eurekaserver|configserver"} |= "$search"
```

> ⚠️ **The dashboard expects the same names as this repo.** It filters on the application names `accounts`, `cards`, `loans` and so on. It also uses exact metric names such as `http_server_requests_milliseconds_count`. If your service names or code are different, some panels show no data. Then fix the JSON.

---

## 5. 🔔 Grafana Alerting: Contact Point and Alert Rule

Open **Alerting** in the Grafana main menu. An alert needs two parts:

| Part | Answers the question |
|---|---|
| **Contact point** | **Who** gets the message, and how (email, Slack, webhook...) |
| **Alert rule** | **When** to send it: a query and a condition |

Create the contact point first. The rule needs it.

### Step 1 — Contact point

1. Go to **Contact points → New contact point**. Name: `PeopleBank SOS Contact`.
2. Pick an **integration**. Grafana supports AWS SNS (Amazon Simple Notification Service), DingDing, Discord, Email, Google Chat, Jira, Microsoft Teams, Slack, Telegram, Webhook and more.
3. The course picks **Webhook**. Email needs an SMTP (Simple Mail Transfer Protocol) server, and Slack needs setup. A webhook is the simplest for a test.
4. For the URL, open the **Hookdeck** console website. It gives you a test URL. Paste it.
5. Click **Test**. A test notification appears in the Hookdeck console. Then click **Save**.

> 💡 Real companies usually send alerts to email or Slack. The webhook only stands in for them in the demo.

### Step 2 — Alert rule "Services are down"

Click **New alert rule** under **Grafana-managed** rules. (Rules can also live in Loki or Prometheus.)

**Query and condition.** We want an alert when one of the six services is down. The Services Reporting panel already counts them, so we reuse its query. But a rule cannot use the dashboard variable `$app`. So the course writes the service names by hand:

```promql
count(count by (application) (max_over_time(jvm_threads_live{application=~"accounts|cards|configserver|eurekaserver|gatewayserver|loans"}[30s])))
```

- Condition: the query result **is not equal to 6**.
- Click **Preview alert rule condition**. With all six running, the state is **Normal**.
- To test it, the course briefly changes 6 to 5. Now 6 ≠ 5, so the preview shows **Firing**. Then it changes the value back to 6.

**The other settings:**

| Setting | Value in the demo | Meaning |
|---|---|---|
| Folder | `PeopleBank` (new) | Where the rule is saved |
| Evaluation group | `PeopleBank 10 seconds`, interval **10 s** | How often Grafana checks the condition. Production often uses 1 or 5 minutes |
| Pending period | **None** (default 1 m) | How long the condition must stay true before the alert fires. None = fire at once |
| Keep firing for | **None** | How long the alert stays "firing" after the condition is no longer true. None = back to normal at once |
| No data | **Alerting** | If the query returns no data, treat it as an alert |
| Error or timeout | Left as is | What to do if the query fails |
| Contact point | `PeopleBank SOS Contact` | Who gets the message |
| Group wait | **10 s** | Wait before the first message for a new group of alerts |
| Group interval | **10 s** | Wait before a message about **changes** in the group, after the first one |
| Repeat interval | **10 s** (default 4 h) | Wait before sending the **same** message again while the alert still fires |
| Summary, description | "Some service is down. Mayday. Look into the issue immediately." | The text of the message |

To change the three timings, open the settings and click **Override timings**.

> ⚠️ **10 seconds is only for the demo.** A 10 s repeat interval sends a new message every 10 seconds. In production, keep longer values, or the team gets too many messages.

---

## 6. 🚨 The Alert in Action

### Test 1 — Stop cards

1. Stop the cards microservice.
2. Wait about 20 seconds. Set the dashboard to "Last 5 minutes" and refresh. **Services Reporting** drops from 6 to **5**.
3. Open **Alerting → Manage alert rules**. Under the `PeopleBank` folder and the `PeopleBank 10 seconds` group, the rule "Services are down" is **Firing**.
4. The Hookdeck console gets a new message about every 10 seconds (the repeat interval). Each one has the summary and the description.
5. Start cards again. After 10–20 seconds, the panel shows 6 and the rule is **Normal**.
6. Hookdeck gets one last message with the status **resolved**. Everyone now knows the problem is fixed.

```mermaid
stateDiagram-v2
    Normal --> Firing: count is not 6
    Firing --> Firing: same message every 10 s
    Firing --> Normal: count is 6 again
    Normal: Normal - no message
    Firing: Firing - message to contact point

    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class Normal ok
    class Firing bad
```

### Test 2 — Create the rule from a panel

There is a second way to create a rule.

1. On the **Services Reporting** panel, open the menu: **More → New alert rule**.
2. The rule name comes from the panel name. The query comes from the panel too. Grafana replaces `$app` with the real values for you.
3. Set the same values: condition "not equal to 6", folder `PeopleBank`, group `PeopleBank 10 seconds`, pending period None, keep firing None, no data = Alerting, contact point `PeopleBank SOS Contact`, all three timings 10 s.
4. Summary: "SOS, urgent". Description: "One of the PeopleBank services is down. Look into it as soon as possible." Save.

The course then stops **loans**. Both rules fire, so Hookdeck gets messages from both. When loans starts again, both rules send a **resolved** message.

### Bonus: alert state inside the panel

A rule made from a panel is linked to that panel. Some visualization types show the alert state on the panel itself.

- **Stat** does not show it. **Time series** does.
- The course changes the Services Reporting panel to **Time series**. A heart icon appears.
- While the alert fires, the heart is **red and broken**. After the fix, it turns **green**.

> 🎯 **Interview Tip:** "A dashboard needs a person to look at it. An alert does not. In Grafana I create a contact point first, then an alert rule with a PromQL query, a condition, an evaluation interval and a pending period. For example: fire when the count of services that report metrics is not 6."

---

## 7. 🐳 Plan: Everything in Docker Compose

Until now, the services ran in the IDE and the `grafana-lgtm` container was started by hand. Now everything runs in Docker Compose.

> ⚠️ **Before you start:** stop all services in the IDE. Remove the Redis and LGTM containers you started by hand. They use the same ports as the new containers.

```mermaid
flowchart LR
    CS["configserver<br/>8071"] --> ES["eurekaserver<br/>8070"]
    ES --> S["accounts 8080<br/>loans 8090<br/>cards 9000"]
    S --> G["gatewayserver<br/>8072"]
    R["redis<br/>6379"] --> G
    S -.->|"OTLP over HTTP 4318"| L["grafana-lgtm<br/>3000 / 4317 / 4318"]

    classDef cfg fill:#2563EB,stroke:#2563EB,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef gw fill:#D97706,stroke:#D97706,color:#fff
    classDef redis fill:#DC2626,stroke:#DC2626,color:#fff
    classDef lgtm fill:#7C3AED,stroke:#7C3AED,color:#fff
    class CS,ES cfg
    class S svc
    class G gw
    class R redis
    class L lgtm
```

A solid arrow means "must be healthy before". The dotted arrow shows the telemetry. In fact **all six** services send to `grafana-lgtm`, not only the three in the box.

| Step | File | Change |
|---|---|---|
| 1 | All six `pom.xml` files | Image tag `s10` → `s11` |
| 2 | — | Build all images: `./build-scripts/build-images.sh -p` |
| 3 | `docker-compose/.env`, `qa.env`, `prod.env` | `IMAGE_TAG=s11` |
| 4 | `docker-compose/compose.yml` | `:-s11` defaults, a new `grafana-lgtm` service, a named volume |
| 5 | `docker-compose/common-config.yml` | Three OTLP environment variables for every service |
| 6 | — | `docker compose up -d`, call the APIs, check Grafana |

> 📜 **Older course version.** The older version of this chapter ran Loki, Promtail (later Alloy), Prometheus, Tempo and Grafana as **separate** containers. Prometheus **pulled** metrics from each service's `/actuator/prometheus` (with `micrometer-registry-prometheus` and a `prometheus.yml` scrape list). A `datasource.yml` file set up the data sources. Now the services **push** logs, traces and metrics over OTLP to **one** container, `grafana/otel-lgtm`. Its data sources are already set up. So the scrape config, the extra containers and the data source file are all gone.

---

## 8. 🏷️ Image Tag s11 and the grafana-lgtm Service

### Step 1 — The tag

This part uses the image tag `s11`. The Jib `<to>` block is the same in all six `pom.xml` files:

```xml
<image>vikas9dev/${project.artifactId}:s11</image>
```

Build all images in parallel from the repo root (Docker must run):

```bash
./build-scripts/build-images.sh -p
```

On Windows, use `build-scripts\build-images.cmd --parallel`. After about a minute, you have six images with the tag `s11`.

Then set `IMAGE_TAG=s11` in `.env`, `qa.env` and `prod.env`. In `compose.yml`, every `image:` line has the default `:-s11`, for example `"vikas9dev/accounts:${IMAGE_TAG:-s11}"`.

### Step 2 — The `grafana-lgtm` service

It comes right after the `redis` service in `compose.yml`:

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

| Line | Why |
|---|---|
| `grafana-lgtm` | The service name. It is also the **host name** inside the Docker network |
| `grafana/otel-lgtm:0.43.0` | LGTM = Loki (logs), Grafana (UI), Tempo (traces), Mimir (metrics). The course says M is Mimir. This image stores metrics in **Prometheus**. Both use PromQL, so Grafana names the data source "Prometheus" |
| `3000` | The Grafana UI |
| `4317` | OTLP over gRPC (a binary RPC (Remote Procedure Call) protocol) |
| `4318` | OTLP over HTTP. Our services use this port |
| `grafana-lgtm-data:/data` | Keeps the data outside the container (see below) |
| `extends: network-deploy-service` | Puts it on the `peoplebank` network. No Spring settings: it is not a Spring app |

### Step 3 — The named volume

The image keeps all its data in the `/data` folder inside the container. That includes Grafana settings (dashboards, alerts), Loki data, Tempo data and the metrics.

- **Without a volume**, this data lives in the container's writable layer. If you remove or recreate the container, the data is gone.
- **With a named volume**, Docker keeps the data. It stays even when the container is deleted or restarted.

The volume is declared at the bottom of `compose.yml`, under `networks`:

```yaml
volumes:
    grafana-lgtm-data:
```

No local folder is given. Docker picks its own default place on the disk.

> ⚠️ `docker compose down` keeps the named volume. `docker compose down -v` deletes it, and your dashboards and alerts with it.

---

## 9. 🔌 OTLP Endpoints in common-config.yml

In each `application.yml`, the OTLP endpoints point to `localhost`:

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

Inside a container, `localhost` is the container itself. No LGTM runs there. So every service must use the service name `grafana-lgtm` instead.

All six services need this. So it goes in `microservice-base-config` in `common-config.yml`. Every service extends it, directly or through `microservice-configserver-config` and `microservice-eureka-config`:

```yaml
  microservice-base-config:
    extends:
      service: network-deploy-service
    # Every service sends traces, logs and metrics to the grafana-lgtm container over OTLP/HTTP.
    environment:
      MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT: http://grafana-lgtm:4318/v1/traces
      MANAGEMENT_OPENTELEMETRY_LOGGING_EXPORT_OTLP_ENDPOINT: http://grafana-lgtm:4318/v1/logs
      MANAGEMENT_OTLP_METRICS_EXPORT_URL: http://grafana-lgtm:4318/v1/metrics
    deploy:
      resources:
        limits:
          memory: 700m
```

The variable name must match the property in `application.yml`. Write the property in capitals and change each `.` to `_`:

| Property in `application.yml` | Environment variable | Path |
|---|---|---|
| `management.opentelemetry.tracing.export.otlp.endpoint` | `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` | `/v1/traces` |
| `management.opentelemetry.logging.export.otlp.endpoint` | `MANAGEMENT_OPENTELEMETRY_LOGGING_EXPORT_OTLP_ENDPOINT` | `/v1/logs` |
| `management.otlp.metrics.export.url` | `MANAGEMENT_OTLP_METRICS_EXPORT_URL` | `/v1/metrics` |

An environment variable wins over `application.yml`. So the same image sends to `localhost` in the IDE and to `grafana-lgtm` in Docker.

> 💡 The services do not wait for `grafana-lgtm` in `depends_on`. They still start if it is not ready yet. Their telemetry cannot reach it until it is up.

---

## 10. 🚀 Run and Test in Docker

### Step 1 — Start

```bash
cd docker-compose
docker compose up -d
```

Compose reads `.env` by itself. The start order: `redis`, `grafana-lgtm` and `configserver` first, then `eurekaserver`, then accounts, loans and cards, and the gateway last. It takes a couple of minutes.

Check the volume: `docker volume ls` lists a volume whose name ends with `grafana-lgtm-data`. Compose adds the project name in front.

### Step 2 — Call the APIs through the gateway

```bash
curl -X POST http://localhost:8072/peoplebank/accounts/api/create \
  -H "Content-Type: application/json" \
  -d '{"name":"Test User","email":"test@example.com","mobileNumber":"1234567890"}'

curl -X POST "http://localhost:8072/peoplebank/cards/api/create?mobileNumber=1234567890"
curl -X POST "http://localhost:8072/peoplebank/loans/api/create?mobileNumber=1234567890"

curl -i "http://localhost:8072/peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=1234567890"
```

The last call returns the customer with the account, loan and card details. The mobile number must have **10 digits**. In the course, an 11-digit number gave a validation error first.

The response headers have `X-Trace-Id`. The gateway's `TraceIdResponseFilter` adds it. The same trace id is in the logs of the gateway and the other services.

### Step 3 — Check Grafana

Open `http://localhost:3000` and log in with `admin` / `admin`. You can skip the password change.

> ⚠️ **Your old dashboards and alerts are gone.** They were saved in the old LGTM container, which had no volume. This is a new container. Import the dashboard again. From now on, the volume keeps it.

| Check | Where | What the course saw |
|---|---|---|
| Metrics | **Drilldown → Metrics**, "Last 15 minutes" | All metrics, including the custom business metrics |
| Logs | **Drilldown → Logs** → **Show logs** | Logs of all services, each with its `trace_id` |
| Traces | **Drilldown → Traces**, search the `X-Trace-Id` value | The `fetchCustomerDetails` request: gateway → accounts → loans and cards, with the total time |
| Dashboard | **Import dashboard**, paste the JSON, pick Prometheus and Loki | The full PeopleBank Microservices dashboard with data |

All three pillars (logs, metrics, traces) work in Docker too.

### Step 4 — Stop

```bash
docker compose down
```

Run it, or the containers keep running and keep the ports busy. When all tests pass, push the images: `./build-scripts/build-images.sh -p --push` (needs `docker login`).

---

## 11. 🔁 Course vs Repo

| Topic | Course | This repo |
|---|---|---|
| Spring Boot | 4.1 | 4.2.0 (Spring Cloud 2026.0.0, Java 25) |
| Names | Course brand names for the dashboard, contact point, folder and group | "PeopleBank" in every name |
| Compose file | `docker-compose.yml` | `docker-compose/compose.yml` |
| Where the OTLP variables go | `environment` in `microservice-base-config`, "under restart" | Same block, next to `deploy.resources.limits` (there is no `restart` key) |
| Trace id header | Called "Trace-Id" in the demo | `X-Trace-Id`, from `TraceIdResponseFilter` |
| "M" in LGTM | Mimir | The `grafana/otel-lgtm:0.43.0` image stores metrics in Prometheus. The dashboard input is labelled "Prometheus/Mimir" |
| Dashboard file | A JSON file in the course's `grafana/dashboards` folder | `grafana/dashboards/peoplebank-microservices-dashboard.json`, adapted from the course (Apache License 2.0) |
| "updated" counter | Counts every update call | Counts only real updates |
| Hand-built dashboard and alerts | Built in the Grafana UI | Not in the repo. They live in Grafana (in the `grafana-lgtm-data` volume) |

---

## 12. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Dashboard structure | Dashboard → rows → panels. Each panel has a visualization (Stat, Gauge, Time series...), a data source and a query |
| PromQL | `metric{label="value", ...}`. Example: `jvm_memory_used_bytes{application="accounts", area="heap"}` |
| Business metric | Counter `accounts.operations` → metric `accounts_operations_total`. Wait for the 10 s export step and check the time range |
| Import | **Dashboards → New → Import dashboard**: an ID from the community page, or the repo's JSON. Pick Prometheus and Loki |
| Repo dashboard | "PeopleBank Microservices": Fleet Overview, Traffic & Latency, Business Metrics, JVM & Resources, Resilience4j, Logs. Refresh 10 s. Variable `$app` |
| Dashboard as code | Keep the JSON in Git. Edit, then upload again. It needs the same service and metric names |
| Alerting | Contact point (who) + alert rule (when). Rule = query + condition + evaluation group + pending period |
| Demo rule | Services Reporting count ≠ 6 → fire. Every 10 s, pending None, no data = Alerting, repeat 10 s (default 4 h) |
| Alert lifecycle | Normal → Firing (repeated messages) → Normal (one "resolved" message) |
| Rule from panel | **More → New alert rule** fills in the query and replaces `$app`. A Time series panel shows a red or green heart |
| grafana-lgtm in Compose | `grafana/otel-lgtm:0.43.0`, ports 3000, 4317, 4318, named volume `grafana-lgtm-data:/data` |
| OTLP in Docker | Three variables in `common-config.yml` point to `http://grafana-lgtm:4318/v1/...` instead of `localhost` |
| Image tag | `s11` in the `pom.xml` files, the `.env` files and `compose.yml` |

> 🎯 **Interview Tip:** "Our services push logs, traces and metrics over OTLP to one Grafana LGTM container. In Docker Compose, an environment variable in a shared base config points every service to `grafana-lgtm:4318`. On top of the data, we keep a dashboard as JSON in Git and use Grafana alert rules. For example, a rule fires when fewer than six services report metrics, and it sends a message to a contact point."
