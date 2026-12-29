# Two-Way Events and Docker Compose

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Spring Cloud Stream and Async Communication](03_Spring_Cloud_Stream_and_Async_Communication.md)  
> ➡️ Next: [Apache Kafka vs RabbitMQ and Kafka Basics](../../11_event_driven_with_kafka/14_event_driven_with_kafka/01_Apache_Kafka_vs_RabbitMQ_and_Kafka_Basics.md)

> 💡 **The repo has all this code.** The message side is in `message/src/main/resources/application.yml` and `message/.../functions/MessageFunctions.java`. The accounts side is in `accounts/.../functions/AccountsFunctions.java`, `entity/Account.java`, `service/AccountService.java`, `schema.sql` and `application.yml`. Docker is in `docker-compose/compose.yml`, the three `.env` files and `build-scripts/`.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Step 1 — Output Binding in the Message Service](#2--step-1--output-binding-in-the-message-service)
3. [Step 2 — The Consumer Function in Accounts](#3--step-2--the-consumer-function-in-accounts)
4. [Step 3 — The Communication Switch Column](#4--step-3--the-communication-switch-column)
5. [Step 4 — Bind the Consumer in Accounts](#5--step-4--bind-the-consumer-in-accounts)
6. [Why the Consumer Group Matters](#6--why-the-consumer-group-matters)
7. [The Full Two-Way Flow](#7--the-full-two-way-flow)
8. [Demo — Run the Services Locally](#8--demo--run-the-services-locally)
9. [Step 5 — Build the Docker Images](#9--step-5--build-the-docker-images)
10. [Step 6 — Add RabbitMQ and Message to Docker Compose](#10--step-6--add-rabbitmq-and-message-to-docker-compose)
11. [Demo — Run Everything with Docker Compose](#11--demo--run-everything-with-docker-compose)
12. [Course vs Repo](#12--course-vs-repo)
13. [Key Takeaways](#13--key-takeaways)

---

## 1. 🧭 Where We Are

The previous note built the first half of the flow. Accounts publishes an event, and the message service reads it.

| Step | What happens | Done? |
|---|---|---|
| 1 | A client creates an account through the gateway | ✅ |
| 2 | accounts saves the account and publishes an event to the `send-communication` exchange | ✅ |
| 3 | RabbitMQ routes it to the queue `send-communication.message` | ✅ |
| 4 | The message service runs `email`, then `sms` | ✅ |
| 5 | The message service publishes the account number to a **new** exchange, `communication-sent` | ❌️ This note |
| 6 | accounts reads it and sets `communicationSw = true` in the database | ❌️ This note |

Why do we need step 5 and 6? The accounts service wants to **know** that the email and SMS were sent. It stores this as a flag on the account. So the event must also travel **back**, from message to accounts.

The second part of this note runs the whole system in Docker Compose. It adds two new containers: `rabbitmq` and `message`.

> 💡 All the events stay **asynchronous**. accounts does not wait for the message service. It returns `201` to the client right after it saves the account.

---

## 2. 📤 Step 1 — Output Binding in the Message Service

The message service already has an **input** binding. It reads from `send-communication`. Now it needs an **output** binding too. Add it in `message/src/main/resources/application.yml`, just below the input binding:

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
        emailsms-out-0:
          destination: communication-sent   # exchange accounts listens to
```

### The binding name

| Part | Meaning |
|---|---|
| `emailsms` | The function definition `email|sms`, without the pipe. It must be the prefix. |
| `out` | An **output** binding. It sends messages to an exchange. |
| `0` | The index. It always starts at 0. |
| `destination: communication-sent` | The **exchange** name. Spring Cloud Stream creates it in RabbitMQ for us. |

### No StreamBridge needed here

In accounts we used `StreamBridge.send(...)` to publish an event. The message service needs **no Java change** at all. Why?

- `email|sms` is a Spring Cloud Function. It has an input and an output.
- Spring Cloud Stream takes the **return value** of the last function (`sms`).
- It sends that value to the output binding `emailsms-out-0`.

So the message is whatever `sms` returns. Here it is the account number:

```java
// Returns only the account number. Spring Cloud Stream publishes it to "communication-sent",
// so accounts can mark the communication as sent.
@Bean
public Function<AccountsMsgDto, Long> sms() {
    return accountsMsgDto -> {
        log.info("Sending sms with the details: {}", accountsMsgDto);
        return accountsMsgDto.accountNumber();
    };
}
```

> 🎯 This is the main gain of Spring Cloud Function with Spring Cloud Stream. The function is plain Java. It has no RabbitMQ code. If you move to another broker later, the function does not change.

---

## 3. 📥 Step 2 — The Consumer Function in Accounts

Now accounts must **accept** the account number. In accounts, create a new package `functions` and a class `AccountsFunctions`.

### Which functional interface?

Spring Cloud Function supports three interfaces. Pick by input and output:

| Interface | Input | Output | Fits here? |
|---|---|---|---|
| `Supplier<T>` | none | yes | ❌️ We receive a value |
| `Function<T, R>` | yes | yes | ❌️ accounts sends nothing back |
| `Consumer<T>` | yes | none | ✅ Takes the account number, updates the database, returns nothing |

The input type is `Long`, because the message service sends the account number.

### The code

```java
package com.knowprogram.accounts.functions;

import com.knowprogram.accounts.service.AccountService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.Consumer;

// Spring Cloud Stream binds this consumer to "updateCommunication-in-0" (see application.yml).
// The message service sends the account number back after it sends the email and SMS.
@Configuration
public class AccountsFunctions {

    private static final Logger log = LoggerFactory.getLogger(AccountsFunctions.class);

    @Bean
    public Consumer<Long> updateCommunication(AccountService accountService) {
        return accountNumber -> {
            log.info("Updating communication status for the account number: {}", accountNumber);
            accountService.updateCommunicationStatus(accountNumber);
        };
    }
}
```

| Code | Meaning |
|---|---|
| `@Configuration` | The class creates beans. |
| `@Bean` | Spring Cloud Function finds the method as a function only if it is a bean. |
| `updateCommunication` | The function name. We use it in `application.yml` (Step 4). |
| `AccountService accountService` | A parameter of a `@Bean` method. Spring injects it. No `@Autowired` needed. |
| `accountNumber -> { ... }` | The lambda is the consumer's logic. It runs once for each message. |

---

## 4. 🗄️ Step 3 — The Communication Switch Column

The consumer calls `updateCommunicationStatus`. That method needs a place to store the flag. We add it in three files.

### schema.sql

Add a new column after `branch_address` in the `accounts` table:

```sql
CREATE TABLE IF NOT EXISTS accounts (
  ...
  branch_address VARCHAR(200) NOT NULL,
  communication_sw BOOLEAN,
  created_at TIMESTAMP NOT NULL,
  ...
);
```

`BOOLEAN` holds only `true` or `false`. A new account starts with `NULL`. It becomes `true` when the message service replies.

### Account entity

Add the matching field after `branchAddress` in `entity/Account.java`:

```java
// true once the message service has sent the email and SMS for this account.
@Column(name = "communication_sw")
private Boolean communicationSw;
```

### AccountService

Add the method that sets the flag:

```java
/**
 * Marks that the email and SMS for this account were sent.
 * Called by the updateCommunication consumer when the message service replies.
 *
 * @param accountNumber the account to update
 * @return true if the account was updated
 */
public boolean updateCommunicationStatus(Long accountNumber) {
    boolean isUpdated = false;
    if (accountNumber != null) {
        Account account = accountRepository.findById(accountNumber)
            .orElseThrow(() -> new ResourceNotFoundException("Account",
                "accountNumber",
                String.valueOf(accountNumber)));
        account.setCommunicationSw(true);
        accountRepository.save(account);
        logger.debug("Communication status updated for accountNumber: {}", accountNumber);
        isUpdated = true;
    }
    return isUpdated;
}
```

The logic, step by step:

1. Check that the account number is not `null`.
2. Load the account with `findById`. If it does not exist, throw `ResourceNotFoundException`.
3. Set `communicationSw` to `true`.
4. Call `save`, so the change goes to the database table.
5. Return `true`. If the number was `null`, return `false`.

> 💡 The repo has no `IAccountService` interface. `AccountService` is a concrete class, so the method goes straight into it.

---

## 5. 🔗 Step 4 — Bind the Consumer in Accounts

Spring Cloud Stream must know which bean to bind. Add this under `spring` in `accounts/src/main/resources/application.yml`:

```yaml
spring:
  # Event-driven messaging with Spring Cloud Stream on RabbitMQ.
  cloud:
    function:
      # The consumer bean that Spring Cloud Stream binds to an input (see AccountsFunctions).
      definition: updateCommunication
    stream:
      bindings:
        # Input: the message service publishes the account number here after it sends the email and SMS.
        updateCommunication-in-0:
          destination: communication-sent
          group: ${spring.application.name}  # durable queue "communication-sent.accounts"
        # Output: AccountService publishes a new-account event here with StreamBridge.
        sendCommunication-out-0:
          destination: send-communication
```

The `spring.rabbitmq` block (host `localhost`, port `5672`, `guest` / `guest`) is the same as in the previous note.

| Property | Meaning |
|---|---|
| `spring.cloud.function.definition` | The function bean to bind. One name here, because accounts has one function. |
| `updateCommunication-in-0` | Input binding: function name + `-in-0`. It reads from a queue. |
| `destination: communication-sent` | Must be the **same** name as the message service's output destination. This is the link. |
| `group: ${spring.application.name}` | The consumer group is `accounts`. The queue becomes `communication-sent.accounts`. |
| `sendCommunication-out-0` | The output binding from the previous note. `StreamBridge` uses it. |

### Many functions

What if a service has several **independent** functions? Separate them with a semicolon, for example `definition: function1;function2;function3`.

| Separator | Meaning |
|---|---|
| `|` (pipe) | **Compose** the functions. The output of one is the input of the next. |
| `;` (semicolon) | **Separate** functions. Each gets its own bindings. |

---

## 6. 👥 Why the Consumer Group Matters

With one instance, the `group` looks unimportant. In production you run **many** instances, for scale and high availability. Say three accounts instances are running.

| | No `group` | `group: accounts` |
|---|---|---|
| Queues | One queue **per instance**, with a random suffix | **One shared** queue |
| Who gets a message | **All three** instances | **Only one** instance |
| Result | The same account is updated three times (duplicate work) | Each message is processed once |
| Durable? | No | Yes. If all instances go down, the message waits in the queue |
| Queue name | Random | Clean: `communication-sent.accounts` |

```mermaid
flowchart LR
    EX["exchange<br/>communication-sent"] --> Q["queue<br/>communication-sent.accounts"]
    Q -->|"message 1"| A1["accounts #1"]
    Q -->|"message 2"| A2["accounts #2"]
    Q -->|"message 3"| A3["accounts #3"]

    classDef ex fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef q fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class EX ex
    class Q q
    class A1,A2,A3 svc
```

> 🎯 Rule: **always set a `group` on an input binding.** This is why both input bindings in the repo use `${spring.application.name}`.

---

## 7. 🔄 The Full Two-Way Flow

Each side owns one output and one input. The destination names must match across the services.

| Service | Binding | Direction | Destination | RabbitMQ object |
|---|---|---|---|---|
| accounts | `sendCommunication-out-0` | out | `send-communication` | exchange |
| message | `emailsms-in-0` | in | `send-communication` | queue `send-communication.message` |
| message | `emailsms-out-0` | out | `communication-sent` | exchange |
| accounts | `updateCommunication-in-0` | in | `communication-sent` | queue `communication-sent.accounts` |

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant C as Client (Postman)
    participant G as Gateway :8072
    participant A as accounts :8080
    participant R as RabbitMQ :5672
    participant M as message :9010
    rect rgba(37,99,235,0.25)
        C->>G: POST /peoplebank/accounts/api/create
        G->>A: forward the request
        A->>A: save customer + account
        A->>R: StreamBridge.send("sendCommunication-out-0", AccountsMsgDto)
        A-->>G: 201 Created
        G-->>C: 201 Created
    end
    rect rgba(5,150,105,0.25)
        R->>M: queue send-communication.message
        M->>M: email() then sms()
    end
    rect rgba(217,119,6,0.25)
        M->>R: account number (return value of sms)
        R->>A: queue communication-sent.accounts
        A->>A: updateCommunication: communicationSw = true
    end
```

Note the order. The client gets `201` **before** the message service runs. The `communicationSw` update happens later, in the background.

---

## 8. 🧪 Demo — Run the Services Locally

### Start

1. Keep the RabbitMQ container running (from the earlier notes).
2. Restart **accounts** and **message**. Both changed a lot.
3. Restart the **gateway** too. When accounts restarts, restart the gateway, because it depends on accounts.

### Check the new column

Open the accounts H2 console at `http://localhost:8080/h2-console`. Check that the `ACCOUNTS` table has the `COMMUNICATION_SW` column. Spring Boot creates it at startup from `schema.sql`, because the database is in-memory. If the column is missing, the demo does not work.

### Check RabbitMQ

Open the management console at http://localhost:15672 (login `guest` / `guest`).

| Tab | What you should see |
|---|---|
| **Exchanges** | `send-communication` and `communication-sent` |
| **Queues** | `send-communication.message` and the new `communication-sent.accounts` |

`communication-sent.accounts` is the queue that accounts reads from.

> 💡 In the lecture, the console also showed an extra exchange, `emailsms-out-0`. It was an **orphan**. An earlier run had the function but no destination for its output binding, so Spring Cloud Stream created a default exchange named after the binding. The old exchange stays until you recreate the RabbitMQ container. A fresh container does not have it. You can ignore it.

### Send the request

In Postman, open the folder **Gateway Server - Security** → **Accounts create - Client Credentials**. Get a new access token, then send this body:

```json
{
    "name": "Hari Om",
    "email": "hari@example.com",
    "mobileNumber": "1234567890"
}
```

You get **201**. (When you run accounts without the gateway, use **Accounts** → **Create Customer** instead.)

### Check the result

Query the table in the H2 console:

```sql
SELECT * FROM ACCOUNTS;
```

`COMMUNICATION_SW` is `TRUE` for the new account.

The accounts console shows the full chain:

```text
Sending communication request for the details: AccountsMsgDto[accountNumber=..., name=Hari Om, email=hari@example.com, mobileNumber=1234567890]
Is the communication request successfully triggered? true
Updating communication status for the account number: ...
```

After the last line, Hibernate runs a `select` (the `findById`), then an `update` (the `save`).

> 💡 In the lecture, a breakpoint in accounts stopped the flow. This confirmed that a message came from message back to accounts.

> 🎯 The whole flow runs **asynchronously** through RabbitMQ. Use event streaming where you can, because it reduces **temporal coupling**: the services do not need to be up at the same time.

---

## 9. 🐳 Step 5 — Build the Docker Images

Stop all the services you started locally. Delete the old containers too, because Compose will create them again.

### New tag: s13

Change the image tag from `s12` to `s13` everywhere. In each `pom.xml` the Jib image is now:

```xml
<image>vikas9dev/${project.artifactId}:s13</image>
```

### Add message to the build scripts

The build scripts must build the new service. In `build-scripts/build-images.sh`:

```bash
DEFAULT_SERVICES=(configserver eurekaserver accounts loans cards gatewayserver message)
```

`build-images.cmd` gets the same change for Windows users.

### Build

From the repo root:

```bash
./build-scripts/build-images.sh -p
```

On Windows, run `build-scripts\build-images.cmd -p`. The `-p` flag builds the services in **parallel**. After a few minutes you have **7 images** with the tag `s13`. The `message` image is new in this part.

---

## 10. 🧩 Step 6 — Add RabbitMQ and Message to Docker Compose

Open `docker-compose/compose.yml`. Change every image tag default from `s12` to `s13`. Then add two services.

### The rabbitmq service

```yaml
rabbitmq:
    image: rabbitmq:4-management
    container_name: rabbitmq
    ports:
        - "5672:5672"
        - "15672:15672"
    healthcheck:
        test: rabbitmq-diagnostics check_port_connectivity
        interval: 10s
        timeout: 5s
        retries: 10
        start_period: 5s
    environment:
        RABBITMQ_DEFAULT_USER: "${RABBITMQ_DEFAULT_USER:-guest}"
        RABBITMQ_DEFAULT_PASS: "${RABBITMQ_DEFAULT_PASS:-guest}"
    deploy:
        resources:
            limits:
                memory: 512m
    extends:
        file: common-config.yml
        service: network-deploy-service
```

| Part | Meaning |
|---|---|
| `rabbitmq:4-management` | RabbitMQ with the management console |
| `5672` | AMQP (Advanced Message Queuing Protocol). The services connect here |
| `15672` | The management console in the browser |
| `healthcheck` | `rabbitmq-diagnostics check_port_connectivity`. Other services wait until this passes |
| `RABBITMQ_DEFAULT_USER` / `_PASS` | Read from the environment. The default is `guest` |
| `extends: network-deploy-service` | Puts RabbitMQ on the same Docker network as the services |

### The env files

In `.env`, `qa.env` and `prod.env`, set `IMAGE_TAG=s13` and add two lines: `RABBITMQ_DEFAULT_USER=guest` and `RABBITMQ_DEFAULT_PASS=guest`.

> ⚠️ `guest` / `guest` is fine for local work only. Change the username and password in higher environments.

### Update accounts

accounts now needs RabbitMQ. Add it to `depends_on`, and pass the host name:

```yaml
depends_on:
    # configserver and eurekaserver stay as before
    rabbitmq:
        condition: service_healthy
environment:
    SPRING_APPLICATION_NAME: "accounts"
    # Inside the Docker network RabbitMQ is rabbitmq:5672, not localhost:5672.
    SPRING_RABBITMQ_HOST: "rabbitmq"
    SPRING_RABBITMQ_USERNAME: "${RABBITMQ_DEFAULT_USER:-guest}"
    SPRING_RABBITMQ_PASSWORD: "${RABBITMQ_DEFAULT_PASS:-guest}"
```

Why? `application.yml` says `spring.rabbitmq.host: localhost`. Inside a container, `localhost` is the container itself. `SPRING_RABBITMQ_HOST` overrides it with the service name `rabbitmq`.

### The message service

```yaml
message:
    image: "vikas9dev/message:${IMAGE_TAG:-s13}"
    container_name: message-ms
    healthcheck:
        # The Java 25 base image (eclipse-temurin) has no curl or wget, so bash sends the HTTP request itself.
        test: ["CMD", "bash", "-c", 'exec 3<>/dev/tcp/localhost/9010 && printf "GET /actuator/health/readiness HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && grep -q UP <&3']
        interval: 10s
        timeout: 5s
        retries: 10
        start_period: 10s
    depends_on:
        rabbitmq:
            condition: service_healthy
    environment:
        SPRING_APPLICATION_NAME: "message"
        SPRING_RABBITMQ_HOST: "rabbitmq"
        SPRING_RABBITMQ_USERNAME: "${RABBITMQ_DEFAULT_USER:-guest}"
        SPRING_RABBITMQ_PASSWORD: "${RABBITMQ_DEFAULT_PASS:-guest}"
    extends:
        file: common-config.yml
        service: microservice-base-config
```

| Part | Meaning |
|---|---|
| No `ports` | Nobody calls message over HTTP. It talks only to RabbitMQ |
| `healthcheck` | Calls `/actuator/health/readiness` on port 9010. This is why message has `spring-boot-starter-webmvc` |
| `depends_on: rabbitmq` | Starts only after RabbitMQ is healthy |
| `microservice-base-config` | Network + OTLP (OpenTelemetry Protocol) settings. No config server and no Eureka, because message does not use them |

Startup order: `rabbitmq` becomes healthy first. Then `message` starts, and `accounts` starts once configserver, eurekaserver and rabbitmq are all healthy.

---

## 11. 🚀 Demo — Run Everything with Docker Compose

From the `docker-compose` folder, start with the prod profile:

```bash
docker compose --env-file prod.env up -d
```

All services start with the prod profile. This time there is a new container: `message-ms`. Wait a few minutes until all containers are healthy.

### Test

1. In Postman, get a new access token.
2. Send **Accounts create - Client Credentials** with mobile number `1234567890`.
3. You get **201**.

### Read the logs

Open the `message-ms` container logs:

```text
Sending email with the details: AccountsMsgDto[accountNumber=..., name=Hari Om, email=hari@example.com, mobileNumber=1234567890]
Sending sms with the details: AccountsMsgDto[accountNumber=..., name=Hari Om, email=hari@example.com, mobileNumber=1234567890]
```

Open the `accounts-ms` container logs:

```text
Sending communication request for the details: AccountsMsgDto[...]
Is the communication request successfully triggered? true
Updating communication status for the account number: ...
```

The same flow works inside the Docker network. You can also watch the queues at http://localhost:15672.

### Clean up

```bash
docker compose --env-file prod.env down
```

This removes all the containers. The section ends here. The next part builds the same flow with Apache Kafka. Since we know Spring Cloud Stream and Spring Cloud Function now, the change is small.

---

## 12. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Service layer | `IAccountService` interface + `AccountServiceImpl` | One concrete class, `AccountService` |
| Entity column | `@Column` was optional (same name as the field) | `@Column(name = "communication_sw")` on `communicationSw` |
| RabbitMQ service name | `rabbit` (host name `rabbit`) | `rabbitmq`, image `rabbitmq:4-management` |
| RabbitMQ credentials | `${VAR}` with no default; Compose fails if not set | `${RABBITMQ_DEFAULT_USER:-guest}`, default `guest` |
| Credentials in services | Only the host was injected | `SPRING_RABBITMQ_HOST`, `_USERNAME` and `_PASSWORD` for accounts and message |
| message in Compose | extends `network-deploy-service`, no healthcheck | extends `microservice-base-config` (OTLP), with a readiness healthcheck |
| Web server in message | not in the course | `spring-boot-starter-webmvc`, only so `/actuator/health` works |
| Gateway path | `/<course-bank>/accounts/**` | `/peoplebank/accounts/**` |
| Versions | Spring Boot 4.1 | Spring Boot 4.2.0, Spring Cloud 2026.0.0, Java 25 |

---

## 13. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Return path | message → `communication-sent` exchange → `communication-sent.accounts` queue → accounts |
| Output from a function | `emailsms-out-0` sends the **return value** of `sms` (the account number). No `StreamBridge` |
| Consumer | `Consumer<Long> updateCommunication(AccountService)`: input, no output |
| Function definition | `|` composes functions; `;` lists independent ones |
| Binding names | `<function>-in-0` reads, `<function>-out-0` writes |
| The link | The output destination of one service = the input destination of the other |
| Consumer group | `group: ${spring.application.name}`: one durable shared queue, each message processed once |
| Database flag | `communication_sw BOOLEAN` → `communicationSw` → set to `true` by `updateCommunicationStatus` |
| Async | The client gets `201` before the email and SMS run |
| Docker images | Tag `s13`, 7 services, `build-images.sh -p` |
| Compose | `rabbitmq` (5672, 15672, healthcheck) + `message`; accounts `depends_on` rabbitmq |
| Host override | `SPRING_RABBITMQ_HOST=rabbitmq`, because `localhost` is wrong inside a container |

> 🎯 **Interview Tip:** "After accounts creates an account, it publishes an event with `StreamBridge`. The message service is a composed Spring Cloud Function, `email|sms`. Spring Cloud Stream sends the return value of `sms`, the account number, to the `communication-sent` exchange. So the function has no broker code. accounts reads it with a `Consumer<Long>` bean and sets `communicationSw` to true. Every input binding has a consumer group, so with many instances each event is processed once, and the durable queue keeps it if all instances are down. The client gets 201 at once, so the services have no temporal coupling."
