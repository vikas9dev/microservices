# API Gateway and Spring Cloud Gateway

> [!NOTE]  
> 📖 **CONCEPT** — why we need one entry point, and how Spring Cloud Gateway works inside.  
> ⬅️ Previous: [Eureka with Docker Compose](../../05_service_communication/08_service_discovery_and_registration/04_Eureka_with_Docker_Compose.md)  
> ➡️ Next: [Building the Gateway Server](02_Building_the_Gateway_Server.md)

> 📝 Revision questions for this chapter: [08_API_Gateway_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/08_API_Gateway_QnA.md)

## Contents

1. [The Problem with External Traffic](#1--the-problem-with-external-traffic)
2. [Why Not a Shared Library](#2--why-not-a-shared-library)
3. [The Edge Server or API Gateway](#3--the-edge-server-or-api-gateway)
4. [Gateway and Eureka Solve Different Problems](#4--gateway-and-eureka-solve-different-problems)
5. [Spring Cloud Gateway](#5--spring-cloud-gateway)
6. [Routes, Predicates and Filters](#6--routes-predicates-and-filters)
7. [How a Request Flows Through the Gateway](#7--how-a-request-flows-through-the-gateway)
8. [Built-in Predicates and Filters](#8--built-in-predicates-and-filters)
9. [Spring Cloud Gateway vs Netflix Zuul](#9--spring-cloud-gateway-vs-netflix-zuul)
10. [The Gateway in This Repo](#10--the-gateway-in-this-repo)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 🚪 The Problem with External Traffic

The last chapter was about **internal** traffic: how accounts, loans and cards find each other with Eureka. This chapter is about **external** traffic: requests that come from outside, such as a mobile app, a website or a partner's system.

The course calls this **challenge 6** of microservices: routing and cross-cutting concerns for external traffic.

Imagine there is no gateway. Every client calls every service directly.

| Client | Calls |
|---|---|
| Mobile app | accounts `:8080`, loans `:8090`, cards `:9000` |
| Website | accounts `:8080`, loans `:8090`, cards `:9000` |
| Partner system | accounts `:8080`, cards `:9000` |

With 3 services this looks fine. Real projects can have 100 or more services. Then three questions come up.

### Question 1 — How do we keep a single entry point?

Without one entry point, every client must know:

- every service it uses,
- the host and port of each service,
- the URL of each endpoint.

When a service moves to a new host or port, every client must change. We want clients to know **one** address only.

### Question 2 — Where do cross-cutting concerns live?

A **cross-cutting concern** is logic that every service needs, but that is not business logic. Examples:

| Concern | What it does |
|---|---|
| Security | Checks who the caller is (authentication) and what they may do (authorization) |
| Logging | Writes what came in and what went out |
| Auditing | Records who did what and when |
| Tracing | Follows one request across many services, to find bugs |
| Rate limiting | Limits how many requests one client can send |

If each service builds these itself, we get:

- **duplicate code** in 100 services,
- **different behaviour**, because different developers write it in different ways,
- **no single place** to change a rule.

### Question 3 — How do we route by our own rules?

Sometimes routing must depend on the request itself. For example:

- A request to path `/accounts/...` goes to accounts. A request to `/cards/...` goes to cards.
- A request with header `version: 2` goes to version 2 of a service. Other requests go to version 1.

Clients should not need to know about these rules. Something in the middle must apply them.

> 💡 All three questions have the same answer: put **one server** at the edge of the microservice network. Every external request goes through it.

---

## 2. 📚 Why Not a Shared Library

A common first idea is this: "Put security, logging and auditing in one shared JAR. Add the JAR to every service."

This fixes the duplicate code. But it creates new problems.

| Problem | Why it hurts |
|---|---|
| **Tight coupling** | Every service depends on the library. A change in the library touches every service. |
| **Regression testing** | After each library change, you must test all services again. With 100 services, this is very costly. |
| **Impact analysis** | You must check that the change breaks no service. This is hard to do well at scale. |
| **Slow roll-out** | Each service must upgrade the library, rebuild and redeploy. Some teams will stay on old versions. |
| **Still runs inside each service** | Bad traffic still reaches every service before it is rejected. |

> ⚠️ A shared library is still **code inside each service**. A gateway is a **separate server in front of the services**. Only the gateway lets you change a rule in one place and deploy it once.

---

## 3. 🛡️ The Edge Server or API Gateway

The answer is an **edge server**. It sits at the edge of the microservice network. Every request coming in and every response going out passes through it.

People use several names for the same thing:

- **Edge server**
- **API Gateway**
- **Gateway**

```mermaid
flowchart LR
    M["Mobile app"] --> GW["API Gateway<br/>single entry point"]
    W["Website"] --> GW
    P["Partner system"] --> GW
    GW --> A["accounts<br/>8080"]
    GW --> L["loans<br/>8090"]
    GW --> C["cards<br/>9000"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#DC2626,stroke:#DC2626,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class M,W,P client
    class GW gw
    class A,L,C svc
```

The gateway accepts the request, runs the cross-cutting logic, and only then forwards the request to the right service.

### What a gateway can do

| Stage | Feature | Example |
|---|---|---|
| **Check the request** | Request validation | Reject a request with a missing field |
| | Allow and deny lists | Block or allow certain IP addresses |
| | Authentication and authorization | Check the token, then check the user's roles |
| | Rate limiting and quotas | A client on the "standard" plan gets fewer requests per minute than one on "premium" |
| **Route the request** | Dynamic routing | Pick the service by path, header or other request data |
| | Service discovery | Ask Eureka where the service instances are |
| | Change the request or response | Add, remove or change headers and body |
| | Protocol conversion | Accept HTTPS from clients, call services over HTTP inside the network |
| | Sticky sessions | Send all requests of one user to the same instance |
| **Handle failures** | Exception handling | Return a clean error to the client |
| | Circuit breaker | Stop calling a service that keeps failing, so the failure does not spread |
| | Retries and timeouts | Try again, or give up after a fixed time |
| **Observe** | Logging and monitoring | Send logs and metrics to tools such as Grafana |
| | Cache | Use Redis, for example to count requests for the rate limiter |

You do not need all of these. Turn on only what your project needs. The list is also not complete. It shows the most common features.

> 💡 Circuit breaker, retries and rate limiting come in later chapters. For now, remember that the gateway is a good place for them.

> 🎯 **Interview Tip:** "An API gateway is the single entry point for all external traffic. It handles routing and cross-cutting concerns such as security, logging and rate limiting in one place. So each service can focus on its business logic."

---

## 4. 🧭 Gateway and Eureka Solve Different Problems

A fair question: "Eureka already knows every service. Why can Eureka not do this work too?"

| | Eureka Server | API Gateway |
|---|---|---|
| Pattern | Service registry and service discovery | Edge server |
| Main job | Keep a list of live service instances | Accept external requests and forward them |
| Traffic | **Internal** — services ask it for addresses | **External** — clients send requests through it |
| Security, logging, rate limiting | ❌️ No | ✅ Yes |
| Sits in the request path | ❌️ No — it only answers "where is X?" | ✅ Yes — every request passes through it |

The two work **together**. The gateway asks Eureka where the accounts instances are, then forwards the request to one of them.

Keeping them as separate components also gives a team a choice:

- Need only service discovery? Use Eureka alone.
- Need both? Run both. Each one solves its own problem.

---

## 5. ☁️ Spring Cloud Gateway

**Spring Cloud Gateway** is the Spring Cloud project for building an API gateway. You build it like any other Spring Boot app: add a dependency, write a little configuration, and run it. It is ready for production use from the start.

The project's stated goal: give a simple, effective way to **route to APIs** and to add **cross-cutting concerns** to them, such as security, monitoring and metrics, and resiliency.

### Built on the reactive stack

The classic Spring Cloud Gateway runs on:

- **Project Reactor** — the reactive library,
- **Spring WebFlux** — the reactive web framework,
- **Netty** — a non-blocking server (not Tomcat).

Why reactive? The gateway receives **all** external traffic. It must handle a very high load. A non-blocking server serves many requests with **few threads** and **little memory**. A thread does not wait while a downstream service is slow. It moves on to other work.

> ⚠️ The WebFlux gateway does not run on Tomcat or as a WAR. Do not add `spring-boot-starter-web` (Spring MVC) to this project. The two web stacks clash, and the gateway fails to start.

### The gatekeeper

Once the gateway is in place:

- Clients talk **only** to the gateway.
- Clients do not know the real address of any service instance.
- With security added later, a client has no way to call a service directly.

So the gateway becomes the **central policy enforcement point**. Routing, security, logging, auditing and metrics are all set in this one place.

### Two flavours

The Spring Cloud Gateway docs show two versions:

| | Server WebFlux | Server Web MVC |
|---|---|---|
| Web stack | Spring WebFlux + Project Reactor | Spring MVC on the Servlet API |
| Model | Reactive, non-blocking | Classic blocking, one thread per request |
| Good for | Heavy traffic with few threads | Teams that know Spring MVC well |
| Used in this course | ✅ Yes | ❌️ No |

We use the **WebFlux** version because of its non-blocking model and how well it scales at the edge.

> 💡 The official reference documentation is the place to look for any predicate or filter. Find it on the Spring Cloud Gateway project page under **Learn → Reference Doc.**

---

## 6. 🧩 Routes, Predicates and Filters

Three words appear all over the Spring Cloud Gateway docs.

| Term | Meaning |
|---|---|
| **Route** | One rule that says "send these requests to this service". It is the basic building block. |
| **Predicate** | A condition. It returns `true` or `false`. If all predicates of a route are `true`, the route matches. |
| **Filter** | Logic that runs on the request **before** it is forwarded, or on the response **after** it comes back. |

### A route has four parts

| Part | Example | What it is |
|---|---|---|
| `id` | `accounts` | A unique name for the route |
| `uri` | `lb://ACCOUNTS` | Where to send the request. `lb://` means "load-balance across the instances that Eureka knows" |
| `predicates` | `Path=/peoplebank/accounts/**` | When this route matches |
| `filters` | `RewritePath=...` | What to change on the request or response |

### Predicate — the same idea as Java's `Predicate`

If you know Java 8 lambdas, you know `java.util.function.Predicate`. It takes a value and returns a `boolean`.

```java
Predicate<String> isAccountsPath = path -> {
    return path.startsWith("/peoplebank/accounts/");
};

boolean matches = isAccountsPath.test("/peoplebank/accounts/api/fetch");
```

A gateway predicate works the same way. It tests the request (path, header, method, time, host and so on). If any predicate of a route is `false`, that route does not match. If **no** route matches, the gateway does not forward the request. It sends an error back to the client (by default `404 Not Found`).

A route can have many predicates. All of them must be `true`.

### Filter — pre and post

| Type | Runs on | Typical use |
|---|---|---|
| **Pre-filter** | The request, before it goes to the service | Validation, auditing, logging, security checks, adding a header |
| **Post-filter** | The response, after the service answers | Changing the response, adding a header, logging the result |

A route can have many filters.

### What a route looks like in YAML

This is only the **shape** of a route. The next notes build the real routes.

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: accounts
              uri: lb://ACCOUNTS
              predicates:
                - Path=/peoplebank/accounts/**
              filters:
                - RewritePath=/peoplebank/accounts/(?<segment>.*), /${segment}
                - AddResponseHeader=X-Served-By, gatewayserver
```

Read it like this:

1. A request comes in for `/peoplebank/accounts/api/fetch`.
2. The `Path` predicate is `true`, so the `accounts` route matches.
3. `RewritePath` removes `/peoplebank/accounts`. The service gets `/api/fetch`.
4. `lb://ACCOUNTS` asks Eureka for the accounts instances and picks one.
5. When the response comes back, `AddResponseHeader` adds the header `X-Served-By: gatewayserver` to it.

> 💡 Routes can also be written in Java, with a `RouteLocator` bean. The next notes show both styles.

---

## 7. 🔄 How a Request Flows Through the Gateway

```mermaid
flowchart LR
    CL["Client<br/>mobile app / website"]

    subgraph GW["Spring Cloud Gateway"]
        HM["Gateway Handler Mapping<br/>uses the route config"]
        PR{"Predicates<br/>does a route match?"}
        PRE["Pre-filters<br/>1 → 2 → 3"]
        POST["Post-filters<br/>3 → 2 → 1"]
    end

    SVC["Microservices<br/>accounts / loans / cards"]
    ERR["404 Not Found"]

    CL -- "1 request" --> HM
    HM -- "2" --> PR
    PR -- "3 yes" --> PRE
    PR -- "no" --> ERR
    PRE -- "4 request" --> SVC
    SVC -- "5 response" --> POST
    POST -- "6" --> HM
    HM -- "7 response" --> CL

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#2563EB,stroke:#2563EB,color:#fff
    classDef check fill:#D97706,stroke:#D97706,color:#fff
    classDef pre fill:#DC2626,stroke:#DC2626,color:#fff
    classDef post fill:#0891B2,stroke:#0891B2,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    classDef err fill:#BE123C,stroke:#BE123C,color:#fff
    class CL client
    class HM gw
    class PR check
    class PRE pre
    class POST post
    class SVC svc
    class ERR err
```

| Step | Component | What happens |
|---|---|---|
| 1 | **Client** | A mobile app, a website or another REST API sends a request to the gateway. |
| 2 | **Gateway Handler Mapping** | Looks at the request and finds the route it belongs to. It has no magic: it uses the routes the developer configured. |
| 3 | **Predicates** | Check the route's conditions. If they fail, the request is rejected with an error. |
| 4 | **Pre-filters** | Run on the request: validation, logging, auditing, security, header changes. |
| 5 | **Microservice** | accounts, loans or cards does the real work and returns a response. |
| 6 | **Post-filters** | Run on the response: change it, check it, log it. |
| 7 | **Client** | The response goes back out through the gateway to the client. |

> 💡 The official Spring docs draw one more box: the **Gateway Web Handler**. The handler mapping finds the route. Then the web handler runs the route's filter chain: the pre-filters, then the call to the service, then the post-filters. The course groups these into the steps above. The idea is the same.

Remember the short version:

- **Predicates** decide **whether and where** to forward.
- **Pre-filters** act on the **request**.
- **Post-filters** act on the **response**.

> 🎯 **Interview Tip:** "In Spring Cloud Gateway, the Gateway Handler Mapping finds the route. A route matches when all its predicates are true. Then the pre-filters run on the request, the service is called, and the post-filters run on the response."

---

## 8. 🧰 Built-in Predicates and Filters

Spring Cloud Gateway ships with ready-made **route predicate factories** and **gateway filter factories**. For common needs, you configure them. You do not write code.

### Route predicate factories (examples)

| Predicate | Matches when |
|---|---|
| `After` | The request comes after a given date and time |
| `Before` | The request comes before a given date and time |
| `Between` | The request comes between two dates and times |
| `Cookie` | A cookie has a given value |
| `Header` | A header has a given value (for example, an API version) |
| `Host` | The request is for one of a set of host names |
| `Method` | The HTTP method is one of a given set (for example `GET`, `POST`) |
| `Path` | The request path matches a pattern |
| `Query` | A query parameter is present, or has a given value |
| `RemoteAddr` | The caller's IP address is in a given range |

Full list with YAML examples: [Route Predicate Factories](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/request-predicates-factories.html) (official docs).

### Gateway filter factories (examples)

| Filter | What it does |
|---|---|
| `AddRequestHeader` | Adds a header to the request before it goes to the service (a pre-filter) |
| `AddResponseHeader` | Adds a header to the response (a post-filter) |
| `RewritePath` | Changes the request path before forwarding |
| `ModifyRequestBody` | Changes the request body |
| `ModifyResponseBody` | Changes the response body |
| `JsonToGrpc` | Converts a JSON request into a gRPC call |
| `TokenRelay` | Passes the user's OAuth2 access token from the gateway on to the service |
| `Retry` | Sends the request again when the service fails |
| `CircuitBreaker` | Stops calling a failing service and returns a fallback answer |

Full list with YAML examples: [GatewayFilter Factories](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/gatewayfilter-factories.html) (official docs). Filters that run on **every** route are listed under [Global Filters](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/global-filters.html).

When the built-in ones are not enough, you write your **own** filter. A later note in this chapter does that for tracing.

> 💡 You do not need to learn every factory now. Learn `Path`, `RewritePath` and `AddResponseHeader` first. Look up the rest in the reference docs when you need them.

---

## 9. 🆚 Spring Cloud Gateway vs Netflix Zuul

Before Spring Cloud Gateway, Java teams often used **Netflix Zuul** through Spring Cloud Netflix.

| | Netflix Zuul 1 (in Spring Cloud) | Spring Cloud Gateway (WebFlux) |
|---|---|---|
| Model | Blocking, Servlet based | Non-blocking, reactive |
| Server | Servlet container (Tomcat) | Netty |
| Threads under load | One thread per request; many threads needed | Few threads serve many requests |
| Circuit breaker and discovery | Hystrix and Ribbon (both now retired) | Spring Cloud CircuitBreaker and Spring Cloud LoadBalancer |
| Status in Spring Cloud | Removed in Spring Cloud 2020.0 | The current, supported gateway |

Why Spring Cloud Gateway wins:

- It is **non-blocking**, so it handles more traffic with fewer resources.
- It **works well** with circuit breakers and service discovery.
- It is **maintained** by the Spring team. Zuul support in Spring Cloud is gone.

> ⚠️ In an interview, do not suggest Zuul for a new Spring project. Say it was the older, blocking option and that Spring Cloud Gateway replaced it.

---

## 10. 📦 The Gateway in This Repo

The gateway follows the same naming as the other servers in this repo.

| Item | Value |
|---|---|
| Project folder / app name | `gatewayserver` |
| Base package | `com.knowprogram.gatewayserver` |
| Port | **8072** |
| Config file | `gatewayserver.yml` in [peoplebank-config](https://github.com/vikas9dev/peoplebank-config) |

The config repo already has `gatewayserver.yml`. It sets `server.port: 8072` and registers the gateway with Eureka:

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

So the full port map becomes:

| Server | Port |
|---|---|
| accounts | 8080 |
| loans | 8090 |
| cards | 9000 |
| eurekaserver | 8070 |
| configserver | 8071 |
| **gatewayserver** | **8072** |

> 💡 The code is in the [`gatewayserver/`](../../../gatewayserver/) folder. At startup it reads `gatewayserver.yml` from the config server (port 8071). The next notes walk through it:
>
> - [Building the Gateway Server](02_Building_the_Gateway_Server.md) — creates the project.
> - [Custom Routing and Filters](03_Custom_Routing_and_Filters.md) — adds the `/peoplebank/...` routes.
> - [Cross-Cutting Concerns: Tracing](04_Cross_Cutting_Concerns_Tracing.md) — adds custom filters for a correlation ID.

### Version note: Spring Cloud 2025.0 renamed the gateway

The repo uses Spring Cloud **2026.0.0** (with Spring Boot 4.2.0). The gateway starters and properties got new names in the **2025.0** release train, and the new names still apply in 2026.0. Older tutorials, including parts of the course, use the old ones.

| | Before 2025.0 | From 2025.0 (this repo uses 2026.0.0) |
|---|---|---|
| WebFlux starter | `spring-cloud-starter-gateway` | `spring-cloud-starter-gateway-server-webflux` |
| Property prefix | `spring.cloud.gateway.*` | `spring.cloud.gateway.server.webflux.*` |

> ⚠️ If you copy an old example with `spring.cloud.gateway.routes`, move it under `spring.cloud.gateway.server.webflux.routes`.

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| The problem | Without a gateway, clients must know every service's host and port, and each service repeats security, logging and auditing |
| Shared library | Removes duplicate code but adds tight coupling and heavy regression testing |
| Edge server / API gateway | One entry point for all external traffic. Runs cross-cutting concerns in one place |
| Gateway features | Validation, allow/deny lists, auth, rate limits, routing, discovery, protocol conversion, circuit breaker, retries, logging |
| Gateway vs Eureka | Eureka finds instances. The gateway sits in the request path and uses Eureka to find where to send it |
| Spring Cloud Gateway | Built on Project Reactor, Spring WebFlux and Netty. Non-blocking: few threads, high load |
| Route | `id` + `uri` + `predicates` + `filters`. `lb://NAME` load-balances over Eureka instances |
| Predicate | A `true`/`false` condition. All must be true for the route to match. No match = error to the client |
| Filters | Pre-filters change the request. Post-filters change the response |
| Request flow | Gateway Handler Mapping → predicates → pre-filters → service → post-filters → client |
| Built-ins | `Path`, `Header`, `Method`, `After` … and `AddRequestHeader`, `AddResponseHeader`, `RewritePath`, `TokenRelay` … |
| Zuul | Old, blocking, removed from Spring Cloud in 2020.0. Spring Cloud Gateway replaced it |
| This repo | `gatewayserver`, `com.knowprogram.gatewayserver`, port 8072. Starter (Spring Cloud 2025.0 and later): `spring-cloud-starter-gateway-server-webflux` |

> 🎯 **Interview Tip:** "An API gateway is the single entry point to the microservices. In Spring Cloud Gateway each route has an id, a URI, predicates and filters. The handler mapping picks the route, predicates decide if it matches, pre-filters work on the request and post-filters on the response. It is reactive, so it handles a high load with few threads."
