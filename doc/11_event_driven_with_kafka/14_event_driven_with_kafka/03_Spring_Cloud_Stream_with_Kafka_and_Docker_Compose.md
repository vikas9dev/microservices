# Spring Cloud Stream with Kafka and Docker Compose

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Kafka Producer and Consumer Stories](02_Kafka_Producer_and_Consumer_Stories.md)  
> ➡️ Next: [Why Kubernetes and Its Architecture](../../12_kubernetes/15_kubernetes/01_Why_Kubernetes_and_Its_Architecture.md)

> 💡 **The repo has all this code.** The changes are in `accounts/pom.xml`, `message/pom.xml`, the two `application.yml` files, `docker-compose/compose.yml` and the three `.env` files. No Java class changed. The images are tagged `s14`.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Step 1 — Run Kafka in Docker](#2--step-1--run-kafka-in-docker)
3. [Step 2 — Swap the Dependencies](#3--step-2--swap-the-dependencies)
4. [Step 3 — Point the Binder at Kafka](#4--step-3--point-the-binder-at-kafka)
5. [One Trace Across Kafka](#5--one-trace-across-kafka)
6. [What Did Not Change](#6--what-did-not-change)
7. [Demo — Run the Services Locally](#7--demo--run-the-services-locally)
8. [Step 4 — Build the Docker Images](#8--step-4--build-the-docker-images)
9. [Step 5 — Kafka in Docker Compose](#9--step-5--kafka-in-docker-compose)
10. [Demo — Run Everything with Docker Compose](#10--demo--run-everything-with-docker-compose)
11. [Course vs Repo](#11--course-vs-repo)
12. [Key Takeaways](#12--key-takeaways)

---

## 1. 🧭 Where We Are

Part 10 built a two-way event flow on RabbitMQ. This note moves the **same** flow to Apache Kafka.

| Step | What happens | Changes for Kafka? |
|---|---|---|
| 1 | A client creates an account through the gateway | No |
| 2 | accounts publishes an `AccountsMsgDto` with `StreamBridge` to `send-communication` | Only the broker |
| 3 | The message service runs `email`, then `sms` | No |
| 4 | message publishes the account number to `communication-sent` | Only the broker |
| 5 | accounts reads it and sets `communicationSw = true` | No |

The plan has two parts:

1. **Locally** (services in the IDE (Integrated Development Environment), Kafka in Docker): swap two dependencies and one block of YAML.
2. **Docker Compose**: replace the `rabbitmq` container with a `kafka` container.

> 🎯 The Java code does not change at all. This is the main point of this note. Spring Cloud Function and Spring Cloud Stream hide the broker from the business logic.

---

## 2. 🐳 Step 1 — Run Kafka in Docker

The website `kafka.apache.org` has a **Quick Start** page. It shows two ways to run Kafka:

| Way | What you do |
|---|---|
| Download | Install Kafka by hand and run some scripts |
| Docker | Run one `docker run` command |

We are microservice developers, so we use Docker. Copy the command from the **JVM (Java Virtual Machine) based** section, not the native one. Add `-d` so the container runs in the background (detached mode):

```bash
docker run -d -p 9092:9092 apache/kafka:4.3.1
```

| Part | Meaning |
|---|---|
| `-d` | Detached. The terminal is free after the container starts |
| `-p 9092:9092` | Publish port 9092 to the host, so services in the IDE can reach Kafka |
| `apache/kafka:4.3.1` | The official Apache Kafka image. Docker pulls it on the first run |

### Check that it started

Open the container logs. You should see that the Kafka broker started and waits for connections on port **9092**. This is the default Kafka port.

> 💡 You can also start only the Kafka container from the repo's Compose file: `docker compose up -d kafka` (from the `docker-compose` folder). Its host listener is `localhost:9092`, so the services in the IDE can use it too. Section 9 explains this.

---

## 3. 📦 Step 2 — Swap the Dependencies

Open `accounts/pom.xml`. Part 10 added **four** messaging dependencies. Look at each one:

| Dependency | RabbitMQ only? | Action |
|---|---|---|
| `spring-boot-starter-amqp` | Yes. AMQP (Advanced Message Queuing Protocol) is the RabbitMQ protocol | ❌️ Delete |
| `spring-rabbit-stream` | Yes | ❌️ Delete |
| `spring-cloud-stream` | No. Kafka uses the same Spring Cloud Stream project | ✅ Keep |
| `spring-cloud-stream-binder-rabbit` | Yes. The RabbitMQ binder | ❌️ Replace |

Kafka needs only **two** dependencies. After the change, the messaging part of `accounts/pom.xml` is:

```xml
<!-- Event-driven messaging: Spring Cloud Stream publishes and consumes events on Apache Kafka. -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-kafka</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-stream</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-stream-binder-kafka</artifactId>
</dependency>
```

| Dependency | Role |
|---|---|
| `spring-boot-starter-kafka` | Spring for Apache Kafka and the Kafka client library |
| `spring-cloud-stream` | The bindings, `StreamBridge` and the function binding (unchanged) |
| `spring-cloud-stream-binder-kafka` | The **binder**: the bridge between Spring Cloud Stream and Kafka |

Also change the Jib image tag from `s13` to `s14`:

```xml
<image>vikas9dev/${project.artifactId}:s14</image>
```

Do the **same** in `message/pom.xml`: delete the two RabbitMQ dependencies, swap the binder, set the tag to `s14`. Then reload the Maven project.

---

## 4. ⚙️ Step 3 — Point the Binder at Kafka

Open `accounts/src/main/resources/application.yml`.

### Delete the RabbitMQ block

Part 10 had these connection details. Kafka does not need them:

```yaml
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
    connection-timeout: 10s
```

### Add the Kafka binder block

Add a child element `kafka` under `spring.cloud.stream`, at the same level as `bindings`. This is the full `spring.cloud` block of accounts now:

```yaml
  # Event-driven messaging with Spring Cloud Stream on Apache Kafka.
  cloud:
    function:
      # The consumer bean that Spring Cloud Stream binds to an input (see AccountsFunctions).
      definition: updateCommunication
    stream:
      bindings:
        # Input: the message service publishes the account number here after it sends the email and SMS.
        updateCommunication-in-0:
          destination: communication-sent
          group: ${spring.application.name}  # consumer group "accounts" on topic "communication-sent"
        # Output: AccountService publishes a new-account event here with StreamBridge.
        sendCommunication-out-0:
          destination: send-communication
      # Spring Cloud Stream's Kafka binder. Only this block and the binder dependency changed
      # from RabbitMQ (part 10): the functions, bindings and destinations stay the same.
      kafka:
        binder:
          brokers:
            - localhost:9092
          # Put the trace context into the Kafka record headers and read it back, so one trace
          # covers accounts -> Kafka -> message -> Kafka -> accounts (off by default for Kafka).
          enable-observation: true
```

| Property | Meaning |
|---|---|
| `spring.cloud.stream.kafka.binder.brokers` | The Kafka brokers to connect to. It is a **list**, because a cluster can have many brokers. We run one, on `localhost:9092` |
| `spring.cloud.stream.kafka.binder.enable-observation` | Carries the trace across Kafka. Added by the repo; see section 5 |

Only the binder block is new. The bindings are the same as in part 10. Only the comments now say "topic" and "consumer group".

### The message service

Do the same in `message/src/main/resources/application.yml`. Delete the `spring.rabbitmq` block and add the same `kafka` block under `spring.cloud.stream`:

```yaml
    stream:
      bindings:
        # Binding names follow <function>-in-<index> / <function>-out-<index>.
        emailsms-in-0:
          destination: send-communication   # topic accounts publishes to
          group: ${spring.application.name} # consumer group "message"
        emailsms-out-0:
          destination: communication-sent   # topic accounts listens to
      # Spring Cloud Stream's Kafka binder. Only this block and the binder dependency changed
      # from RabbitMQ (part 10): the functions, bindings and destinations stay the same.
      kafka:
        binder:
          brokers:
            - localhost:9092
          # Put the trace context into the Kafka record headers and read it back, so one trace
          # covers accounts -> Kafka -> message -> Kafka -> accounts (off by default for Kafka).
          enable-observation: true
```

### Same words, new meaning

The YAML keys did not change. What they create in the broker did change:

| Key | In RabbitMQ (part 10) | In Kafka (this part) |
|---|---|---|
| `destination: send-communication` | An exchange | A **topic** |
| `group: message` | A durable queue `send-communication.message` | A **consumer group** `message` |
| `destination: communication-sent` | An exchange | A **topic** |
| `group: accounts` | A durable queue `communication-sent.accounts` | A **consumer group** `accounts` |

The consumer group still does the same job. With many instances of a service, each event goes to only **one** instance of the group. Note 1 explains consumer groups and partitions.

---

## 5. 🔍 One Trace Across Kafka

> ⚠️ **Repo addition: `enable-observation: true`.** This line is not in the course. The repo found the problem in a live test.
>
> | Setup | What Grafana and the logs showed |
> |---|---|
> | RabbitMQ (part 10), no extra setting | One traceId for the whole flow |
> | Kafka, **without** `enable-observation` | **Three** traceIds: accounts, message and the callback in accounts each started a new trace |
> | Kafka, **with** `enable-observation: true` | **One** traceId on all five log lines |
>
> Why? For Kafka, the binder's observation support is **off** by default. Without it, the binder does not put the trace context into the Kafka record headers. So the consumer cannot continue the trace and starts a new one. With the setting on, the producer writes the trace headers, and the consumer reads them back.
>
> Set it in **every** service that sends or reads Kafka events. Here that is accounts and message.

The five log lines that share one traceId:

| # | Service | Log line |
|---|---|---|
| 1 | accounts | `Sending communication request for the details: ...` |
| 2 | message | `Sending email with the details: ...` |
| 3 | message | `Sending sms with the details: ...` |
| 4 | accounts | `Updating communication status for the account number: ...` |
| 5 | accounts | `Communication status updated for accountNumber: ...` |

The log pattern prints `[traceId=...,spanId=...]` on each line. So you can check it in the console. In Grafana (port **3000**), one search by this traceId shows the whole flow.

> 🎯 Lesson: a broker swap can break things that are **not** business logic. Tracing is one of them. Always check one trace end to end after you change the broker.

---

## 6. ✨ What Did Not Change

These files are the same as in part 10:

| File | Why it did not change |
|---|---|
| `AccountService` (`StreamBridge.send("sendCommunication-out-0", ...)`) | It names a **binding**, not a broker |
| `AccountsFunctions` (`Consumer<Long> updateCommunication`) | Plain Java. It has no broker code |
| `MessageFunctions` (`email`, `sms`) | Plain Java. It has no broker code |
| `AccountsMsgDto` (DTO, Data Transfer Object) | Spring Cloud Stream still sends it as JSON |
| The bindings, destinations and groups | The binder maps them to Kafka objects |

```mermaid
flowchart LR
    F["Business code<br/>functions + StreamBridge"] --> S["Spring Cloud Stream<br/>bindings"]
    S --> B1["Rabbit binder<br/>(part 10)"]
    S --> B2["Kafka binder<br/>(part 11)"]
    B1 --> R["RabbitMQ"]
    B2 --> K["Apache Kafka"]

    classDef code fill:#059669,stroke:#059669,color:#fff
    classDef scs fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef old fill:#DC2626,stroke:#DC2626,color:#fff
    classDef new fill:#0891B2,stroke:#0891B2,color:#fff
    class F code
    class S scs
    class B1,R old
    class B2,K new
```

> 🎯 To change the broker, change the **binder** (one dependency) and its **connection details** (one YAML block). Without Spring Cloud Function and Spring Cloud Stream, you would rewrite the producer and consumer code.

---

## 7. 🧪 Demo — Run the Services Locally

### Start the containers

Four containers run in Docker: Redis, Grafana LGTM (`grafana/otel-lgtm`), Keycloak and Kafka. The only change from part 10: Kafka runs in place of RabbitMQ.

<details>
<summary>🐳 Commands to start the four containers (click to open)</summary>

<br/>

The services run in your IDE, so they reach each container on `localhost`. Stop RabbitMQ first if it still runs from part 10: `docker rm -f rabbitmq`.

```bash
# 1. Kafka: the broker (this part). --name kafka makes the docker exec commands below work.
docker run -d --name kafka -p 127.0.0.1:9092:9092 apache/kafka:4.3.1

# 2. Redis: the gateway's rate limiter (part 07)
docker run -d --name peoplebankredis -p 127.0.0.1:6379:6379 redis:8

# 3. Grafana LGTM: logs, traces and metrics (part 08). Grafana: http://localhost:3000 (admin / admin)
docker run -d --name grafana-lgtm \
  -p 127.0.0.1:3000:3000 -p 127.0.0.1:4317:4317 -p 127.0.0.1:4318:4318 \
  grafana/otel-lgtm:0.43.0

# 4. Keycloak (part 09). It reuses the volume keycloak-data, so the clients, roles and users are already there.
docker run -d --name keycloak -p 127.0.0.1:7080:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin \
  -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v keycloak-data:/opt/keycloak/data \
  quay.io/keycloak/keycloak:26.7.3 start-dev
```

| Check | Command or URL |
|---|---|
| All four containers run | `docker ps --format '{{.Names}}\t{{.Status}}'` |
| Kafka answers | `docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list` (empty before the services start) |
| Keycloak still has your data | http://localhost:7080 → log in `admin` / `admin` → **Clients** shows `peoplebank-callcenter-cc` |
| Redis answers | `docker exec peoplebankredis redis-cli ping` → `PONG` |

- **Kafka started with the course command** (`docker run -d -p 9092:9092 apache/kafka:4.3.1`, no `--name`): it works, but Docker gives it a random name. Use that name from `docker ps` in the `docker exec` commands, or remove it with `docker rm -f <name>` and use the command above.
- **No volume for Kafka:** its data (topics, offsets) lives inside the container. `docker rm` deletes it. Spring Cloud Stream creates the topics again when the services start.
- **`The container name "/keycloak" is already in use`:** the container exists but is stopped. Start it with `docker start keycloak`. The same works for the other three.
- **Next day:** these commands have no `--rm`, so the containers stay after a stop. Run `docker start kafka peoplebankredis grafana-lgtm keycloak`.
- **`127.0.0.1`:** only your own machine can reach the ports. Kafka, Redis, the OTLP ports and Keycloak's dev mode have no real security of their own here.
- **Lost the Keycloak volume?** Start Keycloak with the command above, then run `docker-compose/keycloak-setup.sh` with `KEYCLOAK_CONTAINER=keycloak` (part 09, note 05 §11).
- **Port already in use:** a Compose stack may still run. Stop it from the `docker-compose` folder with `docker compose down`. Your volumes stay.

---

</details><br/>

### Start the services in the IDE

Start them in this order:

1. configserver
2. eurekaserver
3. accounts and message
4. gatewayserver

### Check the topics and consumer groups

<details>
<summary>🖥️ A web UI: Kafbat UI (click to open)</summary>

<br/>

Kafbat UI is a free, open-source (Apache 2.0) web UI for Kafka. It is the maintained continuation of **Provectus Kafka UI**, the best-known Kafka web UI. Provectus has had no new code since July 2024, and key contributors carry it on as Kafbat.

```bash
docker run -d --name kafka-ui --network host \
  -e SERVER_PORT=8085 \
  -e KAFKA_CLUSTERS_0_NAME=local \
  -e KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS=localhost:9092 \
  ghcr.io/kafbat/kafka-ui:latest
```

Open http://localhost:8085.

| Part | Why |
|---|---|
| `--network host` | Kafka tells its clients to connect to `localhost:9092`. With host networking, `localhost` inside the UI container is your machine, so that address works |
| `SERVER_PORT=8085` | The UI uses port 8080 by default, but accounts already uses 8080 |
| `KAFKA_CLUSTERS_0_*` | The cluster name shown in the UI, and the broker address |

| Where in the UI | What you see |
|---|---|
| Dashboard | Cluster `local`: **ONLINE**, 1 broker, KRaft |
| **Topics** | `send-communication` and `communication-sent`. Click one → **Messages** shows each `AccountsMsgDto` JSON |
| **Consumers** | `accounts` and `message`, state **STABLE**. Click one to see its partitions, offsets and lag |

- ⚠️ **Linux only.** `--network host` works this way only on Linux. On Docker Desktop (Windows or Mac), use `-p 8085:8085` and the broker `host.docker.internal:9092`. Kafka must then also advertise that address, so the Compose setup below is easier there.
- **With Docker Compose:** the repo's `compose.yml` already has a `kafka-ui` service (section 9). It starts with the stack, at the same address http://localhost:8085.
- **Stop it:** `docker rm -f kafka-ui`.

| Other Kafka UIs | Licence |
|---|---|
| Redpanda Console | BSL (Business Source License): source-available, free for local use |
| AKHQ | Apache 2.0 |
| Offset Explorer | Desktop app, free for personal use |
| Conduktor | Commercial, with a free tier |

---

</details><br/>

Kafka has **no official UI** (user interface). The course uses an IntelliJ plugin, **Kafkalytic**:

1. In IntelliJ settings, search the plugins for "Kafkalytic", install it and restart IntelliJ.
2. Click the plugin icon on the right side. It lists the Kafka brokers on your machine: one, on port 9092.
3. Expand the broker. Refresh the connection if the consumers do not show.
4. You see two **consumers**, `accounts` and `message`, and the **topics** that Spring Cloud Stream created.

You can also check from the command line, with the scripts inside the Kafka container:

```bash
docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
docker exec kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --list
```

(Use the container name from `docker ps`. With the repo's Compose file it is `kafka`.)

| What | Expected |
|---|---|
| Topics | `send-communication` and `communication-sent` (plus internal topics such as `__consumer_offsets`) |
| Consumer groups | `message` and `accounts` |

The Kafka binder creates each topic when it binds it, if the topic does not exist yet.

### Send the request

In Postman, open **Gateway Server - Security** → **Accounts create - Client Credentials**. Get a new access token from Keycloak, then send:

```json
{
    "name": "Hari Om",
    "email": "hari@example.com",
    "mobileNumber": "1234567890"
}
```

You get **201**. (When you run accounts without the gateway, use **Accounts** → **Create Customer** instead.)

### Check the result

| Where | What you see |
|---|---|
| message console | `Sending email with the details: ...` and `Sending sms with the details: ...` |
| accounts console | `Updating communication status for the account number: ...`, then Hibernate runs `update accounts set ... communication_sw=? ...` |
| accounts H2 console (`SELECT * FROM ACCOUNTS;`) | `COMMUNICATION_SW` is `TRUE` for the new account |

The full flow on Kafka:

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant C as Client (Postman)
    participant G as Gateway :8072
    participant A as accounts :8080
    participant K as Kafka :9092
    participant M as message :9010
    rect rgba(37,99,235,0.25)
        Note over C,A: sync: the client waits
        C->>G: POST /peoplebank/accounts/api/create
        G->>A: forward the request
        A->>A: save customer + account
        A->>K: StreamBridge → topic send-communication
        A-->>G: 201 Created
        G-->>C: 201 Created
    end
    rect rgba(5,150,105,0.25)
        Note over A,M: async: send
        K->>M: consumer group "message"
        M->>M: email() then sms()
    end
    rect rgba(217,119,6,0.25)
        Note over A,M: async: reply
        M->>K: account number → topic communication-sent
        K->>A: consumer group "accounts"
        A->>A: updateCommunication: communicationSw = true
    end
```

---

## 8. 🏗️ Step 4 — Build the Docker Images

Stop all the local services and containers first.

1. Check that the Jib tag in **every** `pom.xml` is `s14`.
2. From the repo root, build all seven images:

```bash
./build-scripts/build-images.sh -p
```

On Windows, run `build-scripts\build-images.cmd -p`. After a few minutes you have **7 images** with the tag `s14`.

---

## 9. 🧩 Step 5 — Kafka in Docker Compose

The Kafka website has no official Docker Compose guide. The course takes the Compose settings from a tutorial on `developer.confluent.io`. Confluent is a well-known Kafka company.

Open `docker-compose/compose.yml`. Delete the `rabbitmq` service and add `kafka`:

```yaml
    kafka:
        image: apache/kafka:4.3.1
        hostname: kafka
        container_name: kafka
        ports:
            - "9092:9092"
        healthcheck:
            test: ["CMD-SHELL", "nc -z localhost 9092 || exit 1"]
            interval: 10s
            timeout: 5s
            retries: 10
            start_period: 10s
        environment:
            KAFKA_NODE_ID: 1
            KAFKA_PROCESS_ROLES: broker,controller
            KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:29093
            KAFKA_LISTENERS: PLAINTEXT://:29092,CONTROLLER://:29093,PLAINTEXT_HOST://:9092
            KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092
            KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT,CONTROLLER:PLAINTEXT
            KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT
            KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
            # One broker only, so every internal topic can have just one copy.
            KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
            KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1
            KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 1
            KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0
            KAFKA_LOG_DIRS: /tmp/kraft-combined-logs
            CLUSTER_ID: MkU3OEVBNTcwNTJENDM2Qk
        extends:
            file: common-config.yml
            service: network-deploy-service
```

### KRaft mode: one node, two roles

The container runs in **KRaft (Kafka Raft)** mode. There is no ZooKeeper. Kafka stores its own cluster metadata.

| Setting | Meaning |
|---|---|
| `KAFKA_NODE_ID: 1` | The id of this node |
| `KAFKA_PROCESS_ROLES: broker,controller` | This one node is the **broker** (stores events) **and** the **controller** (manages the cluster) |
| `KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:29093` | The controller voters: node `1` at `kafka:29093` |
| `KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER` | The listener the controller uses |
| `*_REPLICATION_FACTOR: 1`, `*_MIN_ISR: 1` | Only one broker, so internal topics keep one copy. ISR = in-sync replicas |
| `KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0` | Consumer groups start at once, with no wait |
| `KAFKA_LOG_DIRS` | Where Kafka stores the event data inside the container |
| `CLUSTER_ID` | A fixed id for the KRaft cluster |

> ⚠️ The course tip: the Confluent sample calls its service `broker`. If you rename the service (here: `kafka`), replace the **host name** `broker` everywhere. But do **not** change `broker` in `KAFKA_PROCESS_ROLES`. There it is a role name, not a host name.

### Two listeners: one for containers, one for the host

This is the tricky part. A Kafka client first connects to any address. Then the broker tells it the **advertised** address, and the client uses that address from then on. So the advertised address must work from where the client runs.

| Listener | Port | Advertised as | Used by |
|---|---|---|---|
| `PLAINTEXT` | 29092 | `kafka:29092` | Containers in the Docker network (accounts-ms, message-ms) |
| `PLAINTEXT_HOST` | 9092 | `localhost:9092` | Programs on your machine (IDE, CLI (command-line interface)) |
| `CONTROLLER` | 29093 | not advertised | The KRaft controller only |

```mermaid
flowchart LR
    A["accounts-ms<br/>message-ms"] -->|"kafka:29092"| K["kafka container"]
    I["IDE / CLI<br/>on the host"] -->|"localhost:9092"| K

    classDef svc fill:#059669,stroke:#059669,color:#fff
    classDef host fill:#D97706,stroke:#D97706,color:#fff
    classDef broker fill:#2563EB,stroke:#2563EB,color:#fff
    class A svc
    class I host
    class K broker
```

Inside a container, `localhost` is the container itself. And the name `kafka` does not resolve on the host. So one address cannot serve both. Two listeners solve it.

### Healthcheck

`nc -z localhost 9092` checks that the port accepts connections. Other services wait until it passes.

### Update accounts and message

In both services, replace `rabbitmq` with `kafka` in `depends_on`, and replace the three `SPRING_RABBITMQ_*` variables with one:

```yaml
        depends_on:
            # configserver and eurekaserver stay as before (accounts only)
            kafka:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "accounts"
            # Inside the Docker network Kafka is kafka:29092, not localhost:9092.
            SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS: "kafka:29092"
```

`SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS` overrides `spring.cloud.stream.kafka.binder.brokers` from `application.yml`. The message service gets the same variable, with `SPRING_APPLICATION_NAME: "message"`.

### Kafka UI (repo only)

The repo adds a `kafka-ui` service, Kafbat UI from section 7. The course does not have it.

```yaml
    kafka-ui:
        image: ghcr.io/kafbat/kafka-ui:v1.5.1
        container_name: kafka-ui
        ports:
            - "127.0.0.1:8085:8080"  # 127.0.0.1 only: the UI has no login, and it can read and delete topics.
        depends_on:
            kafka:
                condition: service_healthy
        environment:
            KAFKA_CLUSTERS_0_NAME: peoplebank
            KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS: kafka:29092
```

| Part | Why |
|---|---|
| `127.0.0.1:8085:8080` | The UI listens on 8080 inside the container. On the host it gets 8085, because accounts uses 8080 when it runs in the IDE |
| `127.0.0.1` | Only your own machine can open it. The UI has no login, and anyone who opens it can delete topics |
| `kafka:29092` | The container listener. Inside the Docker network `localhost` is the UI container itself |
| `depends_on` + `service_healthy` | The UI starts after Kafka passes its healthcheck |

### Tags and env files

- Replace every `s13` with `s14` in `compose.yml`.
- In `.env`, `qa.env` and `prod.env`: set `IMAGE_TAG=s14` and delete the two `RABBITMQ_DEFAULT_*` lines.

---

## 10. 🚀 Demo — Run Everything with Docker Compose

From the `docker-compose` folder, start with the prod profile:

```bash
docker compose --env-file prod.env up -d
```

All containers start with the prod profile and the `s14` images. Wait a few minutes until all of them are healthy.

### Test

1. In Postman, get a new access token.
2. Send **Accounts create - Client Credentials** with mobile number `1234567890`.
3. You get **201**.

### Read the logs

You cannot open the H2 console now. From part 09 on, accounts has no host port in Compose. So the container logs are the way to check.

| Container | Log lines |
|---|---|
| `message-ms` | `Sending email with the details: ...` and `Sending sms with the details: ...` |
| `accounts-ms` | `Sending communication request ...`, then `Updating communication status for the account number: ...` |

All of these lines share one traceId (section 5).

> 💡 **Or open Kafbat UI** at http://localhost:8085 → **Topics** → `send-communication` → **Messages**. You see the event that accounts sent.

### Clean up

```bash
docker compose --env-file prod.env down
```

This stops and deletes all the containers.

### The whole change in two lines

1. Replace the RabbitMQ dependencies with the Kafka ones.
2. Replace the RabbitMQ connection details with the Kafka binder details in `application.yml`.

(Plus the Compose file for Docker, and `enable-observation` in the repo.)

---

## 11. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Trace across Kafka | Not covered | `enable-observation: true` in accounts and message. Without it, each service gets a new traceId |
| Kafka listeners | Containers use `kafka:9092`; the host listener is advertised with the Docker host name too, so it works only inside Docker | Two listeners: `kafka:29092` (containers) and `localhost:9092` (host) |
| `SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS` | `kafka:9092` | `kafka:29092` |
| Healthcheck | A shell command with the host name `kafka` | `nc -z localhost 9092` |
| Kafka image | Version from the Quick Start page at that time | `apache/kafka:4.3.1` |
| Checking topics | IntelliJ plugin Kafkalytic | Kafkalytic, `kafka-topics.sh` / `kafka-consumer-groups.sh` in the container, or Kafbat UI (`kafka-ui` service, http://localhost:8085) |
| Gateway path | `/<course-bank>/accounts/**` | `/peoplebank/accounts/**` |
| Versions | Spring Boot 4.1 | Spring Boot 4.2.0, Spring Cloud 2026.0.0, Java 25, Kafka 4.3.1 |

---

## 12. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Dependencies | Drop `spring-boot-starter-amqp` and `spring-rabbit-stream`; add `spring-boot-starter-kafka`; swap the binder to `spring-cloud-stream-binder-kafka` |
| Keep | `spring-cloud-stream`: the same project for both brokers |
| Connection | `spring.cloud.stream.kafka.binder.brokers: [localhost:9092]`, a list of brokers |
| Tracing | `enable-observation: true`, or each service starts a new trace |
| Java code | No change. Functions and `StreamBridge` name bindings, not brokers |
| Mapping | `destination` → topic, `group` → consumer group |
| Check | Topics `send-communication`, `communication-sent`; groups `message`, `accounts` |
| Compose | `apache/kafka:4.3.1` in KRaft mode, one node is broker + controller |
| Listeners | Containers: `kafka:29092`. Host: `localhost:9092` |
| Override | `SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS=kafka:29092` in accounts and message |
| Images | Tag `s14`, 7 services |

> 🎯 **Interview Tip:** "We moved our event flow from RabbitMQ to Kafka with no Java change. The services use Spring Cloud Function beans and `StreamBridge`, which name bindings, not brokers. We swapped the binder dependency and the broker address in YAML. The same `destination` became a Kafka topic, and the same `group` became a consumer group. One thing broke: the trace. The Kafka binder does not carry the trace context by default, so we set `enable-observation: true`. In Docker, Kafka needs two listeners, one for containers and one for the host, because a client uses the address that the broker advertises."
