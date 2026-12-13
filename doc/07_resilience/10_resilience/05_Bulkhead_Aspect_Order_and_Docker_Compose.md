# Bulkhead, Aspect Order and Docker Compose

> [!NOTE]  
> 📖 **CONCEPT + PROCESS** — the bulkhead pattern, the order of Resilience4j annotations on one method, then the steps to run the whole chapter in Docker Compose.  
> ⬅️ Previous: [Rate Limiter Pattern](04_Rate_Limiter_Pattern.md)  
> ➡️ Next: [Observability: Logs, Metrics and Traces](../../08_observability_and_monitoring/11_observability_and_monitoring/01_Observability_Logs_Metrics_and_Traces.md)

> 💡 **What the repo has.** Like the course's final code, the repo has `@Bulkhead` on the cards build-info API (section 3). Sections 5–8 show the real files: the image tag `s10`, the `redis` service and the gateway changes in `docker-compose/compose.yml`.

## Contents

1. [The Bulkhead Pattern](#1--the-bulkhead-pattern)
2. [Bulkhead vs Rate Limiter](#2--bulkhead-vs-rate-limiter)
3. [The Bulkhead Annotation in Cards](#3--the-bulkhead-annotation-in-cards)
4. [Aspect Order When Patterns Stack](#4--aspect-order-when-patterns-stack)
5. [Plan: the Whole Chapter in Docker Compose](#5--plan-the-whole-chapter-in-docker-compose)
6. [Image Tag s10 and the Build](#6--image-tag-s10-and-the-build)
7. [The redis Service and the Gateway Changes](#7--the-redis-service-and-the-gateway-changes)
8. [Run and Test the Patterns](#8--run-and-test-the-patterns)
9. [Course vs Repo](#9--course-vs-repo)
10. [Key Takeaways](#10--key-takeaways)

---

## 1. 🚢 The Bulkhead Pattern

The name comes from ships. A **bulkhead** is a wall inside a ship. It splits the ship into separate compartments.

- If one compartment fills with water, the water does not spread to the others.
- The rest of the ship stays dry, and the ship stays stable.
- This is why the Titanic did not sink at once after it hit the iceberg. The water needed time to move from one compartment to the next.

![Side plan of the Titanic. Red vertical lines mark the bulkheads that split the hull into compartments A to P. Green marks show where the iceberg damaged the front compartments](img/05-titanic-bulkheads.png)

> 🖼️ *The Titanic's hull, split by bulkheads (red lines) into compartments. The iceberg damaged only the front compartments (green marks). The bulkheads slowed the water, so the ship stayed afloat for over two hours.* Source: [Titanic side plan annotated English](https://commons.wikimedia.org/wiki/File:Titanic_side_plan_annotated_English.png), Wikimedia Commons · License: Public domain

The software pattern uses the same idea. You **isolate** the parts of a system. A failure or a heavy load in one part then cannot bring down the whole system. The other parts keep working.

### The problem it solves

Take the accounts microservice with two REST APIs (Application Programming Interfaces):

| API | Work it does |
|---|---|
| `myAccount` | Simple. Reads only accounts data. Fast |
| `myCustomerDetails` | Heavy. Calls loans and cards too. Slow, and it uses more resources |

Both APIs share **one pool of threads** in the server.

- **Without a bulkhead:** many slow `myCustomerDetails` calls can take every thread. Then a call to `myAccount` finds no free thread. A simple, fast API stops working because of a slow one.
- **With a bulkhead:** each API gets its own **limit** (a fixed slice of the pool). `myCustomerDetails` can use only its own slice. `myAccount` always has threads left.

```mermaid
flowchart LR
    C["Clients"] --> A["myAccount<br/>own limit"]
    C --> D["myCustomerDetails<br/>own limit"]
    A --> P1["Slice 1<br/>always free for myAccount"]
    D --> P2["Slice 2<br/>full under heavy load"]
    D -.->|"over its limit"| X["Rejected<br/>or fallback"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef api fill:#0891B2,stroke:#0891B2,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef busy fill:#D97706,stroke:#D97706,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class C client
    class A,D api
    class P1 ok
    class P2 busy
    class X bad
```

In one line: **a bulkhead puts a resource boundary around each API, so one slow API cannot use all the threads.**

### Two kinds of bulkhead in Resilience4j

| Kind | How it limits | Main settings |
|---|---|---|
| Semaphore (the default) | Counts the calls that run at the same moment, on the caller's own thread | `maxConcurrentCalls`, `maxWaitDuration` |
| Thread pool | Runs the calls on a separate, fixed thread pool | `maxThreadPoolSize`, `coreThreadPoolSize`, `queueCapacity` |

The course demo uses the semaphore kind. The thread-pool kind needs an asynchronous method (it returns a `CompletableFuture`).

> ⚠️ **Spring Cloud Gateway has no built-in bulkhead.** The gateway gives us a circuit breaker, retry and a rate limiter as route filters, but not a bulkhead. You add a bulkhead inside a service, with the Resilience4j `@Bulkhead` annotation.

---

## 2. ⚖️ Bulkhead vs Rate Limiter

People often mix up these two. They limit different things.

| | Rate limiter | Bulkhead |
|---|---|---|
| Controls | **Rate**: how many requests in a **time window** | **Concurrency**: how many requests run **at the same moment** |
| Example limit | 1 request every 5 seconds | 2 calls at the same time |
| Cares about time? | Yes. It counts requests over time | No. It only counts calls that run right now |

Two examples show the difference:

- **Rate limiter, 1 request per 5 seconds.** You can send 1 request every 5 seconds forever. You are never blocked.
- **Bulkhead, 2 concurrent calls.** You can send thousands of requests in an hour with no problem. But if 3 arrive at the **same instant**, only 2 run. The third is rejected.

> 💡 Rate limiter = requests per unit of time. Bulkhead = requests at one instant.

---

## 3. 🧪 The Bulkhead Annotation in Cards

> 💡 The course adds this to the cards microservice and keeps it in its final code. The repo does the same: see `cards/pom.xml`, `CardsController` and the cards `application.yml`.

### Step 1 — Dependencies (cards `pom.xml`)

Cards gets two dependencies. The Spring Cloud BOM (bill of materials) sets the version (Resilience4j 2.4.0), so none is written here:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-circuitbreaker-resilience4j</artifactId>
</dependency>
<!-- @Bulkhead needs this module; the starter above does not bring it. -->
<dependency>
    <groupId>io.github.resilience4j</groupId>
    <artifactId>resilience4j-bulkhead</artifactId>
</dependency>
```

> 💡 **Course vs repo:** the course pins `<version>2.3.0</version>` on `resilience4j-bulkhead`. The repo leaves it out, so it gets 2.4.0, the same version as the other Resilience4j modules.

| Dependency | Why |
|---|---|
| `spring-cloud-starter-circuitbreaker-resilience4j` | Brings the Resilience4j annotations, such as `@Bulkhead` |
| `resilience4j-bulkhead` | Brings the bulkhead feature itself |

### Step 2 — The annotation and the fallback (cards controller)

`@Bulkhead` goes on the build-info method. It adds a 6-second sleep on purpose. A slow call makes the limit easy to reach.

```java
// Bulkhead: at most 2 calls run at the same time (see resilience4j.bulkhead in application.yml).
// A 3rd concurrent call does not wait; it gets getBuildInfoFallback() at once.
@Bulkhead(name = "getBuildInfo", fallbackMethod = "getBuildInfoFallback")
@GetMapping("/build-info")
public ResponseEntity<String> getBuildVersion() throws InterruptedException {
    logger.debug("getBuildVersion() method invoked");
    Thread.sleep(6000); // Like the course: a slow call, so the limit of 2 is easy to reach in a demo.
    return ResponseEntity
        .status(HttpStatus.OK)
        // Old code: .body(buildVersion);
        .body(environment.getProperty("build.version", "unknown"));
}

public ResponseEntity<String> getBuildInfoFallback(Throwable throwable) {
    logger.debug("getBuildInfoFallback() method invoked");
    return ResponseEntity
        .status(HttpStatus.OK)
        .body("GetBuildInfo API Fallback - Too many concurrent requests, please try again later!!!");
}
```

| Part | Why |
|---|---|
| `io.github.resilience4j.bulkhead.annotation.Bulkhead` | The import for `@Bulkhead` |
| `name` | The bulkhead instance name. Here it takes the `default` config |
| `fallbackMethod` | Runs when the bulkhead rejects a call. The client gets a friendly message, not an error |
| `throws InterruptedException` | Needed because of `Thread.sleep` |

### Step 3 — The config (cards `application.yml`)

```yaml
resilience4j.bulkhead:
  configs:
    default:
      maxConcurrentCalls: 2  # at most 2 calls at the same time
      maxWaitDuration: 1     # a 3rd call waits only 1 ms, then gets the fallback
```

| Property | Meaning |
|---|---|
| `maxConcurrentCalls: 2` | Only 2 calls to this method can run at the same moment |
| `maxWaitDuration: 1` (ms) | How long a new call waits for a free slot. After that it goes to the fallback |

> 💡 1 ms is very low on purpose, to make the demo easy. A real application waits longer, for example 100 ms or more.

### The demo result

The course opens the build-info request in **3 Postman tabs** and clicks Send in each, very fast.

| Tab | Result |
|---|---|
| 1st | After 6 seconds: the build version (`1.0` in the course) |
| 2nd | After 6 seconds: the build version |
| 3rd | **At once:** the fallback message. Both slots were busy |

The order of the tabs does not matter. The **third** call that arrives while two run gets the fallback.

A live test of this repo sent **4** calls to `http://localhost:9000/api/build-info` at the same time. 2 calls answered after about 6.04 s. The other 2 got the fallback message after 0.04 s.

> ⚠️ If you try this through the gateway, the cards route has a rate limiter (1 request per second per user). It can answer **429** before the bulkhead even sees the call. Call cards directly on port 9000 for this demo.

### Watch the events in Actuator

Open `/actuator/bulkheadevents` on cards. You see one event per call:

| Event | When |
|---|---|
| Call permitted | The bulkhead let the call in |
| Call finished | The call ended |
| Call rejected | No free slot. The fallback ran |

> 🎯 **Interview Tip:** "If one API can eat all the threads and make the other APIs suffer, I put a bulkhead on it. I add it in the service with `@Bulkhead`, because Spring Cloud Gateway has no bulkhead filter."

---

## 4. 🧅 Aspect Order When Patterns Stack

Until now we used one pattern per method. Complex logic may need **several** annotations on one method, for example `@Retry` and `@CircuitBreaker` together. Then a question comes up: **in what order does Resilience4j apply them?**

Each annotation is an **aspect** (from AOP, Aspect-Oriented Programming). Each aspect is a layer that wraps the method.

### The default order

The Resilience4j docs (Getting Started → Spring Boot → "Aspect order") give the default order:

```text
Retry ( CircuitBreaker ( RateLimiter ( TimeLimiter ( Bulkhead ( Function ) ) ) ) )
```

Read it from the outside in. A call goes through Retry first, then CircuitBreaker, RateLimiter, TimeLimiter and Bulkhead. Only then does it reach your method.

```mermaid
flowchart TB
    subgraph R["Retry — outer layer"]
        subgraph CB["CircuitBreaker"]
            subgraph RL["RateLimiter"]
                subgraph TL["TimeLimiter"]
                    subgraph BH["Bulkhead — inner layer"]
                        F["Your method"]
                    end
                end
            end
        end
    end

    classDef retry fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef cb fill:#2563EB,stroke:#2563EB,color:#fff
    classDef rl fill:#0891B2,stroke:#0891B2,color:#fff
    classDef tl fill:#D97706,stroke:#D97706,color:#fff
    classDef bh fill:#DC2626,stroke:#DC2626,color:#fff
    classDef fn fill:#059669,stroke:#059669,color:#fff
    class R retry
    class CB cb
    class RL rl
    class TL tl
    class BH bh
    class F fn
```

Retry sits on the **very outside**. The docs say "Retry is applied at the end (if needed)". So when the whole chain fails, Retry runs the **whole** chain again.

### Change the order

Most of the time the default order is what you want. To change it, set the `*AspectOrder` properties in `application.yml`. This is the example from the docs:

```yaml
resilience4j:
  circuitbreaker:
    circuitBreakerAspectOrder: 1
  retry:
    retryAspectOrder: 2
```

The docs say this example makes the CircuitBreaker start **after Retry has finished its work**.

How to read the numbers:

| What | Detail |
|---|---|
| The docs and the course | "Higher value = higher priority" |
| What Spring really does | Spring sorts the aspects by order value. The **smaller** value is the **outer** layer. So a higher value puts the aspect **closer to your method** |
| The defaults (from the `resilience4j-spring6` source) | Retry `LOWEST_PRECEDENCE - 5`, CircuitBreaker `- 4`, RateLimiter `- 3`, TimeLimiter `- 2`, Bulkhead `- 1`. Retry has the smallest value, so it is the outer layer |
| The example above | Retry `2` > CircuitBreaker `1`. Now CircuitBreaker is the outer layer. Retry makes all its attempts inside it. The circuit breaker sees only the final result |

> ⚠️ **Do not stack every pattern on one method.** The course calls it over-engineering. Untested combinations can surprise you in production. Use only the patterns that the API really needs, and test the combination.

> 🎯 **Interview Tip:** "By default Retry is the outer layer and Bulkhead the inner one: Retry, CircuitBreaker, RateLimiter, TimeLimiter, Bulkhead, then the method. I can change it with properties such as `retryAspectOrder` and `circuitBreakerAspectOrder`. In practice I keep the default and use as few patterns as I can."

---

## 5. 🐳 Plan: the Whole Chapter in Docker Compose

Until now we tested every pattern with the apps on our machine. Now we run all of them as Docker containers.

The new part is **Redis**. The gateway's rate limiter on the cards route keeps its buckets in Redis. So Redis must run in Compose too, and the gateway must start after it.

```mermaid
flowchart LR
    CS["configserver<br/>8071"] --> ES["eurekaserver<br/>8070"]
    ES --> S["accounts 8080<br/>loans 8090<br/>cards 9000"]
    S --> G["gatewayserver<br/>8072"]
    R["redis<br/>6379"] --> G

    classDef cfg fill:#2563EB,stroke:#2563EB,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef gw fill:#D97706,stroke:#D97706,color:#fff
    classDef redis fill:#DC2626,stroke:#DC2626,color:#fff
    class CS,ES cfg
    class S svc
    class G gw
    class R redis
```

An arrow means "must be healthy before".

| Step | File | Change |
|---|---|---|
| 1 | All six `pom.xml` files | Image tag `s9` → `s10` |
| 2 | — | Build all images with `./build-scripts/build-images.sh` |
| 3 | `docker-compose/.env`, `qa.env`, `prod.env` | `IMAGE_TAG=s10` |
| 4 | `docker-compose/compose.yml` | `:-s10` defaults, a new `redis` service, gateway `depends_on` redis, `SPRING_DATA_REDIS_*` variables |
| 5 | — | `docker compose up -d` and test through port 8072 |

> ⚠️ **Before you start:** stop every service that runs in your IDE. Also remove the Redis container you started by hand with `docker run` for the rate limiter: `docker rm -f peoplebankredis`. Both use the same ports (6379, 8070–8090, 9000) as the new containers.

---

## 6. 🏷️ Image Tag s10 and the Build

### Step 1 — The tag in every `pom.xml`

This chapter is part 07, and its image tag is `s10`. The Jib `<to>` block is the same in all six `pom.xml` files (configserver, eurekaserver, accounts, loans, cards, gatewayserver):

```xml
<image>vikas9dev/${project.artifactId}:s10</image>
```

### Step 2 — Build all the images

Docker must be running. From the repo root:

```bash
./build-scripts/build-images.sh -p
```

| Flag | Meaning |
|---|---|
| `-p` (or `--parallel`) | Build all services at the same time |
| `--push` | Also push to Docker Hub. Leave it out until the Compose test passes |

On Windows, use `build-scripts\build-images.cmd --parallel`.

After the build, `docker images vikas9dev/*` shows six images with the tag `s10`.

### Step 3 — The tag in the `.env` files

`docker-compose/.env`:

```bash
# Loaded automatically by `docker compose` when you run it from this folder (default profile).
# Safe to commit: local/dev-only values, never real secrets.
COMPOSE_PROJECT_NAME=default
IMAGE_TAG=s10
SPRING_PROFILE=default
```

`qa.env` and `prod.env` change the same line: `IMAGE_TAG=s10`.

> ⚠️ The tag is in three places: the `pom.xml` files, the three `.env` files, and the `:-s10` default in every `image:` line of `compose.yml`. If one place keeps `s9`, Compose runs an old image without the resilience code.

---

## 7. 📝 The redis Service and the Gateway Changes

All changes are in `docker-compose/compose.yml`. `common-config.yml` needs no change.

### Step 1 — The new `redis` service

It is the first service in `compose.yml`:

```yaml
    # Redis keeps the gateway's rate limiter buckets (RedisRateLimiter on the cards route).
    redis:
        image: redis:8
        container_name: redis
        ports:
            - "6379:6379"
        healthcheck:
            test: ["CMD-SHELL", "redis-cli ping | grep PONG"]
            interval: 10s
            timeout: 5s
            retries: 10
            start_period: 10s
        extends:
            file: common-config.yml
            service: network-deploy-service
```

| Line | Why |
|---|---|
| `image: redis:8` | The official Redis image, major version 8 |
| `6379:6379` | The default Redis port |
| `redis-cli ping \| grep PONG` | Redis answers `PONG` to a `ping` when it is ready. `grep` gives exit code 0 only if `PONG` is there |
| `CMD-SHELL` | Runs the test in a shell. The pipe (`\|`) needs a shell |
| `extends: network-deploy-service` | Puts Redis on the `peoplebank` network. No memory limit and no Config Server settings: Redis is not a Spring app |

Because Redis is on the same network, the other containers reach it by its **service name**, `redis`.

### Step 2 — The gateway waits for Redis and gets its address

This is the `gatewayserver` service now:

```yaml
    gatewayserver:
        image: "vikas9dev/gatewayserver:${IMAGE_TAG:-s10}"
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
            redis:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "gatewayserver"
            SPRING_DATA_REDIS_CONNECT-TIMEOUT: 2s
            SPRING_DATA_REDIS_HOST: redis
            SPRING_DATA_REDIS_PORT: 6379
            SPRING_DATA_REDIS_TIMEOUT: 1s
        extends:
            file: common-config.yml
            service: microservice-eureka-config
```

| Change | Why |
|---|---|
| `redis: condition: service_healthy` | The gateway starts only when Redis answers `PONG` |
| `SPRING_DATA_REDIS_HOST: redis` | **The important one.** `application.yml` says `host: localhost`. Inside the gateway container, `localhost` is the gateway container itself, and no Redis runs there. `redis` is the Compose service name, so Docker's network finds the Redis container by it |
| `SPRING_DATA_REDIS_PORT: 6379` | Same as `application.yml` |
| `SPRING_DATA_REDIS_CONNECT-TIMEOUT`, `SPRING_DATA_REDIS_TIMEOUT` | Same values as `application.yml` (`2s`, `1s`). The course says you can leave them out |

This is the matching block in `gatewayserver/src/main/resources/application.yml`. The environment variables override it:

```yaml
  # Redis stores the rate limiter buckets (RedisRateLimiter on the cards route).
  data:
    redis:
      connect-timeout: 2s
      host: localhost
      port: 6379
      timeout: 1s
```

> ⚠️ Without `SPRING_DATA_REDIS_HOST: redis`, the gateway looks for Redis on `localhost`. Every call on the cards route then fails, because the rate limiter cannot reach Redis.

---

## 8. 🚀 Run and Test the Patterns

### Step 1 — Start the stack

```bash
cd docker-compose
docker compose up -d
```

From this folder, Compose reads `.env` by itself (the `default` profile). To use another profile, pass its file, for example `docker compose --env-file prod.env up -d`. The course uses `prod.env`.

> 💡 The flag is `--env-file`, with a dash. The course first types `--env.file` by mistake, and Compose rejects it.

The containers start in this order: redis and configserver, then eurekaserver, then accounts, loans and cards, and the gateway last. Open the Eureka dashboard at `http://localhost:8070`. All services, the gateway too, should be there.

### Step 2 — Rate limiter in accounts (`@RateLimiter`)

Call the Java version API through the gateway:

```bash
curl http://localhost:8072/peoplebank/accounts/api/java-version
```

| Call | Result |
|---|---|
| First call | The `JAVA_HOME` path inside the container |
| Several calls fast, one after another | `Java 25` — the text from `getJavaVersionFallback()` |

The config allows 1 call per 5 seconds (`limitForPeriod: 1`, `limitRefreshPeriod: 5000`). A call over the limit waits up to 1 second, then gets the fallback.

### Step 3 — Rate limiter in the gateway (Redis, cards route)

Send 10 requests, 2 at a time, with the `hey` load tool:

```bash
hey -n 10 -c 2 http://localhost:8072/peoplebank/cards/api/contact-info
```

| Result | Why |
|---|---|
| A few `200` responses | `RedisRateLimiter(1, 1, 1)`: 1 token per second, a bucket of 1 |
| The rest `429 Too Many Requests` | No token left in the bucket |

In the course run in Docker, 2 of the 10 requests got `200`, and the rest got `429`. On the local run in the previous note, it was 1. The exact number depends on timing, because a new token comes every second. There is no `user` header, so every request uses the same `anonymous` bucket.

### Step 4 — Retry and circuit breaker

The course does **not** test these again in Docker. To see them, you must throw exceptions in the code on purpose and rebuild the images. They were tested on the local machine, and they work the same in containers.

If you still want a quick check of the gateway circuit breaker, stop accounts and call it through the gateway:

```bash
docker stop accounts-ms
curl http://localhost:8072/peoplebank/accounts/api/contact-info
docker start accounts-ms
```

The call to accounts fails, so `accountsCircuitBreaker` forwards it to `/contactSupport`. You get the text from `FallbackController`: `An error occurred. Please try after some time or contact support team!!!`

This was tested with the services run as jars, not in Docker: every call returned this text with status `200`. After 10 failed calls, `/actuator/circuitbreakers` showed `accountsCircuitBreaker` as **OPEN**.

### Step 5 — Stop and remove the containers

```bash
docker compose down
```

> ⚠️ If you started with `--env-file prod.env`, pass the same file to `down`. Each `.env` file sets its own `COMPOSE_PROJECT_NAME`.

When all tests pass, push the images: `./build-scripts/build-images.sh -p --push` (needs `docker login`).

---

## 9. 🔁 Course vs Repo

| Topic | Course | This repo |
|---|---|---|
| Bulkhead | Adds `@Bulkhead` and `resilience4j-bulkhead` (pinned 2.3.0) to cards | The same code in cards. The version comes from the BOM (2.4.0) |
| Redis image | `redis` (no version tag) | `redis:8` |
| Compose start | `docker compose --env-file prod.env up -d` | Any of the three files works. This note uses the default `.env` (`docker compose up -d`) |
| Build | macOS `.sh` with the parallel option | Same script: `./build-scripts/build-images.sh -p`. Windows: `build-images.cmd --parallel` |
| Aspect order in the old notes | `instances.<name>.aspect-order`, and the order listed inner to outer | The real properties are `retryAspectOrder`, `circuitBreakerAspectOrder` and so on. The default is Retry outer, Bulkhead inner |

---

## 10. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Why resilience | One slow or failed service must not bring down the others (cascading failure). Fail fast, give a fallback, recover by itself |
| Circuit breaker | Three states: CLOSED, OPEN, HALF_OPEN. Opens when 50% or more of the last 10 calls fail. Stays OPEN for 10 s |
| Circuit breaker in the gateway | `accountsCircuitBreaker` on the accounts route. Fallback `forward:/contactSupport`. Time limit 4 s (`resilience4j.timelimiter` in the gateway YAML) |
| Circuit breaker in accounts | HTTP service clients `LoansClient` and `CardsClient` with `@HttpServiceFallback`. `CustomerServiceImpl` checks for `null` from the fallback |
| HTTP timeouts | Gateway `httpclient`: `connect-timeout: 1000` ms, `response-timeout: 10s`. Without them a slow service can hold a gateway thread forever |
| Retry in the gateway | Loans route: 3 retries, GET only (idempotent), backoff 100 ms → 1000 ms, factor 2 |
| Retry in accounts | `@Retry(name = "getBuildInfo")`: 3 attempts, 500 ms then 1000 ms. Retries `TimeoutException`, ignores `NullPointerException`. Fallback `"0.9"` |
| Rate limiter in the gateway | Cards route: `RedisRateLimiter(1, 1, 1)`, one bucket per `user` header (`anonymous` if missing). Over the limit: `429` |
| Rate limiter in accounts | `@RateLimiter(name = "getJavaVersion")`: 1 call per 5 s, wait up to 1 s. Fallback `"Java 25"` |
| Bulkhead | Limits **concurrent** calls per API, so one slow API cannot use all the threads. `@Bulkhead` in a service only, not in the gateway. Ours is on the cards build-info API |
| Rate limiter vs bulkhead | Rate limiter = requests per time window. Bulkhead = requests at the same instant |
| Aspect order | Default: Retry ( CircuitBreaker ( RateLimiter ( TimeLimiter ( Bulkhead ( method ) ) ) ) ). Change it with `*AspectOrder` properties. Do not stack every pattern |
| Docker Compose | Tag `s10` everywhere. A `redis:8` service with a `PONG` healthcheck. The gateway waits for Redis and uses `SPRING_DATA_REDIS_HOST: redis` |
| Test in Docker | Only through `http://localhost:8072/peoplebank/...`. `Java 25` fallback for accounts, `429` from `hey` for cards |

> 🎯 **Interview Tip:** "I pick the pattern by the problem. Circuit breaker stops calls to a service that keeps failing. Retry handles short, temporary errors, only on idempotent calls. Rate limiter protects a service from too many requests over time. Bulkhead stops one slow API from using all the threads. I put routing-level patterns in the gateway and the rest in the service, and I keep the number of stacked patterns small."
