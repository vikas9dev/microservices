# Config Server with Docker Compose

> [!NOTE]
> 🛠️ **PROCESS** — step-by-step, hands-on.

> 📝 Revision questions for this chapter: [05_Config_Management_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/05_Config_Management_QnA.md)

## Contents

1. [Why Run Everything in Docker](#1--why-run-everything-in-docker)
2. [One Folder, One Env File per Environment](#2--one-folder-one-env-file-per-environment)
3. [Build the Four Images with Jib](#3--build-the-four-images-with-jib)
4. [Add RabbitMQ and the Config Server to Compose](#4--add-rabbitmq-and-the-config-server-to-compose)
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

## 2. 📁 One Folder, One Env File per Environment

In part 02 the Compose file lived inside `accounts/`. Now it moves to a new top-level folder. There is **one** `compose.yml` for all environments. Only a small env file changes:

```text
docker-compose/
├── .env                 # default profile, loaded by itself
├── qa.env               # QA profile
├── prod.env             # prod profile
├── common-config.yml
└── compose.yml
```

| Env file | `SPRING_PROFILE` | Start command | Config files the services load |
|---|---|---|---|
| `.env` | `default` | `docker compose up -d` | `accounts.yml`, `loans.yml`, `cards.yml` |
| `qa.env` | `qa` | `docker compose --env-file qa.env up -d` | `accounts-qa.yml`, … |
| `prod.env` | `prod` | `docker compose --env-file prod.env up -d` | `accounts-prod.yml`, … |

The three env files differ in **one line only**: `SPRING_PROFILE`. [Section 8](#env-files-for-the-values-that-change) explains them.

> 💡 `--env-file` **replaces** `.env`. It does not add to it. So with `--env-file qa.env`, Compose reads only `qa.env`. Each env file must list every variable.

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

The tag is now `s6` (part 02 used `s4`). The tag tells you which part of the course an image belongs to.

> ⚠️ The Docker daemon must be running. `jib:dockerBuild` writes the image into it, so the build fails without it.

Build each image into the local Docker daemon:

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

### One command for all services

Typing the build command once per folder has two problems:

- **It is manual.** Someone must go into each folder and run the right command. A mistake gives a wrong image.
- **It is slow.** The images build one after another. With 20 or 30 services, this takes a long time.

A small script fixes both. The repo has one in [`build-scripts/`](../../../build-scripts/), taken from the course code:

| File | Platform |
|---|---|
| `build-images.sh` | Linux / macOS (bash) |
| `build-images.cmd` | Windows (Command Prompt or PowerShell) |

Run it from the repo root:

```bash
./build-scripts/build-images.sh                    # all 4 services, one at a time
./build-scripts/build-images.sh accounts cards     # only the named services
./build-scripts/build-images.sh -p                 # all 4 at the same time (parallel)
./build-scripts/build-images.sh --push             # build, then docker push each image
./build-scripts/build-images.sh -p --push cards    # flags and names can be combined
```

On Windows, use `build-scripts\build-images.cmd` with the same arguments.

- With no service names, it builds `configserver accounts loans cards`.
- For each service it runs `mvn clean compile jib:dockerBuild` in that folder. `clean` deletes the old `target/` first. Without it, an old `.class` file from a renamed package stays there, and Jib fails with "Multiple valid main classes were found".
- `--push` reads the image name from the `<to><image>` tag in the service's `pom.xml`, so it always pushes `vikas9dev/<service>:s6`. Run `docker login` once before.
- With `-p`, each service writes its Maven output to `build-scripts/.build-logs/<service>.log`. Git ignores this folder.
- The exit code is not `0` if any build or push fails. One at a time, it stops at the first failure. In parallel, it lists the failed services at the end.

> ⚠️ If `./build-scripts/build-images.sh` says "Permission denied", the file lost its execute bit. Fix it with `chmod +x build-scripts/build-images.sh`.

Without the script, this bash loop does the same simple build:

```bash
for svc in configserver accounts loans cards; do
    (cd "$svc" && mvn compile jib:dockerBuild) || echo "FAILED: $svc"
done
```

> ⚠️ **Rebuild the image after every code or config change.** An image is a snapshot. If you change `configserver/src/main/resources/application.yml` and forget to rebuild, the container still runs the old settings. For example, the probe settings in [section 5](#5--liveness-and-readiness-probes) do not exist in an old image. Then the config server never becomes healthy, and no microservice starts.

---

## 4. 🧩 Add RabbitMQ and the Config Server to Compose

The part 02 Compose file has three services: `accounts`, `loans` and `cards`. Now it needs two more: `configserver` and `rabbit`. This section builds the first version step by step. [Section 8](#8--share-settings-with-extends) later moves the repeated parts into `common-config.yml`.

### Step 1 — Change the image tags to `s6`

Search the file for `s4` and replace it with `s6` everywhere. The images from [section 3](#3--build-the-four-images-with-jib) have the `s6` tag.

### Step 2 — Add the config server service

Copy one microservice block and change it:

```yaml
configserver:
    image: "vikas9dev/configserver:s6"
    container_name: configserver-ms
    ports:
        - "8071:8071"
    deploy:
        resources:
            limits:
                memory: 700m
    networks:
        - peoplebank
```

Port 8071 is the same on both sides. The service joins the same `peoplebank` network as the others.

### Step 3 — Add the RabbitMQ service

The config server and the microservices need RabbitMQ for Spring Cloud Bus. Add it as its own service:

```yaml
rabbit:
    image: rabbitmq:4.4-management
    hostname: rabbitmq
    ports:
        - "5672:5672"
        - "15672:15672"
    deploy:
        resources:
            limits:
                memory: 512m
    healthcheck:
        test: rabbitmq-diagnostics check_port_connectivity
        interval: 10s
        timeout: 5s
        retries: 10
        start_period: 5s
    networks:
        - peoplebank
```

> ⚠️ The service name `rabbit` matters. On the Compose network, the service name **is** the host name. Other containers reach RabbitMQ as `rabbit`.

The `healthcheck` tells Docker how to test whether RabbitMQ is really up. The command comes from the RabbitMQ documentation. Docker runs it like this:

1. Wait `start_period` (5 seconds) so RabbitMQ can boot.
2. Run the `test` command. Wait at most `timeout` (5 seconds) for the result.
3. If it passes, the container is **healthy**. Services that wait for it can start.
4. If it fails, wait `interval` (10 seconds) and try again, up to `retries` (10) times.
5. After 10 failures in a row, the container is **unhealthy**. Services that wait for it never start.

[Section 6](#6--health-checks-in-compose) explains each setting.

> 💡 RabbitMQ gets a `512m` memory limit, as in the course. The config server and the microservices get `700m` from the shared template in [section 8](#8--share-settings-with-extends). The course also sets `restart: unless-stopped`; our files leave it out.

### Step 4 — Replace `localhost` with service names

Each microservice's `application.yml` points to the config server on `localhost`:

```yaml
spring:
  config:
    import: "optional:configserver:http://localhost:8071/"
```

Inside a container, `localhost` means **that same container**. The config server runs in a different container, so this URL fails. On the Compose network, each service is reachable by its **service name**. So the right URL is `http://configserver:8071/`.

We do not change `application.yml`. We override the values with **environment variables** in Compose. Environment variables have a higher priority than `application.yml`, so they win.

To turn a property name into an environment variable name: write it in upper case and replace each `.` with `_`. So `spring.config.import` becomes `SPRING_CONFIG_IMPORT`, and `spring.rabbitmq.host` becomes `SPRING_RABBITMQ_HOST`.

| Environment variable | Value in our files | Why |
|---|---|---|
| `SPRING_CONFIG_IMPORT` | `configserver:http://configserver:8071/` | Use the service name, not `localhost` |
| `SPRING_PROFILES_ACTIVE` | `default` / `qa` / `prod` | Picks which profile files the config server returns. The `application.yml` of accounts, loans and cards sets `active: prod`, so without this variable every container would start with `prod` |
| `SPRING_APPLICATION_NAME` | `accounts` / `loans` / `cards` | Must match the file names in the config repo (`accounts.yml`, …) |
| `SPRING_RABBITMQ_HOST` | `rabbit` | Spring Cloud Bus must reach RabbitMQ by its service name. The config server needs it too: its `application.yml` also says `host: localhost` |

Some values need **no** override:

- **RabbitMQ port.** Our RabbitMQ container uses the default `5672`, which matches `application.yml`. If you change it, override `SPRING_RABBITMQ_PORT` too.
- **RabbitMQ username and password.** In this first version they stay at the default `guest` / `guest`. The final files in [section 8](#env-files-for-the-values-that-change) take them from the env file.
- **The config server's Git URI.** GitHub has the same address inside and outside Docker.
- **The H2 database.** It is in memory, inside the same container. An external database would need its host, username and password as environment variables.

> 💡 The value in Compose has **no** `optional:` prefix. So in Docker, a microservice **fails to start** if it cannot load its config. This is what we want. A service with missing config should not run.

> 💡 `SPRING_APPLICATION_NAME` repeats what `application.yml` already says. The course sets it explicitly to be safe, and our files keep it.

So in the first version, each service gets an `environment` block:

```yaml
configserver:
    # ... image, ports, deploy, networks as in Step 2
    environment:
        SPRING_RABBITMQ_HOST: "rabbit"

accounts:
    image: "vikas9dev/accounts:s6"
    container_name: accounts-ms
    ports:
        - "8080:8080"
    deploy:
        resources:
            limits:
                memory: 700m
    environment:
        SPRING_APPLICATION_NAME: "accounts"
        SPRING_CONFIG_IMPORT: "configserver:http://configserver:8071/"
        SPRING_PROFILES_ACTIVE: default
        SPRING_RABBITMQ_HOST: "rabbit"
    networks:
        - peoplebank
```

`loans` and `cards` get the same four variables, with their own `SPRING_APPLICATION_NAME`.

### Step 5 — Tell Compose the start order

The services depend on each other:

- The **config server** connects to RabbitMQ at startup.
- **accounts**, **loans** and **cards** connect to the config server and to RabbitMQ at startup. Without `optional:`, they fail if the config server is not up yet.

But Compose does **not** start services in the order they appear in the file. It may start `accounts` first, and then `accounts` fails. `depends_on` with `condition: service_healthy` fixes this:

```yaml
configserver:
    depends_on:
        rabbit:
            condition: service_healthy

accounts:
    depends_on:
        configserver:
            condition: service_healthy
```

[Section 7](#7--start-order-with-depends_on) compares the three conditions and shows the full startup chain.

### The open problem: a health check for the config server

`service_healthy` on `configserver` only works if the config server **has** a health check. RabbitMQ's check comes from its documentation. The config server is our own Spring Boot app, so we must write its check ourselves. To do that, we first need liveness and readiness probes.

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

Kubernetes sends client requests to a container only when **both** probes are positive. The platform calls the probes again and again, also when it scales up and adds a new instance.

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

The two `health.*-state` keys turn on the health indicators behind the probes (`LivenessStateHealthIndicator` and `ReadinessStateHealthIndicator`). The `endpoint.health.probes` key exposes them as the two HTTP paths.

> ⚠️ `management.endpoints` (plural) and `management.endpoint` (singular) are two different keys. Mixing them up, or getting the indentation wrong, means the probe paths do not appear.

> 💡 Spring Boot turns the probes on by itself when it runs on Kubernetes. On a laptop or in Docker Compose, you need `management.endpoint.health.probes.enabled: true`.

### Test them locally

1. Start the config server, with RabbitMQ **stopped**.
2. Open the three endpoints and compare:

| Endpoint | RabbitMQ stopped | RabbitMQ running |
|---|---|---|
| `http://localhost:8071/actuator/health` | `DOWN` | `UP` |
| `http://localhost:8071/actuator/health/liveness` | `UP` | `UP` |
| `http://localhost:8071/actuator/health/readiness` | `UP` | `UP` |

3. Start RabbitMQ and check again. The overall status becomes `UP`.

Each endpoint returns a small JSON body such as `{"status":"UP"}`.

Why are the probes `UP` while the overall health is `DOWN`? The overall status includes **every** health indicator, also the RabbitMQ one. The probes do not. Without RabbitMQ, the config server still serves config. Only the Spring Cloud Bus refresh does not work. So it is fair to call it alive and ready.

> 💡 That is why our Compose health check asks `/actuator/health/readiness`, not `/actuator/health`. Choose the endpoint that matches what the clients need.

> ⚠️ Stop the local config server and the local RabbitMQ container before you run Compose. They hold ports 8071, 5672 and 15672, so the containers cannot start.

---

## 6. 🩺 Health Checks in Compose

A Compose `healthcheck` runs a command **inside the container** at regular times. Exit code `0` means healthy. Any other exit code means unhealthy.

### Config server — bash `/dev/tcp`, not curl

The course **video** uses this check:

```yaml
test: "curl --fail --silent localhost:8071/actuator/health/readiness | grep UP || exit 1"
```

It works like this. `--fail` makes curl exit with a non-zero code on an HTTP 4xx or 5xx reply. A `DOWN` readiness reply is HTTP 503, so the check fails. `--silent` hides curl's progress output. `grep UP` looks for `UP` in the body. `|| exit 1` returns `1` if any step fails.

> ⚠️ **This check never passes in our setup.** Jib builds our images on the Java 25 base image `eclipse-temurin:25-jre` (Ubuntu). That image has **no `curl` and no `wget`**. The command fails every time, the config server never becomes healthy, and nothing else starts.
>
> Leaving tools like `curl` out of an image is normal. Fewer tools in a container give an attacker less to use.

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

> 💡 The course **repo** (tag `4.1.0`) later moved to bash `/dev/tcp` too, for the same reason. Its version differs in small ways:
>
> ```yaml
> test: ["CMD", "bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8071 && printf 'GET /actuator/health/readiness HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n' >&3 && grep -q '\"status\":\"UP\"' <&3"]
> ```
>
> | | Ours | Course repo |
> |---|---|---|
> | Host | `localhost` | `127.0.0.1` (skips name lookup) |
> | Close the connection | `HTTP/1.0` closes it by default | `HTTP/1.1` + `Connection: close` |
> | Match | `grep -q UP` | `grep -q '"status":"UP"'`, which matches only the JSON field |
> | `start_period` | `10s` | `5s` |
>
> Both work. The stricter `"status":"UP"` match is the safer choice if the reply could contain `UP` somewhere else.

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

### The three conditions

Compose does **not** start services in the order they appear in the file. Without `depends_on`, `accounts` may start before RabbitMQ and the config server, and then it fails.

`depends_on` takes a `condition`. There are three values:

| Condition | Compose waits until the dependency is … | Fits |
|---|---|---|
| `service_started` (also what the short form `depends_on: [configserver]` means) | **started** (the container runs, the app may still be booting) | Rarely enough |
| `service_completed_successfully` | **finished**, with exit code `0` | One-time jobs that run and stop, such as a database migration. Not RabbitMQ or the config server: they never stop by themselves |
| `service_healthy` | **healthy** (its health check passed) | Long-running services with a health check. **Our choice** |

`service_started` is not enough. A started config server may not serve config yet. So every microservice uses `service_healthy`:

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

`accounts` does not list `rabbit`. It does not need to. The config server becomes healthy only after RabbitMQ is healthy, so waiting for the config server is enough.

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
      SPRING_RABBITMQ_USERNAME: ${RABBITMQ_DEFAULT_USER:?set RABBITMQ_DEFAULT_USER in the .env file}
      SPRING_RABBITMQ_PASSWORD: ${RABBITMQ_DEFAULT_PASS:?set RABBITMQ_DEFAULT_PASS in the .env file}

  microservice-configserver-config:
    extends:
      service: microservice-base-config
    environment:
      SPRING_PROFILES_ACTIVE: ${SPRING_PROFILE:-default}
      SPRING_CONFIG_IMPORT: configserver:http://configserver:8071/
```

These are not real services. Compose never runs them. They are **templates** in three layers:

| Template | Adds | Used by |
|---|---|---|
| `network-deploy-service` | network `peoplebank` | `rabbit` |
| `microservice-base-config` | + 700m memory limit, `SPRING_RABBITMQ_HOST`, `_USERNAME`, `_PASSWORD` | `configserver` |
| `microservice-configserver-config` | + `SPRING_PROFILES_ACTIVE`, `SPRING_CONFIG_IMPORT` | `accounts`, `loans`, `cards` |

The config server uses the middle layer. It **is** the config server, so it does not import config from one.

> 💡 Why is `depends_on: configserver` repeated in each microservice, and not in a template? The course video says `extends` copies only settings that stand alone (`environment`, `ports`, `deploy`, `networks`), not settings that name another service. That was a rule of the old Compose file format. The current Compose spec copies `depends_on` too, but the service it names must exist in the main file. Our files keep `depends_on` in each service. It is easy to read and works with any Compose version.

> 💡 Inside `common-config.yml`, `extends` has no `file:` key. The template is in the same file. In `compose.yml`, `extends` needs `file: common-config.yml`.

### `compose.yml`

```yaml
services:
    rabbit:
        image: rabbitmq:4.4-management
        hostname: rabbitmq
        ports:
            - "5672:5672"
            - "15672:15672"
        deploy:
            resources:
                limits:
                    memory: 512m
        environment:
            RABBITMQ_DEFAULT_USER: ${RABBITMQ_DEFAULT_USER:?set RABBITMQ_DEFAULT_USER in the .env file}
            RABBITMQ_DEFAULT_PASS: ${RABBITMQ_DEFAULT_PASS:?set RABBITMQ_DEFAULT_PASS in the .env file}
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
        image: "vikas9dev/configserver:${IMAGE_TAG:-s6}"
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
        image: "vikas9dev/accounts:${IMAGE_TAG:-s6}"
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
        image: "vikas9dev/loans:${IMAGE_TAG:-s6}"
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
        image: "vikas9dev/cards:${IMAGE_TAG:-s6}"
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

For `accounts`, Compose **merges** the `environment` maps. The container gets six variables: `SPRING_RABBITMQ_HOST`, `SPRING_RABBITMQ_USERNAME`, `SPRING_RABBITMQ_PASSWORD`, `SPRING_PROFILES_ACTIVE`, `SPRING_CONFIG_IMPORT` (from the templates) and `SPRING_APPLICATION_NAME` (its own).

> ⚠️ The service name `rabbit` and `SPRING_RABBITMQ_HOST: "rabbit"` must match. The other services find RabbitMQ by this name on the network.

### Env files for the values that change

The values that change go into env files next to `compose.yml`. Compose reads `.env` **by itself** when you run `docker compose` from the `docker-compose/` folder. `.env`:

```properties
# Loaded automatically by `docker compose` when you run it from this folder (default profile).
# Safe to commit: local/dev-only values, never real secrets.
IMAGE_TAG=s6
SPRING_PROFILE=default
RABBITMQ_DEFAULT_USER=guest
RABBITMQ_DEFAULT_PASS=guest
```

`qa.env` and `prod.env` are the same, except `SPRING_PROFILE=qa` and `SPRING_PROFILE=prod`.

| Variable | Used in | Effect |
|---|---|---|
| `IMAGE_TAG` | `compose.yml`: `vikas9dev/accounts:${IMAGE_TAG:-s6}` | Which image tag to run |
| `SPRING_PROFILE` | `common-config.yml`: `SPRING_PROFILES_ACTIVE` | Which profile files the config server returns |
| `RABBITMQ_DEFAULT_USER`, `RABBITMQ_DEFAULT_PASS` | `rabbit` service, and `SPRING_RABBITMQ_USERNAME` / `_PASSWORD` in the template | The RabbitMQ user. The broker creates it, and the Java services log in with it |

The two syntax forms:

| Form | Meaning |
|---|---|
| `${SPRING_PROFILE:-default}` | Use the variable. If it is not set, use `default` |
| `${RABBITMQ_DEFAULT_USER:?message}` | Use the variable. If it is not set, **stop** with `message`. A missing password should fail early, not start a broken stack |

> ⚠️ Both the broker and the services read the same two RabbitMQ variables. So a new user or password in an env file changes both sides at once. If only RabbitMQ got it, every service would fail to log in.

> ⚠️ These env files are **committed** on purpose. They hold only local demo values (`guest` / `guest`). Never put a real password in a committed env file. In real projects, a CI/CD pipeline or a secrets store sets these variables, and the Compose files stay the same.

> 💡 Run `docker compose` from the `docker-compose/` folder. From another folder, Compose does not find `.env`. Then `${RABBITMQ_DEFAULT_USER:?…}` stops with its message.

### Check the merged file with `docker compose config`

Before you start anything, run this in the `docker-compose/` folder:

```bash
docker compose config                       # default (.env)
docker compose --env-file qa.env config     # QA
```

It applies every `extends` and prints the final Compose file that `up` would use. If something is wrong, it fails with an error. For example, if `extends` in `compose.yml` has no `file: common-config.yml`, it reports that the service is not found. This is faster than finding the mistake during `docker compose up`.

### Another way: one folder per environment

Some teams keep a **separate folder** per environment instead, each with its own `compose.yml` and `common-config.yml`:

| | One folder + env files (this repo, as in the course) | One folder per environment |
|---|---|---|
| Change the profile | Pass another `--env-file` | Run from another folder |
| Copies of `compose.yml` | One | Three |
| Room for per-environment changes | Small: only what the variables cover | Large: each folder can change anything |

Env files fit when the environments differ only in a few values, as here. Separate folders fit when one environment needs its own ports, memory limits or extra services.

> 💡 The course video also puts `restart: unless-stopped` in the base template. Our files leave it out.

---

## 9. 🚀 Run and Test the Stack

Start the `default` environment:

```bash
cd docker-compose
docker compose up -d
docker compose ps
```

Wait until all five containers show as running (healthy where a health check exists). Then test:

| Request | Expected result |
|---|---|
| `GET http://localhost:8071/actuator/health/readiness` | `{"status":"UP"}` |
| `GET http://localhost:8080/api/build-info` | `3.0` (from the GitHub config repo, `default` profile) |
| `GET http://localhost:8080/api/contact-info` | The contact message from the GitHub config repo |
| `GET http://localhost:8080/api/java-version` | The Java home path **inside the container**, not the one on your machine |
| `http://localhost:15672` | RabbitMQ management UI |

The values come from the config server, not from the JAR. This proves that the containers reach the config server by service name. Repeat the checks on loans (8090) and cards (9000).

### Test the refresh inside Docker

The GitHub webhook from [Refreshing Configuration at Runtime](03_Refreshing_Configuration_at_Runtime.md#5--full-automation-with-config-monitor-and-a-github-webhook) still works. The config server container publishes port 8071 on the host, so the tunnel tool (for example Hookdeck) still reaches `/monitor`. Keep the tunnel running.

1. In the config repo, edit the **default** profile file, for example `cards.yml`. The containers run with the `default` profile, so a change in `cards-prod.yml` shows nothing.
2. Commit the change.
3. Call `GET http://localhost:9000/api/contact-info`. The new value appears, with no restart.

Stop and remove everything:

```bash
docker compose down
```

To run QA or prod, add the env file to every command, for example `docker compose --env-file qa.env up -d` and `docker compose --env-file qa.env down`. Run only one environment at a time. All three use the same host ports and container names.

---

## 10. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Folder | One `docker-compose/` folder, one `compose.yml`. Pick the environment with `--env-file qa.env` / `prod.env` |
| Env files | `.env` is read by itself; `--env-file` replaces it. `IMAGE_TAG`, `SPRING_PROFILE`, RabbitMQ user and password. Demo values only, never real secrets |
| Images | All four built with Jib 3.5.2: `mvn compile jib:dockerBuild` → `vikas9dev/<service>:s6`. `./build-scripts/build-images.sh` builds all four (`-p` parallel, `--push` push) |
| Config URL | In a container use `configserver:http://configserver:8071/`, never `localhost` |
| Overrides | Env vars (`SPRING_CONFIG_IMPORT`, `SPRING_PROFILES_ACTIVE`, …) override `application.yml` |
| Liveness | "Is it alive?" — on failure Kubernetes restarts it |
| Readiness | "Can it take traffic?" — on failure Kubernetes stops sending traffic |
| Probes | `management.endpoint.health.probes.enabled: true` → `/actuator/health/liveness` and `/readiness` |
| Health check | `eclipse-temurin:25-jre` has no curl/wget → bash `/dev/tcp` sends the HTTP GET |
| Start order | Compose ignores the order in the file. `depends_on` + `condition: service_healthy`: rabbit → configserver → accounts/loans/cards |
| Probes vs overall health | Without RabbitMQ, `/actuator/health` is `DOWN` but the probes stay `UP`. The health check asks readiness |
| New image | Rebuild the image after any change to `application.yml`. An old image has old settings |
| `extends` | Shared network, memory and env vars live once in `common-config.yml` |
| Check first | `docker compose config` prints the merged file and catches mistakes before `up` |

> 🎯 **Interview Tip:** "Liveness decides **restart**. Readiness decides **traffic**. In Compose, a health check plus `service_healthy` makes clients wait until the config server is ready, so they never start without their config."
