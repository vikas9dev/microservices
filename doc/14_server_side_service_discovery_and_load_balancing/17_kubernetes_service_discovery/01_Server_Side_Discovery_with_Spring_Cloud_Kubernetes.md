# Server-Side Discovery with Spring Cloud Kubernetes

> [!NOTE]
> 📖 **CONCEPT + CODE WALK** — client-side vs server-side discovery, the Spring Cloud Kubernetes discovery server, and the code changes that replace Eureka.  
> ⬅️ Previous: [Install, Upgrade, History and Rollback](../../13_helm/16_helm/04_Install_Upgrade_History_and_Rollback.md)  
> ➡️ Next: [Helm Changes and Demo](02_Helm_Changes_and_Demo.md)

> 💡 **Everything in this note is in the repo.** The Java and YAML (YAML Ain't Markup Language) changes are in `accounts/`, `loans/`, `cards/` and `gatewayserver/`. The Helm side (the new `discoveryserver` chart) is in the next note.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Recap — Client-Side Discovery with Eureka](#2--recap--client-side-discovery-with-eureka)
3. [Server-Side Discovery — the Idea](#3--server-side-discovery--the-idea)
4. [Eureka vs the Discovery Server](#4--eureka-vs-the-discovery-server)
5. [Spring Cloud Kubernetes](#5--spring-cloud-kubernetes)
6. [The Discovery Server and Its Permissions](#6--the-discovery-server-and-its-permissions)
7. [The Discovery Server HTTP API](#7--the-discovery-server-http-api)
8. [Code Change 1 — pom.xml](#8--code-change-1--pomxml)
9. [Code Change 2 — @EnableDiscoveryClient](#9--code-change-2--enablediscoveryclient)
10. [Code Change 3 — application.yml](#10--code-change-3--applicationyml)
11. [Code Change 4 — Gateway Routes](#11--code-change-4--gateway-routes)
12. [accounts Still Uses lb — Client-Side](#12--accounts-still-uses-lb--client-side)
13. [Local Runs and Tests](#13--local-runs-and-tests)
14. [Build the Images](#14--build-the-images)
15. [Course vs Repo](#15--course-vs-repo)
16. [Key Takeaways](#16--key-takeaways)

---

## 1. 🧭 Where We Are

Since part 05, the services find each other through **Eureka**. Since part 13, Helm runs the whole stack on Kubernetes (K8s).

Kubernetes already knows where every pod runs. So why keep a second registry? This part removes Eureka. Kubernetes becomes the source of service locations.

| Part | Discovery | Who balances the load |
|---|---|---|
| 05–13 | Eureka server + Eureka client in each service | The caller (Spring Cloud LoadBalancer) |
| 14 (this part) | Spring Cloud Kubernetes discovery server + discovery client | The gateway path: the Kubernetes Service. The accounts → loans/cards path: still the caller (section 12) |

This note covers lectures 01–03: the idea, the discovery server, and the code changes. The next note covers the Helm charts and the demo.

---

## 2. 🔁 Recap — Client-Side Discovery with Eureka

Part 05 explained this in detail: [Service Discovery Concepts](../../05_service_communication/08_service_discovery_and_registration/01_Service_Discovery_Concepts.md) and [HTTP Service Clients and Self-Preservation](../../05_service_communication/08_service_discovery_and_registration/03_HTTP_Service_Clients_and_Self_Preservation.md). Here is the short version.

Each service **registers** with Eureka at startup. It sends **heartbeats** to prove it is alive. It **unregisters** when it shuts down.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant L as loans pods (2)
    participant E as Eureka server
    participant A as accounts
    rect rgba(5,150,105,0.25)
        L->>E: 1. Register (host, port, instance info)
    end
    rect rgba(37,99,235,0.25)
        A->>E: 2. Where is loans?
        E-->>A: 3. Two IP addresses
        A->>A: Spring Cloud LoadBalancer picks one
        A->>L: 4. Request to the chosen pod
    end
```

The **client** (accounts) picks the instance. So this is **client-side** discovery and load balancing.

| | Client-side (Eureka) |
|---|---|
| ✅ Advantage | The client has full control over load balancing. Spring Cloud LoadBalancer offers several strategies |
| ❌️ Disadvantage | You build and run the Eureka server yourself (a Spring Boot app). Every service needs Eureka configuration |

---

## 3. 🖥️ Server-Side Discovery — the Idea

The server-side approach in this course **needs a Kubernetes cluster**. Without Kubernetes, you cannot use it.

Two things change:

1. **Nobody registers.** A discovery server inside the cluster asks the **Kubernetes API** for the Services and Endpoints of all microservices.
2. **The caller does not pick a pod.** It sends the request to the **Kubernetes Service name** (a DNS, Domain Name System, name such as `loans`). The Service forwards it to one of the pods.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant DS as Discovery server
    participant API as Kubernetes API
    participant G as gatewayserver
    participant S as Service "loans"
    participant P as loans pod (one of N)
    rect rgba(217,119,6,0.25)
        DS->>API: 1. Read Services and Endpoints
        API-->>DS: Current pods, Services, Endpoints
    end
    rect rgba(37,99,235,0.25)
        G->>S: 2. http://loans:8090/...
        S->>P: 3. Kubernetes picks a ready pod
        P-->>G: Response
    end
```

The load balancing now happens **inside the cluster**, not in the caller. That is why it is called **server-side** load balancing.

| | Server-side (Kubernetes) |
|---|---|
| ✅ Advantage | No Eureka server to build and run. The caller only needs a Service name and port |
| ✅ Advantage | The cluster decides how to spread the load |
| ❌️ Disadvantage | Works only on Kubernetes. The caller has no control over the load-balancing strategy |

> 💡 **Neither approach is better.** Pick one based on your needs. The course shows both: Eureka in parts 05–13, Kubernetes from part 14.

---

## 4. ⚖️ Eureka vs the Discovery Server

A fair question: "We removed one server (Eureka) and added another (the discovery server). What did we gain?"

The difference is **where the data comes from**.

| | Eureka | Discovery server |
|---|---|---|
| Who feeds it | The apps. Each app registers itself | Nobody. It reads the Kubernetes API |
| Registrations | Accepted | **Not accepted at all** |
| App crashes without unregistering | Eureka keeps the old entry until the lease runs out | Kubernetes already knows. It starts, restarts and probes the pods |
| Source of truth | The applications | The **platform** (Kubernetes) |
| Code to write | A Spring Boot app with `@EnableEurekaServer` | None. A ready-made Docker image |

> 🎯 **Core idea:** with server-side discovery, the source of truth moves from the applications to the platform. The information is always first-hand.

---

## 5. 🍃 Spring Cloud Kubernetes

Do our Spring Boot apps need a lot of new code to understand Kubernetes? **No.** The **Spring Cloud Kubernetes** project does the work.

The lecture lists what it gives a Spring Boot app:

| Feature | What it does |
|---|---|
| Kubernetes awareness | When the app sees it runs inside Kubernetes, it turns on a `kubernetes` profile |
| **Discovery client** | A `DiscoveryClient` backed by Kubernetes. **This part uses it** |
| Config from ConfigMaps and Secrets | Loads properties from Kubernetes objects (not used in this course) |
| Discovery server | A ready-made server that reads the Kubernetes API and serves the data over HTTP |

To implement server-side discovery, we change **two places**:

1. **The cluster:** start the discovery server (a Helm chart, next note).
2. **The services:** replace the Eureka client with the Kubernetes discovery client (sections 8–12).

---

## 6. 🔐 The Discovery Server and Its Permissions

The Spring Cloud Kubernetes docs give a reference manifest for the discovery server. It uses `kind: List`, so one file can hold many objects under `items:`. It holds five objects.

| Object | Name | Purpose |
|---|---|---|
| Service | `spring-cloud-kubernetes-discoveryserver` | Port **80** → container port **8761**. Type `ClusterIP` (inside the cluster only). The services use this name as the host |
| ServiceAccount | `spring-cloud-kubernetes-discoveryserver` | An identity for the discovery server pod |
| Role | `namespace-reader` | Read-only verbs `get`, `list`, `watch` on `pods`, `services`, `endpoints` |
| RoleBinding | — | Gives the Role to the ServiceAccount |
| Deployment | — | Runs the image `springcloud/spring-cloud-kubernetes-discoveryserver` with a readiness probe |

### Why the extra security objects?

By default, a pod **may not read** other objects from the Kubernetes API server. Without permission, the discovery server tries to list Services and gets **403 Forbidden**.

So we use RBAC (Role-Based Access Control):

```mermaid
flowchart LR
    P["Discovery server pod"]
    SA["ServiceAccount<br/>spring-cloud-kubernetes-discoveryserver"]
    RB["RoleBinding"]
    R["Role namespace-reader<br/>get, list, watch"]
    API["Kubernetes API<br/>pods, services, endpoints"]
    P -->|runs as| SA
    RB -->|binds| SA
    RB -->|to| R
    R -->|allows read on| API
    classDef violet fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef cyan fill:#0891B2,stroke:#0891B2,color:#fff
    classDef amber fill:#D97706,stroke:#D97706,color:#fff
    classDef green fill:#059669,stroke:#059669,color:#fff
    class P violet
    class SA cyan
    class RB amber
    class R amber
    class API green
```

The three verbs only read. The discovery server **cannot change** anything in the cluster.

The Spring Cloud team builds the image and publishes it on Docker Hub under the `springcloud` account. So, unlike Eureka, **there is no Spring Boot app for us to write**. This repo pins the tag `3.1.0`. The next note shows the Helm chart for all five objects.

---

## 7. 🌐 The Discovery Server HTTP API

The discovery server reads the pods and Services. Then it serves them over HTTP:

| Path | Returns |
|---|---|
| `GET /apps` | A JSON array of all Services. Each item has the Kubernetes Service name and its instances |
| `GET /apps/{name}` | All instances of one Service |
| `GET /apps/{name}/{instanceId}` | One instance |

You never call these paths yourself. The **discovery client** in each service calls them. You write no code for it.

The services find the server through one property. In the Helm ConfigMap it is the environment variable:

```text
SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL=http://spring-cloud-kubernetes-discoveryserver:80
```

Spring maps it to `spring.cloud.kubernetes.discovery.discovery-server-url`. The next note shows where the ConfigMap sets it.

---

## 8. 📦 Code Change 1 — pom.xml

Four services talked to Eureka: **accounts, loans, cards, gatewayserver**. In each `pom.xml`, swap the starter:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <!-- was: spring-cloud-starter-netflix-eureka-client -->
    <artifactId>spring-cloud-starter-kubernetes-discoveryclient</artifactId>
</dependency>
```

This starter has the logic to talk to the discovery server.

Also change the Jib image tag in **every** service, from `s14` to `s17`:

```xml
<to>
    <image>vikas9dev/${project.artifactId}:s17</image>
</to>
```

| Service | Starter swapped | Tag `s17` |
|---|---|---|
| accounts, loans, cards, gatewayserver | ✅ | ✅ |
| configserver, message | ❌️ (never used Eureka) | ✅ |

---

## 9. 🏷️ Code Change 2 — @EnableDiscoveryClient

Add `@EnableDiscoveryClient` to the main class of the same four services. It turns on the starter you just added.

```java
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
@ImportHttpServices(group = "loans", types = LoansClient.class)
@ImportHttpServices(group = "cards", types = CardsClient.class)
@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")
public class AccountsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AccountsApplication.class, args);
    }
}
```

(The real class also has `@OpenAPIDefinition`; it is left out here.)

The same annotation goes on `LoansApplication`, `CardsApplication` and `GatewayserverApplication`.

---

## 10. ⚙️ Code Change 3 — application.yml

### Remove the Eureka block

Delete this block from accounts, loans and cards:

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

### Add the Kubernetes discovery properties

**accounts** already has a `spring.cloud` block (for Spring Cloud Stream). The new keys go inside it, above `function`:

```yaml
spring:
  cloud:
    kubernetes:
      discovery:
        all-namespaces: true
    function:
      definition: updateCommunication
```

**loans** and **cards** have no `spring.cloud` block. So the new block goes right after `spring.config`:

```yaml
spring:
  cloud:
    kubernetes:
      discovery:
        all-namespaces: true
```

`all-namespaces: true` lets the app find Services in **other namespaces** too. Today all PeopleBank services run in one namespace. Some projects spread apps across namespaces, and then this property matters.

### The gateway

In `gatewayserver/src/main/resources/application.yml`:

1. **Remove** the `discovery.locator` block under `spring.cloud.gateway.server.webflux`. It built routes from Eureka names.
2. **Add** the Kubernetes discovery keys, with one extra key:

```yaml
spring:
  cloud:
    kubernetes:
      discovery:
        all-namespaces: true
        enabled: true
```

`enabled: true` turns on Kubernetes discovery explicitly. The lecture adds it only on the gateway, because the gateway is the edge server and should know all service endpoints.

| Service | Eureka block removed | `all-namespaces: true` | `enabled: true` |
|---|---|---|---|
| accounts, loans, cards | ✅ | ✅ | — |
| gatewayserver | ✅ (`discovery.locator`) | ✅ | ✅ |
| configserver, message | — | — | — |

---

## 11. 🚪 Code Change 4 — Gateway Routes

Before, each route URI started with `lb://`. `lb` means "load balancer". Spring Cloud LoadBalancer looked up the Eureka name (`ACCOUNTS`) and picked an instance **in the gateway**.

Now the route goes to the **Kubernetes Service name and port**:

```java
@Bean
public RouteLocator peopleBankRouteConfig(RouteLocatorBuilder builder) {
    return builder.routes()
        .route("accounts_route", p -> p
            .path("/peoplebank/accounts/**")
            .filters(f -> f
                .rewritePath("/peoplebank/accounts/(?<segment>.*)", "/${segment}")
                // ... circuit breaker as before
            )
            .uri("http://accounts:8080"))   // was lb://ACCOUNTS
        // loans_route:  .uri("http://loans:8090")   was lb://LOANS
        // cards_route:  .uri("http://cards:9000")   was lb://CARDS
        .build();
}
```

| Route | Before | After |
|---|---|---|
| accounts | `lb://ACCOUNTS` | `http://accounts:8080` |
| loans | `lb://LOANS` | `http://loans:8090` |
| cards | `lb://CARDS` | `http://cards:9000` |

The filters (circuit breaker, retry, rate limiter) do not change.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant C as Postman
    participant G as gatewayserver
    participant S as Service "accounts" (ClusterIP)
    participant P1 as accounts pod 1
    participant P2 as accounts pod 2
    rect rgba(37,99,235,0.25)
        C->>G: /peoplebank/accounts/api/fetch?mobileNumber=1234567890
        G->>S: http://accounts:8080/api/fetch?...
    end
    rect rgba(8,145,178,0.25)
        alt Kubernetes picks pod 1
            S->>P1: Forward
            P1-->>G: Response
        else Kubernetes picks pod 2
            S->>P2: Forward
            P2-->>G: Response
        end
    end
    G-->>C: Response
```

The gateway now sends each request to one stable address. **The Kubernetes Service** picks a ready pod. That is the server-side load balancing of this part.

> ⚠️ **Precise wording.** The lecture says the discovery server does this load balancing. It does not. The discovery server is not on the request path. The Kubernetes Service (through `kube-proxy` on each node) forwards the call to a ready pod behind it. In this repo, no gateway route uses the discovery client any more. The gateway keeps the starter and `@EnableDiscoveryClient`, as the course does.

---

## 12. 🔀 accounts Still Uses lb — Client-Side

accounts calls loans and cards through **HTTP service clients** (part 05). Their base URLs stay the same:

```yaml
spring:
  # HTTP service clients: one group per called service. lb:// asks Spring Cloud LoadBalancer
  # to pick an instance from the discovery client, so no host or port is written here.
  # The group names (loans, cards) must match the Kubernetes Service names.
  http:
    serviceclient:
      loans:
        base-url: lb://loans
      cards:
        base-url: lb://cards
```

The group names `loans` and `cards` come from `@ImportHttpServices(group = "loans", ...)` and `@ImportHttpServices(group = "cards", ...)`. They already match the Kubernetes Service names. So **no code change** is needed here.

> ⚠️ **If a group name differs from the Service name**, change one of them so they match. Otherwise the call from accounts does not go through.

### This path is still client-side

The lecture says the discovery server does the load balancing for these calls too. Be exact here:

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant A as accounts
    participant DC as Discovery client (in accounts)
    participant DS as Discovery server
    participant LB as Spring Cloud LoadBalancer (in accounts)
    participant P as loans pod
    rect rgba(217,119,6,0.25)
        A->>DC: Instances of "loans"?
        DC->>DS: GET /apps/loans
        DS-->>DC: Pod addresses
        DC-->>LB: Instance list
        LB->>LB: Pick one pod
    end
    rect rgba(5,150,105,0.25)
        A->>P: Request straight to that pod
    end
```

| Call path | URI | Who picks the pod | Kind |
|---|---|---|---|
| gateway → accounts / loans / cards | `http://accounts:8080` | Kubernetes Service | **Server-side** |
| accounts → loans / cards | `lb://loans`, `lb://cards` | Spring Cloud LoadBalancer in accounts | **Client-side** (the discovery server only supplies the list) |

So only the gateway path is truly server-side. The accounts path keeps client-side load balancing. Only the **source of the instance list** changed: from Eureka to the discovery server.

---

## 13. 🧪 Local Runs and Tests

The Kubernetes discovery client auto-configuration is active **only on Kubernetes**. It uses `@ConditionalOnCloudPlatform(KUBERNETES)`.

| Where | Discovery client | Effect |
|---|---|---|
| `mvn test` | Off | Tests need no cluster. `mvn clean verify` passes for all 6 services |
| `mvn spring-boot:run` on a laptop | Off | The service starts. But `lb://loans` finds **no instances**, so accounts cannot call loans or cards |
| Pod in Kubernetes | On | Asks the discovery server at the ConfigMap URL |

The gateway routes use plain host names (`accounts`, `loans`, `cards`). Those names exist only in the cluster DNS. So outside a cluster they do not resolve either.

> 💡 From this part on, **Helm is the only way to run the stack.** `eurekaserver/`, `docker-compose/` and `kubernetes/` are removed. They need Eureka, and they stay on the part 05–13 branches.

---

## 14. 🔨 Build the Images

`build-scripts/build-images.sh` used to build `eurekaserver` too. That folder is gone, so it is removed from the default list:

```bash
DEFAULT_SERVICES=(configserver accounts loans cards gatewayserver message)
```

Build all six and push them to Docker Hub, so the cluster can pull them:

```bash
./build-scripts/build-images.sh --parallel --push
```

The result is `vikas9dev/<service>:s17` for all six services. Docker Desktop must be running.

The discovery server has no folder and no build. It is a ready-made image.

> ⚠️ **Two hyphens.** The lecture first types `-push` and gets an error. The flag is `--push`.

---

## 15. ⚖️ Course vs Repo

| Topic | Course | This repo |
|---|---|---|
| Who balances the load | The lecture says the discovery server does it (gateway and accounts paths) | The Kubernetes Service balances gateway calls. accounts → loans/cards stays client-side (Spring Cloud LoadBalancer over the discovery server's list) |
| Starting code | Copies the section folders into a new workspace, without `eurekaserver` and Docker Compose | Same branch. Deletes `eurekaserver/`, `docker-compose/` and `kubernetes/` |
| `HttpStatus` compile error | After removing the Eureka client, a wrong `HttpStatus` import breaks the build, and the IDE re-imports it | No error. The code already imports `org.springframework.http.HttpStatus` |
| Gateway `discovery.locator` | Removed | Removed (it was `enabled: false`, `lowerCaseServiceId: true`) |
| Discovery server image | From the docs manifest | `springcloud/spring-cloud-kubernetes-discoveryserver:3.1.0`, `IfNotPresent` |
| Local runs and tests | Not covered | The discovery client is on only in Kubernetes, so tests need no cluster |
| Build script | Removes the Eureka folder by hand | `DEFAULT_SERVICES` lists 6 services |
| Config repo | — | Still has an unused `eureka:` block for the gateway. It is harmless |
| Check status | Shown working in the lectures | `mvn clean verify` passes for all 6 services. Helm checked statically only |

---

## 16. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Client-side discovery | Apps register with Eureka. The caller asks for instances and picks one with Spring Cloud LoadBalancer |
| Server-side discovery | Nobody registers. The caller sends to a Service name. Kubernetes picks the pod |
| Source of truth | Moves from the apps (Eureka) to the platform (Kubernetes API) |
| Discovery server | Ready-made image. Reads pods, Services, Endpoints. Serves `/apps`, `/apps/{name}`, `/apps/{name}/{instanceId}` |
| RBAC | ServiceAccount + Role `namespace-reader` (`get`, `list`, `watch`) + RoleBinding. Without them: 403 Forbidden |
| Starter | `spring-cloud-starter-kubernetes-discoveryclient` replaces `spring-cloud-starter-netflix-eureka-client` |
| Annotation | `@EnableDiscoveryClient` on accounts, loans, cards, gatewayserver |
| Properties | `spring.cloud.kubernetes.discovery.all-namespaces: true`. The gateway also sets `enabled: true` |
| Gateway routes | `lb://ACCOUNTS` → `http://accounts:8080` (also loans 8090, cards 9000). Server-side |
| accounts clients | Keep `lb://loans`, `lb://cards`. Still client-side. Group names must match Service names |
| Outside Kubernetes | Discovery client is off. Tests pass. `lb://loans` finds no instances |
| Images | `vikas9dev/<svc>:s17`. Helm is now the only way to run the stack |

> 🎯 **Interview Tip:** "With Eureka, each service registers itself and the caller picks an instance. That is client-side discovery and load balancing. On Kubernetes we replaced Eureka with the Spring Cloud Kubernetes discovery server. It accepts no registrations. It reads pods, Services and Endpoints from the Kubernetes API, so the platform is the source of truth. It needs a read-only Role through a ServiceAccount, or the API returns 403. Our gateway routes now go to `http://accounts:8080`, and the Kubernetes Service spreads the calls over the pods. That part is server-side. Service-to-service calls with `lb://loans` still balance in the caller, but they get the instance list from the discovery server."
