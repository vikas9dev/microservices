# Spring Cloud Stream and Async Communication

> [!NOTE]
> 📖 **PROCESS** — theory first, then hands-on.  
> ⬅️ Previous: [Spring Cloud Function and the Message Service](02_Spring_Cloud_Function_and_the_Message_Service.md)  
> ➡️ Next: [Two-Way Events and Docker Compose](04_Two_Way_Events_and_Docker_Compose.md)

> 💡 **The repo has all this code.** The message service is in `message/` (`pom.xml`, `application.yml`, `functions/MessageFunctions.java`, `dto/AccountsMsgDto.java`). The accounts parts are in `accounts/pom.xml`, `accounts/src/main/resources/application.yml`, `dto/AccountsMsgDto.java` and `service/AccountService.java`. The repo holds the **final** code of this part. Some lines you see there (the reply event) belong to the next note.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Why Spring Cloud Stream](#2--why-spring-cloud-stream)
3. [The Three Building Blocks](#3--the-three-building-blocks)
4. [Bindings, Destinations and Groups](#4--bindings-destinations-and-groups)
5. [Step 1 — Message Service Dependencies](#5--step-1--message-service-dependencies)
6. [Step 2 — Message Service Input Binding](#6--step-2--message-service-input-binding)
7. [Step 3 — Accounts Dependencies and the DTO](#7--step-3--accounts-dependencies-and-the-dto)
8. [Step 4 — Accounts Output Binding](#8--step-4--accounts-output-binding)
9. [Step 5 — Send the Event with StreamBridge](#9--step-5--send-the-event-with-streambridge)
10. [Step 6 — Demo Setup and the RabbitMQ Console](#10--step-6--demo-setup-and-the-rabbitmq-console)
11. [Step 7 — Demo: Create an Account](#11--step-7--demo-create-an-account)
12. [Course vs Repo](#12--course-vs-repo)
13. [Key Takeaways](#13--key-takeaways)

---

## 1. 🧭 Where We Are

The previous note built the **message** service with Spring Cloud Function:

| Piece | State after the previous note |
|---|---|
| `email()` function | ✅ Logs "Sending email", returns the same DTO (Data Transfer Object) |
| `sms()` function | ✅ Logs "Sending sms" |
| Composition `email\|sms` | ✅ One function: `email` runs first, its output goes into `sms` |
| Link to RabbitMQ | ❌️ None. Nobody can send an event to these functions yet |

This note connects the functions to RabbitMQ with **Spring Cloud Stream**. Then accounts sends an event after it creates an account. The message service reads it and "sends" the email and SMS.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant P as Postman
    participant A as accounts :8080
    participant X as Exchange send-communication
    participant Q as Queue send-communication.message
    participant M as message :9010
    rect rgba(37,99,235,0.25)
        P->>A: POST /api/create (Hari Om, 1234567890)
        A->>A: save customer + account
        A->>X: StreamBridge.send("sendCommunication-out-0", AccountsMsgDto)
        A-->>P: 201 Created (does not wait for message)
    end
    rect rgba(217,119,6,0.25)
        X->>Q: route the event
        Q->>M: deliver to email|sms
        M->>M: log "Sending email..." then "Sending sms..."
    end
```

The key point: accounts returns **201** at once. It does not wait for the email or SMS. This is **asynchronous** communication.

---

## 2. 🤔 Why Spring Cloud Stream

Spring Cloud Function lets us write business logic as plain Java functions. We can expose them as REST APIs (Representational State Transfer) with one dependency. But how do we connect them to an **event broker** like RabbitMQ or Apache Kafka? For that we need Spring Cloud Stream.

**Spring Cloud Stream** is a framework for scalable event-driven and streaming applications. It does the broker work for you:

- It connects to the broker.
- It creates the exchanges and queues.
- It reads messages and calls your function.
- It turns your return value into a message and publishes it.

You write only the business logic.

### The old way vs Spring Cloud Stream

| | Before (plain broker code) | With Spring Cloud Stream |
|---|---|---|
| Business logic | Inside `@RestController` methods | Plain `Function`, `Consumer`, `Supplier` beans |
| Broker code | Many RabbitMQ-specific classes and interfaces | None in your code |
| Move RabbitMQ → Kafka | Delete the RabbitMQ classes, learn and write Kafka classes | Change the binder dependency and a few properties |

### Supported brokers

Spring Cloud Stream gives the same developer experience for every broker. You add a **binder** dependency for your broker.

| Maintained by | Binders |
|---|---|
| Spring team | RabbitMQ, Apache Kafka, Kafka Streams, Amazon Kinesis |
| Partners | Google Pub/Sub, Solace PubSub+, Azure Event Hubs, Apache RocketMQ |

The project page also lists Apache Pulsar. Today you may use RabbitMQ. Later you may move to Kafka. The function code does not change.

---

## 3. 🧱 The Three Building Blocks

| Block | What it is | In our project |
|---|---|---|
| **Destination binder** | The component that talks to the real broker. It does the actual integration. | The RabbitMQ binder (`spring-cloud-stream-binder-rabbit`) |
| **Destination binding** | The bridge between the broker and your code. The binder creates it. It is **input** or **output**. | `emailsms-in-0` in message, `sendCommunication-out-0` in accounts |
| **Message** | The data structure producers and consumers use to talk to the binder, and through it to other apps. | `AccountsMsgDto`. Spring wraps it in a `Message` (headers + payload) |

> 💡 **Binder vs binding.** The names look alike. The **binder** is one per broker type: it knows how to talk to RabbitMQ. A **binding** is one per input or output: it says "this function reads from here" or "this code writes to there".

```mermaid
flowchart LR
    F["Your functions<br/>email#124;sms"] --> B["Destination bindings<br/>input / output"]
    B --> D["Destination binder<br/>RabbitMQ binder"]
    D --> R["RabbitMQ<br/>exchanges + queues"]

    classDef code fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef bind fill:#0891B2,stroke:#0891B2,color:#fff
    classDef binder fill:#D97706,stroke:#D97706,color:#fff
    classDef broker fill:#059669,stroke:#059669,color:#fff
    class F code
    class B bind
    class D binder
    class R broker
```

### Input vs output binding

| Binding | Direction | Connects to |
|---|---|---|
| **Output** | Your service → broker. Use it to publish an event. | An **exchange**. The exchange routes the message to a queue. |
| **Input** | Broker → your service. Use it to read events. | A **queue**. Your function reads each message from it. |

---

## 4. 🔗 Bindings, Destinations and Groups

### Binding names

Spring Cloud Stream names a binding like this:

```text
<function name>-in-<index>     input binding
<function name>-out-<index>    output binding
```

The index starts at `0`. Most functions have one input and one output, so it is `0`.

| Function definition | Input binding | Output binding |
|---|---|---|
| `email\|sms` (composed) | `emailsms-in-0` | `emailsms-out-0` |
| `updateCommunication` (next note) | `updateCommunication-in-0` | none (it is a `Consumer`) |

> ⚠️ **The `|` is not in the binding name.** For a composed function, Spring Cloud Stream joins the names: `email|sms` becomes `emailsms`. The RabbitMQ console in the demo shows `emailsms-out-0`.

If you do not set any bindings, Spring Cloud Stream uses this default naming anyway. The course writes the default name in `application.yml` to make it clear.

> 💡 **A `Function` gets both bindings.** Spring Cloud Stream creates an input **and** an output binding for every `Function`. So message gets `emailsms-out-0` too, even though we do not configure it in this note.

### Destination

A binding name tells Spring **which function** to call. The `destination` tells it **where** in RabbitMQ the data comes from or goes to.

| Binding type | `destination` means |
|---|---|
| Output | The **exchange** name |
| Input | The name the **queue** is built from (and the exchange it binds to) |

The **same destination on both sides** is what links them. accounts publishes to `send-communication`. message reads from `send-communication`. If the names differ, the exchange and queue are not bound, and no message arrives.

### Group

The input binding also sets a `group`. The repo uses the application name, so the group is `message`.

| | No `group` | `group: message` |
|---|---|---|
| Queue name | `send-communication.` + a random value | `send-communication.message` |
| Many instances of message | Each instance gets its **own** random queue, so the messages are not shared out correctly | All instances share **one** queue. Each message goes to only one instance |
| Message service down | The random queue goes away | The queue stays. Messages wait in it |

So with a group, you can scale message to 10 or 20 instances. They all join the same group.

---

## 5. 📦 Step 1 — Message Service Dependencies

Stop the message service. Open `message/pom.xml`. Remove the Spring Cloud Function dependencies from the previous note (the lecture names `spring-cloud-function-context`). Keep the test dependency. Add four new ones:

```xml
<!-- Event-driven messaging: Spring Cloud Stream binds the email|sms functions to RabbitMQ. -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-amqp</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.amqp</groupId>
    <artifactId>spring-rabbit-stream</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-stream</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-stream-binder-rabbit</artifactId>
</dependency>
```

| Dependency | Why |
|---|---|
| `spring-cloud-stream` | The Stream framework. It also brings Spring Cloud Function, so no separate function dependency is needed. |
| `spring-boot-starter-amqp` | RabbitMQ speaks AMQP (Advanced Message Queuing Protocol). This starter handles it. |
| `spring-rabbit-stream` | RabbitMQ integration from Spring AMQP. |
| `spring-cloud-stream-binder-rabbit` | The **binder**: it joins Spring Cloud Stream and RabbitMQ. |

The message `pom.xml` also needs the Jib plugin to build a Docker image. Copy it from the accounts `pom.xml`. The image tag for this part is `s13`:

```xml
<plugin>
    <groupId>com.google.cloud.tools</groupId>
    <artifactId>jib-maven-plugin</artifactId>
    <version>3.5.2</version>
    <configuration>
        <to>
            <image>vikas9dev/${project.artifactId}:s13</image>
        </to>
    </configuration>
</plugin>
```

> 💡 The repo's message `pom.xml` also has `spring-boot-starter-webmvc`. It is not in the course. It gives the service a web server, so `/actuator/health` works for the Docker healthcheck. It does **not** expose `email` or `sms` over HTTP. That needs `spring-cloud-function-web`, which the repo does not use.

Reload Maven so the new libraries download.

---

## 6. 📥 Step 2 — Message Service Input Binding

Open `message/src/main/resources/application.yml`. The function definition is already there from the previous note. Add the binding under `spring.cloud.stream`, and the RabbitMQ connection under `spring.rabbitmq`:

```yaml
spring:
  application:
    name: message
  cloud:
    function:
      # Compose the two functions: the output of email() becomes the input of sms().
      definition: email|sms
    stream:
      bindings:
        # Binding names follow <function>-in-<index> / <function>-out-<index>.
        emailsms-in-0:
          destination: send-communication   # exchange accounts publishes to
          group: ${spring.application.name} # durable queue "send-communication.message"
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
    connection-timeout: 10s
```

> 💡 **Next note.** The repo file also has an `emailsms-out-0` binding with destination `communication-sent`. That is the reply event to accounts. Note 4 adds it. In this note the message service only **consumes**.

### Why only an input binding?

The `email` and `sms` functions need input from accounts. So the message service is the **consumer** here. It must declare where its input comes from.

| Property | Value | Meaning |
|---|---|---|
| `emailsms-in-0` | binding name | Input number 0 of the composed `email\|sms` function |
| `destination` | `send-communication` | Read from the queue built on this destination |
| `group` | `message` (the app name) | Queue name becomes `send-communication.message` |
| `spring.rabbitmq.host` / `port` | `localhost` / `5672` | AMQP port of RabbitMQ |
| `username` / `password` | `guest` / `guest` | RabbitMQ default user |
| `connection-timeout` | `10s` | How long to wait for a connection |

That is all. The message service is now event-driven. It reads every message from the `send-communication.message` queue and passes it to `email|sms`. The Java functions do not change:

```java
@Bean
public Function<AccountsMsgDto, AccountsMsgDto> email() {
    return accountsMsgDto -> {
        log.info("Sending email with the details: {}", accountsMsgDto);
        return accountsMsgDto;
    };
}
```

---

## 7. 📦 Step 3 — Accounts Dependencies and the DTO

### Dependencies

Add the **same four dependencies** to `accounts/pom.xml`: `spring-boot-starter-amqp`, `spring-rabbit-stream`, `spring-cloud-stream`, `spring-cloud-stream-binder-rabbit`. Reload Maven.

### The event DTO

In the accounts `dto` package, create the record `AccountsMsgDto`:

```java
package com.knowprogram.accounts.dto;

/**
 * The event accounts publishes after it creates an account. The message service reads it
 * to send the welcome email and SMS. A record fits here: the event is never changed after it is built.
 */
public record AccountsMsgDto(Long accountNumber, String name, String email, String mobileNumber) {
}
```

It has the **same fields** as the record in the message service.

> ⚠️ **Keep the two DTOs in step.** Spring Cloud Stream sends the record as JSON. The message service maps the JSON back to its own `AccountsMsgDto` by field name. If a field name differs, that field arrives as `null`.

---

## 8. 📤 Step 4 — Accounts Output Binding

Open `accounts/src/main/resources/application.yml`. Under `spring`, add the output binding and the RabbitMQ connection. The `rabbitmq` key sits at the same level as `cloud`:

```yaml
spring:
  cloud:
    stream:
      bindings:
        # Output: AccountService publishes a new-account event here with StreamBridge.
        sendCommunication-out-0:
          destination: send-communication
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
    connection-timeout: 10s
```

| Property | Meaning |
|---|---|
| `sendCommunication-out-0` | An **output** binding. accounts has no function for it, so the name is free. The course picks `sendCommunication`. |
| `destination: send-communication` | For an output binding this is the **exchange** name. It matches message's input destination. |

> 💡 **Next note.** The repo file also has `spring.cloud.function.definition: updateCommunication` and an `updateCommunication-in-0` input binding. Those receive the reply from message. Note 4 covers them.

---

## 9. 🌉 Step 5 — Send the Event with StreamBridge

accounts creates an account inside a normal service method. It is not a function bean. So how does it publish? With **`StreamBridge`**.

`StreamBridge` is a bean that Spring Cloud Stream creates at startup. It sends data to an output binding from any code.

### Inject it

In `AccountService`, add a field:

```java
// Publishes events to a Spring Cloud Stream output binding from normal (non-function) code.
private final StreamBridge streamBridge;
```

The class has Lombok's `@RequiredArgsConstructor`. So Spring injects every `final` field through the constructor.

### Send after the account is saved

```java
public void createAccount(CustomerDTO customerDTO) {
    // ... check the mobile number, save the customer, save the account ...
    Customer savedCustomer = customerRepository.save(customer);
    Account newAccount = accountRepository.save(createNewAccount(savedCustomer));
    logger.debug("Created new account with accountNumber: {} for customerId: {}",
        newAccount.getAccountNumber(), savedCustomer.getCustomerId());
    meterRegistry.counter("accounts.operations", "operation", "created").increment();
    sendCommunication(newAccount, savedCustomer);
}

// Asks the message service to send the welcome email and SMS. The call is asynchronous:
// the account is already saved, and the message service may run later.
private void sendCommunication(Account account, Customer customer) {
    var accountsMsgDto = new AccountsMsgDto(account.getAccountNumber(),
        customer.getName(),
        customer.getEmail(),
        customer.getMobileNumber());
    logger.info("Sending communication request for the details: {}", accountsMsgDto);
    boolean result = streamBridge.send("sendCommunication-out-0", accountsMsgDto);
    logger.info("Is the communication request successfully triggered? {}", result);
}
```

| Code | Meaning |
|---|---|
| `sendCommunication(newAccount, savedCustomer)` | Called at the **end** of `createAccount`. By then the account is saved in the database. |
| `new AccountsMsgDto(...)` | Builds the event from the account number and the customer's name, email and mobile number. |
| `streamBridge.send("sendCommunication-out-0", ...)` | First argument: the binding name. It **must** match `application.yml`. Second: the payload. |
| `boolean result` | `true` when the binder accepted the message. The second log line prints it. |

```mermaid
flowchart LR
    C["createAccount()"] --> S["sendCommunication()"]
    S --> SB["StreamBridge.send<br/>sendCommunication-out-0"]
    SB --> EX["Exchange<br/>send-communication"]
    EX --> Q["Queue<br/>send-communication.message"]
    Q --> FN["message: email#124;sms"]

    classDef acc fill:#2563EB,stroke:#2563EB,color:#fff
    classDef bridge fill:#0891B2,stroke:#0891B2,color:#fff
    classDef broker fill:#D97706,stroke:#D97706,color:#fff
    classDef msg fill:#059669,stroke:#059669,color:#fff
    class C,S acc
    class SB bridge
    class EX,Q broker
    class FN msg
```

> 💡 **Beyond the course.** The account is saved first, then the event is sent. If the send fails, the account still exists but no email goes out. Production systems often solve this with the **transactional outbox** pattern. The course does not cover it.

---

## 10. 🐳 Step 6 — Demo Setup and the RabbitMQ Console

### Start the containers

The RabbitMQ website has an installation guide with a Docker command. The course copies it and adds `-d` so the terminal stays free:

```bash
docker run -d --rm --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:4-management
```

| Port | Use |
|---|---|
| `5672` | AMQP. The services connect here. |
| `15672` | Management console in the browser. |

The services also need three more containers. Start them as in the earlier notes:

1. **Redis** — the gateway's rate limiter needs it.
2. **Grafana LGTM** — for observability.
3. **Keycloak** — with its volume, so you do not create the clients, roles and users again.

<details>
<summary>🐳 Commands to start Redis, Grafana LGTM and Keycloak again (click to open)</summary>

<br/>

Run these when the containers from parts 07–09 are gone. The services run in your IDE, so they reach each container on `localhost`.

```bash
# 1. Redis: the gateway's rate limiter (part 07)
docker run -d --name peoplebankredis -p 127.0.0.1:6379:6379 redis:8

# 2. Grafana LGTM: logs, traces and metrics (part 08). Grafana: http://localhost:3000 (admin / admin)
docker run -d --name grafana-lgtm \
  -p 127.0.0.1:3000:3000 -p 127.0.0.1:4317:4317 -p 127.0.0.1:4318:4318 \
  grafana/otel-lgtm:0.43.0

# 3. Keycloak (part 09). It reuses the volume keycloak-data, so the clients, roles and users are already there.
docker run -d --name keycloak -p 127.0.0.1:7080:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin \
  -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v keycloak-data:/opt/keycloak/data \
  quay.io/keycloak/keycloak:26.7.3 start-dev
```

| Check | Command or URL |
|---|---|
| All four containers run (with `rabbitmq`) | `docker ps --format '{{.Names}}\t{{.Status}}'` |
| Keycloak still has your data | http://localhost:7080 → log in `admin` / `admin` → **Clients** shows `peoplebank-callcenter-cc` |
| Redis answers | `docker exec peoplebankredis redis-cli ping` → `PONG` |

- **`The container name "/keycloak" is already in use`:** the container exists but is stopped. Start it with `docker start keycloak`. The same works for `peoplebankredis` and `grafana-lgtm`.
- **Next day:** these commands have no `--rm`, so the containers stay after a stop. Run `docker start peoplebankredis grafana-lgtm keycloak`.
- **`127.0.0.1`:** only your own machine can reach the ports. Redis, the OTLP ports and Keycloak's dev mode have no real security of their own.
- **Keycloak volume:** use `keycloak-data`, the volume from `docker run` in part 09. `default_keycloak-data` is the Compose copy. Pick one and keep it, or your changes end up in two places.
- **Lost the volume?** Start Keycloak with the command above, then run `docker-compose/keycloak-setup.sh` with `KEYCLOAK_CONTAINER=keycloak`. It creates the clients, roles and user again (part 09, note 05 §11).
- **Port already in use:** a Compose stack may still run. Stop it from the `docker-compose` folder with `docker compose down`. Your volumes stay.

---

</details><br/>

> ⚠️ **Port clash in the lecture.** The instructor first started Keycloak with host port `8080`. accounts also runs on `8080`, so getting a token failed. He recreated Keycloak on host port **`7080`**. Keep Keycloak on `7080`.

### The console before the services start

Open http://localhost:15672. Log in with `guest` / `guest`. These are the same values as in `application.yml`.

| Tab | What you see |
|---|---|
| Connections | none |
| Channels | none |
| Exchanges | only RabbitMQ's own built-in exchanges |
| Queues and Streams | none |

### Start the services

Start them in this order: configserver, eurekaserver, accounts, message, gatewayserver. loans and cards are not needed for this demo.

> 💡 **Why message has no Eureka or Config Server.** An event service talks only to the broker. Nobody calls it by HTTP, so it does not need to register with Eureka or read from the Config Server. Brokers like RabbitMQ and Kafka also have their own tools to monitor the events. You can still add these clients if you need them.

### The console after the services start

Refresh the console:

| Tab | What you see | Where it comes from |
|---|---|---|
| Connections | **2** — one for accounts, one for message | Each service connects at startup |
| Channels | **2** | The two services |
| Exchanges | `send-communication` | accounts' output binding destination |
| Queues and Streams | `send-communication.message` | message's destination + group |
| Exchanges | `emailsms-out-0` | message's default output binding |

Click the `send-communication` exchange. Under **Bindings**, it is bound to the queue `send-communication.message`. Spring Cloud Stream created all of this at startup. The link works because **both** services use the destination `send-communication`.

The `emailsms-out-0` exchange has **no** binding. Spring Cloud Stream created it because `email|sms` is a `Function`, so it has an output. Nothing reads it yet. Note 4 uses it for the reply.

---

## 11. 🧪 Step 7 — Demo: Create an Account

### Send the request

Clear the console logs of accounts and message first. In Postman, open **Gateway Server - Security** → **Accounts create - Client Credentials**:

```text
POST {{gateway-server}}/peoplebank/accounts/api/create
```

```json
{
    "name": "Hari Om",
    "email": "hari@example.com",
    "mobileNumber": "1234567890"
}
```

1. On the **Authorization** tab, click **Get New Access Token**, then **Use Token**. The token looks like `eyJhbGciOi...`.
2. Click **Send**. You get **201 Created**.

> 💡 If you run accounts on its own (no gateway), use **Accounts** → **Create Customer** instead. The event flow is the same.

The repo's message service has **no HTTP endpoint** for `email` or `sms`. You check the result in the logs and the RabbitMQ console.

### The logs

**accounts** console:

```text
Sending communication request for the details: AccountsMsgDto[accountNumber=..., name=Hari Om, ...]
... (RabbitMQ connection logs) ...
Is the communication request successfully triggered? true
```

**message** console:

```text
Sending email with the details: AccountsMsgDto[accountNumber=..., name=Hari Om, ...]
Sending sms with the details: AccountsMsgDto[accountNumber=..., name=Hari Om, ...]
```

`true` means the event reached the broker. The message logs show that the queue delivered it to `email|sms`. After processing, the message service sends an acknowledgement to RabbitMQ, so the message leaves the queue.

### Stop the message service, then create another account

This is the real value of events.

1. Stop the message service.
2. Create another account with a **new** mobile number.
3. accounts still returns **201**. The event waits in the queue `send-communication.message`.
4. Start the message service again.
5. It reads the waiting event at once. The logs show "Sending email" and "Sending sms" with the new mobile number.

The instructor set a breakpoint in the function to catch it. The message was processed before he could. The logs still showed it.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant A as accounts
    participant Q as Queue send-communication.message
    participant M as message
    rect rgba(220,38,38,0.25)
        Note over M: stopped
        A->>Q: AccountsMsgDto (new account)
        A-->>A: 201 Created
        Note over Q: event waits in the queue
    end
    rect rgba(5,150,105,0.25)
        Note over M: started again
        Q->>M: deliver the waiting event
        M->>M: Sending email, Sending sms
    end
```

> 💡 **Temporal decoupling.** accounts and message do not need to run at the same time. With a REST call, a down message service would break account creation. The lecture says "temporal coupling" here. It means the services are now **free** of it.

> ⚠️ **Beyond the course.** The event survived because the queue already existed. message created it at its first startup, because of the `group`. If message had **never** started, there would be no queue. The exchange would drop the event. The producer property `spring.cloud.stream.bindings.sendCommunication-out-0.producer.required-groups` makes accounts create the queue too. The course and repo do not set it.

### What comes next

This is one-way. Next, message should tell accounts "I sent the communication". This could come minutes later, or even a day later. accounts then updates its own data. That makes it **two-way** asynchronous communication. Note 4 builds it.

---

## 12. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Spring Boot version | 4.1 | 4.2.0 (Spring Cloud 2026.0.0, Java 25) |
| Service class | `AccountServiceImpl` with Lombok `@AllArgsConstructor` | `AccountService` with `@RequiredArgsConstructor` and `final` fields |
| Message service web layer | none: the lecture removes the earlier dependencies | `spring-boot-starter-webmvc` for `/actuator/health` (Docker healthcheck). Still no `/email` or `/sms` endpoints |
| Message service observability | none, on purpose | OpenTelemetry dependencies and OTLP export, like the other services |
| Message `application.yml` | only the `emailsms-in-0` input binding in this lecture | also `emailsms-out-0` → `communication-sent` (added in note 4) |
| Accounts `application.yml` | only `sendCommunication-out-0` in this lecture | also `function.definition: updateCommunication` and `updateCommunication-in-0` (note 4) |
| RabbitMQ | `docker run` from the RabbitMQ site | Same command works for this demo. The repo also has the `rabbitmq` service (`rabbitmq:4-management`) in `docker-compose/compose.yml` (note 4) |
| Postman request | the course's own client credentials request | **Gateway Server - Security** → **Accounts create - Client Credentials** |
| Mobile numbers | different numbers per demo | `1234567890` in the collection; any new number for the second account |
| Wording | "we established a temporal coupling" | This note says **temporal decoupling**, which is what the demo shows |

---

## 13. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Why Stream | Connects functions to a broker. You write only business logic. Same code for RabbitMQ, Kafka, Kinesis and others |
| Building blocks | **Binder** (talks to the broker), **bindings** (input/output bridges), **message** (the data) |
| Binding names | `<function>-in-<n>` / `<function>-out-<n>`. `email\|sms` → `emailsms-in-0` (no `\|`) |
| Destination | Output → the exchange name. Input → the queue is built from it. Must be the **same** on both sides |
| Group | `group: message` → durable queue `send-communication.message`, shared by all instances |
| Dependencies | `spring-cloud-stream`, `spring-cloud-stream-binder-rabbit`, `spring-rabbit-stream`, `spring-boot-starter-amqp` |
| Connection | `spring.rabbitmq.host/port/username/password` → `localhost`, `5672`, `guest`, `guest` |
| StreamBridge | Publishes from normal code: `streamBridge.send("sendCommunication-out-0", dto)` returns `boolean` |
| DTOs | `AccountsMsgDto` with identical fields in accounts and message (JSON by field name) |
| Console | http://localhost:15672, `guest` / `guest`. Exchange `send-communication` bound to queue `send-communication.message` |
| Default output | A `Function` also gets `emailsms-out-0`. Unbound until note 4 |
| Demo result | 201 at once. accounts logs `true`. message logs email and SMS. With message stopped, the event waits in the queue |

> 🎯 **Interview Tip:** "Spring Cloud Stream binds plain Java functions to a broker. A binder per broker does the integration. Bindings named like `emailsms-in-0` link a function to a destination. For an output, the destination is an exchange. For an input, it becomes a queue, and a consumer group makes it durable and shared by all instances. accounts uses `StreamBridge` to publish a new-account event after it saves the account, and returns 201 at once. The message service reads it from `send-communication.message`. If message is down, the event waits in the queue. This removes temporal coupling between the two services."
