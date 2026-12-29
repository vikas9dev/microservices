# Eureka Server and Clients

> [!NOTE]  
> 🛠️ **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Service Discovery Concepts](01_Service_Discovery_Concepts.md)  
> ➡️ Next: [HTTP Service Clients and Self-Preservation](03_HTTP_Service_Clients_and_Self_Preservation.md)

## Contents

1. [What We Build](#1--what-we-build)
2. [Create the Eureka Server Project](#2--create-the-eureka-server-project)
3. [Configure the Eureka Server](#3--configure-the-eureka-server)
4. [Start the Eureka Server](#4--start-the-eureka-server)
5. [Register accounts with Eureka](#5--register-accounts-with-eureka)
6. [Register loans and cards](#6--register-loans-and-cards)
7. [Read the Registry over REST](#7--read-the-registry-over-rest)
8. [Deregistration on Graceful Shutdown](#8--deregistration-on-graceful-shutdown)
9. [Heartbeats Demo](#9--heartbeats-demo)
10. [Key Takeaways](#10--key-takeaways)

---

## 1. 🧭 What We Build

The previous note explained service discovery in theory. This note builds it with **Eureka** from **Spring Cloud Netflix**.

| Piece | Role | Port |
|---|---|---|
| `eurekaserver` | The **service discovery agent**. It keeps the service registry. | 8070 |
| `configserver` | Serves the Eureka server's properties from `peoplebank-config`. | 8071 |
| accounts, loans, cards | **Eureka clients.** They register at startup and send heartbeats. | 8080, 8090, 9000 |

```mermaid
flowchart LR
    GIT["peoplebank-config<br/>eurekaserver.yml"] --> CS["configserver<br/>8071"]
    CS --> ES["eurekaserver<br/>8070"]
    A["accounts<br/>8080"] -->|"register +<br/>heartbeat"| ES
    L["loans<br/>8090"] -->|"register +<br/>heartbeat"| ES
    C["cards<br/>9000"] -->|"register +<br/>heartbeat"| ES

    classDef repo fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef server fill:#0891B2,stroke:#0891B2,color:#fff
    classDef eureka fill:#DC2626,stroke:#DC2626,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class GIT repo
    class CS server
    class ES eureka
    class A,L,C svc
```

### Start order

Each step depends on the one before it:

1. **configserver** — the Eureka server reads its properties from it.
2. **eurekaserver** — the services register with it.
3. **accounts, loans, cards** — in any order.

> 💡 Part 04 used MySQL ([MySQL notes](../../04_mysql_database/07_mysql_database/01_MySQL_Containers_and_Code_Changes.md)). From part 05 the repo goes back to **H2**, like the course, to keep RAM low as more containers are added. So there are no database containers to start. Each service has its own in-memory database (`jdbc:h2:mem:testdb`, user `sa`, empty password). The data is lost on every restart.

> 💡 The course also removes Spring Cloud Bus, Config Monitor and RabbitMQ at the start of this lecture. This repo already did that in part 04. Nothing to do here.

---

## 2. 🏗️ Create the Eureka Server Project

### Step 1 — Generate the project

Use [Spring Initializr](https://start.spring.io/) with these values:

| Field | Value |
|---|---|
| Build tool / language | Maven / Java |
| Group | `com.knowprogram` |
| Artifact | `eurekaserver` |
| Description | `Service Discovery Agent for PeopleBank Microservices` |
| Java | 25 |
| Spring Boot | 4.2.0 |
| Packaging / config | JAR / YAML |
| Dependencies | **Eureka Server**, **Config Client**, **Actuator** |

Why each dependency:

| Initializr name | Maven artifact | Why |
|---|---|---|
| **Eureka Server** | `spring-cloud-starter-netflix-eureka-server` | Turns the app into the discovery agent. |
| **Config Client** | `spring-cloud-starter-config` | The Eureka server loads its properties from the Config Server at startup. |
| **Actuator** | `spring-boot-starter-actuator` | Health endpoints. Docker Compose uses them later as a healthcheck. |

> ⚠️ Do not mix up the two Eureka dependencies. **Eureka Server** goes only into `eurekaserver`. **Eureka Discovery Client** (`spring-cloud-starter-netflix-eureka-client`) goes into accounts, loans and cards.

The repo's `eurekaserver/pom.xml` uses Spring Cloud **2026.0.0** through the `spring-cloud-dependencies` BOM. The Jib plugin (3.5.2) builds the image `vikas9dev/eurekaserver:s8`:

```xml
<plugin>
    <groupId>com.google.cloud.tools</groupId>
    <artifactId>jib-maven-plugin</artifactId>
    <version>3.5.2</version>
    <configuration>
        <to>
            <image>vikas9dev/${project.artifactId}:s8</image>
        </to>
    </configuration>
</plugin>
```

`build-scripts/build-images.sh` now builds five images: configserver, **eurekaserver**, accounts, loans and cards.

### Step 2 — Add the project to the IDE

Unzip the project into the repo root, next to `configserver/`. If IntelliJ IDEA does not detect it, open the **Maven** tab, click **Add Maven Projects** and select `eurekaserver/pom.xml`.

### Step 3 — Enable the Eureka server

Add `@EnableEurekaServer` to the main class. Without it, the app is a plain Spring Boot app.

```java
package com.knowprogram.eurekaserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

@SpringBootApplication
@EnableEurekaServer
public class EurekaserverApplication {

    public static void main(String[] args) {
        SpringApplication.run(EurekaserverApplication.class, args);
    }

}
```

---

## 3. ⚙️ Configure the Eureka Server

The configuration is split in two places:

| File | Holds |
|---|---|
| `eurekaserver/src/main/resources/application.yml` | Only what the server needs **before** it can reach the Config Server: its name, the Config Server URL, actuator settings. |
| `eurekaserver.yml` in `peoplebank-config` | Everything else: port and Eureka settings. |

### Step 1 — Local `application.yml`

Rename `application.properties` to `application.yml`, to match the other projects. The repo's file:

```yaml
spring:
  application:
    name: "eurekaserver"
  config:
    import: "optional:configserver:http://localhost:8071"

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

| Property | Why |
|---|---|
| `spring.application.name` | The Config Server looks for `eurekaserver.yml`. The two names must match exactly. |
| `spring.config.import` | Same line as in accounts, loans and cards. `localhost` works in the IDE. Docker Compose overrides it later. |
| `management.*` | Exposes `/actuator/health/readiness` and `/actuator/health/liveness`. Docker Compose uses them to start the services only after Eureka is ready. The Config Server has the same block. |

> 💡 The course also adds a `logging.pattern` property here. The repo's `eurekaserver` does not have it. It is only for log format.

### Step 2 — `eurekaserver.yml` in the config repo

Add `eurekaserver.yml` to [`peoplebank-config`](https://github.com/vikas9dev/peoplebank-config):

```yaml
server:
  port: 8070

eureka:
  instance:
    hostname: localhost
  client:
    fetchRegistry: false
    registerWithEureka: false
    serviceUrl:
      defaultZone: http://${eureka.instance.hostname}:${server.port}/eureka/
```

| Property | Value | Meaning |
|---|---|---|
| `server.port` | `8070` | The Eureka port. The Docker and Kubernetes setup later expects 8070, so keep it. |
| `eureka.instance.hostname` | `localhost` | The host name of the server on your machine. |
| `eureka.client.fetchRegistry` | `false` | Default is `true`. The server never calls the services, so it does not need a copy of the registry. |
| `eureka.client.registerWithEureka` | `false` | Default is `true`. The server must not register **itself** in its own registry. |
| `eureka.client.serviceUrl.defaultZone` | `http://localhost:8070/eureka/` | The URL where the server offers its API. Clients use this URL to register and to look up services. |

These two `false` values make the server run in **standalone** mode: one server, no peers.

> 💡 There is **one** file, with no `-qa` or `-prod` version. The Eureka server works the same in every environment. It has no database password and no business values that change per profile.

> ⚠️ `defaultZone` is built from two other properties: `${eureka.instance.hostname}` and `${server.port}`. The result is `http://localhost:8070/eureka/`. The path `/eureka/` is part of the URL.

---

## 4. ▶️ Start the Eureka Server

### Step 1 — Start the Config Server

Start `configserver` first. Then check that it serves the Eureka properties:

```
GET http://localhost:8071/eurekaserver/default
```

The response lists `server.port`, `eureka.instance.hostname` and the `eureka.client.*` values from `eurekaserver.yml`.

### Step 2 — Start the Eureka server

Run `EurekaserverApplication`. The log shows two things, in this order:

1. It connects to the Config Server on port 8071 and loads the `default` profile.
2. It starts on port **8070**.

### Step 3 — Open the dashboard

Open `http://localhost:8070` in a browser. You see the **Eureka dashboard**. Spring Cloud Netflix provides this page. You write no code for it.

Under **Instances currently registered with Eureka**, the list is empty. No service is connected yet.

> ⚠️ Start order matters. With `optional:`, the Eureka server **still starts** when the Config Server is down. But then it has no `server.port` and starts on the default port **8080**. That port belongs to accounts.

---

## 5. 🔌 Register accounts with Eureka

Now accounts will register with the Eureka server at startup. After that it sends a **heartbeat every 30 seconds** (the default).

### Step 1 — Add the Eureka client dependency

In `accounts/pom.xml`:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-netflix-eureka-client</artifactId>
</dependency>
```

In Spring Initializr this is **Eureka Discovery Client**. The Spring Cloud BOM from the config chapter already sets its version.

### Step 2 — Add the Eureka properties

In `accounts/src/main/resources/application.yml`:

```yaml
eureka:
  instance:
    preferIpAddress: true
  client:
    fetchRegistry: true
    registerWithEureka: true
    serviceUrl:
      defaultZone: http://localhost:8070/eureka/
```

Compare it with the server's settings:

| Property | Eureka server | Client (accounts) | Why the client value |
|---|---|---|---|
| `fetchRegistry` | `false` | `true` | accounts needs the registry to find loans and cards. |
| `registerWithEureka` | `false` | `true` | accounts must appear in the registry. |
| `defaultZone` | built from placeholders | `http://localhost:8070/eureka/` | Must be the **same URL** the server offers. |
| `instance.hostname` | `localhost` | — | Only the server needs it. |
| `instance.preferIpAddress` | — | `true` | See below. |

`true` is already the default for `fetchRegistry` and `registerWithEureka`. The repo writes them anyway, to make the intent clear.

**Why `preferIpAddress: true`?**

- By default, a client registers with its **host name**.
- A host name works only when DNS maps it to an address. Your local machine has no such DNS setup.
- With `preferIpAddress: true`, the client registers with its **IP address**.
- When another service asks Eureka for accounts, it gets an IP address it can connect to.

> 💡 Spring accepts both forms of property names: `preferIpAddress` (camel case) and `prefer-ip-address` (kebab case). The repo uses camel case.

### Step 3 — Add `info` details

```yaml
info:
  app:
    name: accounts
    description: PeopleBank Accounts Application
    version: 1.0.0
```

The Eureka dashboard shows these values when you click an instance. With many services, they help you tell the instances apart.

Actuator serves them at `/actuator/info`. But the `env` info source is **off** by default. Turn it on:

```yaml
management:
  info:
    env:
      enabled: true
```

Now actuator reads every `info.*` property and returns it at `/actuator/info`.

### Step 4 — Enable the shutdown endpoint

To show deregistration later (§8), we need a way to stop the service **gracefully**. Actuator has a `shutdown` endpoint for this. It is sensitive, so it is **disabled** by default.

The repo's full `management` block:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: "*"
  endpoint:
    health:
      show-details: always
    shutdown:
      access: unrestricted
  info:
    env:
      enabled: true
```

| Property | Meaning |
|---|---|
| `management.endpoint.shutdown.access: unrestricted` | Turns on `/actuator/shutdown`. Note: `endpoint` (singular). |
| `management.endpoints.web.exposure.include: "*"` | Exposes all endpoints over HTTP, so `shutdown` is reachable too. Nothing extra is needed. |

> 💡 **`access` is the Spring Boot 3.4+ key.** Older guides write `management.endpoint.shutdown.enabled: true`. That key is deprecated in Spring Boot 3.5. It still works. The repo and the course both use `access: unrestricted`.

> ⚠️ Some guides also add `endpoints.shutdown.enabled: true` at the **root level** (outside `management`). That is a **Spring Boot 1.x** key. Spring Boot 2.0 moved all actuator settings under `management.*`, so Spring Boot 2 and 3 ignore it. The repo does not use it.

> ⚠️ Never expose `/actuator/shutdown` publicly in production. Anyone who can call it can stop your service. See [How production stops a service](#how-production-stops-a-service).

### Step 5 — Run and check

Start configserver first, then eurekaserver, then accounts. Keep this order. The Eureka server gets its port (8070) from the Config Server. Its config import is `optional:`, so if configserver is not up, eurekaserver still starts, but on port 8080, and clashes with accounts. See [Start order](#start-order).

In the accounts log you see:

- The service starts on port **8080**.
- It registers with Eureka. The log shows **`registration status: 204`**: Eureka accepted the registration.
- The **renewal interval is 30 seconds**. That is the default heartbeat interval.

Refresh `http://localhost:8070`. Under **Instances currently registered with Eureka**:

| Column | Value |
|---|---|
| Application | `ACCOUNTS` — from `spring.application.name`, in upper case |
| Availability Zones | `(1)` — one instance |
| Status | `UP` |

Click the instance link. It opens `http://<your-ip>:8080/actuator/info` and shows the `info.app` values: name, description and version.

> 💡 The link may show a host name (such as your machine name) instead of the IP. Tools like Docker add host-file entries for your local IP. If the link works and shows the info, everything is fine.

> 💡 The dashboard may show a red warning: **EMERGENCY! EUREKA MAY BE INCORRECTLY CLAIMING INSTANCES ARE UP WHEN THEY'RE NOT.** It is not an error. It is **self-preservation mode**, covered in [HTTP Service Clients and Self-Preservation](03_HTTP_Service_Clients_and_Self_Preservation.md). Ignore it for now.

Every 30 seconds after that, accounts sends a heartbeat. Eureka answers each one with status **200**.

---

## 6. 💳 Register loans and cards

Repeat §5 Steps 1–4 in `loans/` and `cards/`. Everything is the same, except the `info` block:

| Service | `info.app.name` | `info.app.description` | `info.app.version` |
|---|---|---|---|
| accounts | `accounts` | `PeopleBank Accounts Application` | `1.0.0` |
| loans | `loans` | `PeopleBank Loans Application` | `1.0.0` |
| cards | `cards` | `PeopleBank Cards Application` | `1.0.0` |

The `eureka` block is identical in all three. All of them use `defaultZone: http://localhost:8070/eureka/`.

> 💡 `version: 1.0.0` is a demo value. In a real project, put the version you actually deploy.

Build, then start loans and cards. Refresh the dashboard. You now see three applications: **ACCOUNTS**, **CARDS** and **LOANS**, each with one instance.

Look at what you did **not** do: nobody typed an IP address into a registry. Each service registered itself at startup. With 100 services, the steps would be the same.

| Step | Done by |
|---|---|
| A central server that keeps the registry | `eurekaserver` (§2–§4) |
| Each service registers at startup | accounts, loans, cards (§5–§6) |
| Services find and call each other, with load balancing | Next note |

---

## 7. 🔍 Read the Registry over REST

The dashboard is for people. Programs read the same registry through the Eureka REST API.

### All applications

```
GET http://localhost:8070/eureka/apps
```

The response lists every application and every instance of it. For each instance you see, among others:

| Field | Example |
|---|---|
| `instanceId` | `<host>:loans:8090` |
| `hostName`, `ipAddr` | the IP, because of `preferIpAddress: true` |
| `app` | `LOANS` |
| `status` | `UP` |
| `port` | `8090` |
| `leaseInfo.renewalIntervalInSecs` | `30` |
| `registrationTimestamp`, `lastRenewalTimestamp`, `serviceUpTimestamp` | times in milliseconds |
| `homePageUrl`, `statusPageUrl` | links to the instance |

With more instances of loans, all of them appear under `LOANS`.

### XML or JSON

The default response is **XML**. For JSON, add a header:

```bash
curl -H "Accept: application/json" http://localhost:8070/eureka/apps
```

In Postman, add the header `Accept: application/json` to the request.

### One application only

Add the application name to the path:

```bash
curl -H "Accept: application/json" http://localhost:8070/eureka/apps/accounts
curl -H "Accept: application/json" http://localhost:8070/eureka/apps/cards
```

> 💡 The repo's Postman collection (`Microservices.postman_collection.json`) has a **Eureka Server** folder with these requests, already set up with the `Accept: application/json` header. Each service folder also has a **Shutdown** request (`POST /actuator/shutdown`) for section 8.

---

## 8. 🛑 Deregistration on Graceful Shutdown

A service registers at startup. On a **graceful** shutdown, it also **deregisters** itself.

### Do not use the IDE Stop button

The Stop button in IntelliJ IDEA kills the process at once. The service gets no chance to run its shutdown tasks. In dev, QA and prod, teams stop services with scripts or the actuator `shutdown` endpoint instead.

A graceful shutdown waits a short grace period. In that time the service finishes pending work. One of those tasks is to deregister from Eureka.

### Step 1 — Call the shutdown endpoint

The endpoint accepts **POST** only. A browser sends GET, so it gets an error.

```bash
curl -X POST http://localhost:8080/actuator/shutdown
```

Response:

```json
{"message":"Shutting down, bye..."}
```

### Step 2 — Check Eureka

Refresh `http://localhost:8070`. Only **CARDS** and **LOANS** remain. `GET /eureka/apps` also no longer lists accounts.

The accounts log shows the steps:

1. `Unregistering ...` — accounts calls the Eureka server.
2. Eureka answers with status **200**.
3. `Completed shut down of DiscoveryClient`.

### Step 3 — Stop loans and cards

```bash
curl -X POST http://localhost:9000/actuator/shutdown
curl -X POST http://localhost:8090/actuator/shutdown
```

Refresh the dashboard: **no instances** are registered. `/eureka/apps` returns no applications.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant A as accounts (8080)
    participant E as eurekaserver (8070)
    rect rgba(5,150,105,0.25)
        A->>E: register at startup
        E-->>A: 204
    end
    rect rgba(37,99,235,0.25)
        loop every 30 seconds
            A->>E: heartbeat (PUT)
            E-->>A: 200
        end
    end
    rect rgba(217,119,6,0.25)
        Note over A: POST /actuator/shutdown
        A->>E: deregister
        E-->>A: 200
    end
```

> ⚠️ A process that is killed (IDE Stop, `kill -9`, a crash) does **not** deregister. Eureka removes it only after its heartbeats stop for long enough. Until then, other services may still get its address.

### How production stops a service

The shutdown endpoint is for this demo. In production, the platform stops the service. It sends the **SIGTERM** signal to the process. No HTTP call is needed.

| Where the service runs | What sends SIGTERM | When it force-kills (SIGKILL) |
|---|---|---|
| Docker | `docker stop`, `docker compose down` | After 10 s (default) |
| Kubernetes | Pod delete, rolling update, scale down | After `terminationGracePeriodSeconds` (default 30 s) |
| VM with systemd | `systemctl stop` | After `TimeoutStopSec` |
| Local terminal | Ctrl+C (sends SIGINT, handled the same way) | — |

On SIGTERM, Spring Boot does a graceful shutdown:

1. It stops taking new requests.
2. It lets running requests finish. Graceful shutdown is the default since Spring Boot 3.4. The wait limit is `spring.lifecycle.timeout-per-shutdown-phase` (default 30 s).
3. It closes the application context, so beans such as the database pool shut down.
4. The Eureka client **deregisters** the instance, exactly as in Step 2.

```mermaid
flowchart LR
    P["Platform<br/>docker stop / k8s"]:::platform -->|SIGTERM| S["Spring Boot<br/>graceful shutdown"]:::app
    S -->|finish requests| S
    S -->|deregister| E["eurekaserver"]:::eureka
    P -.->|SIGKILL if too slow| S
    classDef platform fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef app fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef eureka fill:#059669,stroke:#059669,color:#fff
```

If you still need the shutdown endpoint in production, never put it on the public port:

| Protection | How |
|---|---|
| Separate management port | `management.server.port: 9091`. Only the internal network can reach it, not the gateway or the internet. |
| Spring Security | Allow the shutdown endpoint only for an admin role. |
| Expose only what you need | `management.endpoints.web.exposure.include: health,info` instead of `"*"`. |

> 💡 Keep the shutdown time under the platform's force-kill time. If Spring Boot needs 30 s but Docker kills after 10 s, the service is killed before it deregisters.

---

## 9. 💓 Heartbeats Demo

This demo proves that the clients really send heartbeats.

1. Start accounts, loans and cards. Check that all three show on the dashboard.
2. Stop the **Eureka server**.
3. Clear the console logs of the three services.
4. Wait about **30 seconds**.

Each service now logs errors. It tries to send a heartbeat, but nobody answers. Search the log for `heartbeat`:

```
Request execution failed with message: I/O error on PUT request for
"http://localhost:8070/eureka/apps/ACCOUNTS/<host>:accounts:8080": ... Connection refused

DiscoveryClient_ACCOUNTS/<host>:accounts:8080 - was unable to send heartbeat!

com.netflix.discovery.shared.transport.TransportException: Cannot execute request on any known server
```

What the log shows:

- A heartbeat is an HTTP **PUT** to `/eureka/apps/<APP>/<instanceId>`.
- The service keeps running. It logs the error and tries again at the next interval.
- loans and cards log the same errors.

### The full lifecycle

| When | What the client does | Eureka response |
|---|---|---|
| Startup | Registers | 204 |
| While running | Heartbeat every 30 seconds | 200 |
| Graceful shutdown | Deregisters | 200 |

All three happen **automatically**. You only added a dependency and a few properties.

---

## 10. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Eureka server | `spring-cloud-starter-netflix-eureka-server` + `@EnableEurekaServer`. Port **8070** |
| Server config | Local `application.yml` has the name, `config.import` and actuator. `eurekaserver.yml` in `peoplebank-config` has the rest |
| Standalone mode | Server sets `fetchRegistry: false` and `registerWithEureka: false` |
| Start order | configserver → eurekaserver → accounts, loans, cards (H2 in memory, no DB containers) |
| Eureka client | `spring-cloud-starter-netflix-eureka-client` + `defaultZone: http://localhost:8070/eureka/` |
| `preferIpAddress` | Register with the IP, because there is no local DNS for host names |
| `info.app.*` | Shown on the dashboard. Needs `management.info.env.enabled: true` |
| Shutdown endpoint | `management.endpoint.shutdown.access: unrestricted` (old key `enabled: true` is deprecated in Boot 3.5). POST only |
| Dashboard | `http://localhost:8070`. App names come from `spring.application.name`, in upper case |
| REST API | `/eureka/apps` and `/eureka/apps/<name>`. XML by default, JSON with `Accept: application/json` |
| Lifecycle | Register at startup (204), heartbeat every 30 s (200), deregister on graceful shutdown (200) |
| Killed process | No deregistration. Eureka removes it only after the heartbeats stop |

> 🎯 **Interview Tip:** "Each service registers itself with Eureka at startup and sends a heartbeat every 30 seconds. On a graceful shutdown it deregisters. If it crashes, Eureka drops it only after the heartbeats stop. So no one maintains IP addresses by hand."
