# API Gateway — Q&A

**API Gateway — Q&A** | Interview questions on the API gateway (edge server), how Spring Cloud Gateway works, routing, global filters with a correlation ID, the gateway patterns, and running the gateway in Docker Compose.

- [1. Why an API Gateway](#why-gateway)
- [2. Spring Cloud Gateway Internals](#scg-internals)
- [3. Routing](#gateway-routing)
- [4. Cross-Cutting Concerns & Global Filters](#cross-cutting)
- [5. Gateway Patterns & Docker Compose](#patterns-docker)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Why an API Gateway](#why-gateway) | 5 |
| 2 | [Spring Cloud Gateway Internals](#scg-internals) | 6 |
| 3 | [Routing](#gateway-routing) | 7 |
| 4 | [Cross-Cutting Concerns & Global Filters](#cross-cutting) | 6 |
| 5 | [Gateway Patterns & Docker Compose](#patterns-docker) | 6 |
| | **Total** | **30** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [API gateway and Spring Cloud Gateway](../06_api_gateway_and_routing/09_api_gateway_and_routing/01_API_Gateway_and_Spring_Cloud_Gateway.md) · [Building the gateway server](../06_api_gateway_and_routing/09_api_gateway_and_routing/02_Building_the_Gateway_Server.md) · [Custom routing and filters](../06_api_gateway_and_routing/09_api_gateway_and_routing/03_Custom_Routing_and_Filters.md) · [Cross-cutting concerns: tracing](../06_api_gateway_and_routing/09_api_gateway_and_routing/04_Cross_Cutting_Concerns_Tracing.md) · [Gateway patterns and Docker Compose](../06_api_gateway_and_routing/09_api_gateway_and_routing/05_Gateway_Patterns_and_Docker_Compose.md)

---

<a id="why-gateway"></a>

## 1. Why an API Gateway

1. **🚪 What is an API gateway (edge server), and what problems does it solve? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

An **API gateway** is one server at the edge of the microservice network. Every **external** request goes through it first. Other names for it: **edge server**, or just **gateway**.

Without a gateway, every client (mobile app, website, partner system) calls every service directly. With 100 services, three problems come up:

| Problem | Without a gateway | With a gateway |
|---|---|---|
| 🧭 **One entry point** | Each client knows the host, port and URL of every service. A moved service breaks every client. | Clients know **one** address. Only the gateway route changes. |
| 🔁 **Cross-cutting concerns** | Each service builds its own security, logging, auditing, tracing and rate limiting. Duplicate code, different behaviour. | The gateway does them **in one place**. |
| 🔀 **Custom routing rules** | Clients must know rules like "header `version: 2` goes to version 2". | The gateway applies the rules. Clients do not know them. |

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

- 🛡️ The gateway accepts the request, runs the cross-cutting logic, and only then forwards it to the right service.
- 🔐 Once security is added, clients **cannot** call a service directly. So the gateway becomes the **central policy enforcement point**.
- 💼 Each service keeps only its business logic.

🎯 **Interview Tip:** "An API gateway is the single entry point for all external traffic. It handles routing and cross-cutting concerns such as security, logging and rate limiting in one place. So each service can focus on its business logic."

---

</details>

---

2. **📚 Why not put security, logging and auditing in a shared library instead of a gateway? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A shared JAR removes the duplicate code. But it adds new problems:

| Problem | Why it hurts |
|---|---|
| 🔗 **Tight coupling** | Every service depends on the library. A change in it touches every service. |
| 🧪 **Regression testing** | After each library change, you test all services again. With 100 services, this costs a lot. |
| 🔍 **Impact analysis** | You must prove the change breaks no service. Hard to do well at scale. |
| 🐢 **Slow roll-out** | Each service must upgrade, rebuild and redeploy. Some teams stay on old versions. |
| 🚧 **Still runs inside each service** | Bad traffic still reaches every service before it is rejected. |

🔑 **Key Point:** a shared library is still **code inside each service**. A gateway is a **separate server in front of the services**. Only the gateway lets you change a rule in one place and deploy it once.

---

</details>

---

3. **🧰 What features can an API gateway provide? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Stage | Feature | Example |
|---|---|---|
| ✅ **Check the request** | Request validation | Reject a request with a missing field |
| | Allow and deny lists | Block or allow certain IP addresses |
| | Authentication and authorization | Check the token, then the user's roles |
| | Rate limiting and quotas | A "standard" plan gets fewer requests per minute than "premium" |
| 🔀 **Route the request** | Dynamic routing | Pick the service by path, header or other request data |
| | Service discovery | Ask Eureka where the service instances are |
| | Change the request or response | Add, remove or change headers and body |
| | Protocol conversion | HTTPS from clients, HTTP inside the network |
| | Sticky sessions | Send all requests of one user to the same instance |
| 🛟 **Handle failures** | Exception handling | Return a clean error to the client |
| | Circuit breaker | Stop calling a service that keeps failing |
| | Retries and timeouts | Try again, or give up after a fixed time |
| 📊 **Observe** | Logging and monitoring | Send logs and metrics to tools such as Grafana |
| | Cache | Redis, for example to count requests for the rate limiter |

💡 **Key Insight:** you do not need all of these. Turn on only what your project needs. Circuit breaker, retries and rate limiting come in later parts of the course. The gateway is a good place for them.

---

</details>

---

4. **🧭 Eureka already knows every service. Why do we still need a gateway? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

They solve different problems, and they work **together**.

| | Eureka Server | API Gateway |
|---|---|---|
| **Pattern** | Service registry and service discovery | Edge server |
| **Main job** | Keep a list of live service instances | Accept external requests and forward them |
| **Traffic** | **Internal** — services ask it for addresses | **External** — clients send requests through it |
| **Security, logging, rate limiting** | ❌️ No | ✅ Yes |
| **In the request path** | ❌️ No — it only answers "where is X?" | ✅ Yes — every request passes through it |

🔄 **How they work together:** the gateway asks Eureka where the accounts instances are. Then it forwards the request to one of them (`lb://ACCOUNTS`).

📝 **Note:** separate components give a choice. Need only discovery? Run Eureka alone. Need both? Run both.

---

</details>

---

5. **⚠️ What are the downsides of an API gateway, and how do you reduce them? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Downside | Why | How to reduce it |
|---|---|---|
| 💥 **Single point of failure** | All external traffic goes through it. If it is down, everything is down. | Run **several gateway instances** behind a load balancer. The gateway keeps no state, so this is easy. |
| ⏱️ **Extra network hop** | Every request takes one more hop. | Keep the gateway light. A non-blocking gateway (WebFlux + Netty) adds little delay. |
| 📈 **Bottleneck under load** | It receives all traffic. | Non-blocking model, more instances, rate limiting. |
| 🏛️ **Can grow into a monolith** | Teams start to add business rules to it. | **Never** put business logic in the gateway. Only routing and cross-cutting concerns. |
| 🛠️ **One more app to run** | Build, deploy, monitor, upgrade. | Treat it like any other service: config server, health checks, CI/CD. |

🎯 **Interview Tip:** when you propose a gateway in a design round, say the SPOF problem and its fix before the interviewer asks. It shows you see the cost, not only the benefit.

---

</details>

---

<a id="scg-internals"></a>

## 2. Spring Cloud Gateway Internals

1. **☁️ What is Spring Cloud Gateway, and why is it built on a reactive stack? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Spring Cloud Gateway** is the Spring Cloud project for building an API gateway. You build it like any Spring Boot app: add a dependency, write a little config, run it.

The classic (WebFlux) version runs on:

- ⚛️ **Project Reactor** — the reactive library,
- 🌊 **Spring WebFlux** — the reactive web framework,
- 🚀 **Netty** — a non-blocking server (not Tomcat).

**Why reactive?** The gateway receives **all** external traffic. A non-blocking server serves many requests with **few threads** and **little memory**. A thread does not wait while a downstream service is slow. It moves on to other work.

There are two versions:

| | Server WebFlux | Server Web MVC |
|---|---|---|
| **Web stack** | Spring WebFlux + Project Reactor | Spring MVC on the Servlet API |
| **Model** | Reactive, non-blocking | Blocking, one thread per request |
| **Good for** | Heavy traffic with few threads | Teams that know Spring MVC well |
| **Starter** | `spring-cloud-starter-gateway-server-webflux` | `spring-cloud-starter-gateway-server-webmvc` |
| **Used in the course** | ✅ Yes | ❌️ No |

⚠️ **Caution:** do not add `spring-boot-starter-web` (Spring MVC) to a WebFlux gateway project. The two web stacks clash, and the gateway fails to start. It also does not run as a WAR on Tomcat.

---

</details>

---

2. **🧩 What are routes, predicates and filters in Spring Cloud Gateway? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Term | Meaning |
|---|---|
| 🛣️ **Route** | One rule: "send these requests to this service". The basic building block. |
| ❓ **Predicate** | A condition that returns `true` or `false`. If **all** predicates of a route are `true`, the route matches. |
| 🔧 **Filter** | Logic that runs on the request **before** it is forwarded, or on the response **after** it comes back. |

A route has four parts:

| Part | Example | Meaning |
|---|---|---|
| `id` | `accounts` | A unique name |
| `uri` | `lb://ACCOUNTS` | Where to send it. `lb://` = load-balance over the instances Eureka knows |
| `predicates` | `Path=/peoplebank/accounts/**` | When the route matches |
| `filters` | `RewritePath=...` | What to change on the request or response |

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
                - RewritePath=/peoplebank/accounts/(?<segment>.*), /$\{segment}
                - AddResponseHeader=X-Served-By, gatewayserver
```

🧠 **In Simple Words:** a gateway predicate is the same idea as Java's `java.util.function.Predicate`. It tests the request (path, header, method, time, host) and returns a `boolean`.

⚠️ **Caution:** if **no** route matches, the gateway does not forward the request. It returns an error to the client (by default `404 Not Found`).

---

</details>

---

3. **🔄 Walk through how a request flows through Spring Cloud Gateway. 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```mermaid
flowchart LR
    CL["Client"] --> HM["Gateway<br/>Handler Mapping"]
    HM --> PR["Predicates<br/>true / false"]
    PR --> PRE["Pre-filters"]
    PRE --> SVC["Microservice<br/>accounts / loans / cards"]
    SVC --> POST["Post-filters"]
    POST --> CL

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#DC2626,stroke:#DC2626,color:#fff
    classDef filter fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class CL client
    class HM,PR gw
    class PRE,POST filter
    class SVC svc
```

| Step | Component | What happens |
|---|---|---|
| 1 | **Client** | Sends a request to the gateway. |
| 2 | **Gateway Handler Mapping** | Finds the route for the request. It uses the routes the developer configured. |
| 3 | **Predicates** | Check the route's conditions. No match → error to the client. |
| 4 | **Pre-filters** | Run on the request: validation, logging, auditing, security, header changes. |
| 5 | **Microservice** | Does the real work and returns a response. |
| 6 | **Post-filters** | Run on the response: change it, check it, log it. |
| 7 | **Client** | Gets the response back through the gateway. |

🔑 **Key Point:**

- ❓ **Predicates** decide **whether and where** to forward.
- ➡️ **Pre-filters** act on the **request**.
- ⬅️ **Post-filters** act on the **response**.

🎯 **Interview Tip:** "The Gateway Handler Mapping finds the route. A route matches when all its predicates are true. Then the pre-filters run on the request, the service is called, and the post-filters run on the response."

---

</details>

---

4. **🧰 Name some built-in predicates and filters in Spring Cloud Gateway. ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Spring Cloud Gateway ships ready-made **route predicate factories** and **gateway filter factories**. For common needs, you configure them. You do not write code.

| Predicate | Matches when |
|---|---|
| `Path` | The request path matches a pattern |
| `Method` | The HTTP method is one of a set (`GET`, `POST`) |
| `Header` | A header has a given value (for example, an API version) |
| `Host` | The request is for one of a set of host names |
| `Cookie` | A cookie has a given value |
| `After` / `Before` / `Between` | The request comes after, before or between given date-times |

| Filter | What it does |
|---|---|
| `RewritePath` | Changes the request path before forwarding |
| `AddRequestHeader` / `AddRequestParameter` | Adds a header or query parameter to the request |
| `AddResponseHeader` | Adds a header to the response |
| `ModifyRequestBody` / `ModifyResponseBody` | Changes the body |
| `CircuitBreaker` / `FallbackHeaders` | Wraps the route in a circuit breaker; adds error details on fallback |
| `CacheRequestBody` | Caches the body so it can be read again |
| `TokenRelay` | Passes the user's OAuth2 access token on to the service |
| `JsonToGrpc` | Converts a JSON request into a gRPC call |

💡 **Pro Tip:** learn `Path`, `RewritePath` and `AddResponseHeader` first. Check the built-ins before you write a custom filter. Look up the rest in the reference docs.

---

</details>

---

5. **🆚 How is Spring Cloud Gateway different from Netflix Zuul? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Netflix Zuul 1 (in Spring Cloud) | Spring Cloud Gateway (WebFlux) |
|---|---|---|
| **Model** | Blocking, Servlet based | Non-blocking, reactive |
| **Server** | Servlet container (Tomcat) | Netty |
| **Threads under load** | One thread per request; many threads | Few threads serve many requests |
| **Circuit breaker, load balancing** | Hystrix and Ribbon (both retired) | Spring Cloud CircuitBreaker and Spring Cloud LoadBalancer |
| **Status in Spring Cloud** | ❌️ Removed in Spring Cloud 2020.0 | ✅ The current, supported gateway |

Why Spring Cloud Gateway wins:

- ⚡ **Non-blocking** — more traffic with fewer resources.
- 🔌 **Works well** with circuit breakers and service discovery.
- 🛠️ **Maintained** by the Spring team.

⚠️ **Caution:** do not suggest Zuul for a new Spring project. Say it was the older, blocking option, and Spring Cloud Gateway replaced it.

---

</details>

---

6. **🏗️ How do you set up a Spring Cloud Gateway server project? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

In the notes the app is `gatewayserver`, package `com.knowprogram.gatewayserver`, port **8072**, on Spring Boot 3.5.16 and Spring Cloud 2025.0.3. (The gateway code is not in this repo yet. The notes show how to build it.)

**Dependencies:**

| Initializr name | Maven artifact | Why |
|---|---|---|
| **Reactive Gateway** | `spring-cloud-starter-gateway-server-webflux` | The gateway itself |
| **Eureka Discovery Client** | `spring-cloud-starter-netflix-eureka-client` | To find the services |
| **Config Client** | `spring-cloud-starter-config` | To load its config from the Config Server |
| **Actuator** | `spring-boot-starter-actuator` | `/actuator/gateway/routes` and health |

**Main class — no extra annotation.** Eureka needs `@EnableEurekaServer` and the Config Server needs `@EnableConfigServer`. The gateway needs nothing. The starter on the classpath is enough.

```java
@SpringBootApplication
public class GatewayserverApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayserverApplication.class, args);
    }
}
```

**Config split:**

| Where | What |
|---|---|
| Local `application.yml` | `spring.application.name: gatewayserver`, `spring.config.import` (Config Server), actuator exposure, `management.endpoint.gateway.access: unrestricted` |
| `gatewayserver.yml` in the config repo | `server.port: 8072` and the Eureka client settings (`fetchRegistry: true`, `registerWithEureka: true`) |

- 📖 `fetchRegistry: true` is a must. The gateway's whole job is to forward requests, so it must read the registry.
- 🗄️ No database, no profile, no business properties.

<details>
<summary><strong>🤔 Doubt: My old tutorial uses `spring-cloud-starter-gateway` and `spring.cloud.gateway.routes`. Are these wrong?</strong></summary>

They are the **old names**. Spring Cloud **2025.0** renamed them:

| | Before 2025.0 | From 2025.0 |
|---|---|---|
| WebFlux starter | `spring-cloud-starter-gateway` | `spring-cloud-starter-gateway-server-webflux` |
| Property prefix | `spring.cloud.gateway.*` | `spring.cloud.gateway.server.webflux.*` |

The old property keys still work, but the app logs a deprecation warning. Move old examples under `spring.cloud.gateway.server.webflux.*`.

---

</details>
<br/>

<details>
<summary><strong>🤔 Doubt: Why `management.endpoint.gateway.access: unrestricted` and not `enabled: true`? 🛠️</strong></summary>

`access: unrestricted` is the Spring Boot 3.4+ way to turn on an actuator endpoint. Older guides write `management.endpoint.gateway.enabled: true`. Note `endpoint` (singular), not `endpoints`.

---

</details>
<br/>

---

</details>

---

<a id="gateway-routing"></a>

## 3. Routing

1. **🔀 What is discovery-locator (default) routing, and how are the default routes built? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

One property tells the gateway to build routes from the Eureka registry:

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          discovery:
            locator:
              enabled: true
```

For **every** service in Eureka, the gateway:

1. 🏷️ Reads the service ID, for example `LOANS`.
2. 🛣️ Creates a route with the predicate `/LOANS/**`.
3. ✂️ Adds a `RewritePath` filter that removes the `/LOANS` prefix.
4. 🎯 Sends the request to `lb://LOANS`.

| Step | Path |
|---|---|
| Client calls the gateway | `/LOANS/api/fetch?mobileNumber=...` |
| Route matches | `/LOANS/**` ✅ |
| `RewritePath` removes the prefix | `/api/fetch?mobileNumber=...` |
| loans receives | `/api/fetch?mobileNumber=...` |

The prefix only tells the gateway **which service** gets the request. The service never sees it.

📝 **Note:** the gateway also gets a route to **itself** (`/GATEWAYSERVER/**`), because it is registered in Eureka too.

⚠️ **Caution:** start the gateway **after** the services. If it starts first, Eureka has nothing to tell it. The routes appear only after the services register and the gateway's registry cache refreshes.

---

</details>

---

2. **🔡 The default routes need `/ACCOUNTS/...` in capitals. How do you allow lower case? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The default routes use the Eureka ID, which is in capitals. So `/accounts/api/fetch` matches no route. Add `lower-case-service-id`:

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

| Request | Result |
|---|---|
| `GET /accounts/api/fetch?...` | ✅ Works |
| `GET /ACCOUNTS/api/fetch?...` | ❌️ Fails |

⚠️ **Caution:** it does **not** accept both cases. It **replaces** the upper-case routes with lower-case ones (`/accounts/**`, `/loans/**`, `/cards/**`).

📝 **Note:** the camelCase form `lowerCaseServiceId` also works (relaxed binding). It only matters for default routes.

---

</details>

---

3. **🛠️ How do you write custom routes with a `RouteLocator` bean? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Custom routes let you choose the path shape. Here every path starts with the organization name: `/peoplebank/<service>/...`.

| | Default routes | Custom routes |
|---|---|---|
| **Path shape** | `/<service>/<api path>` | `/peoplebank/<service>/<api path>` |
| **Who builds them** | The gateway, from Eureka | You, in code or YAML |
| **Route ID** | Generated | Your own |
| **Control** | Little | Full: any path, any filters |

Add a `@Bean` method that returns a `RouteLocator`:

```java
@Bean
public RouteLocator peopleBankRouteConfig(RouteLocatorBuilder builder) {
    return builder.routes()
        .route("accounts_route", p -> p
            .path("/peoplebank/accounts/**")
            .filters(f -> f
                .rewritePath("/peoplebank/accounts/(?<segment>.*)", "/${segment}"))
            .uri("lb://ACCOUNTS"))
        .route("loans_route", p -> p
            .path("/peoplebank/loans/**")
            .filters(f -> f
                .rewritePath("/peoplebank/loans/(?<segment>.*)", "/${segment}"))
            .uri("lb://LOANS"))
        .route("cards_route", p -> p
            .path("/peoplebank/cards/**")
            .filters(f -> f
                .rewritePath("/peoplebank/cards/(?<segment>.*)", "/${segment}"))
            .uri("lb://CARDS"))
        .build();
}
```

| Call | Meaning |
|---|---|
| `builder.routes()` | Starts a list of routes |
| `.route("accounts_route", p -> ...)` | One route. `p` is a `PredicateSpec` |
| `p.path(...)` | The path predicate. `**` matches anything after the prefix |
| `.filters(f -> ...)` | The filters. `f` is a `GatewayFilterSpec`. Chain as many as you need |
| `.uri("lb://ACCOUNTS")` | Where to send it |
| `.build()` | Creates the `RouteLocator`. Call it once, after the last route |

- 💡 The method name can be anything. Spring cares about `@Bean` and the return type.
- 🏷️ The route ID is optional. Without it the gateway makes a random ID. A readable ID makes the actuator output easier to read.
- ✅ The services need **no code change**. They still get `/api/...`.

---

</details>

---

4. **🔍 How does the `rewritePath` regex work? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```java
.rewritePath("/peoplebank/accounts/(?<segment>.*)", "/${segment}")
```

`rewritePath` takes two arguments: a Java **regex** for the old path, and the **replacement**.

| Part | Meaning |
|---|---|
| `/peoplebank/accounts/` | Fixed text. The path must start with exactly this |
| `.*` | Zero or more of any character |
| `(?<segment> ... )` | A **named capturing group**. It saves the matched text as `segment` |
| `/${segment}` | The new path: a `/`, then the saved text |

| Incoming path | `segment` | Path sent to accounts |
|---|---|---|
| `/peoplebank/accounts/api/create` | `api/create` | `/api/create` |
| `/peoplebank/accounts/api/fetch` | `api/fetch` | `/api/fetch` |
| `/peoplebank/accounts/` | (empty) | `/` |

- 🔗 The query string is not part of the path. `?mobileNumber=...` passes through unchanged.
- 🔁 The default routes do the same job. Their `RewritePath` uses a group called `remaining`.

⚠️ **Caution:** in **YAML**, write `/$\{segment}`, not `/${segment}`. Spring reads `${...}` in YAML as a property placeholder. The backslash stops that. In Java code, `${segment}` is fine.

---

</details>

---

5. **🔗 What does `lb://ACCOUNTS` mean, and how does the gateway find an instance? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Part | Meaning |
|---|---|
| `lb://` | Use **client-side load balancing** with **Spring Cloud LoadBalancer** |
| `ACCOUNTS` | The service name as registered in Eureka |

How it works:

1. 📨 The gateway hands the request to Spring Cloud LoadBalancer.
2. 📖 LoadBalancer reads the instances of `ACCOUNTS` from the Eureka registry (the local cached copy).
3. 🎯 It picks one instance. The gateway forwards the request to its host and port.

⚠️ **Caution:** write the name the way the Eureka dashboard shows it: `ACCOUNTS`, `LOANS`, `CARDS`. The name in the URI must match the Eureka name.

💡 **Key Insight:** with `lb://`, there is no fixed host or port in the gateway. You can add or remove instances, and the gateway follows Eureka.

<details>
<summary><strong>🤔 Doubt: Can a route use a fixed URL instead of `lb://`?</strong></summary>

Yes. A route URI can be a plain address such as `http://localhost:8080`. Then the gateway always calls that one address. There is no load balancing and no discovery. Use `lb://` when the service is registered in a service registry.

---

</details>
<br/>

---

</details>

---

6. **🚫 After adding custom routes, why turn off the default routes? Do you still need Eureka? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

With the locator still on, `/actuator/gateway/routes` shows **both** kinds of route. So `/accounts/api/fetch` **and** `/peoplebank/accounts/api/fetch` both work. Two styles for one API confuse clients. Keep one.

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          discovery:
            locator:
              enabled: false
```

| Request path | Locator on | Locator off |
|---|---|---|
| `/peoplebank/accounts/api/create` | ✅ Works | ✅ Works |
| `/accounts/api/create` | ✅ Works | ❌️ 404 |

🔑 **Key Point:** **Eureka is still needed.** `enabled: false` only stops the automatic **route creation**. `lb://ACCOUNTS` still asks Eureka for the instances.

🛠️ **Check the routes** at any time:

```bash
curl http://localhost:8072/actuator/gateway/routes
```

Each entry shows `route_id`, `predicate`, `filters`, `uri` and `order`. It needs `management.endpoint.gateway.access: unrestricted`.

📝 **Note:** with only custom routes there is no route to the gateway itself. That is expected. A gateway should hold no business APIs.

---

</details>

---

7. **⚖️ Should you define routes in Java or in YAML? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Both work. The same accounts route in YAML:

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: accounts_route
              uri: lb://ACCOUNTS
              predicates:
                - Path=/peoplebank/accounts/**
              filters:
                - RewritePath=/peoplebank/accounts/(?<segment>.*), /$\{segment}
```

| | Java (`RouteLocator` bean) | YAML (`application.yml`) |
|---|---|---|
| **Style** | Fluent Java API | Short text config |
| **Logic** | ✅ Conditions, helper methods, any Java code | ❌️ Fixed values only |
| **Many routes and filters** | ✅ Easy | ⚠️ Gets hard to read |
| **Change without a rebuild** | ❌️ Needs a rebuild | ✅ Can come from the Config Server |
| **Course advice** | **Preferred** | Fine for simple cases |

💡 **Pro Tip:** the YAML names (`Path`, `RewritePath`, `AddResponseHeader`) map to Java methods with the same names (`path`, `rewritePath`, `addResponseHeader`). The reference docs usually show YAML. Translate it.

---

</details>

---

<a id="cross-cutting"></a>

## 4. Cross-Cutting Concerns & Global Filters

1. **🌐 What is the difference between a global filter and a route filter? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Global filter | Route (gateway) filter |
|---|---|---|
| **Runs for** | **Every** request that hits the gateway | Only the route it is attached to |
| **How to define** | A bean of type `GlobalFilter` | In the route: `.filters(f -> f.rewritePath(...))` or `filters:` in YAML |
| **Example** | Correlation ID filters (`RequestTraceFilter`, `ResponseTraceFilter`) | `RewritePath`, `AddResponseHeader` on the accounts route |
| **Good for** | Cross-cutting concerns: tracing, logging, auditing | Route-specific changes |

Two ways to write a global filter:

1. 🧱 A class that `implements GlobalFilter`, marked `@Component`.
2. 🫘 A `@Bean` method of type `GlobalFilter` (a lambda) inside a `@Configuration` class.

🔢 **Order:** `@Order(1)` on a filter sets its run order. A **lower** number runs **earlier**.

⚠️ **Caution:** the gateway only finds filters that are **Spring beans**. Forget `@Component` (or `@Bean`) and the filter never runs, with no error.

---

</details>

---

2. **🔖 What is a correlation ID, and why create it at the gateway? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **correlation ID** is one random ID per client request. Every service logs it. Then you can find **one** request across many log files.

Example: `GET /api/fetchCustomerDetails` goes from the gateway to accounts, and accounts calls loans and cards. That is four log files.

```mermaid
flowchart LR
    C["Client"] -->|"no ID"| G["gatewayserver<br/>8072<br/>creates the ID"]
    G -->|"peoplebank-correlation-id"| A["accounts<br/>8080"]
    A -->|"same header<br/>(HTTP client)"| L["loans<br/>8090"]
    A -->|"same header<br/>(HTTP client)"| K["cards<br/>9000"]
    G -.->|"ID in the<br/>response header"| C

    classDef edge fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef client fill:#D97706,stroke:#D97706,color:#fff
    class G edge
    class A,L,K svc
    class C client
```

1. 🆔 The gateway creates a UUID and puts it in the request header `peoplebank-correlation-id`.
2. 📝 Each service reads the header, logs it, and sends it on to the next service.
3. ↩️ The gateway also puts the ID in the **response** header, so the client knows it.

**Why at the gateway?** It is the one place every external request passes. So every request gets an ID, and no service has to create one.

| Logs that contain the ID | What it tells you |
|---|---|
| gateway, accounts, loans, cards | The request reached every service. Look for a logic bug |
| gateway, accounts, loans — **not** cards | The call from accounts to cards failed |
| gateway only | It failed in the gateway or on the way to accounts |

🎯 **Interview Tip:** "The client sends the ID with the support ticket. We search all logs for it and see exactly where the request stopped."

---

</details>

---

3. **➡️ How do you write a pre-filter that adds the correlation ID to the request? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```java
@Order(1)
@Component
public class RequestTraceFilter implements GlobalFilter {

    private static final Logger logger = LoggerFactory.getLogger(RequestTraceFilter.class);

    private final FilterUtility filterUtility;

    public RequestTraceFilter(FilterUtility filterUtility) {
        this.filterUtility = filterUtility;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        HttpHeaders requestHeaders = exchange.getRequest().getHeaders();
        if (filterUtility.getCorrelationId(requestHeaders) != null) {
            logger.debug("peoplebank-correlation-id found in RequestTraceFilter : {}",
                    filterUtility.getCorrelationId(requestHeaders));
        } else {
            String correlationId = UUID.randomUUID().toString();
            exchange = filterUtility.setCorrelationId(exchange, correlationId);
            logger.debug("peoplebank-correlation-id generated in RequestTraceFilter : {}", correlationId);
        }
        return chain.filter(exchange);
    }
}
```

`FilterUtility` (a `@Component` in `com.knowprogram.gatewayserver.filters`) holds the header name and adds the header:

```java
public ServerWebExchange setRequestHeader(ServerWebExchange exchange, String name, String value) {
    return exchange.mutate()
            .request(exchange.getRequest()
                    .mutate()
                    .header(name, value)
                    .build())
            .build();
}
```

| Type | Meaning |
|---|---|
| `ServerWebExchange` | Holds the current request **and** response |
| `GatewayFilterChain` | The filters still to run. `chain.filter(exchange)` calls the next one |
| `Mono<Void>` | A reactive result meaning "finished, no value" |

- 🔁 **Keep an existing ID.** A request can pass through the gateway more than once. A new ID would break the link in the logs.
- ⚠️ **The request is read-only.** Call `mutate()`, add the header, `build()`, and use the **new** exchange.
- ⚠️ **Pass the new exchange on:** `return chain.filter(exchange)`. Pass the old one and the services never see the header. Forget the `return` and the request stops here.

---

</details>

---

4. **⬅️ How do you write a post-filter that runs after the service responds? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Put the code inside `chain.filter(exchange).then(...)`. This example also shows the second way to write a global filter: a `@Bean` in a `@Configuration` class.

```java
@Configuration
public class ResponseTraceFilter {

    private static final Logger logger = LoggerFactory.getLogger(ResponseTraceFilter.class);

    private final FilterUtility filterUtility;

    public ResponseTraceFilter(FilterUtility filterUtility) {
        this.filterUtility = filterUtility;
    }

    @Bean
    public GlobalFilter postGlobalFilter() {
        return (exchange, chain) -> {
            return chain.filter(exchange).then(Mono.fromRunnable(() -> {
                HttpHeaders requestHeaders = exchange.getRequest().getHeaders();
                String correlationId = filterUtility.getCorrelationId(requestHeaders);
                logger.debug("Updated the correlation id to the outbound headers: {}", correlationId);
                exchange.getResponse()
                        .getHeaders()
                        .add(FilterUtility.CORRELATION_ID, correlationId);
            }));
        };
    }
}
```

| Part | Why |
|---|---|
| `chain.filter(exchange)` | Runs the rest of the chain. The request goes to the service |
| `.then(...)` | Runs the code **only after** the service has answered |
| `Mono.fromRunnable(...)` | Wraps plain code (no return value) as a `Mono` |
| `exchange.getResponse().getHeaders().add(...)` | Adds the ID to the response for the client |

| | Pre-filter | Post-filter |
|---|---|---|
| **Where the code goes** | Before `return chain.filter(exchange)` | Inside `chain.filter(exchange).then(...)` |
| **Works on** | The request | The response |
| **Example** | `RequestTraceFilter` | `ResponseTraceFilter` |

💡 **Key Insight:** in reactive code, a line written after `chain.filter(exchange)` does **not** wait for the response. Only `.then(...)` does.

---

</details>

---

5. **🔗 How does the correlation ID travel through accounts, loans and cards, and what replaces this manual code later? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Each service must **read** the header, **log** it, and **pass it on**. The notes change only `GET /api/fetchCustomerDetails`, because it is the one call that goes through all three services. (These service changes are not in this branch yet. They come with the gateway.)

| Step | Where | What happens |
|---|---|---|
| 1 | gateway `RequestTraceFilter` | Creates the ID and adds the request header |
| 2 | accounts `CustomerController` | `@RequestHeader("peoplebank-correlation-id")`, logs it, passes it to the service |
| 3 | accounts `CustomerServiceImpl` | Passes it to both HTTP service clients |
| 4 | `LoansClient`, `CardsClient` | `@RequestHeader` as the first parameter. The client sends it as an HTTP header |
| 5 | loans / cards controllers | Read the header and log it |
| 6 | gateway `ResponseTraceFilter` | Copies the ID into the response header |

```java
@HttpExchange("/api")
public interface LoansClient {

    @GetExchange(value = "/fetch", accept = "application/json")
    ResponseEntity<LoansDto> fetchLoanDetails(
            @RequestHeader("peoplebank-correlation-id") String correlationId,
            @RequestParam String mobileNumber);
}
```

- 📜 An HTTP service client is a **contract**. The loans and cards controllers must accept the same header.
- ⚠️ `@RequestHeader` is **required** by default. A direct call to 8080 without the header gets `400 Bad Request`.
- 🔍 DEBUG logs need `logging.level.com.knowprogram.<service>: DEBUG`. A wrong package name gives **no error**, just no logs.

❌️ **Limits of the manual way:**

- Every API needs a new parameter in controller, service and HTTP service client.
- One missing `@RequestHeader` breaks the chain.
- Only an ID, no timing per service.

✅ **Later:** **Micrometer Tracing** with **OpenTelemetry** creates and passes a trace ID and span ID **automatically**. It adds them to every log line and sends timing data to a tool such as Grafana Tempo.

🎯 **Interview Tip:** "I built it by hand to learn the idea: create an ID at the edge, pass it in a header, log it everywhere. In production I would use Micrometer Tracing with OpenTelemetry."

---

</details>

---

6. **🕐 A route adds `X-Response-Time` with `LocalDateTime.now()`, but every response shows the same time. Why? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```java
.filters(f -> f
    .rewritePath("/peoplebank/accounts/(?<segment>.*)", "/${segment}")
    .addResponseHeader("X-Response-Time", LocalDateTime.now().toString()))
```

`LocalDateTime.now().toString()` runs **once**, when Spring builds the `RouteLocator` bean at startup. `addResponseHeader` stores that one fixed string. So every response gets the **gateway's start time**, not the response time.

| What you expect | What happens |
|---|---|
| A new time on each response | ❌️ The same value on every response |
| The clock read per request | The clock read once, at startup |

✅ **Fix:** write a custom filter (for example a `GlobalFilter`) that reads the clock **inside** `filter(...)`, so it runs on each request.

💡 **Key Insight:** the route builder code is **configuration**. It runs once. Only code inside a filter's `filter(...)` method runs per request.

---

</details>

---

<a id="patterns-docker"></a>

## 5. Gateway Patterns & Docker Compose

1. **🔀 What are the Gateway Routing and Gateway Offloading patterns? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Pattern | The gateway... | In our design |
|---|---|---|
| 🔀 **Gateway Routing** | Sends each request to the right service by **path**, **header** or **query parameter** | `/peoplebank/accounts/**` → accounts, `/peoplebank/loans/**` → loans, `/peoplebank/cards/**` → cards, found through Eureka |
| 🧹 **Gateway Offloading** | Takes over **cross-cutting concerns** from the services | The correlation ID filters. Later: security and resilience |

What can move to the gateway, and what must stay:

| Can move to the gateway | Must stay in the service |
|---|---|
| Security (authentication, token checks) | Business rules |
| Rate limiting, caching | Database access |
| Logging, monitoring, auditing, tracing | Validation of business data |
| SSL termination, load balancing | |

- 💡 Routing lets you move or split a service with **no change** in the clients. Only the route changes.
- ⚠️ **Never** move business logic into the gateway. If the gateway knows how to open an account, you have built a new monolith in front of your microservices.

---

</details>

---

2. **🧩 What is the Gateway Aggregation (Composition) pattern, and when should you use it? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

One screen often needs data from **several** services. Example: a bank home page shows one customer's account, loans and cards. Three ways to build it:

| Way | How | Problem |
|---|---|---|
| 1. Client calls each service | 3 calls from the browser or phone | Many round trips. Slow on mobile networks |
| 2. One service calls the others | Client calls accounts. Accounts calls loans and cards and joins the data | Accounts now depends on loans and cards |
| 3. **Gateway calls the services** | Client makes **one** call. The gateway calls 3 services and joins the data | More logic in the gateway |

Way 3 is **Gateway Aggregation** (also called **Gateway Composition**).

✅ **Use it when:**

- 📱 The client is slow or far away (mobile), so fewer round trips matter.
- 🔗 The combined data is only a **join** of responses, with no business rule.

⚠️ **Caution:** if the join needs business rules, put it in a service, not the gateway.

📝 **Note:** the course uses way 2. `GET /api/fetchCustomerDetails` in accounts calls loans and cards with `LoansClient` and `CardsClient`. So the aggregation lives in a service, not in the gateway.

---

</details>

---

3. **📱 What is the Backend for Frontend (BFF) pattern? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**BFF** means **one gateway per type of client**: a web gateway, a mobile gateway, maybe a tablet gateway.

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

**Why?** Different clients need different responses:

| Client | What it may need |
|---|---|
| 🖥️ Web | A full response: transaction list, images, all details. Large screen |
| 📱 Mobile | A small response: a summary and transactions, no images, maybe compressed. Small screen, slow network |

The services return the **same** response to every gateway. Each BFF shapes it for its own client: it removes fields, adds a summary, or compresses it.

⚠️ **Trade-off:** each extra gateway is one more app to build, deploy and monitor. For a small system with one client, one gateway is enough.

---

</details>

---

4. **🗺️ Which gateway pattern do you use when? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Pattern | The gateway... | Use it when |
|---|---|---|
| API Gateway | Is the single entry point | You have more than a few services and external clients |
| Gateway Routing | Sends each request to the right service | Always. This is the basic job of a gateway |
| Gateway Offloading | Handles security, rate limiting, tracing, logging | Many services repeat the same cross-cutting code |
| Gateway Aggregation | Calls several services and returns one response | A screen needs data from several services, and round trips are costly |
| Backend for Frontend | Exists once per client type | Web and mobile need very different responses |

One gateway often does several jobs at once. The `gatewayserver` in the notes follows the first three. It does not aggregate, and there is only one gateway (no BFF).

🎯 **Interview Tip:** "Routing and offloading are what almost every gateway does. Aggregation and BFF are choices. I use aggregation only for a pure join of data, and BFF only when clients really need different responses."

---

</details>

---

5. **🐳 How do you run the gateway in Docker Compose so that it starts last? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The gateway needs accounts, loans and cards to be up. Compose controls the order with `depends_on` and `condition: service_healthy`.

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

An arrow means "must be healthy before". The steps:

| Step | Change |
|---|---|
| 1 | Turn on health probes in accounts, loans and cards (`readiness-state`, `liveness-state`, `endpoint.health.probes.enabled: true`) |
| 2 | Add a Compose `healthcheck` to each, on `/actuator/health/readiness`, with **its own port** |
| 3 | Add `gatewayserver` to the build scripts and build its image with Jib |
| 4 | Add the `gatewayserver` service to `compose.yml` |

```yaml
    gatewayserver:
        image: "vikas9dev/gatewayserver:${IMAGE_TAG:-s8}"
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

- 🔗 No `configserver` or `eurekaserver` in `depends_on`. accounts, loans and cards already wait for both.
- 🚫 No healthcheck on the gateway. Nothing waits for it.
- 🏷️ The tag `s8` is today's tag. The notes say a new tag is picked when the gateway is added, and then it must be the same in all six `pom.xml` files and the `.env` files.

⚠️ **Caution:** without `probes.enabled: true`, `/actuator/health/readiness` returns **404**. The service stays "unhealthy" and the gateway **never starts**. The same happens if you copy the healthcheck and forget to change the port.

🛠️ **Test:** call only `http://localhost:8072/peoplebank/...`. Then `docker compose --env-file qa.env logs | grep <correlation-id>` shows the ID in gateway, accounts, loans and cards.

---

</details>

---

6. **🩺 The gateway returns 503 or 404 for a route that should work. What do you check? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Symptom | Likely cause | Fix |
|---|---|---|
| **503** on the first calls after start | The services just registered. The gateway has not fetched the new registry yet, so `lb://` finds no instance | Wait a few seconds and retry. Start the gateway **last** |
| **404** from the gateway | No route matches the path | Check `GET /actuator/gateway/routes`. Check the prefix (`/peoplebank/...`) and the case (`/accounts` vs `/ACCOUNTS`) |
| **404** for old paths like `/accounts/api/...` | The discovery locator is off | Expected. Use the custom path |
| Routes from an old tutorial do nothing | Old property prefix | Use `spring.cloud.gateway.server.webflux.*` (Spring Cloud 2025.0) |
| **503** on one route only, all the time | The name in `lb://` does not match the Eureka name, so no instance is found | Use the Eureka name: `lb://ACCOUNTS` |
| **400** from a service | `@RequestHeader` is required, and the header is missing | Call through the gateway, or add the header by hand |

💡 **Pro Tip:** a **404 with a body from the service** (for example "no loan found") means routing **works**. The service itself answered. A 404 with no route match comes from the gateway.

---

</details>

---
