# Building the Gateway Server

> [!NOTE]  
> 🛠️ **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [API Gateway and Spring Cloud Gateway](01_API_Gateway_and_Spring_Cloud_Gateway.md)  
> ➡️ Next: [Custom Routing and Filters](03_Custom_Routing_and_Filters.md)

> 📝 Revision questions for this chapter: [08_API_Gateway_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/08_API_Gateway_QnA.md)

> 📁 **Code in this repo:** [`gatewayserver/`](../../../gatewayserver/) — [`pom.xml`](../../../gatewayserver/pom.xml), [`application.yml`](../../../gatewayserver/src/main/resources/application.yml) and [`GatewayserverApplication.java`](../../../gatewayserver/src/main/java/com/knowprogram/gatewayserver/GatewayserverApplication.java). The config file is [`gatewayserver.yml`](https://github.com/vikas9dev/peoplebank-config/blob/main/gatewayserver.yml) in `peoplebank-config`. The repo holds the **final** state, after [note 03](03_Custom_Routing_and_Filters.md). This note shows the steps on the way there.

## Contents

1. [What We Build](#1--what-we-build)
2. [Create the Gateway Server Project](#2--create-the-gateway-server-project)
3. [Write the Local application.yml](#3--write-the-local-applicationyml)
4. [Add gatewayserver.yml to the Config Repo](#4--add-gatewayserveryml-to-the-config-repo)
5. [Turn On Discovery-Based Routing](#5--turn-on-discovery-based-routing)
6. [Start Everything in the Right Order](#6--start-everything-in-the-right-order)
7. [Read the Routes with Actuator](#7--read-the-routes-with-actuator)
8. [Default Routing Demo](#8--default-routing-demo)
9. [Accept Lower-Case Service Names](#9--accept-lower-case-service-names)
10. [Key Takeaways](#10--key-takeaways)

---

## 1. 🧭 What We Build

We add a new Spring Boot app: **`gatewayserver`**. It is the **edge server**. All outside clients send their requests to it, not to accounts, loans or cards.

The gateway needs three things:

| Need | How it gets it |
|---|---|
| Its own configuration (port, Eureka URL) | From the **Config Server** (8071), like every other service |
| The real address of each microservice | From **Eureka** (8070) |
| A rule that says which request goes where | In this note: **default routes** built from the Eureka registry |

```mermaid
flowchart LR
    CL["Client<br/>Postman"] -->|"/accounts/api/..."| GW["gatewayserver<br/>8072"]
    GW -->|"reads registry"| EU["eurekaserver<br/>8070"]
    GW -->|"lb://ACCOUNTS"| A["accounts<br/>8080"]
    GW -->|"lb://LOANS"| L["loans<br/>8090"]
    GW -->|"lb://CARDS"| C["cards<br/>9000"]

    classDef client fill:#D97706,stroke:#D97706,color:#fff
    classDef gw fill:#DC2626,stroke:#DC2626,color:#fff
    classDef reg fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class CL client
    class GW gw
    class EU reg
    class A,L,C svc
```

| App | Port |
|---|---|
| configserver | 8071 |
| eurekaserver | 8070 |
| **gatewayserver** | **8072** |
| accounts / loans / cards | 8080 / 8090 / 9000 |

---

## 2. 🏗️ Create the Gateway Server Project

### Step 1 — Generate the project

Use [Spring Initializr](https://start.spring.io/) with the same values as `eurekaserver`:

| Field | Value |
|---|---|
| Project / Language | Maven / Java |
| Group | `com.knowprogram` |
| Artifact | `gatewayserver` |
| Package | `com.knowprogram.gatewayserver` |
| Packaging | Jar |
| Configuration | YAML |
| Java | 25 |
| Spring Boot | 4.2.0 |

Click **Generate**. Unzip the project next to `accounts`, `loans` and the other apps. Then open the parent folder in your IDE:

1. If the IDE shows a **Load Maven project** pop-up, click it.
2. Open the **Maven** tool window. Check that `gatewayserver` is listed with the other projects.

### Step 2 — Pick the dependencies

| Initializr name | Maven artifact | Why |
|---|---|---|
| **Reactive Gateway** | `spring-cloud-starter-gateway-server-webflux` | The gateway itself, built on WebFlux (non-blocking) |
| **Eureka Discovery Client** | `spring-cloud-starter-netflix-eureka-client` | To read the address of every service from Eureka |
| **Config Client** | `spring-cloud-starter-config` | To load its properties from the Config Server at startup |
| **Spring Boot Actuator** | `spring-boot-starter-actuator` | To expose `/actuator/gateway/routes` and health |
| DevTools (optional) | `spring-boot-devtools` | Faster restarts while you develop. accounts, loans and cards also have it |

> ⚠️ Initializr shows two gateway options. Pick **Reactive Gateway**. The plain **Gateway** option is the servlet version (`spring-cloud-starter-gateway-server-webmvc`, Spring Web MVC). The course and the next notes use the reactive one.

> 💡 **Names changed in Spring Cloud 2025.0.** The old starter was `spring-cloud-starter-gateway`. The properties moved from `spring.cloud.gateway.*` to `spring.cloud.gateway.server.webflux.*`. The old keys still work, but the app logs a deprecation warning. This note uses only the new names.

### Step 3 — The `pom.xml`

This mirrors `eurekaserver/pom.xml`. Spring Cloud comes from the **2026.0.0** BOM. This is the real `gatewayserver/pom.xml` (the empty `url`, `licenses`, `developers` and `scm` tags from Initializr are left out):

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.0</version>
    <relativePath/>
</parent>
<groupId>com.knowprogram</groupId>
<artifactId>gatewayserver</artifactId>
<version>0.0.1-SNAPSHOT</version>
<name>gatewayserver</name>
<description>Gateway Server for PeopleBank Microservices</description>

<properties>
    <java.version>25</java.version>
    <spring-cloud.version>2026.0.0</spring-cloud.version>
</properties>

<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-actuator</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.cloud</groupId>
        <artifactId>spring-cloud-starter-config</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.cloud</groupId>
        <artifactId>spring-cloud-starter-gateway-server-webflux</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.cloud</groupId>
        <artifactId>spring-cloud-starter-netflix-eureka-client</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-devtools</artifactId>
        <scope>runtime</scope>
        <optional>true</optional>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-actuator-test</artifactId>
        <scope>test</scope>
    </dependency>
</dependencies>

<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-dependencies</artifactId>
            <version>${spring-cloud.version}</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>
```

### Step 4 — Add the Jib plugin

Every other service builds its image with Jib **3.5.2**. Add the same plugin next to `spring-boot-maven-plugin`. Do not remove the Spring Boot plugin.

```xml
<build>
    <plugins>
        <plugin>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-maven-plugin</artifactId>
        </plugin>
        <plugin>
            <groupId>com.google.cloud.tools</groupId>
            <artifactId>jib-maven-plugin</artifactId>
            <version>3.5.2</version>
            <configuration>
                <to>
                    <image>vikas9dev/${project.artifactId}:s9</image>
                </to>
            </configuration>
        </plugin>
    </plugins>
</build>
```

> ⚠️ The image tag moves from `s8` to **`s9`** in this part. Update it in **every** service's `pom.xml`, not only the gateway's: accounts, loans, cards, configserver, eurekaserver and gatewayserver all use `s9` now.

### Step 5 — The main class

Initializr creates it. Unlike Eureka (`@EnableEurekaServer`) and the Config Server (`@EnableConfigServer`), the gateway needs **no extra annotation**. The starter on the classpath is enough.

```java
package com.knowprogram.gatewayserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class GatewayserverApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayserverApplication.class, args);
    }

}
```

> 📁 The repo's final `GatewayserverApplication.java` also has a `RouteLocator` bean with the custom `/peoplebank/...` routes. [Note 03](03_Custom_Routing_and_Filters.md) adds it.

---

## 3. 📝 Write the Local application.yml

Start from a copy of `accounts/src/main/resources/application.yml`. Then delete what the gateway does not need:

| Property in accounts | Keep in gateway? | Why |
|---|---|---|
| `server.port` | ❌️ No | It moves to the Config Server (`gatewayserver.yml`) |
| `spring.application.name` | ✅ Yes | Change it to `gatewayserver` |
| `spring.profiles.active` | ❌️ No | The gateway works the same in every environment |
| `spring.datasource`, `spring.sql`, `spring.jpa` | ❌️ No | The gateway has no database |
| `spring.config.import` | ✅ Yes | Same Config Server URL as every app |
| `management.endpoints.web.exposure.include` | ✅ Yes | Expose all actuator endpoints |
| `shutdown` properties | ❌️ No | Not needed here |
| `eureka.*` | ❌️ No | It moves to the Config Server |
| `build`, `accounts.*` | ❌️ No | The gateway is not a business service |
| `info.app.*` | ✅ Yes | New values for the gateway |

The result:

```yaml
spring:
  application:
    name: "gatewayserver"
  config:
    import: "optional:configserver:http://localhost:8071/"

management:
  endpoints:
    web:
      exposure:
        include: "*"
  endpoint:
    gateway:
      access: unrestricted
  info:
    env:
      enabled: true

info:
  app:
    name: "gatewayserver"
    description: "PeopleBank Gateway Server Application"
    version: "1.0.0"

logging:
  level:
    com:
      knowprogram:
        gatewayserver: DEBUG
```

| Property | Meaning |
|---|---|
| `spring.application.name` | The Config Server looks for `gatewayserver.yml`. Eureka registers the app as `GATEWAYSERVER`. |
| `management.endpoint.gateway.access: unrestricted` | Turns on the **gateway** actuator endpoint, so you can read the routes. Note `endpoint` (singular), not `endpoints`. |
| `management.info.env.enabled: true` | Shows the `info.app.*` values at `/actuator/info` and on the Eureka dashboard link. |
| `logging.level...gatewayserver: DEBUG` | More detailed logs from your own gateway code. Useful while you set up routes. |

> 💡 `access: unrestricted` is the Spring Boot 3.4+ way to turn on an endpoint. Older guides write `management.endpoint.gateway.enabled: true`.

---

## 4. 🗂️ Add gatewayserver.yml to the Config Repo

The Config Server serves the gateway's port and Eureka settings. The file name must match `spring.application.name`, so it is `gatewayserver.yml`.

This file already exists in [`vikas9dev/peoplebank-config`](https://github.com/vikas9dev/peoplebank-config/blob/main/gatewayserver.yml):

```yaml
server:
  port: 8072

eureka:
  instance:
    preferIpAddress: true
  client:
    fetchRegistry: true
    registerWithEureka: true
    serviceUrl:
      defaultZone: http://localhost:8070/eureka/
```

| Property | Why the gateway needs it |
|---|---|
| `server.port: 8072` | The gateway's port. 8070 and 8071 are taken by Eureka and the Config Server. |
| `fetchRegistry: true` | The gateway **must** read the registry. Its whole job is to forward requests, so it must know where each service runs. |
| `registerWithEureka: true` | The gateway also registers itself. It shows up on the Eureka dashboard. |
| `defaultZone` | The Eureka server URL. Docker Compose overrides it later with `http://eurekaserver:8070/eureka/`. |

These are the same Eureka properties that accounts, loans and cards use.

> 💡 You can see what the gateway will get before you start it: `GET http://localhost:8071/gatewayserver/default`.

---

## 5. 🔀 Turn On Discovery-Based Routing

The gateway now knows every service through Eureka. But it does not yet use that list to route traffic. One property tells it to do so.

Add it under `spring` in the gateway's `application.yml`:

```yaml
spring:
  application:
    name: "gatewayserver"
  config:
    import: "optional:configserver:http://localhost:8071/"
  cloud:
    gateway:
      server:
        webflux:
          discovery:
            locator:
              enabled: true
```

With `enabled: true`, the gateway does this for every service in Eureka:

1. It reads the service ID, for example `ACCOUNTS`.
2. It creates a route that matches the path `/ACCOUNTS/**`.
3. It sends the matched request to `lb://ACCOUNTS`, after it removes the `/ACCOUNTS` prefix.

The old (pre-2025.0) key was `spring.cloud.gateway.discovery.locator.enabled`. It still works, with a deprecation warning.

> 📁 The repo's final `application.yml` has `enabled: false`. Note 03 sets it.

> ⚠️ This is a **temporary** setting to see the default behaviour. In [Custom Routing and Filters](03_Custom_Routing_and_Filters.md) we write our own routes and set it back to `false`. The course's config repo already has `false`. If you copy from there, change it to `true` for this demo.

> 💡 The `peoplebank-config` copy of `gatewayserver.yml` does not have the locator properties. They live in the gateway's own `application.yml` in this note.

---

## 6. 🚦 Start Everything in the Right Order

Start the apps from your IDE in this order:

| # | App | Why this order |
|---|---|---|
| 1 | **configserver** (8071) | Every other app loads its properties from it |
| 2 | **eurekaserver** (8070) | Services register here |
| 3 | **accounts**, **loans**, **cards** | They register with Eureka |
| 4 | **gatewayserver** (8072) — **last** | At startup it reads the registry to build its routes |

> 💡 The course goes back to H2 at this point to save RAM. This repo does the same in part 05. Each service uses an in-memory H2 database (`jdbc:h2:mem:testdb`), so there is no database to start first.

> ⚠️ Why last? If the gateway starts before the services, Eureka has nothing to tell it about them. The routes appear only after the services register and the gateway's registry cache refreshes. In the IDE you control the order by hand. In Docker Compose, `depends_on` will do it.

### Check the Eureka dashboard

Open `http://localhost:8070`. You should see four apps: `ACCOUNTS`, `LOANS`, `CARDS` and `GATEWAYSERVER`. Click the `GATEWAYSERVER` link. It opens `/actuator/info` and shows the `info.app` values from §3.

---

## 7. 🔍 Read the Routes with Actuator

Open `http://localhost:8072/actuator`. The list has a `gateway` link. Add `/routes` to it:

> 💡 A JSON viewer extension in the browser makes these responses easier to read. It is optional.

```
GET http://localhost:8072/actuator/gateway/routes
```

You get one route per service in Eureka. One entry looks like this (shortened; the exact text can differ by version):

```json
{
  "predicate": "Paths: [/LOANS/**], match trailing slash: true",
  "metadata": { "...": "Eureka metadata of loans" },
  "route_id": "ReactiveCompositeDiscoveryClient_LOANS",
  "filters": [
    "[[RewritePath /LOANS/?(?<remaining>.*) = '/${remaining}'], order = 1]"
  ],
  "uri": "lb://LOANS",
  "order": 0
}
```

| Field | Meaning |
|---|---|
| `predicate` | The condition. If the request path starts with `/LOANS/`, this route matches. |
| `uri` | Where to send it. `lb://` means **load balancer**. `LOANS` is the name in Eureka. |
| `filters` | `RewritePath` removes the `/LOANS` prefix before the request goes on. |
| `route_id` | Built from the discovery client name and the service ID. |
| `metadata` | The Eureka metadata of the service, such as its port. |

### How `lb://LOANS` works

A port alone is not enough. The gateway needs the real host and port of a running instance.

1. The gateway hands the request to **Spring Cloud LoadBalancer**.
2. LoadBalancer asks the Eureka registry for the instances of `LOANS`.
3. It picks one instance and the gateway forwards the request there.

### What `RewritePath` does

| Step | Path |
|---|---|
| Client sends to the gateway | `/LOANS/api/fetch?mobileNumber=...` |
| Route matches on prefix | `/LOANS/**` ✅ |
| `RewritePath` removes the prefix | `/api/fetch?mobileNumber=...` |
| loans receives | `/api/fetch?mobileNumber=...` |

The prefix only tells the gateway **which service** gets the request. The service never sees it.

> 💡 There is also a route for `GATEWAYSERVER` itself. The gateway is an app registered in Eureka too. A path that starts with `/GATEWAYSERVER/` goes back to the gateway on port 8072.

### If the routes are not what you expect

| What you see | Likely cause | Fix |
|---|---|---|
| No `gateway` link under `/actuator` | `management.endpoint.gateway.access` is missing, or you wrote `endpoints` (plural) | Add `management.endpoint.gateway.access: unrestricted` (§3) |
| `/actuator/gateway/routes` returns `[]` | `discovery.locator.enabled` is `false`. This happens if you copied the course's final config | Set it to `true` (§5) |
| A service is missing from the list | The gateway started before that service registered | Wait about 30 seconds for the gateway's registry cache to refresh, or restart the gateway |
| Only `GATEWAYSERVER` is listed | accounts, loans and cards are not running, or they use a different Eureka URL | Start them and check `http://localhost:8070` |

---

## 8. 📬 Default Routing Demo

Now send requests to the gateway (8072) instead of to the services.

> 💡 The repo's Postman collection (`Microservices.postman_collection.json`) has a **Gateway Server** folder with every request in this chapter. It uses the variable `{{gateway-server}}` = `http://localhost:8072`. The requests below are in its **Default Routes (upper case)** sub-folder.

### Step 1 — Create an account through the gateway

```
POST http://localhost:8072/ACCOUNTS/api/create
Content-Type: application/json
```

```json
{
  "name": "Test User",
  "email": "test.user@example.com",
  "mobileNumber": "1234567890"
}
```

The URL has three parts:

| Part | Value | Meaning |
|---|---|---|
| Host and port | `localhost:8072` | The gateway, not accounts |
| Service ID | `ACCOUNTS` | The name in Eureka, in **capital letters** |
| Path | `/api/create` | The real path in accounts |

The response is `201` with `Account created successfully`.

### Step 2 — Fetch the account

```
GET http://localhost:8072/ACCOUNTS/api/fetch?mobileNumber=1234567890
```

You get the customer and account you just created.

### Step 3 — Try loans and cards

```
GET http://localhost:8072/LOANS/api/fetch?mobileNumber=1234567890
GET http://localhost:8072/CARDS/api/fetch?mobileNumber=1234567890
```

Both return **404 Not Found**, because no loan or card exists for this number. That is fine. The 404 comes from loans and cards, so the routing itself works.

> ⚠️ Right now a client can still call `http://localhost:8080/api/fetch` directly. Later, when we add security, the services will accept traffic only through the gateway.

---

## 9. 🔡 Accept Lower-Case Service Names

### The problem

Send the same request with a lower-case prefix:

```
GET http://localhost:8072/accounts/api/fetch?mobileNumber=1234567890
```

It fails. No route matches, because the default routes use the Eureka ID in capitals (`/ACCOUNTS/**`).

Capital letters in a URL path look odd. We should not ask every client to write `ACCOUNTS`.

### The fix

Add `lower-case-service-id: true` next to `enabled`:

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          discovery:
            locator:
              enabled: true
              lower-case-service-id: true
```

The full key is `spring.cloud.gateway.server.webflux.discovery.locator.lower-case-service-id`. The camelCase form `lowerCaseServiceId` also works (Spring's relaxed binding). The repo's `application.yml` uses the camelCase form.

Rebuild the gateway. With DevTools on the classpath, a build in the IDE restarts the app by itself. Without DevTools, restart it by hand. Then test:

| Request | Result |
|---|---|
| `GET /accounts/api/fetch?mobileNumber=...` | ✅ Works |
| `POST /accounts/api/create` with a new mobile number | ✅ `201` |
| `GET /ACCOUNTS/api/fetch?mobileNumber=...` | ❌️ Fails — now only lower case matches |

> ⚠️ `lower-case-service-id` does not accept both cases. It **replaces** the upper-case routes with lower-case ones. Check `/actuator/gateway/routes` again: the predicates are now `/accounts/**`, `/loans/**` and `/cards/**`.

> ⚠️ If `create` returns an error, check the mobile number. accounts rejects a second customer with the same number. Use a new one.

From here on, all gateway URLs use lower case:

```
http://localhost:8072/accounts/api/...
http://localhost:8072/loans/api/...
http://localhost:8072/cards/api/...
```

> 🎯 **Interview Tip:** "With the discovery locator on, Spring Cloud Gateway builds one route per Eureka service. The path prefix is the service ID, `RewritePath` strips it, and `lb://` sends the request through Spring Cloud LoadBalancer. I add `lower-case-service-id` so clients can use lower-case paths."

---

## 10. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Repo code | `gatewayserver/` (pom, `application.yml`, main class) + `gatewayserver.yml` in `peoplebank-config`. The repo shows the final state, after note 03 |
| Project | `com.knowprogram:gatewayserver`, Java 25, Boot 4.2.0, Spring Cloud 2026.0.0, Jib 3.5.2, image tag `s9` |
| Dependencies | Reactive Gateway, Eureka Discovery Client, Config Client, Actuator |
| New names (2025.0) | Starter `spring-cloud-starter-gateway-server-webflux`. Properties under `spring.cloud.gateway.server.webflux.*`. Old `spring.cloud.gateway.*` keys log a deprecation warning |
| No annotation | The gateway needs no `@Enable...` annotation |
| Local `application.yml` | Name, config import, actuator, `info.app`, DEBUG logging. No port, no profile, no database |
| `gatewayserver.yml` | Port **8072** + Eureka client settings, served by the Config Server |
| Actuator | `management.endpoint.gateway.access: unrestricted` → `GET /actuator/gateway/routes` |
| Discovery locator | `discovery.locator.enabled: true` → one route per Eureka service. Temporary; custom routes replace it next |
| Default route | Predicate `/ACCOUNTS/**`, filter `RewritePath` strips the prefix, URI `lb://ACCOUNTS` |
| `lb://` | Spring Cloud LoadBalancer picks one instance from Eureka |
| Start order | configserver → eurekaserver → services → **gateway last** |
| Lower case | `lower-case-service-id: true` → `/accounts/**`. Upper case then stops working |
| Repo vs course | Like the course, the repo goes back to H2 in part 05 to save RAM. All services move to image tag `s9` |

> 🎯 **Interview Tip:** "My gateway is a Spring Cloud Gateway app on WebFlux. It loads its config from the Config Server and reads the service list from Eureka. Clients call one URL, like `/accounts/api/fetch`. The gateway strips the prefix and load-balances the call to a live accounts instance."
