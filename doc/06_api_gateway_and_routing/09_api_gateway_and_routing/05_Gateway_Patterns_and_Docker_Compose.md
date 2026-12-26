# Gateway Patterns and Docker Compose

> [!NOTE]  
> 📖 **CONCEPT + PROCESS** — the design patterns around an API gateway, then the steps to run the gateway in Docker Compose.  
> ⬅️ Previous: [Cross-Cutting Concerns: Tracing](04_Cross_Cutting_Concerns_Tracing.md)  
> ➡️ Next: [Why Resilience and the Circuit Breaker](../../07_resilience/10_resilience/01_Why_Resilience_and_Circuit_Breaker.md)

> 📝 Revision questions for this chapter: [08_API_Gateway_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/08_API_Gateway_QnA.md)

> 💡 **The repo has all these changes.** Sections 8–11 show the real files: the health probes in accounts, loans and cards, the `gatewayserver` image (tag `s9`), and the healthchecks and the `gatewayserver` service in `docker-compose/compose.yml`.

## Contents

1. [The API Gateway Pattern](#1--the-api-gateway-pattern)
2. [Gateway Routing](#2--gateway-routing)
3. [Gateway Offloading](#3--gateway-offloading)
4. [Gateway Aggregation (Composition)](#4--gateway-aggregation-composition)
5. [Backend for Frontend (BFF)](#5--backend-for-frontend-bff)
6. [Which Pattern When](#6--which-pattern-when)
7. [Plan: the Gateway in Docker Compose](#7--plan-the-gateway-in-docker-compose)
8. [Turn On Health Probes in accounts, loans and cards](#8--turn-on-health-probes-in-accounts-loans-and-cards)
9. [Build the gatewayserver Image](#9--build-the-gatewayserver-image)
10. [Add Healthchecks and the gatewayserver Service](#10--add-healthchecks-and-the-gatewayserver-service)
11. [Run and Test Through the Gateway](#11--run-and-test-through-the-gateway)
12. [Key Takeaways](#12--key-takeaways)

---

## 1. 🚪 The API Gateway Pattern

An **API gateway** is one entry point in front of all the microservices. Every client request goes to it first.

In this chapter we built one with Spring Cloud Gateway. It is the `gatewayserver` on port **8072**.

```mermaid
flowchart LR
    subgraph CA["Client apps (outside)"]
        WEB["Web app"]
        MOB["Mobile app"]
    end

    subgraph MS["Microservices (inside)"]
        GW["API Gateway<br/>gatewayserver 8072"]
        ACC["accounts"] --> DBA[("DB")]
        LOA["loans"] --> DBL[("DB")]
        CAR["cards"] --> DBC[("DB")]
    end

    WEB --> GW
    MOB --> GW
    GW --> ACC
    GW --> LOA
    GW --> CAR

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#2563EB,stroke:#2563EB,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    classDef db fill:#D97706,stroke:#D97706,color:#fff
    class WEB,MOB client
    class GW gw
    class ACC,LOA,CAR svc
    class DBA,DBL,DBC db
```

The clients see only the gateway. The services and their databases stay inside. Each service owns its own database. In this design, clients never call a service or a database directly. (Today our services still accept direct calls on 8080, 8090 and 9000. The security chapter blocks those direct calls.)

| Without a gateway | With a gateway |
|---|---|
| The client knows the address of every service (8080, 8090, 9000) | The client knows **one** address: `http://localhost:8072` |
| Every service does its own security, logging, tracing | The gateway does these jobs in one place |
| A change in a service address breaks the clients | Only the gateway route changes |

The next four patterns are different **jobs** that a gateway can do. One gateway often does several of them at the same time.

> 💡 People also call the gateway an **edge server**. It sits at the edge of the microservice network.

---

## 2. 🔀 Gateway Routing

**Gateway Routing** means: the gateway looks at a request and sends it to the right backend service.

It can decide on:

- the **URL path** (the most common),
- **headers**,
- **query parameters**.

Our gateway already does this. It uses the path:

| Request to the gateway | Goes to |
|---|---|
| `/peoplebank/accounts/**` | accounts (8080) |
| `/peoplebank/loans/**` | loans (8090) |
| `/peoplebank/cards/**` | cards (9000) |

The gateway finds the real address of each service in Eureka. So our gateway follows the Gateway Routing pattern.

> 💡 Routing lets you move or split a service without any change in the clients. Only the route in the gateway changes.

---

## 3. 🧹 Gateway Offloading

**Gateway Offloading** means: the gateway takes over **cross-cutting concerns** from the services. Each service then keeps only its own business logic.

The name comes from this: the gateway **offloads** (takes away) common work from each service.

```mermaid
flowchart LR
    C["Client"] --> G["Gateway<br/>security, rate limiting,<br/>tracing, logging, SSL"]
    G --> A["accounts<br/>business logic only"]
    G --> L["loans<br/>business logic only"]
    G --> K["cards<br/>business logic only"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class C client
    class G gw
    class A,L,K svc
```

| Can move to the gateway | Must stay in the service |
|---|---|
| Security (authentication, token checks) | Business rules of accounts, loans, cards |
| Rate limiting | Database access |
| Caching | Validation of business data |
| Logging, monitoring, auditing | |
| Tracing (correlation ID) | |
| SSL termination | |
| Load balancing | |

Our gateway already offloads some work. For example, the request and response filters from the [previous note](04_Cross_Cutting_Concerns_Tracing.md) add and log a correlation ID. So it follows this pattern too. Later parts move security and resilience into the gateway as well.

> ⚠️ Never move business logic into the gateway. If the gateway knows how to open an account, you have built a new monolith in front of your microservices.

---

## 4. 🧩 Gateway Aggregation (Composition)

Sometimes one screen needs data from **several** services. Example: a bank home page shows the account, the loans and the cards of one customer.

There are three ways to build this:

| Way | How it works | Problem |
|---|---|---|
| 1. The client calls each service | 3 calls from the browser or the phone: accounts, loans, cards | Many network calls from the client. Slow on mobile networks |
| 2. One service calls the others | The client calls accounts. Accounts calls loans and cards, and joins the data | Accounts now depends on loans and cards |
| 3. The gateway calls the services | The client calls one gateway API. The gateway calls the 3 services and joins the data | More logic in the gateway |

Way 1 is not a good choice: it sends three times the traffic over the client network.

Way 3 is the **Gateway Aggregation** pattern. Another name is **Gateway Composition**. The client makes **one** call. The gateway makes many calls on the inside and returns one combined response.

```mermaid
flowchart LR
    C["Client"] -->|"1 call<br/>GET /fetchSummary"| G["Gateway<br/>joins the data"]
    G --> A["accounts"]
    G --> L["loans"]
    G --> K["cards"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class C client
    class G gw
    class A,L,K svc
```

The steps:

1. The client calls one gateway API, for example `/fetchSummary`.
2. The gateway calls accounts, loans and cards.
3. The gateway joins the three responses into one.
4. The gateway returns the combined response to the client.

> 💡 `/fetchSummary` is only an example name. Our `gatewayserver` has no such API.

> 💡 This repo uses way 2 today. `GET /api/fetchCustomerDetails` in accounts calls loans and cards through the HTTP service clients `LoansClient` and `CardsClient`. The aggregation lives in a service, not in the gateway.

When to use the gateway for aggregation:

- the client is slow or far away (mobile), and fewer round trips matter,
- the combined data is only a **join** of responses, with no business rule.

> ⚠️ If the join needs business rules, put it in a service, not in the gateway. Keep the rule from section 3: no business logic in the gateway.

---

## 5. 📱 Backend for Frontend (BFF)

**Backend for Frontend** (BFF) means: you build **one gateway per type of client**. A web gateway, a mobile gateway, maybe a tablet gateway.

```mermaid
flowchart LR
    W["Web app"] --> WB["Web gateway<br/>(BFF)"]
    M["Mobile app"] --> MB["Mobile gateway<br/>(BFF)"]
    WB --> S["accounts / loans / cards"]
    MB --> S

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class W,M client
    class WB,MB gw
    class S svc
```

**Why more than one gateway?** Different clients need different responses.

| Client | What it may need |
|---|---|
| Web | A full response: transaction list, images, all details. The screen is large |
| Mobile | A small response: a summary and the transactions, no images. Maybe a compressed body. The screen is small and the network may be slow |
| Tablet | Like mobile: a compressed body, because a tablet is also a light client |

The services return the **same** response to every gateway. Each BFF changes the response for its own client: it removes fields, adds a summary, or compresses it.

> 💡 BFF is useful in large products with very different clients. For a small system with one client, one gateway is enough. Each extra gateway is one more app to build, deploy and watch.

---

## 6. 🗺️ Which Pattern When

| Pattern | The gateway... | Use it when |
|---|---|---|
| API Gateway | is the single entry point | You have more than a few services and external clients |
| Gateway Routing | sends each request to the right service by path, header or parameter | Always. This is the basic job of a gateway |
| Gateway Offloading | handles security, rate limiting, tracing, logging | Many services repeat the same cross-cutting code |
| Gateway Aggregation | calls several services and returns one response | A client screen needs data from several services, and round trips are costly |
| Backend for Frontend | exists once per client type | Web and mobile need very different responses |

Our `gatewayserver` follows the first three. It does not aggregate, and there is only one gateway (no BFF).

> 🎯 **Interview Tip:** "Routing and offloading are what almost every gateway does. Aggregation and BFF are choices. I use aggregation only for a pure join of data, and BFF only when clients really need different responses."

---

## 7. 🐳 Plan: the Gateway in Docker Compose

Until now we tested the gateway with all apps running on our machine. Now we run the full setup in Docker Compose. If it works there, it will also work in other environments, such as a cloud server or Kubernetes.

The gateway must start **last**. It needs accounts, loans and cards to be up, or its first calls fail. Compose controls the order with `depends_on` and `condition: service_healthy`.

```mermaid
flowchart LR
    CS["configserver<br/>8071"] --> ES["eurekaserver<br/>8070"]
    ES --> A["accounts<br/>8080"]
    ES --> L["loans<br/>8090"]
    ES --> C["cards<br/>9000"]
    A --> G["gatewayserver<br/>8072"]
    L --> G
    C --> G

    classDef cfg fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef gw fill:#D97706,stroke:#D97706,color:#fff
    class CS,ES cfg
    class A,L,C svc
    class G gw
```

An arrow means "must be healthy before". accounts, loans and cards also wait for configserver. The diagram leaves out those arrows to keep it small.

The steps:

| Step | File | Change |
|---|---|---|
| 1 | `accounts`, `loans`, `cards` → `application.yml` | Turn on the liveness and readiness probes |
| 2 | `build-scripts/build-images.sh` and `.cmd` | Add `gatewayserver` to the list |
| 3 | `docker-compose/compose.yml` | Healthchecks on accounts, loans, cards. A new `gatewayserver` service |
| 4 | — | Run with Compose and test through port 8072 |

> ⚠️ **Memory.** The course goes back to H2 at this point to save RAM. This repo does the same in part 05, so there are no database containers. The stack is 6 Spring apps: configserver, eurekaserver, accounts, loans, cards and gatewayserver. Each has a 700 MB limit, so up to about 4.2 GB in total. Give Docker enough memory, and stop other heavy apps before you start it.

---

## 8. 🩺 Turn On Health Probes in accounts, loans and cards

The Compose healthcheck asks each service for `GET /actuator/health/readiness`. That URL exists only when the health probes are on.

configserver and eurekaserver had them before this step. This is the `management` block of `eurekaserver/src/main/resources/application.yml`:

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

Before this step, accounts, loans and cards had `endpoint.health.show-details` and `endpoint.shutdown`, but no probes. So we copy the probe keys into them.

### The `management` block in each of the three `application.yml` files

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
      show-details: always
      probes:
        enabled: true
    shutdown:
      access: unrestricted
  info:
    env:
      enabled: true
```

The block is the same in `accounts`, `loans` and `cards`. The new keys are `health.readiness-state`, `health.liveness-state` and `endpoint.health.probes.enabled`. All the old keys stay.

> ⚠️ Without `probes.enabled: true`, `/actuator/health/readiness` returns **404**. The healthcheck never sees `UP`, the service stays "unhealthy", and the gateway never starts.

> 💡 Check it on your machine before you build images: start accounts and open `http://localhost:8080/actuator/health/readiness`. You should see `{"status":"UP"}`.

---

## 9. 🏗️ Build the gatewayserver Image

### Step 1 — Jib in the gateway `pom.xml`

The gateway builds with Jib (plugin 3.5.2), like the other five services. The image name follows the same pattern. This is from `gatewayserver/pom.xml`:

```xml
<to>
    <image>vikas9dev/${project.artifactId}:s9</image>
</to>
```

> ⚠️ **About the tag.** This step moves every service from `s8` to `s9`. The **same** tag is in all six `pom.xml` files and in `IMAGE_TAG=s9` in `.env`, `qa.env` and `prod.env`. If one place keeps `s8`, Compose runs an old image without the new changes, or cannot find the image at all.

### Step 2 — Add gatewayserver to the build scripts

`build-scripts/build-images.sh` has a fixed list of services. Before this step it ended at `cards`. Now `gatewayserver` is at the end:

```bash
DEFAULT_SERVICES=(configserver eurekaserver accounts loans cards gatewayserver)
```

`build-scripts/build-images.cmd` (Windows) has the same list:

```bat
set "SERVICES=configserver eurekaserver accounts loans cards gatewayserver"
```

### Step 3 — Build

Stop any service that runs on your machine first. Otherwise its port is busy when Compose starts the containers. Docker must be running. From the repo root:

```bash
./build-scripts/build-images.sh -p
```

| Flag | Meaning |
|---|---|
| `-p` | Build all services at the same time. Logs go to `build-scripts/.build-logs/<service>.log` |
| `--push` | Also push to Docker Hub. Leave it out until the Compose test passes |

Each service runs `mvn clean compile jib:dockerBuild`. After the build, `docker images vikas9dev/*` shows six images, `gatewayserver` among them.

> 💡 If the script fails at once with a Docker error, Docker Desktop (or the Docker daemon) is not running. Start it and run the script again.

---

## 10. 📝 Add Healthchecks and the gatewayserver Service

All changes are in `docker-compose/compose.yml`. `common-config.yml` needs no change.

### Step 1 — A healthcheck on accounts, loans and cards

The healthcheck is a copy of the one on `eurekaserver`. Only the port changes. This is the eurekaserver one:

```yaml
        healthcheck:
            # The Java 25 base image (eclipse-temurin) has no curl or wget, so bash sends the HTTP request itself.
            test: ["CMD", "bash", "-c", 'exec 3<>/dev/tcp/localhost/8070 && printf "GET /actuator/health/readiness HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && grep -q UP <&3']
            interval: 10s
            timeout: 5s
            retries: 10
            start_period: 10s
```

How the `test` line works:

| Part | What it does |
|---|---|
| `exec 3<>/dev/tcp/localhost/8070` | Bash opens a TCP connection to the port as file number 3 |
| `printf "GET /actuator/health/readiness ..." >&3` | Sends a plain HTTP request on that connection |
| `grep -q UP <&3` | Reads the response. Exit code 0 (healthy) only if it contains `UP` |

This is the `accounts` service in `compose.yml` (port 8080):

```yaml
    accounts:
        image: "vikas9dev/accounts:${IMAGE_TAG:-s9}"
        container_name: accounts-ms
        ports:
            - "8080:8080"
        healthcheck:
            # The Java 25 base image (eclipse-temurin) has no curl or wget, so bash sends the HTTP request itself.
            test: ["CMD", "bash", "-c", 'exec 3<>/dev/tcp/localhost/8080 && printf "GET /actuator/health/readiness HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && grep -q UP <&3']
            interval: 10s
            timeout: 5s
            retries: 10
            start_period: 10s
        depends_on:
            configserver:
                condition: service_healthy
            eurekaserver:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "accounts"
        extends:
            file: common-config.yml
            service: microservice-eureka-config
```

`loans` has the same healthcheck with `/dev/tcp/localhost/8090`, and `cards` with `/dev/tcp/localhost/9000`.

> ⚠️ Change the port in **each** copy. If loans checks port 8080, it checks a port where nothing listens inside the loans container. It stays unhealthy forever, and the gateway never starts.

### Step 2 — The new gatewayserver service

It comes after `cards` in `compose.yml`:

```yaml
    gatewayserver:
        image: "vikas9dev/gatewayserver:${IMAGE_TAG:-s9}"
        container_name: gatewayserver-ms
        ports:
            - "8072:8072"
        depends_on:
            accounts:
                condition: service_healthy
            loans:
                condition: service_healthy
            cards:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "gatewayserver"
        extends:
            file: common-config.yml
            service: microservice-eureka-config
```

| Line | Why |
|---|---|
| `${IMAGE_TAG:-s9}` | Same pattern as the other services. The tag comes from the `.env` file. `s9` is the default when `IMAGE_TAG` is not set |
| `8072:8072` | `gatewayserver.yml` in [peoplebank-config](https://github.com/vikas9dev/peoplebank-config) sets `server.port: 8072` |
| `depends_on` accounts, loans, cards | The gateway starts only after all three are **healthy** |
| No configserver / eurekaserver in `depends_on` | Not needed. accounts, loans and cards already wait for both. So when they are healthy, both servers are healthy too |
| `SPRING_APPLICATION_NAME: "gatewayserver"` | The Config Server uses this name to find `gatewayserver.yml` |
| `extends: microservice-eureka-config` | Gives the gateway the `peoplebank` network, the 700 MB limit, the profile, `SPRING_CONFIG_IMPORT` for the Config Server, and `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE: http://eurekaserver:8070/eureka/` |
| No `healthcheck` | No other service waits for the gateway, so Compose does not need its health |

### Step 3 — The image tag

The tag `s9` is set in three places. Keep them the same:

- the six `pom.xml` files (Jib `<to><image>`),
- `IMAGE_TAG=s9` in `.env`, `qa.env` and `prod.env`,
- the `:-s9` default in every `image:` line of `compose.yml`.

---

## 11. 🚀 Run and Test Through the Gateway

### Step 1 — Start the stack with the QA profile

```bash
cd docker-compose
docker compose --env-file qa.env up -d
```

`qa.env` sets `SPRING_PROFILE=qa`, so every service reads its `-qa` file from the Config Server.

### Step 2 — Watch the start order

```bash
docker compose --env-file qa.env ps
```

The containers start in this order:

1. configserver.
2. eurekaserver, when configserver is healthy.
3. accounts, loans and cards, when configserver and eurekaserver are healthy.
4. gatewayserver, when all three services are healthy.

The gateway starts last. This can take a minute or more.

> 💡 If the gateway answers **503** on the first call, wait a few seconds and try again. The services register in Eureka, and the gateway must fetch the new registry before it can find them.

### Step 3 — Create data through the gateway

Send every request to port **8072** with the `/peoplebank/<service>` prefix. Never call 8080, 8090 or 9000 directly.

```bash
curl -X POST http://localhost:8072/peoplebank/accounts/api/create \
    -H "Content-Type: application/json" \
    -d '{"name": "Hari Om", "email": "test1@gmail.com", "mobileNumber": "1234567890"}'

curl -X POST "http://localhost:8072/peoplebank/loans/api/create?mobileNumber=1234567890"

curl -X POST "http://localhost:8072/peoplebank/cards/api/create?mobileNumber=1234567890"
```

Each call returns **201 Created**.

### Step 4 — Fetch the combined details and follow the trace

```bash
curl -i "http://localhost:8072/peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=1234567890"
```

You get **200 OK** with the account, loans and cards in one body. The response headers include the correlation ID from the [previous note](04_Cross_Cutting_Concerns_Tracing.md).

Search for that ID in the logs:

```bash
docker compose --env-file qa.env logs | grep <correlation-id>
```

You should see it in this order:

| Order | Where | Log line |
|---|---|---|
| 1 | gatewayserver | The request filter creates the ID |
| 2 | accounts | `fetchCustomerDetails` starts |
| 3 | loans | The HTTP client call from accounts |
| 4 | cards | The HTTP client call from accounts |
| 5 | gatewayserver | The response filter logs the ID before it returns the response |

This shows the gateway works the same in Compose as on your machine.

### Step 5 — Stop and remove the containers

```bash
docker compose --env-file qa.env down
```

> ⚠️ Pass the **same** `--env-file` to `down`. `qa.env` sets `COMPOSE_PROJECT_NAME=qa`. Without it, Compose looks for the `default` project and finds nothing to stop.

> 💡 Each service keeps its data in an in-memory H2 database. The data is lost when a container restarts or when you run `down`. Create the test data again after each start.

When the test passes, push the images: `./build-scripts/build-images.sh -p --push` (needs `docker login`).

---

## 12. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| API Gateway | One entry point for all clients. Ours is `gatewayserver` on 8072 |
| Gateway Routing | Send each request to the right service by path, header or parameter. Ours uses `/peoplebank/<service>/**` |
| Gateway Offloading | Move cross-cutting work (security, rate limiting, tracing, SSL) to the gateway. Never business logic |
| Gateway Aggregation | The gateway calls several services and returns one response. Here accounts does the join instead (`fetchCustomerDetails` + HTTP service clients) |
| BFF | One gateway per client type (web, mobile). Each shapes the response for its client |
| Health probes | accounts, loans, cards need `readiness-state`, `liveness-state` and `probes.enabled`, or `/actuator/health/readiness` is 404 |
| Healthcheck | bash `/dev/tcp` request to `/actuator/health/readiness`, because the Java 25 image has no curl. Change the port per service |
| gatewayserver service | Port 8072, extends `microservice-eureka-config`, `depends_on` accounts/loans/cards `service_healthy`, no healthcheck of its own |
| Build | Add `gatewayserver` to both build scripts. Same tag in all `pom.xml` and `.env` files |
| Test | Only through `http://localhost:8072/peoplebank/...`. Follow one correlation ID across all logs |
| Course vs repo | Like the course, the repo goes back to H2 in part 05 to save RAM. No database containers, and data is lost on restart |

> 🎯 **Interview Tip:** "Our gateway does routing and offloading: it routes by path through Eureka and handles tracing in one place. In Docker Compose it starts last. It waits until accounts, loans and cards pass their readiness checks, so its first calls do not fail."
