# Config Server with Docker Compose

> [!NOTE]
> 🛠️ **PROCESS** — step-by-step, hands-on.

## Contents

1. [Why Run Everything in Docker](#1--why-run-everything-in-docker)
2. [One Folder per Environment](#2--one-folder-per-environment)
3. [Build the Four Images with Jib](#3--build-the-four-images-with-jib)
4. [Reach the Config Server by Service Name](#4--reach-the-config-server-by-service-name)
5. [Liveness and Readiness Probes](#5--liveness-and-readiness-probes)
6. [Health Checks in Compose](#6--health-checks-in-compose)
7. [Start Order with depends_on](#7--start-order-with-depends_on)
8. [Share Settings with extends](#8--share-settings-with-extends)
9. [Run and Test the Stack](#9--run-and-test-the-stack)
10. [Key Takeaways](#10--key-takeaways)

---

## 1. 🐳 Why Run Everything in Docker

So far we tested the config server and the three microservices on our local machine. The next step is to run all of them as containers:

- **configserver**, **accounts**, **loans** and **cards**
- **RabbitMQ**, which Spring Cloud Bus needs

Later we deploy to a Kubernetes cluster. Containers give the same runtime on every system. So we test the whole setup in Docker first.

This note builds on [Docker Hub and Docker Compose](../../02_containers_and_cloud_native/04_docker/05_Docker_Hub_and_Compose.md). Read that note for Compose basics: `services`, `ports`, `networks`, `up -d`, `down`.

---

## 2. 📁 One Folder per Environment

In part 02 the Compose file lived inside `accounts/`. Now it moves to a new top-level folder, with one sub-folder per environment (profile):

```text
docker-compose/
├── default/
│   ├── common-config.yml
│   └── compose.yml
├── qa/
│   ├── common-config.yml
│   └── compose.yml
└── prod/
    ├── common-config.yml
    └── compose.yml
```

| Folder | `SPRING_PROFILES_ACTIVE` | Config files the services load |
|---|---|---|
| `default/` | `default` | `accounts.yml`, `loans.yml`, `cards.yml` |
| `qa/` | `qa` | `accounts-qa.yml`, … |
| `prod/` | `prod` | `accounts-prod.yml`, … |

The three folders are copies. They differ in **one line only**: `SPRING_PROFILES_ACTIVE` in `common-config.yml`.

> 💡 Separate files per environment give more freedom. Later, one environment can get its own ports, memory limits or extra services without touching the others.

---

## 3. 🔨 Build the Four Images with Jib

From part 03 on, all four services build with **Jib**. The config server did not have the plugin, so we add it to `configserver/pom.xml`:

```xml
<plugin>
    <groupId>com.google.cloud.tools</groupId>
    <artifactId>jib-maven-plugin</artifactId>
    <version>3.5.2</version>
    <configuration>
        <to>
            <image>vikas9dev/${project.artifactId}:s6</image>
        </to>
    </configuration>
</plugin>
```

The tag is now `s6` (part 02 used `s4`). Build each image into the local Docker daemon:

```bash
cd accounts && mvn compile jib:dockerBuild && cd ..
cd loans && mvn compile jib:dockerBuild && cd ..
cd cards && mvn compile jib:dockerBuild && cd ..
cd configserver && mvn compile jib:dockerBuild && cd ..
docker images
```

Optionally, push them to Docker Hub:

```bash
docker image push docker.io/vikas9dev/accounts:s6
docker image push docker.io/vikas9dev/loans:s6
docker image push docker.io/vikas9dev/cards:s6
docker image push docker.io/vikas9dev/configserver:s6
```

> ⚠️ Use your own Docker Hub username in the image name, as in part 02.

---

## 4. 🔗 Reach the Config Server by Service Name

Each microservice's `application.yml` points to the config server on `localhost`:

```yaml
spring:
  config:
    import: "optional:configserver:http://localhost:8071/"
```

Inside a container, `localhost` means **that same container**. The config server runs in a different container, so this URL fails. On the Compose network, each service is reachable by its **service name**. So the right URL is `http://configserver:8071/`.

We do not change `application.yml`. We override the values with **environment variables** in Compose. Spring Boot maps `SPRING_CONFIG_IMPORT` to `spring.config.import`, and so on.

| Environment variable | Value in our files | Why |
|---|---|---|
| `SPRING_CONFIG_IMPORT` | `configserver:http://configserver:8071/` | Use the service name, not `localhost` |
| `SPRING_PROFILES_ACTIVE` | `default` / `qa` / `prod` | Picks which profile files the config server returns |
| `SPRING_APPLICATION_NAME` | `accounts` / `loans` / `cards` | Must match the file names in the config repo (`accounts.yml`, …) |
| `SPRING_RABBITMQ_HOST` | `rabbit` | Spring Cloud Bus must reach RabbitMQ by its service name |

> 💡 The value in Compose has **no** `optional:` prefix. So in Docker, a microservice **fails to start** if it cannot load its config. This is what we want. A service with missing config should not run.

> 💡 `SPRING_APPLICATION_NAME` repeats what `application.yml` already says. The course sets it explicitly to be safe, and our files keep it.

---

## 5. ❤️ Liveness and Readiness Probes

### The problem

Docker Compose starts containers in parallel by default. It does **not** wait for one service to be ready. If `accounts` starts before the config server can serve config, `accounts` fails.

We need a way to ask the config server: "Are you ready?" Liveness and readiness probes answer this question. Kubernetes uses them, and Docker can use them too.

### Liveness vs readiness

| | **Liveness** | **Readiness** |
|---|---|---|
| Question | Is the app **alive**? | Is the app **ready to take traffic**? |
| Answer | true / false | true / false |
| On failure (Kubernetes) | **Restarts** the container (or replaces it) | **Stops sending traffic** to it, no restart |
| Typical cause of failure | App is stuck or broken inside | App is still starting: loading config, connecting to a database, warming caches |
| Spring Boot state | `LivenessState`: `CORRECT` / `BROKEN` | `ReadinessState`: `ACCEPTING_TRAFFIC` / `REFUSING_TRAFFIC` |
| Actuator endpoint | `/actuator/health/liveness` | `/actuator/health/readiness` |

> 🎯 **Analogy:** a boxer who sits in the corner, drinks water and warms up is **alive** but not **ready**. When he stands in the middle of the ring with gloves on, he is **alive and ready**. Only then does the fight start.

### Turn on the probes in the config server

Spring Boot Actuator gives these endpoints. Our `configserver/src/main/resources/application.yml` turns them on:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: "*"
  health:
    readiness-state:
      enabled: true
    liveness-state:
      enabled: true
  endpoint:
    health:
      probes:
        enabled: true
```

> 💡 Spring Boot turns the probes on by itself when it runs on Kubernetes. On a laptop or in Docker Compose, you need `management.endpoint.health.probes.enabled: true`.

### Test them locally

1. Start the config server.
2. Open `http://localhost:8071/actuator/health`. If RabbitMQ is not running, the overall status can be `DOWN`.
3. Start RabbitMQ and check again. The status becomes `UP`.
4. Open the two probe endpoints:
   - `http://localhost:8071/actuator/health/liveness`
   - `http://localhost:8071/actuator/health/readiness`

Each returns a small JSON body such as `{"status":"UP"}`.

---

## 6. 🩺 Health Checks in Compose

A Compose `healthcheck` runs a command **inside the container** at regular times. Exit code `0` means healthy. Any other exit code means unhealthy.

### Config server — bash `/dev/tcp`, not curl

The course uses this check:

```yaml
test: "curl --fail --silent localhost:8071/actuator/health/readiness | grep UP || exit 1"
```

> ⚠️ **This check never passes in our setup.** Jib builds our images on the Java 25 base image `eclipse-temurin:25-jre` (Ubuntu). That image has **no `curl` and no `wget`**. The command fails every time, the config server never becomes healthy, and nothing else starts.

Our `compose.yml` uses bash alone instead:

```yaml
healthcheck:
    # The Java 25 base image (eclipse-temurin) has no curl or wget, so bash sends the HTTP request itself.
    test: ["CMD", "bash", "-c", 'exec 3<>/dev/tcp/localhost/8071 && printf "GET /actuator/health/readiness HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && grep -q UP <&3']
    interval: 10s
    timeout: 5s
    retries: 10
    start_period: 10s
```

What the command does, step by step:

| Part | What it does |
|---|---|
| `exec 3<>/dev/tcp/localhost/8071` | Bash opens a TCP connection to port 8071. File descriptor `3` is the connection, for reading and writing. If the port is closed, this step fails and the check fails. |
| `printf "GET /actuator/health/readiness HTTP/1.0 ..." >&3` | Sends a raw HTTP GET request for the readiness endpoint over that connection. |
| `grep -q UP <&3` | Reads the reply from the connection. Exit code `0` if the reply contains `UP`, else `1`. |
| `&&` | Each step runs only if the step before it worked. |

> 💡 `HTTP/1.0` makes the server close the connection after it replies. So `grep` reaches the end of the input and finishes. It does not wait forever.

> 💡 `/dev/tcp/<host>/<port>` is a **bash** feature, not a real file. It does not work in `sh`. That is why the check calls `bash -c`.

This was tested: with this check, the whole stack starts and every service becomes healthy.

### The timing settings

| Setting | Value | Meaning |
|---|---|---|
| `interval` | `10s` | Run the check every 10 seconds |
| `timeout` | `5s` | A check that takes longer than 5 seconds counts as a failure |
| `retries` | `10` | After 10 failures in a row, the container is `unhealthy` |
| `start_period` | `10s` | Failures in the first 10 seconds do not count. The app gets time to boot |

### RabbitMQ

The RabbitMQ image has its own CLI tool, so its check is simple:

```yaml
healthcheck:
    test: rabbitmq-diagnostics check_port_connectivity
    interval: 10s
    timeout: 5s
    retries: 10
    start_period: 5s
```

`check_port_connectivity` passes when RabbitMQ accepts connections on its listener ports.

---

## 7. 🚦 Start Order with depends_on

### Short form vs `service_healthy`

| Syntax | Compose waits until the dependency is … |
|---|---|
| `depends_on: [configserver]` | **started** (the container runs, the app may still be booting) |
| `depends_on: configserver: condition: service_healthy` | **healthy** (its health check passed) |

The short form is not enough. A started config server may not serve config yet. So every microservice uses `service_healthy`:

```yaml
accounts:
    depends_on:
        configserver:
            condition: service_healthy
```

The config server also needs RabbitMQ, for Spring Cloud Bus:

```yaml
configserver:
    depends_on:
        rabbit:
            condition: service_healthy
```

### The startup chain

```mermaid
flowchart LR
    R["rabbit<br/>rabbitmq:4.4-management<br/>5672 · 15672"] -->|service_healthy| C["configserver-ms<br/>8071"]
    C -->|service_healthy| A["accounts-ms<br/>8080"]
    C -->|service_healthy| L["loans-ms<br/>8090"]
    C -->|service_healthy| K["cards-ms<br/>9000"]

    classDef broker fill:#D97706,stroke:#D97706,color:#fff
    classDef config fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class R broker
    class C config
    class A,L,K svc
```

1. RabbitMQ starts first and becomes healthy.
2. The config server starts. It becomes healthy when its readiness endpoint returns `UP`.
3. Accounts, loans and cards start, all at the same time.
4. All five containers join the `peoplebank` network and reach each other by service name.

> ⚠️ If a dependency never becomes healthy, Compose does not start the services that wait for it. `docker compose up` reports that the dependency failed. Check `docker compose ps` and `docker compose logs configserver`.

> 🎯 **Interview Tip:** "`depends_on` alone only controls start **order**, not **readiness**. Add a health check on the dependency and `condition: service_healthy` on the client. In Kubernetes, readiness probes and init containers do this job."

---

## 8. ♻️ Share Settings with extends

The three microservices repeat the same network, memory limit and environment variables. The `extends` key lets a service **inherit** settings from another service definition. We put the shared parts in `common-config.yml`.

### `common-config.yml`

```yaml
services:
  network-deploy-service:
    networks:
      - peoplebank

  microservice-base-config:
    extends:
      service: network-deploy-service
    deploy:
      resources:
        limits:
          memory: 700m
    environment:
      SPRING_RABBITMQ_HOST: "rabbit"

  microservice-configserver-config:
    extends:
      service: microservice-base-config
    environment:
      SPRING_PROFILES_ACTIVE: default
      SPRING_CONFIG_IMPORT: configserver:http://configserver:8071/
```

These are not real services. Compose never runs them. They are **templates** in three layers:

| Template | Adds | Used by |
|---|---|---|
| `network-deploy-service` | network `peoplebank` | `rabbit` |
| `microservice-base-config` | + 700m memory limit, `SPRING_RABBITMQ_HOST` | `configserver` |
| `microservice-configserver-config` | + `SPRING_PROFILES_ACTIVE`, `SPRING_CONFIG_IMPORT` | `accounts`, `loans`, `cards` |

The config server uses the middle layer. It **is** the config server, so it does not import config from one.

> 💡 Inside `common-config.yml`, `extends` has no `file:` key. The template is in the same file. In `compose.yml`, `extends` needs `file: common-config.yml`.

### `default/compose.yml`

```yaml
services:
    rabbit:
        image: rabbitmq:4.4-management
        hostname: rabbitmq
        ports:
            - "5672:5672"
            - "15672:15672"
        healthcheck:
            test: rabbitmq-diagnostics check_port_connectivity
            interval: 10s
            timeout: 5s
            retries: 10
            start_period: 5s
        extends:
            file: common-config.yml
            service: network-deploy-service

    configserver:
        image: "vikas9dev/configserver:s6"
        container_name: configserver-ms
        ports:
            - "8071:8071"
        depends_on:
            rabbit:
                condition: service_healthy
        healthcheck:
            # The Java 25 base image (eclipse-temurin) has no curl or wget, so bash sends the HTTP request itself.
            test: ["CMD", "bash", "-c", 'exec 3<>/dev/tcp/localhost/8071 && printf "GET /actuator/health/readiness HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && grep -q UP <&3']
            interval: 10s
            timeout: 5s
            retries: 10
            start_period: 10s
        extends:
            file: common-config.yml
            service: microservice-base-config

    accounts:
        image: "vikas9dev/accounts:s6"
        container_name: accounts-ms
        ports:
            - "8080:8080"
        depends_on:
            configserver:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "accounts"
        extends:
            file: common-config.yml
            service: microservice-configserver-config

    loans:
        image: "vikas9dev/loans:s6"
        container_name: loans-ms
        ports:
            - "8090:8090"
        depends_on:
            configserver:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "loans"
        extends:
            file: common-config.yml
            service: microservice-configserver-config

    cards:
        image: "vikas9dev/cards:s6"
        container_name: cards-ms
        ports:
            - "9000:9000"
        depends_on:
            configserver:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "cards"
        extends:
            file: common-config.yml
            service: microservice-configserver-config

networks:
    peoplebank:
        driver: bridge
```

For `accounts`, Compose **merges** the `environment` maps. The container gets four variables: `SPRING_RABBITMQ_HOST`, `SPRING_PROFILES_ACTIVE`, `SPRING_CONFIG_IMPORT` (from the templates) and `SPRING_APPLICATION_NAME` (its own).

> ⚠️ The service name `rabbit` and `SPRING_RABBITMQ_HOST: "rabbit"` must match. The other services find RabbitMQ by this name on the network.

### QA and prod

Copy both files into `qa/` and `prod/`. Then change one line in each `common-config.yml`:

```yaml
  microservice-configserver-config:
    environment:
      SPRING_PROFILES_ACTIVE: qa
```

Use `prod` in the `prod/` folder. `compose.yml` stays the same in all three folders.

---

## 9. 🚀 Run and Test the Stack

Start the `default` environment:

```bash
cd docker-compose/default
docker compose up -d
docker compose ps
```

Wait until all five containers show as running (healthy where a health check exists). Then test:

| Request | Expected result |
|---|---|
| `GET http://localhost:8071/actuator/health/readiness` | `{"status":"UP"}` |
| `GET http://localhost:8080/api/build-info` | `3.0` (from the GitHub config repo, `default` profile) |
| `GET http://localhost:8080/api/contact-info` | The contact message from the GitHub config repo |
| `http://localhost:15672` | RabbitMQ management UI |

The values come from the config server, not from the JAR. This proves that the containers reach the config server by service name.

Stop and remove everything:

```bash
docker compose down
```

To run QA or prod, run the same commands from `docker-compose/qa` or `docker-compose/prod`. Run only one environment at a time. All three use the same host ports and container names.

---

## 10. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Folders | `docker-compose/default`, `qa`, `prod` — they differ only in `SPRING_PROFILES_ACTIVE` |
| Images | All four built with Jib 3.5.2: `mvn compile jib:dockerBuild` → `vikas9dev/<service>:s6` |
| Config URL | In a container use `configserver:http://configserver:8071/`, never `localhost` |
| Overrides | Env vars (`SPRING_CONFIG_IMPORT`, `SPRING_PROFILES_ACTIVE`, …) override `application.yml` |
| Liveness | "Is it alive?" — on failure Kubernetes restarts it |
| Readiness | "Can it take traffic?" — on failure Kubernetes stops sending traffic |
| Probes | `management.endpoint.health.probes.enabled: true` → `/actuator/health/liveness` and `/readiness` |
| Health check | `eclipse-temurin:25-jre` has no curl/wget → bash `/dev/tcp` sends the HTTP GET |
| Start order | `depends_on` + `condition: service_healthy`: rabbit → configserver → accounts/loans/cards |
| `extends` | Shared network, memory and env vars live once in `common-config.yml` |

> 🎯 **Interview Tip:** "Liveness decides **restart**. Readiness decides **traffic**. In Compose, a health check plus `service_healthy` makes clients wait until the config server is ready, so they never start without their config."
