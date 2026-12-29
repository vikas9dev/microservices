# Spring Cloud Function and the Message Service

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Event-Driven Microservices and RabbitMQ](01_Event_Driven_Microservices_and_RabbitMQ.md)  
> ➡️ Next: [Spring Cloud Stream and Async Communication](03_Spring_Cloud_Stream_and_Async_Communication.md)

> 💡 **The repo has all this code.** The new service is in `message/`: `pom.xml`, `src/main/resources/application.yml`, `.../dto/AccountsMsgDto.java` and `.../functions/MessageFunctions.java`. The repo shows the **final** state of the part. Its `pom.xml` already has the Spring Cloud Stream and RabbitMQ dependencies from the next note. This note explains the Spring Cloud Function side.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Why Spring Cloud Function](#2--why-spring-cloud-function)
3. [Supplier, Function and Consumer](#3--supplier-function-and-consumer)
4. [One Function, Many Ways to Run It](#4--one-function-many-ways-to-run-it)
5. [Step 1 — Create the Message Project](#5--step-1--create-the-message-project)
6. [Step 2 — The AccountsMsgDto Record](#6--step-2--the-accountsmsgdto-record)
7. [Step 3 — The email and sms Functions](#7--step-3--the-email-and-sms-functions)
8. [Step 4 — Port and Log Pattern](#8--step-4--port-and-log-pattern)
9. [Step 5 — Course Demo: Functions as REST APIs](#9--step-5--course-demo-functions-as-rest-apis)
10. [Step 6 — Compose email and sms](#10--step-6--compose-email-and-sms)
11. [Step 7 — Remove the Web Dependency](#11--step-7--remove-the-web-dependency)
12. [Course vs Repo](#12--course-vs-repo)
13. [Key Takeaways](#13--key-takeaways)

---

## 1. 🧭 Where We Are

The previous note explained the publisher–subscriber model and RabbitMQ. Now we build the first piece: a new **message** service.

The message service has one job:

1. Receive an event from the message broker (RabbitMQ).
2. Send an email and an SMS to the customer.
3. Tell the accounts service that the communication is done.

```mermaid
flowchart LR
    A["accounts<br/>:8080"]:::svc -->|"new account event"| R1["RabbitMQ<br/>send-communication"]:::broker
    R1 --> M["message :9010<br/>email → sms"]:::msg
    M -->|"account number"| R2["RabbitMQ<br/>communication-sent"]:::broker
    R2 --> A
    classDef svc fill:#2563EB,stroke:#2563EB,color:#fff
    classDef broker fill:#D97706,stroke:#D97706,color:#fff
    classDef msg fill:#7C3AED,stroke:#7C3AED,color:#fff
```

This note covers only the **message** service itself (lectures 05–08). The RabbitMQ wiring comes in the next note.

> 💡 The email and SMS are **not** really sent. The functions only write a log line. The course keeps the business logic small, so the focus stays on Spring Cloud Function, Spring Cloud Stream and RabbitMQ.

---

## 2. 💡 Why Spring Cloud Function

The other services (accounts, loans, cards) use the normal REST style:

- `@RestController`
- `@GetMapping`, `@PostMapping`

The message service does **not** use this style. It uses **Spring Cloud Function** instead.

### What it is

Spring Cloud Function lets you write business logic as plain Java **functions**. Spring Cloud Function takes care of the rest: how the function is called and from where.

You write each function with one of the three standard functional interfaces from Java 8 (`java.util.function`):

- `Supplier`
- `Function`
- `Consumer`

### The problem with the REST-only style

If you write your business logic only as REST APIs, you can use it only where REST works. Then these questions have no easy answer:

| New need | REST-only style |
|---|---|
| Read events from a broker (stream the data) | Big code changes in the service |
| Deploy to a serverless platform | Big code changes in the service |
| A new technology comes next year | Big code changes again |

With Spring Cloud Function, the developer writes only the business logic. You choose **how to expose it** with a few properties in `application.yml` and the right dependency.

> 🎯 This is why Spring Cloud Function fits **event-driven** microservices well. The same function can move to a new technology with very little change.

### Advantages (from the lecture)

| Advantage | Meaning |
|---|---|
| Choice of style | Write functions in a reactive, imperative or hybrid style |
| Plain POJO functions | The logic is in simple Java functions. POJO = Plain Old Java Object |
| Composition | Join many functions into one unit (Step 6) |
| REST for free | With the web dependency, every function becomes an HTTP endpoint |
| Streaming | With Spring Cloud Stream, the functions read from and write to RabbitMQ or Apache Kafka |
| Serverless | Package the functions for AWS Lambda, Microsoft Azure Functions or Google Cloud Functions |

### The documentation

The lecture opens the project page: spring.io → **Spring Cloud** → **Spring Cloud Function**. The page lists the project goals:

- Write business logic as functions.
- Keep the business logic apart from the runtime. The same code runs as a web endpoint, a stream processor or a task.
- Run the logic standalone, on your machine or on a PaaS (Platform as a Service).
- Adapters for AWS Lambda, Microsoft Azure and Google Cloud Functions.

The **LEARN** button opens the reference docs. They have sections for standalone web apps, standalone streaming apps, packaged functions and the serverless adapters.

---

## 3. 🧩 Supplier, Function and Consumer

Every piece of business logic fits one of three shapes:

| Interface | Input | Output | Other names | Abstract method |
|---|---|---|---|---|
| `Supplier<T>` | none | yes (`T`) | Producer, Publisher, Source | `T get()` |
| `Function<T, R>` | yes (`T`) | yes (`R`) | Processor | `R apply(T t)` |
| `Consumer<T>` | yes (`T`) | none | Subscriber, Sink | `void accept(T t)` |

- **Supplier:** no input, but it gives an output. It "supplies" data.
- **Function:** takes an input, processes it, and gives an output.
- **Consumer:** the opposite of a Supplier. It takes an input and gives no output.

> 💡 Can business logic fit none of these? No. Either it takes no input and gives an output, takes an input and gives no output, or takes an input and gives an output. So these three cover every case.

In this part we use two of them:

| Where | Interface | Bean |
|---|---|---|
| message service | `Function` | `email`, `sms` (this note) |
| accounts service | `Consumer` | `updateCommunication` (note 4) |

---

## 4. 🔀 One Function, Many Ways to Run It

You write the function **once**. The dependency you add decides how it runs.

```mermaid
flowchart LR
    F["Your function<br/>email / sms"]:::fn --> W["HTTP endpoint<br/>spring-cloud-function-web"]:::web
    F --> S["Broker events<br/>Spring Cloud Stream"]:::stream
    F --> L["Serverless<br/>AWS Lambda adapter"]:::cloud
    classDef fn fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef web fill:#0891B2,stroke:#0891B2,color:#fff
    classDef stream fill:#059669,stroke:#059669,color:#fff
    classDef cloud fill:#D97706,stroke:#D97706,color:#fff
```

| Way to run | What you add | Used in this part? |
|---|---|---|
| HTTP endpoint | `spring-cloud-starter-function-web` | Course demo only (Step 5), then removed |
| Broker events | `spring-cloud-stream` + a binder (RabbitMQ) | ✅ Yes — the next note |
| Serverless | A Spring Cloud Function adapter | ❌️ No |

---

## 5. 🛠️ Step 1 — Create the Message Project

The lecture creates the project on **start.spring.io**:

| Field | Value |
|---|---|
| Project | Maven |
| Language | Java |
| Spring Boot | the default stable version |
| Group | `com.knowprogram` (this repo) |
| Artifact | `message` |
| Package name | `com.knowprogram.message` |
| Packaging | Jar |
| Configuration | YAML |
| Java | the latest LTS (Long-Term Support) version — **25** in this repo |
| Dependency | **Function** (Spring Cloud) — this adds `spring-cloud-function-context` |

The lecture copies the code of the previous part into a new folder. Then it adds the new `message` project next to the six old services. So the workspace now has **seven** applications:

| Service | Port |
|---|---|
| configserver | 8071 |
| eurekaserver | 8070 |
| gatewayserver | 8072 |
| accounts | 8080 |
| loans | 8090 |
| cards | 9000 |
| **message** (new) | **9010** |

The message project gets two new packages:

| Package | Holds |
|---|---|
| `dto` | `AccountsMsgDto` — the data that comes from the broker |
| `functions` | `MessageFunctions` — the business logic as functions |

---

## 6. 📦 Step 2 — The AccountsMsgDto Record

The accounts service sends a message to the broker. The message service receives it in this shape. DTO = Data Transfer Object.

`message/src/main/java/com/knowprogram/message/dto/AccountsMsgDto.java`:

```java
package com.knowprogram.message.dto;

/**
 * The event accounts publishes after it creates an account.
 * It must have the same fields as accounts' AccountsMsgDto, because Spring Cloud Stream
 * sends it as JSON and maps the JSON back to this record by field name.
 */
public record AccountsMsgDto(Long accountNumber, String name, String email, String mobileNumber) {
}
```

### Why a record

| Record feature | Why it helps here |
|---|---|
| The compiler creates the accessor methods | Less code to write |
| All fields are `final` | Once the object is built, nobody can change the event |
| Accessors have **no** `get` prefix | You call `accountNumber()`, not `getAccountNumber()` |

### The four fields

| Field | Used for |
|---|---|
| `accountNumber` | Sent back to accounts after the communication (Step 3) |
| `name` | The customer name, e.g. Hari Om |
| `email` | Needed to send the email, e.g. `hari@example.com` |
| `mobileNumber` | Needed to send the SMS, e.g. `1234567890` |

> 💡 A real project would send much more data. Four fields are enough for the demo.

> ⚠️ The accounts service has its own copy of this record (`accounts/.../dto/AccountsMsgDto.java`) with the **same fields**. The message travels as JSON. Spring maps the JSON back to the record **by field name**, so the names must match.

---

## 7. ⚙️ Step 3 — The email and sms Functions

Create `MessageFunctions` in the `functions` package.

`message/src/main/java/com/knowprogram/message/functions/MessageFunctions.java`:

```java
package com.knowprogram.message.functions;

import com.knowprogram.message.dto.AccountsMsgDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.Function;

// Plain Java functions. Spring Cloud Function composes them as "email|sms" (see application.yml),
// and Spring Cloud Stream binds the composed function to RabbitMQ. No messaging code is needed here.
@Configuration
public class MessageFunctions {

    private static final Logger log = LoggerFactory.getLogger(MessageFunctions.class);

    // Returns the same DTO, so the next function (sms) gets it as input.
    @Bean
    public Function<AccountsMsgDto, AccountsMsgDto> email() {
        return accountsMsgDto -> {
            log.info("Sending email with the details: {}", accountsMsgDto);
            return accountsMsgDto;
        };
    }

    // Returns only the account number. Spring Cloud Stream publishes it to "communication-sent",
    // so accounts can mark the communication as sent.
    @Bean
    public Function<AccountsMsgDto, Long> sms() {
        return accountsMsgDto -> {
            log.info("Sending sms with the details: {}", accountsMsgDto);
            return accountsMsgDto.accountNumber();
        };
    }

}
```

### Line by line

| Code | Meaning |
|---|---|
| `@Configuration` | The class defines beans. Spring creates them at startup. |
| `Function<AccountsMsgDto, AccountsMsgDto>` | `java.util.function.Function<T, R>`. `T` is the input type, `R` is the output type. |
| `return accountsMsgDto -> { ... };` | The method returns a **lambda**. The lambda is the body of `apply(T)`. |
| `log.info(...)` | The "business logic". Assume a log line means the email or SMS was sent. |
| `@Bean` | Registers the function as a Spring bean. Spring Cloud Function finds `Function`, `Supplier` and `Consumer` beans and adds them to its **function catalog**. |
| Method name `email` / `sms` | The bean name is the **function name**. Later it becomes the HTTP path (Step 5) and part of the binding name (next note). |

> ⚠️ **Import the right `Function`.** It must be `java.util.function.Function`. Your IDE may offer other classes with the same name.

> ⚠️ **No `@Bean`, no function.** Without `@Bean`, the method is a normal Java method. Spring Cloud Function does not see it.

### Why these input and output types

The two functions run **one after the other** as one unit (Step 6). The output of `email` becomes the input of `sms`.

| Function | Input | Output | Why |
|---|---|---|---|
| `email` | `AccountsMsgDto` | `AccountsMsgDto` (the same object) | `sms` needs all the same data (it needs the mobile number) |
| `sms` | `AccountsMsgDto` | `Long` (the account number) | After the communication, the message service tells accounts "done". Accounts finds the row by account number and updates a new column (note 4) |

When the lecture changes the `sms` output type to `Long`, the old `return accountsMsgDto;` no longer compiles. The fix is `return accountsMsgDto.accountNumber();`. The record accessor returns a `Long`, so the types match.

> 💡 You could write both pieces of logic in one function. The course uses two functions to show **function composition**.

---

## 8. 🔧 Step 4 — Port and Log Pattern

The lecture renames `application.yaml` to `application.yml`, to match the other services. It then adds the port and the console log pattern.

The relevant lines of `message/src/main/resources/application.yml`:

```yaml
server:
  port: 9010
spring:
  application:
    name: message

logging:
  pattern:
    console: ${CONSOLE_LOG_PATTERN:%green(%d{HH:mm:ss.SSS}) %blue(%-5level) %red([%thread]) %yellow(%logger{15}) %magenta([traceId=%X{traceId:-},spanId=%X{spanId:-}]) - %cyan(%msg%n)}
```

| Property | Why |
|---|---|
| `server.port: 9010` | The message service runs on port 9010 |
| `spring.application.name: message` | Created by start.spring.io. The next note also uses it as the consumer group name |
| `logging.pattern.console` | The same log pattern as the other services |

> 💡 The repo file has more: the function definition (Step 6), the Stream bindings and RabbitMQ settings (next note), and the `management.*` observability properties from Part 8.

---

## 9. 🌐 Step 5 — Course Demo: Functions as REST APIs

> ⚠️ **This step is a course demo only.** The repo does **not** have it. The message service in this repo exposes no HTTP endpoints for its functions. The Postman **Message** folder still has the three demo requests (**Email**, **Sms**, **EmailSms**, marked "course demo"). They return 404 until you add the dependency below. The actuator requests in the same folder work as is.

The lecture shows how easy it is to turn the functions into REST APIs. It adds one dependency to `message/pom.xml`:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-function-context</artifactId>
</dependency>
<!-- Course demo only: exposes every function as an HTTP endpoint -->
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-function-web</artifactId>
</dependency>
```

| Dependency | Job |
|---|---|
| `spring-cloud-function-context` | Finds the function beans and builds the **function catalog** at startup. The startup log shows this |
| `spring-cloud-starter-function-web` | Exposes each function in the catalog as an HTTP endpoint |

### The rule: path = function name

| Function | HTTP call |
|---|---|
| `email` | `POST http://localhost:9010/email` |
| `sms` | `POST http://localhost:9010/sms` |

The request body is JSON with the four record fields:

```json
{
    "accountNumber": 1023456789,
    "name": "Hari Om",
    "email": "hari@example.com",
    "mobileNumber": "1234567890"
}
```

### What the lecture shows

| Request | Breakpoint stops in | Console log | Response body |
|---|---|---|---|
| `POST /email` | `email()` lambda | `Sending email with the details: ...` | The same JSON that was sent |
| `POST /sms` | `sms()` lambda | `Sending sms with the details: ...` | Only the account number |

In Postman, the body type is **raw** → **JSON**, and the method is **POST**.

> 🎯 The point: nobody wrote a REST controller. The business logic was written as functions. One dependency turned them into REST APIs.

---

## 10. 🔗 Step 6 — Compose email and sms

Now we want **one** call that runs both functions as one logical unit. This is **function composition**.

Add this to `message/src/main/resources/application.yml` (repo code):

```yaml
spring:
  cloud:
    function:
      # Compose the two functions: the output of email() becomes the input of sms().
      definition: email|sms
```

| Part | Meaning |
|---|---|
| `spring.cloud.function.definition` | Which function (or composed function) Spring Cloud Function should use |
| `email\|sms` | The pipe symbol `\|` joins the functions. `email` runs first; its output goes into `sms` |
| More functions | You can join any number: `a\|b\|c` |

### The composed REST call (course demo)

The composed function gets one path: the function names **joined, with no pipe and no space**.

| Definition | HTTP path |
|---|---|
| `email\|sms` | `POST http://localhost:9010/emailsms` |

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant P as Postman
    participant M as message :9010
    participant E as email()
    participant S as sms()
    P->>M: POST /emailsms (AccountsMsgDto JSON)
    rect rgba(37,99,235,0.25)
        M->>E: apply(AccountsMsgDto)
        E->>E: log "Sending email with the details"
        E-->>M: AccountsMsgDto
    end
    rect rgba(5,150,105,0.25)
        M->>S: apply(AccountsMsgDto)
        S->>S: log "Sending sms with the details"
        S-->>M: accountNumber (Long)
    end
    M-->>P: account number
```

Two rules for the composed call:

1. **Input** = what the **first** function (`email`) expects: the `AccountsMsgDto` JSON.
2. **Output** = what the **last** function (`sms`) returns: the account number. The output of `email` never reaches the client.

The lecture result: the response is the account number. The console shows two log lines, **email first, then SMS**. So both functions ran as one unit.

> 💡 The composed name also matters for RabbitMQ. In the next note, the binding names start with `emailsms` (`emailsms-in-0`, `emailsms-out-0`) — the same joined name.

---

## 11. ↩️ Step 7 — Remove the Web Dependency

At the end of lecture 08, the course **removes** `spring-cloud-starter-function-web` from `pom.xml`. We do not want the functions as REST APIs. We want them connected to RabbitMQ.

| File | What to do |
|---|---|
| `pom.xml` | ❌️ Remove `spring-cloud-starter-function-web` |
| `application.yml` | ✅ **Keep** `spring.cloud.function.definition: email\|sms`. The event model needs it too |

To connect functions to RabbitMQ (or Kafka), you add **Spring Cloud Stream** next to Spring Cloud Function. That is the next note.

### The repo's final pom.xml (for reference)

The repo has the end state of the whole part. These are the messaging and web dependencies in `message/pom.xml`:

```xml
<!-- Not in the course: a web server so /actuator/health works for the Docker healthcheck.
     It does not expose the functions over HTTP (that needs spring-cloud-function-web). -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-webmvc</artifactId>
</dependency>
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

| Point | Detail |
|---|---|
| No `spring-cloud-function-context` line | `spring-cloud-stream` brings it in as a transitive dependency. The function catalog still works |
| `spring-boot-starter-webmvc` | Only for `/actuator/health` (used by the Docker healthcheck). It does **not** turn `email` or `sms` into endpoints. Only `spring-cloud-function-web` does that |
| Stream and binder | Explained in the next note |

---

## 12. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Spring Boot | 4.1 | 4.2.0 (Spring Cloud 2026.0.0, Java 25) |
| Group / package | the course's own group | `com.knowprogram` / `com.knowprogram.message` |
| Function dependency | `spring-cloud-function-context` listed in `pom.xml` | Not listed. It comes through `spring-cloud-stream` |
| `spring-cloud-starter-function-web` | Added for the REST demo, then removed | Never present |
| HTTP endpoints `/email`, `/sms`, `/emailsms` | Shown in Postman (a "message" folder) | None (they return 404). Postman **Message** has them as "course demo" requests, plus `/actuator/functions` and `/actuator/bindings`, which work |
| Web starter | None after the rollback | `spring-boot-starter-webmvc`, only for the actuator health check in Docker Compose |
| Final `pom.xml` at the end of lecture 08 | Function context only | Already has Stream + RabbitMQ binder (the part's end state) |
| Demo in this repo | Call the functions over HTTP | Create an account (Postman **Gateway Server - Security** → **Accounts create - Client Credentials**, or **Accounts** → **Create Customer** when accounts runs alone). Then read the message service logs and the RabbitMQ console at http://localhost:15672 (guest/guest). Or send Postman **RabbitMQ** → **Publish Account Event** to start step 4 without accounts. Notes 3 and 4 show this |
| Extra repo files | — | `logback-spring.xml` and `config/OpenTelemetryLoggingConfig.java` (observability from Part 8) |

---

## 13. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Message service | New service, port 9010. Receives an event, "sends" email and SMS (log lines), returns the account number |
| Spring Cloud Function | Write business logic as plain `Supplier` / `Function` / `Consumer` beans. The runtime (HTTP, broker, serverless) is chosen by dependencies and properties |
| Three shapes | `Supplier<T>`: no input, output. `Function<T, R>`: input and output. `Consumer<T>`: input, no output |
| Registration | `@Bean` on a method that returns the functional interface. Spring adds it to the **function catalog** |
| DTO | `record AccountsMsgDto(Long accountNumber, String name, String email, String mobileNumber)`. Same fields in accounts and message |
| `email` | `Function<AccountsMsgDto, AccountsMsgDto>` — returns the same object for the next function |
| `sms` | `Function<AccountsMsgDto, Long>` — returns `accountNumber()` so accounts can mark the communication as sent |
| REST demo | `spring-cloud-starter-function-web` → `POST /email`, `POST /sms`. Path = function name. Course only |
| Composition | `spring.cloud.function.definition: email\|sms`. Input of the first, output of the last. REST path `/emailsms` |
| Rollback | Remove the web dependency, **keep** the definition property |
| Repo extra | `spring-boot-starter-webmvc` only for `/actuator/health`. It does not expose the functions |

> 🎯 **Interview Tip:** "Our message service has no REST controller. Its logic is two Spring Cloud Function beans: `email` and `sms`, both `java.util.function.Function`. We compose them with `spring.cloud.function.definition: email|sms`, so `email`'s output becomes `sms`'s input. `sms` returns the account number. The same functions can be HTTP endpoints with the function-web starter, or broker consumers with Spring Cloud Stream. Only the dependencies and properties change, not the business code."
