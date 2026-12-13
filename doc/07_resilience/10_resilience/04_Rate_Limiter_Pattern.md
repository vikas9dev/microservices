# Rate Limiter Pattern

> [!NOTE]  
> 📖 **CONCEPT + PROCESS** — why we limit the request rate, then two ways to build it: a Redis rate limiter in the gateway, and a Resilience4j rate limiter inside accounts.  
> ⬅️ Previous: [Retry Pattern](03_Retry_Pattern.md)  
> ➡️ Next: [Bulkhead, Aspect Order and Docker Compose](05_Bulkhead_Aspect_Order_and_Docker_Compose.md)

> 💡 **The repo has all the code for this note.** The gateway rate limiter is in `gatewayserver/src/main/java/com/knowprogram/gatewayserver/GatewayserverApplication.java` (the `cards_route`, `redisRateLimiter()` and `userKeyResolver()`). The Redis settings are in `gatewayserver/src/main/resources/application.yml`. The accounts rate limiter is on `getJavaVersion()` in `accounts/src/main/java/com/knowprogram/accounts/controller/AccountsController.java`, with its settings in `accounts/src/main/resources/application.yml`.

## Contents

1. [What the Rate Limiter Pattern Is](#1--what-the-rate-limiter-pattern-is)
2. [How to Key the Limit](#2--how-to-key-the-limit)
3. [The Gateway RequestRateLimiter Filter](#3--the-gateway-requestratelimiter-filter)
4. [The Token Bucket Algorithm](#4--the-token-bucket-algorithm)
5. [Step 1 — Gateway: Dependency and Beans](#5--step-1--gateway-dependency-and-beans)
6. [Step 2 — Gateway: Run Redis and Connect to It](#6--step-2--gateway-run-redis-and-connect-to-it)
7. [Step 3 — Gateway: Load Test with hey](#7--step-3--gateway-load-test-with-hey)
8. [Step 4 — Accounts: @RateLimiter with Resilience4j](#8--step-4--accounts-ratelimiter-with-resilience4j)
9. [Gateway Limiter vs Resilience4j Limiter](#9--gateway-limiter-vs-resilience4j-limiter)
10. [Key Takeaways](#10--key-takeaways)

---

## 1. 🧭 What the Rate Limiter Pattern Is

Think of the balloon game at a fair. You pay, and the owner gives you a fixed number of shots, maybe 3 or 5. When the shots are over, you stop. If the owner gave unlimited shots, he would lose money. So he limits your use based on what you paid.

The **rate limiter pattern** does the same for an API (Application Programming Interface). It controls how many requests a client can send to an API or a microservice in a given time.

### Why we need it

Without any limit, one client can send as many requests as it wants. This can cause:

- **Slow performance** for every other user.
- **Resource exhaustion** — CPU, memory, threads or database connections run out.
- A **DoS (Denial of Service) attack** — one bad user sends millions of requests to slow down or stop the system.

A rate limiter gives us:

| Goal | What it means |
|---|---|
| Protect from overload | The service gets only the traffic it was sized for |
| Stop abuse | A bad script or an attacker cannot flood the service |
| Fair use | One heavy user cannot take all the capacity from others |
| Control cost | You pay for infrastructure sized for normal load, not for an attack |

**Example.** You expect 10,000 requests per second. You size the servers for that and set the rate limiter to match. Suddenly you see 1 million requests per second. Most likely someone is abusing the system. The rate limiter rejects the extra requests, and the service stays up.

### What the client gets back

When a client crosses the limit, the server returns:

```text
HTTP/1.1 429 Too Many Requests
```

HTTP (HyperText Transfer Protocol) status **429** tells the client: "I cannot take more requests now. Try again after some seconds or minutes."

---

## 2. 🔑 How to Key the Limit

A limit is always counted **per something**. This "something" is the **key**. Each key gets its own counter.

| Key | Example | When to use it |
|---|---|---|
| User | the logged-in username | Each user gets the same fair share |
| IP (Internet Protocol) address | `203.0.113.10` | No login, but you want to stop one machine from flooding you |
| Session | the session ID | Limit per browser session |
| Tenant | one company in a multi-tenant system | Each customer company gets its own quota |
| Server | the whole service | Protect the total capacity, for all callers together |
| Tier | basic, premium, enterprise | Paid plans get higher limits |

> 💡 The tier key fits subscription plans well. A basic user might get 10 requests per second, a premium user 100, and an enterprise user 1,000.

---

## 3. 🚪 The Gateway RequestRateLimiter Filter

Spring Cloud Gateway has a built-in filter for this: the **RequestRateLimiter GatewayFilter Factory**. It decides if the current request may go on. If not, it returns **429 Too Many Requests** by default.

The filter needs two things:

| Part | Job |
|---|---|
| **`KeyResolver`** | Returns the key for this request: user, IP, session, and so on. You write this logic. |
| **`RateLimiter`** | Counts requests per key and says "allow" or "deny". |

### The KeyResolver

`KeyResolver` is an interface. You give it your own logic.

- Spring Cloud Gateway has a default implementation, `PrincipalNameKeyResolver`. It uses the name of the logged-in user from Spring Security.
- By default, if the resolver finds **no key**, the gateway **denies** the request. A property can change this.
- The docs show a `KeyResolver` bean that reads a query parameter called `user`. Our repo reads a **header** called `user` instead.

### The RateLimiter implementations

| Implementation | Based on | Note |
|---|---|---|
| `RedisRateLimiter` | Redis, token bucket algorithm | Used in this course. More mature. |
| `Bucket4jRateLimiter` | The Bucket4j Java library | Another option |
| Your own class | Your own logic | Implement the `RateLimiter` interface |

**Redis** is a fast in-memory key-value store. Here it stores the token count for each key. The Redis rate limiter is based on work done at **Stripe**. Their blog post [Scaling your API with rate limiters](https://stripe.com/blog/rate-limiters) lists cases where a limiter helps:

- One user's traffic spike hurts the service for everyone else.
- A user runs a broken or bad script that floods the API.
- Low-priority traffic pushes out high-priority traffic.
- Something breaks inside the system, and you must drop low-priority load to stay up.

---

## 4. 🪣 The Token Bucket Algorithm

`RedisRateLimiter` uses the **token bucket** algorithm. Each key (each user, for us) has its own bucket.

```mermaid
flowchart LR
    R["Refill<br/>replenishRate tokens<br/>every second"] --> B["Bucket for one key<br/>max = burstCapacity"]
    Q["Request<br/>costs requestedTokens"] --> D{"Enough tokens<br/>in the bucket?"}
    B --> D
    D -->|"yes: take tokens"| OK["Forward to cards<br/>200 OK"]
    D -->|"no"| NO["Reject<br/>429 Too Many Requests"]

    classDef fill fill:#2563EB,stroke:#2563EB,color:#fff
    classDef bucket fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef check fill:#D97706,stroke:#D97706,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class R,Q fill
    class B bucket
    class D check
    class OK ok
    class NO bad
```

### The three properties

| Property | Meaning | Example |
|---|---|---|
| `replenishRate` | Tokens added to the bucket **each second**. So it is the allowed requests per second. | `100` → 100 tokens every second |
| `burstCapacity` | The **most** tokens the bucket can hold. | `200` → the bucket never holds more than 200 |
| `requestedTokens` | Tokens **one request costs**. Default is `1`. | `60` → each request takes 60 tokens |

**Why `burstCapacity` exists.** Say `replenishRate` is 100 and the user sends nothing. Without a cap, after 10 seconds the bucket holds 1,000 tokens. Later it holds millions. Then the user could fire millions of requests at once. `burstCapacity` stops this. With `replenishRate` 100 and `burstCapacity` 200, the bucket is full after 2 seconds. After that, no more tokens are added until some are used.

### Three common setups

| Goal | `replenishRate` | `burstCapacity` | `requestedTokens` | Result |
|---|---|---|---|---|
| Steady rate | 100 | 100 | 1 | 100 requests per second. Unused tokens are lost. |
| Allow short bursts | 100 | 200 | 1 | Unused tokens carry over, up to 200 at once |
| One request per minute | 1 | 60 | 60 | 1 token per second → 60 tokens in a minute. Each request costs 60. So 1 request per minute. |

> ⚠️ **Never set `burstCapacity` to `0`.** The bucket can never hold a token, so the limiter **blocks every request**.

> 💡 The [docs](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/gatewayfilter-factories/requestratelimiter-factory.html#redis-ratelimiter) show how to set these three values in YAML on a route. This repo sets them in Java, in a `RedisRateLimiter` bean.

---

## 5. 🛠️ Step 1 — Gateway: Dependency and Beans

### Add the Redis dependency

In `gatewayserver/pom.xml`:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis-reactive</artifactId>
</dependency>
```

The gateway is reactive (WebFlux), so it uses the **reactive** Redis starter.

### Add two beans

In `GatewayserverApplication`:

```java
// Token bucket in Redis: replenishRate 1 token per second, burstCapacity 1, each request costs 1 token.
// Over the limit, the gateway answers 429 Too Many Requests.
@Bean
public RedisRateLimiter redisRateLimiter() {
    return new RedisRateLimiter(1, 1, 1);
}

// One bucket per user: the "user" request header, or "anonymous" when it is missing.
@Bean
public KeyResolver userKeyResolver() {
    return exchange -> Mono.justOrEmpty(exchange.getRequest().getHeaders().getFirst("user"))
        .defaultIfEmpty("anonymous");
}
```

| Bean | What it does |
|---|---|
| `RedisRateLimiter(1, 1, 1)` | The arguments are `replenishRate`, `burstCapacity`, `requestedTokens`. One token is added each second. The bucket holds one token at most. One request costs one token. So **each user can send 1 request per second**. |
| `userKeyResolver()` | Reads the `user` header. If the header is missing, `Mono.justOrEmpty(...)` is empty, and `defaultIfEmpty("anonymous")` gives the key `anonymous`. |

Imports used:

```java
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import reactor.core.publisher.Mono;
```

> 💡 **Course vs repo.** The course copies the docs' resolver, which checks the header for `null` with a `? :` expression. The repo does the same job with `Mono.justOrEmpty(...).defaultIfEmpty("anonymous")`. The result is the same: the header value, or `anonymous`.

> 💡 Because of `defaultIfEmpty`, the key is never empty. So the "deny when there is no key" default from section 3 never applies here.

### Apply the filter on the cards route

Each route uses one resilience pattern: accounts has a circuit breaker, loans has retry, and **cards** gets the rate limiter.

```java
.route("cards_route", p -> p
    .path("/peoplebank/cards/**")
    .filters(f -> f
        .rewritePath("/peoplebank/cards/(?<segment>.*)", "/${segment}")
        .addResponseHeader("X-Response-Time", LocalDateTime.now().toString())
        .requestRateLimiter(config -> config
            .setRateLimiter(redisRateLimiter())
            .setKeyResolver(userKeyResolver())))
    .uri("lb://CARDS"))
```

| Call | Meaning |
|---|---|
| `requestRateLimiter(config -> ...)` | Adds the RequestRateLimiter filter to this route |
| `setRateLimiter(redisRateLimiter())` | Uses our `RedisRateLimiter` bean (1, 1, 1) |
| `setKeyResolver(userKeyResolver())` | Uses our header-based `KeyResolver` bean |

Now every request to `/peoplebank/cards/**` must take a token from its user's bucket first.

---

## 6. 🐳 Step 2 — Gateway: Run Redis and Connect to It

The buckets live in Redis. So Redis must run before the gateway can serve the cards route.

### Start Redis in Docker

Make sure Docker Engine is running. Then run:

```bash
docker run -p 6379:6379 --name peoplebankredis -d redis:8
```

| Part | Meaning |
|---|---|
| `-p 6379:6379` | Map port 6379 (the Redis default port) in the container to port 6379 on your machine |
| `--name peoplebankredis` | The container name. You can pick any name. |
| `-d` | Detached mode: run in the background |
| `redis:8` | The Redis image, version 8 (the same tag as in `docker-compose/compose.yml`) |

### Tell the gateway where Redis is

In `gatewayserver/src/main/resources/application.yml`, under `spring`, next to `config` and `cloud`:

```yaml
spring:
  # Redis stores the rate limiter buckets (RedisRateLimiter on the cards route).
  data:
    redis:
      connect-timeout: 2s
      host: localhost
      port: 6379
      timeout: 1s
```

| Property | Value | Meaning |
|---|---|---|
| `spring.data.redis.connect-timeout` | `2s` | Max time to open a connection to Redis |
| `spring.data.redis.host` | `localhost` | Redis runs on this machine (the Docker port is mapped) |
| `spring.data.redis.port` | `6379` | The port from the `docker run` command |
| `spring.data.redis.timeout` | `1s` | Max time to wait for one Redis command |

> ⚠️ Put `data` directly under `spring`, at the same level as `config` and `cloud`. If you put it under `cloud`, Spring does not read it.

> 💡 In Docker Compose the gateway cannot use `localhost` for Redis. `docker-compose/compose.yml` sets `SPRING_DATA_REDIS_HOST: redis` (the service name) instead. The next note covers this.

---

## 7. 🧪 Step 3 — Gateway: Load Test with hey

### Start the services

1. Redis (from Step 2)
2. configserver (8071)
3. eurekaserver (8070)
4. cards (9000) — the rate limiter is only on the cards route
5. gatewayserver (8072) — build and restart it after the changes

### Why a load tool

Our limit is 1 request per second. To see it work, we must send many requests **within one second**. Clicking in Postman is too slow. So we use a small load test tool: **[hey](https://github.com/rakyll/hey)**, the same tool the course uses.

| OS | How to get `hey` |
|---|---|
| Ubuntu / Debian | `sudo apt install hey` |
| macOS | `brew install hey` |
| Windows | Download the Windows binary from the links in the [hey README](https://github.com/rakyll/hey#installation), or `go install github.com/rakyll/hey@latest` if Go is installed |

### Run the test

```bash
hey -n 10 -c 2 http://localhost:8072/peoplebank/cards/api/contact-info
```

| Flag | Meaning |
|---|---|
| `-n 10` | Send 10 requests in total |
| `-c 2` | Concurrency 2: 2 workers send requests at the same time, not one by one |
| URL | The cards `contact-info` API **through the gateway** (port 8072), not cards directly |

### The result

All 10 requests arrive in well under one second. The bucket holds only 1 token. So:

- The **first** request (sometimes two) gets **200 OK**.
- **Most** requests get **429 Too Many Requests**.

In the course run, 1 request got 200 and 9 got 429. The end of the `hey` report shows it like this (trimmed):

```log
Status code distribution:
  [200] 1 responses
  [429] 9 responses
```

`hey` does not print headers. To see the rate limit headers that the gateway adds, send two quick requests with `curl -i`:

```bash
curl -s -o /dev/null http://localhost:8072/peoplebank/cards/api/contact-info
curl -i http://localhost:8072/peoplebank/cards/api/contact-info
```

The second answer looks like this:

```log
HTTP/1.1 429 Too Many Requests
X-RateLimit-Remaining: 0
X-RateLimit-Requested-Tokens: 1
X-RateLimit-Burst-Capacity: 1
X-RateLimit-Replenish-Rate: 1
content-length: 0
```

> 💡 The 429 response has an **empty body** (`content-length: 0`). The client only gets the status code and these headers.

> 💡 **Other tool: Apache Benchmark.** `ab -n 10 -c 2 -v 3 <url>` sends the same load (`sudo apt install apache2-utils`). With `-v 3` it also prints each response's headers. In its summary, the 429s show up as `Non-2xx responses: 9`.

### Why every request shares one bucket

The test sends **no** `user` header. So the `KeyResolver` returns `anonymous` for all 10 requests. They all use the same bucket.

To give a request its own bucket, add the header:

```bash
hey -n 10 -c 2 -H "user: ram" http://localhost:8072/peoplebank/cards/api/contact-info
```

Now the key is `ram`, not `anonymous`. Each different `user` value gets its own 1-request-per-second bucket.

You can see the buckets in Redis. A live test of this repo (Spring Cloud Gateway 5.1) sent calls with no header and with `user: alice`. Redis then had these keys. Each key holds the **route ID** and the user:

```text
request_rate_limiter.{cards_route.anonymous}.tokens
request_rate_limiter.{cards_route.anonymous}.timestamp
request_rate_limiter.{cards_route.alice}.tokens
request_rate_limiter.{cards_route.alice}.timestamp
```

So the same user gets a separate bucket on each route. Check the keys with `docker exec peoplebankredis redis-cli keys '*'`.

---

## 8. ⚙️ Step 4 — Accounts: @RateLimiter with Resilience4j

The gateway limiter works per key. Sometimes you want a limit on **one method inside a service**, for all callers together. For that, use the Resilience4j `@RateLimiter` annotation.

Accounts already has the `spring-cloud-starter-circuitbreaker-resilience4j` dependency from note 02. No new dependency and no Redis are needed.

### 8.1 Annotate the method (first without a fallback)

The course first adds the annotation **without** a fallback, to show the error:

```java
@RateLimiter(name = "getJavaVersion")
@GetMapping("/java-version")
public ResponseEntity<String> getJavaVersion() {
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(environment.getProperty("JAVA_HOME"));
}
```

Import: `io.github.resilience4j.ratelimiter.annotation.RateLimiter`.

The `name` is the rate limiter instance name. The course uses the method name.

### 8.2 Add the properties

In `accounts/src/main/resources/application.yml`, below the circuit breaker and retry blocks:

```yaml
# Rate limiter for @RateLimiter methods (getJavaVersion).
resilience4j.ratelimiter:
  configs:
    default:
      timeoutDuration: 1000     # a call waits up to 1 s for a permission
      limitRefreshPeriod: 5000  # permissions are renewed every 5 s
      limitForPeriod: 1         # 1 permission per period
```

`configs.default` applies to **every** rate limiter in accounts. Today there is only `getJavaVersion`.

| Property | Value | Meaning |
|---|---|---|
| `limitRefreshPeriod` | `5000` ms | Every 5 seconds, the quota is renewed |
| `limitForPeriod` | `1` | The quota: 1 call is allowed in each 5-second period |
| `timeoutDuration` | `1000` ms | A call over the quota **waits** up to 1 second for the next period. If no permission comes, it fails. |

> 💡 In production, `limitForPeriod` would be in the thousands. The value `1` only makes the demo easy to see.

```mermaid
flowchart LR
    C["Call to<br/>getJavaVersion()"] --> P{"Permission left<br/>in this 5 s period?"}
    P -->|"yes"| M["Run the method<br/>200 JAVA_HOME value"]
    P -->|"no"| W["Wait up to 1 s<br/>timeoutDuration"]
    W -->|"permission came"| M
    W -->|"still none"| E["RequestNotPermitted<br/>or the fallback"]

    classDef attempt fill:#2563EB,stroke:#2563EB,color:#fff
    classDef check fill:#D97706,stroke:#D97706,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class C attempt
    class P,W check
    class M ok
    class E bad
```

### 8.3 Test without a fallback

Build and restart accounts. Then restart the gateway too, and wait 1–2 minutes so the gateway gets the new registry data from Eureka.

```text
GET http://localhost:8072/peoplebank/accounts/api/java-version
```

| Call | Result |
|---|---|
| First call | **200 OK** with the `JAVA_HOME` value |
| Quick calls after it, in the same 5 s period | **500 Internal Server Error** |

The error comes from Resilience4j. It throws `RequestNotPermitted` (package `io.github.resilience4j.ratelimiter`). The `GlobalExceptionHandler` in accounts catches it in its `Exception.class` handler and returns 500:

```json
{
    "apiPath": "uri=/api/java-version",
    "errorCode": "INTERNAL_SERVER_ERROR",
    "errorMessage": "RateLimiter 'getJavaVersion' does not permit further calls",
    "errorTime": "2026-12-12T10:15:30.123456"
}
```

The same happens in a browser. Refresh the page many times, and you get the 500 error.

### 8.4 Add a fallback

The final code in the repo:

```java
// Rate limiter: 1 call per 5 seconds (see resilience4j.ratelimiter in application.yml).
// A call over the limit waits up to 1 second, then gets getJavaVersionFallback().
@RateLimiter(name = "getJavaVersion", fallbackMethod = "getJavaVersionFallback")
@GetMapping("/java-version")
public ResponseEntity<String> getJavaVersion() {
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(environment.getProperty("JAVA_HOME"));
}

public ResponseEntity<String> getJavaVersionFallback(Throwable throwable) {
    return ResponseEntity
        .status(HttpStatus.OK)
        .body("Java 25");
}
```

The fallback rules are the same as for `@Retry` and `@CircuitBreaker`:

- Same return type as the original method.
- Same parameters, **plus one extra** `Throwable` parameter at the end.

### 8.5 Test with the fallback

Build and restart accounts. Call the API several times quickly:

| Call | Result |
|---|---|
| First call in a period | **200 OK** with the `JAVA_HOME` value, from the real method |
| A quick second call | **200 OK** with `Java 25`, from the fallback |

The quick call first waits up to 1 second (`timeoutDuration`). The next period starts only after 5 seconds. So the wait ends with no permission, and the fallback runs.

> 💡 In a real project the original method may do heavy work, while the API itself is low priority. The fallback can return something light: a "please try again later" message, or a value from a cache. The choice depends on your business logic.

---

## 9. ⚖️ Gateway Limiter vs Resilience4j Limiter

The two approaches solve different problems.

| | Gateway `RedisRateLimiter` | Resilience4j `@RateLimiter` |
|---|---|---|
| Where it runs | In the gateway, as a route filter | Inside the microservice, around one method |
| Where the count lives | In **Redis** | In the memory of **each service instance** |
| Shared across instances? | **Yes.** All gateway instances read the same Redis buckets. | **No.** Each accounts instance has its own counter. 3 instances = 3× the limit. |
| Limit per | A key from the `KeyResolver`: user, IP, session, server | All calls to that method together. No per-user split. |
| Algorithm | Token bucket (`replenishRate`, `burstCapacity`, `requestedTokens`) | A quota per period (`limitForPeriod`, `limitRefreshPeriod`, `timeoutDuration`) |
| Waits for a permission? | No. It answers at once. | Yes, up to `timeoutDuration` |
| Response when limited | **429 Too Many Requests**, empty body | `RequestNotPermitted` → **500** via `GlobalExceptionHandler`; or the fallback result (here **200** `Java 25`) |
| Extra infrastructure | A Redis server | None |
| In this repo | `cards_route` | `AccountsController.getJavaVersion()` |

### When to use which

| Need | Use |
|---|---|
| Fair use per user, per IP, or per subscription tier | Gateway limiter |
| Stop abuse before the request reaches any service | Gateway limiter |
| A hard cap on what one service can take, say 10,000 requests per second | Resilience4j limiter |
| Slow down a low-priority API so high-priority APIs get the resources | Resilience4j limiter |

> 💡 For each pattern in this chapter, the course shows both places: the gateway and the service with Resilience4j annotations. Pick the place based on your business need. You can also use both.

---

## 10. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Rate limiter | Limits how many requests a client can send in a time window |
| Why | Protects from overload and abuse (DoS), gives fair use, controls cost |
| Over the limit | HTTP **429 Too Many Requests** |
| Key | The limit is counted per key: user, IP, session, tenant, server or tier |
| Gateway filter | `requestRateLimiter` with a `RateLimiter` and a `KeyResolver` |
| Token bucket | `replenishRate` = tokens per second, `burstCapacity` = bucket size, `requestedTokens` = cost per request |
| Trap | `burstCapacity: 0` blocks every request |
| Repo gateway setup | `RedisRateLimiter(1, 1, 1)` on `cards_route` = 1 request per second per user |
| Repo key | The `user` header, else `anonymous` |
| Dependency | `spring-boot-starter-data-redis-reactive` + `spring.data.redis.*` (host, port 6379, timeouts) |
| Load test | `hey -n 10 -c 2 ...` through the gateway: one or two 200, the rest 429 |
| Resilience4j limiter | `@RateLimiter(name = "getJavaVersion", fallbackMethod = "getJavaVersionFallback")` |
| Resilience4j config | `limitForPeriod: 1`, `limitRefreshPeriod: 5000`, `timeoutDuration: 1000` |
| No fallback | `RequestNotPermitted` → 500 "RateLimiter 'getJavaVersion' does not permit further calls" |
| With fallback | First call: `JAVA_HOME` value. Quick second call: `Java 25` |
| Big difference | Gateway + Redis = shared, per key. Resilience4j = per instance, for all callers |

> 🎯 **Interview Tip:** "I put per-user limits at the gateway. Spring Cloud Gateway's `RequestRateLimiter` filter uses a `KeyResolver` to pick the key and a `RedisRateLimiter` token bucket to count. Redis keeps the buckets, so all gateway instances share them, and a client over the limit gets 429. Inside a service, I use Resilience4j `@RateLimiter` to cap one method for all callers. Its count is per instance, and a fallback can return a light answer instead of a 500."
