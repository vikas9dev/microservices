# Refreshing Configuration at Runtime

> [!NOTE]
> 🛠️ **PROCESS** — step-by-step, hands-on. The config server setup is in [02_Spring_Cloud_Config_Server.md](02_Spring_Cloud_Config_Server.md).

> 📝 Revision questions for this chapter: [05_Config_Management_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/05_Config_Management_QnA.md)

## Contents

1. [Why Refresh Without a Restart](#1--why-refresh-without-a-restart)
2. [Three Ways to Refresh — Comparison](#2--three-ways-to-refresh--comparison)
3. [Manual Refresh with /actuator/refresh](#3--manual-refresh-with-actuatorrefresh)
4. [Spring Cloud Bus with /actuator/busrefresh](#4--spring-cloud-bus-with-actuatorbusrefresh)
5. [Full Automation with Config Monitor and a GitHub Webhook](#5--full-automation-with-config-monitor-and-a-github-webhook)
6. [Key Takeaways](#6--key-takeaways)

---

## 1. 🔄 Why Refresh Without a Restart

The config server keeps all properties in one place. But a running microservice reads its properties **only at startup**. If we change a value in Git, the service still uses the old value.

Example: a **feature flag** controls some business logic. We change the flag in Git. We want every instance to use the new value **now**, without a restart.

Restarting services for every config change is a bad idea:

- It is **manual** and slow.
- It hurts **availability** — instances stop taking traffic while they restart.
- It does **not scale** — a large system has hundreds of services and many instances of each.

Spring gives us three ways to load new values into a **running** service. Each one builds on the one before.

---

## 2. ⚖️ Three Ways to Refresh — Comparison

| | Manual refresh | Spring Cloud Bus | Config Monitor + webhook |
|---|---|---|---|
| Endpoint | `POST /actuator/refresh` | `POST /actuator/busrefresh` | `POST /monitor` (on the config server) |
| Who calls it | You, on **every** instance | You, on **any one** instance | **GitHub**, by itself, after a push |
| Calls needed | One per instance (100 services × 5 instances = 500) | One | Zero |
| Extra dependency | `spring-boot-starter-actuator` | + `spring-cloud-starter-bus-amqp` | + `spring-cloud-config-monitor` (config server only) |
| Extra infrastructure | None | Message broker (RabbitMQ or Kafka) | Broker + a public URL for the config server |
| Manual work | High | One call per change | None |

> 🎯 **Interview Tip:** Say it as a ladder. **Refresh** reloads one instance. **Bus** spreads one refresh to all instances through a broker. **Monitor** lets a Git push start the bus refresh, so nobody calls anything.

---

## 3. 🖐️ Manual Refresh with /actuator/refresh

### Step 1 — Add the Actuator dependency

Every microservice needs Spring Boot Actuator in `pom.xml`:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
```

### Step 2 — Use a mutable class, not a record

In [01_Config_Basics_Profiles_and_Externalizing.md](01_Config_Basics_Profiles_and_Externalizing.md) §3.3 the DTO is a record. Now change it to a class.

A Java **record** is immutable. It has no setters, and Spring binds it **once**, through its constructor. A refresh re-binds the properties on the **existing** bean. It needs setters to do that. So a record keeps its old values after a refresh.

Our repo uses a normal class with Lombok setters — `accounts/src/main/java/com/knowprogram/accounts/dto/AccountsContactDto.java`:

```java
@ConfigurationProperties(prefix = "accounts")
@Setter
@Getter
public class AccountsContactDto {
    private String message;
    private Map<String, String> contactDetails;
    private List<String> onCallSupport;
}
```

`AccountsController` registers it with `@EnableConfigurationProperties(AccountsContactDto.class)`. Loans and cards use the same pattern in their own `ContactDto` class.

> 💡 A `@ConfigurationProperties` bean is re-bound on refresh with no extra annotation. A field injected with `@Value` is **not**. For `@Value`, the bean needs `@RefreshScope`.

### Step 2b — Read `build.version` from `Environment`, not `@Value`

In [01_Config_Basics_Profiles_and_Externalizing.md](01_Config_Basics_Profiles_and_Externalizing.md) §3.1 the controllers read `build.version` into a `@Value` field. That field does **not** change on refresh. So change `/api/build-info` in all three controllers to read the `Environment` on each call:

```java
private final Environment environment;

@GetMapping("/build-info")
public ResponseEntity<String> getBuildVersion() {
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(environment.getProperty("build.version", "unknown"));
}
```

Remove the `@Value` field and its import. `Environment` is already injected for `/api/java-version`.

<details>
<summary><strong>🤔 Doubt: <code>/actuator/refresh</code> returned <code>["build.version", ...]</code>, but <code>/api/build-info</code> still shows the old version. Why?</strong></summary>

The refresh worked. The list shows the keys that changed in the `Environment`. But a `@Value` field is set **once**, when Spring creates the bean. A refresh does not touch it.

| Fix | How it works |
|---|---|
| Read from `Environment` on each call (our choice) | Always returns the current value |
| Add `@RefreshScope` to the controller | On a refresh, Spring drops the bean. The next call builds a new one with the new value |

After the code change, restart the service once. From then on, a refresh updates `/api/build-info` too.

</details>

### Step 3 — Expose the refresh endpoint

Spring Boot does not expose `/actuator/refresh` over HTTP by default. Expose it in each microservice's `application.yml`:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: refresh
```

Our services expose **all** Actuator endpoints instead. This also covers `busrefresh` later:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: "*"
```

### Step 4 — Start everything and check the first values

1. Build and start the **config server** (port 8071).
2. Start **accounts** (8080), **loans** (8090) and **cards** (9000).
3. Check that each service gets its values from the config server:

```bash
curl http://localhost:8080/api/contact-info
```

### Step 5 — Change a property in Git

1. Open the config repo `https://github.com/vikas9dev/peoplebank-config`.
2. Change a value, for example `accounts.message` in `accounts-prod.yml`.
3. Commit the change to GitHub.

### Step 6 — Check that the config server sees the change

```bash
curl http://localhost:8071/accounts/prod
```

The response shows the new value. The config server reads Git on each request. But the **microservice** still shows the old value.

### Step 7 — Call refresh on the microservice

```bash
curl -X POST http://localhost:8080/actuator/refresh
```

- The endpoint accepts **only `POST`**. A browser sends `GET`, so opening the URL in a browser gives **405 Method Not Allowed**.
- The request body can be empty.

The response is a JSON list of the property keys that changed, for example `accounts.message`. It also lists `config.client.version`. The config server changes this version on every new Git commit, so you can ignore it. Then test again:

```bash
curl http://localhost:8080/api/contact-info
curl http://localhost:8080/api/build-info
```

The new values appear, and the service did not restart. Repeat the `POST` for loans (8090) and cards (9000).

```mermaid
flowchart LR
    U["👤 Developer"] -->|"1. Push new config"| G["GitHub<br/>config repo"]
    U -->|"2. POST /actuator/refresh"| A["Accounts<br/>microservice"]
    A -->|"3. Ask for latest config"| C["Config server<br/>:8071"]
    C -->|"4. Pull latest changes"| G
    C -->|"5. Return new config"| A
    A -.->|"6. Re-bind properties<br/>without restart"| A

    class U user
    class G repo
    class C cfg
    class A svc
    classDef user fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef repo fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef cfg fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#DC2626,stroke:#DC2626,color:#fff
```

### The problem with manual refresh

- With **100 microservices** and **5 instances** each, you must call `/actuator/refresh` **500 times**.
- A CI/CD script or a Jenkins job can make these calls. But it must know every instance, and that list changes all the time.

We need **one** call that reaches every instance. Spring Cloud Bus gives us that.

---

## 4. 🚌 Spring Cloud Bus with /actuator/busrefresh

### How the bus works

1. **Spring Cloud Bus** connects every microservice to one **message broker** (RabbitMQ or Kafka).
2. You call `/actuator/busrefresh` on **any one** instance.
3. That instance publishes a refresh event to the broker.
4. The broker delivers the event to **every** connected instance. Each one refreshes itself.

### Step 1 — Run RabbitMQ

Start RabbitMQ in Docker, with the management UI:

```bash
docker run -it --rm --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:4.4-management
```

| Port | Use |
|---|---|
| `5672` | AMQP — the services connect here |
| `15672` | Management UI — open `http://localhost:15672` (login `guest` / `guest`) |

> 💡 Our `docker-compose/compose.yml` uses the same image, `rabbitmq:4.4-management`, with the same two ports.

### Step 2 — Add the bus dependency

Add this to `pom.xml` in **all** microservices **and** the config server:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-bus-amqp</artifactId>
</dependency>
```

The version comes from the Spring Cloud BOM. Our poms use `spring-cloud.version` **2026.0.0**.

### Step 3 — Expose the busrefresh endpoint

Each microservice must expose `busrefresh`. The config server does not need it for this step.

```yaml
management:
  endpoints:
    web:
      exposure:
        include: busrefresh
```

Our services already have `include: "*"`, so no change is needed.

> ⚠️ The endpoint ID is **`busrefresh`** (no hyphen). Older Spring Cloud versions used `bus-refresh`. The URL is `/actuator/busrefresh`.

### Step 4 — Add the RabbitMQ connection

This is in each service's `application.yml` (accounts, loans, cards and the config server):

```yaml
spring:
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
```

These four values are the RabbitMQ **defaults**. If you leave them out, the services still connect to a local RabbitMQ. You **must** set them when the host, port, username or password is different.

Now start the config server, then all the microservices.

### Step 5 — Change config and call busrefresh once

1. Change a value in the config Git repo and commit it.
2. Call `busrefresh` on **any one** service:

   ```bash
   curl -X POST http://localhost:8080/actuator/busrefresh
   ```

3. The call returns **HTTP 204** (No Content) — it has no response body.
4. Check `/api/contact-info` on accounts (8080), loans (8090) and cards (9000). All show the new value.

> 💡 In the RabbitMQ UI, open **Queues**. Each service has its own queue named `springCloudBus.anonymous.*`. Each refresh event reaches every service through its own queue.

```mermaid
flowchart LR
    U["👤 Developer"] -->|"1. Push new config"| G["GitHub<br/>config repo"]
    U -->|"2. POST /actuator/busrefresh<br/>on any one service"| S
    S -->|"3. Publish refresh event"| B["RabbitMQ<br/>:5672"]
    B -->|"4. Deliver event<br/>to every service"| S
    subgraph S["All microservices"]
        A["Accounts"]
        L["Loans"]
        K["Cards"]
    end
    S -.->|"5. Fetch new config<br/>without restart"| C["Config server<br/>:8071"]
    C --- G

    class U user
    class G repo
    class C cfg
    class A,L,K svc
    class B broker
    classDef user fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef repo fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef cfg fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#DC2626,stroke:#DC2626,color:#fff
    classDef broker fill:#059669,stroke:#059669,color:#fff
```

### Pros and limits

| ✅ Pros | ⚠️ Limits |
|---|---|
| **One** call updates every instance | Someone must still call `busrefresh` after each change |
| No restarts, no downtime | Needs a running message broker |
| Works the same for 3 or 500 instances | If config changes often, the manual call becomes a chore |

A CI/CD pipeline can make the call. But Spring gives a cleaner way: let the Git push trigger it.

---

## 5. 🪝 Full Automation with Config Monitor and a GitHub Webhook

### The idea

- A **GitHub webhook** sends an HTTP `POST` to a URL when something happens in a repo.
- **Spring Cloud Config Monitor** adds a `POST /monitor` endpoint to the config server.
- We point the webhook at `/monitor`. On each push, GitHub calls the config server.
- The config server then sends a refresh event over Spring Cloud Bus. Every service refreshes.

Nobody calls any endpoint by hand. This builds **on top of** the bus setup from section 4.

### Step 1 — Add Config Monitor to the config server

Add this **only** to `configserver/pom.xml`. The microservices do not need it.

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-config-monitor</artifactId>
</dependency>
```

> 💡 `/monitor` is **not** an Actuator endpoint. The config server exposes it directly, so the URL has no `/actuator` part.

The config server also needs `spring-cloud-starter-bus-amqp` (section 4, step 2). Our `configserver/pom.xml` has both.

### Step 2 — Update the config server's application.yml

Expose all management endpoints, so the bus refresh can run in the config server:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: "*"
```

Add the RabbitMQ connection too. The values are the defaults, so this is optional. But it keeps the config server the same as the other services:

```yaml
spring:
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
```

Our `configserver/src/main/resources/application.yml` has both blocks.

### Step 3 — Check that /monitor is reachable

Restart the config server and open `http://localhost:8071/monitor` in a browser:

| Response | Meaning |
|---|---|
| **405 Method Not Allowed** | Good. `/monitor` accepts only `POST`, and the browser sent `GET` |
| **403 Forbidden** | The webhook validation filter blocked the request (newer versions only, see below) |

Newer Spring Cloud Config versions check a **webhook secret** on `/monitor`. They reject a request with no valid secret with **403**. In those versions:

- In production, set the same secret in GitHub and in `spring.cloud.config.server.monitor.github.webhook-secret`.
- For a local test only, you can turn the check off:

```yaml
spring:
  cloud:
    config:
      server:
        monitor:
          validation-filter-enabled: false
```

> 💡 Our repo uses Spring Cloud **2026.0.0**, which brings `spring-cloud-config-monitor` **5.1.0**. This version has the validation filter, so our `application.yml` sets `validation-filter-enabled: false`, like the course. Without it, every call to `/monitor` returns **403**.

> ⚠️ Turn the filter off only for a local test. In production, keep it on. Set a secret in the GitHub webhook and the same value in `spring.cloud.config.server.monitor.github.webhook-secret`, for example from an environment variable. GitHub then signs each request (`X-Hub-Signature-256`), and the config server rejects any request without a valid signature.

### Step 4 — Give the config server a public URL

The webhook URL is the config server's `/monitor`: `http://localhost:8071/monitor`.

> ⚠️ GitHub runs on the internet. It **cannot** send a request to `localhost`. For a local test, you need a tunnel tool. It gives you a public URL and forwards each request to your machine.

Tools like [**Hookdeck**](https://inspect.hookdeck.com/) or **ngrok** do this. With Hookdeck, as an example:

1. In the Hookdeck console, add a **destination** of type **Localhost**. Set the path to `/monitor`.
2. Install the Hookdeck CLI and log in on your machine.
3. Start listening on the config server port. The general form is `hookdeck listen [port] [source]`. Add `--path /monitor` so Hookdeck forwards each event to `http://localhost:8071/monitor`:

   ```bash
   hookdeck listen 8071 Source --path /monitor
   ```

   Run it in a new terminal. Keep the RabbitMQ terminal running.

4. Hookdeck prints a public URL, for example `https://hkdk.events/<your-id>`. Use it as the webhook's payload URL.

### Step 5 — Create the webhook in GitHub

Open the **config repo** (`peoplebank-config`), not the code repo. Go to **Settings → Webhooks → Add webhook**.

| Field | Value |
|---|---|
| **Payload URL** | The public URL from the tunnel tool |
| **Content type** | `application/json` |
| **Secret** | Empty for a local test (the repo turns the validation filter off, see step 3) |
| **SSL verification** | Enabled |
| **Which events would you like to trigger this webhook?** | **Just the push event** — not "Send me everything", which also fires on other repo events |
| **Active** | Checked |

Start the config server **before** you save. GitHub sends a test **ping** event as soon as the webhook is created. The webhook page shows "Last delivery was successful", and the Hookdeck terminal shows status `200`.

> 💡 Open the webhook and go to **Recent Deliveries**. Each delivery shows the request payload and the response. A push payload lists the files that changed.

> ⚠️ You can add a webhook only to a repo you own or administer. To practise, push the config files to your own repo and point the config server's `spring.cloud.config.server.git.uri` at it.

### Step 6 — Test it

1. Start RabbitMQ, the tunnel, the config server and all microservices.
2. Change a property in the config repo, for example in `cards-prod.yml`, and commit.
3. GitHub calls `/monitor`. The config server sends a bus refresh event.
4. Call `GET http://localhost:9000/api/contact-info`. It shows the new value. You did not call any refresh endpoint.

```mermaid
flowchart LR
    U["👤 Developer"] -->|"1. Push new config"| G["GitHub<br/>config repo"]
    G -->|"2. Webhook calls<br/>POST /monitor"| C["Config server<br/>:8071"]
    C -->|"3. Publish refresh event"| B["RabbitMQ<br/>:5672"]
    B -->|"4. Deliver event<br/>to every service"| S
    subgraph S["All microservices"]
        A["Accounts"]
        L["Loans"]
        K["Cards"]
    end
    S -.->|"5. Fetch new config<br/>without restart"| C

    class U user
    class G repo
    class C cfg
    class A,L,K svc
    class B broker
    classDef user fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef repo fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef cfg fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#DC2626,stroke:#DC2626,color:#fff
    classDef broker fill:#059669,stroke:#059669,color:#fff
```

> 🎯 **Interview Tip:** In production, the config server sits behind a real public or internal URL, so no tunnel is needed. Protect `/monitor` (for example with a webhook secret or a network rule). Anyone who can call it can trigger a refresh of every service.

---

## 6. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| The problem | Services read config only at startup; restarts do not scale |
| Manual refresh | `POST http://localhost:8080/actuator/refresh` — one call per instance |
| Records | Immutable, constructor-bound — a refresh cannot re-bind them. Use a class with setters |
| `@Value` | Needs `@RefreshScope`; `@ConfigurationProperties` beans are re-bound by themselves |
| Expose endpoints | `management.endpoints.web.exposure.include: "*"` (or `refresh` / `busrefresh`) |
| Spring Cloud Bus | `spring-cloud-starter-bus-amqp` + RabbitMQ; one `POST /actuator/busrefresh` → HTTP 204 → all services refresh |
| RabbitMQ | `rabbitmq:4.4-management`, ports 5672 (AMQP) and 15672 (UI); defaults `localhost` / `guest` / `guest` |
| Config Monitor | `spring-cloud-config-monitor` in the config server only; adds `POST /monitor` (not Actuator) |
| Webhook | Config repo → Settings → Webhooks; `application/json`; push event only |
| Local testing | GitHub cannot reach `localhost`; use a tunnel tool (Hookdeck, ngrok) |

> 🎯 **Interview Tip:** "How do you change config without a restart?" Answer in three levels: Actuator `refresh` per instance, Spring Cloud Bus for one call to all instances, and a Git webhook to `/monitor` for zero manual calls. Then mention that `@ConfigurationProperties` beans re-bind, but `@Value` fields need `@RefreshScope`.
