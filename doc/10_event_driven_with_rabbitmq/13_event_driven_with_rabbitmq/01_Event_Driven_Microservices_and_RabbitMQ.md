# Event-Driven Microservices and RabbitMQ

> [!NOTE]
> 📖 **CONCEPT** — why we need event-driven microservices, temporal coupling, sync vs async communication, the pub/sub and event streaming models, the accounts → message flow we build, and RabbitMQ basics (producer, exchange, queue, consumer, AMQP).  
> ⬅️ Previous: [Authorization Code Grant and Docker Compose](../../09_security/12_microservices_security/05_Authorization_Code_Grant_and_Docker_Compose.md)  
> ➡️ Next: [Spring Cloud Function and the Message Service](02_Spring_Cloud_Function_and_the_Message_Service.md)

> 💡 **What the repo has.** This note is theory. The next three notes build the code: the new `message` service (port 9010), the event code in `accounts`, and the `rabbitmq` container in `docker-compose/compose.yml`. Section 9 maps each idea in this note to a real part of the repo.

## Contents

1. [Challenge 10: Event-Driven Microservices](#1--challenge-10-event-driven-microservices)
2. [Loose Coupling vs Temporal Coupling](#2--loose-coupling-vs-temporal-coupling)
3. [Sync Communication: Imperative vs Reactive](#3--sync-communication-imperative-vs-reactive)
4. [What Is an Event](#4--what-is-an-event)
5. [Two Event-Driven Models: Pub/Sub vs Event Streaming](#5--two-event-driven-models-pubsub-vs-event-streaming)
6. [What We Build: Accounts and Message](#6--what-we-build-accounts-and-message)
7. [RabbitMQ Basics](#7--rabbitmq-basics)
8. [Inside the Broker: Exchanges and Queues](#8--inside-the-broker-exchanges-and-queues)
9. [The Pieces in This Repo](#9--the-pieces-in-this-repo)
10. [Course vs Repo](#10--course-vs-repo)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 🚀 Challenge 10: Event-Driven Microservices

So far the course solved nine challenges. Challenge 10 is about **event-driven microservices**.

The course starts with one question:

> How can we avoid **temporal coupling** wherever possible inside our microservice network?

To answer it, we need three ideas:

| # | Idea | Section |
|---|---|---|
| 1 | Temporal coupling, and how it differs from loose coupling | 2 |
| 2 | Why sync communication is not always needed | 3 |
| 3 | Events, event brokers and async communication | 4–8 |

To build event-driven microservices, we follow an **event-driven architecture** (EDA). In EDA, services produce and consume events. They use **async communication** and an **event broker** between them.

The course uses two Spring Cloud projects for this:

| Project | Job | Note |
|---|---|---|
| **Spring Cloud Function** | Write business logic as plain Java functions | [Note 2](02_Spring_Cloud_Function_and_the_Message_Service.md) |
| **Spring Cloud Stream** | Connect those functions to a broker like RabbitMQ | [Note 3](03_Spring_Cloud_Stream_and_Async_Communication.md) |

---

## 2. 🔗 Loose Coupling vs Temporal Coupling

These two terms sound alike. They mean different things.

### Loose coupling

We build each part of the business logic as a **separate microservice**. Each one is developed, deployed and scaled on its own.

We have done this from the start of the course:

- Account logic lives in `accounts`.
- Card logic lives in `cards`.
- Loan logic lives in `loans`.

That is loose coupling. We already have it.

### Temporal coupling

Temporal coupling happens when one service **needs an immediate response** from another service before it can continue.

Example:

1. Microservice 1 calls microservice 2.
2. Microservice 1 waits until microservice 2 answers.
3. Only then does microservice 1 continue its own work.

Microservice 1 has temporal coupling with microservice 2. If microservice 2 is slow, microservice 1 is slow too.

```mermaid
flowchart LR
    M1["Microservice 1<br/>(waits)"] -->|"sync call"| M2["Microservice 2<br/>(slow)"]
    M2 -->|"late response"| M1
    M1 --> U["End user<br/>also waits"]

    classDef svc fill:#2563EB,stroke:#2563EB,color:#fff
    classDef slow fill:#DC2626,stroke:#DC2626,color:#fff
    classDef user fill:#D97706,stroke:#D97706,color:#fff
    class M1 svc
    class M2 slow
    class U user
```

### Where it comes from

| Communication | Temporal coupling? | In our services today |
|---|---|---|
| **Synchronous** (for example REST calls) | Yes. The caller waits | ✅ All our calls so far are REST |
| **Asynchronous** (events through a broker) | No. The caller does not wait | Built in this part |

> 🎯 **Rule:** use async communication wherever possible. Sync communication is not always needed. In many real cases, async communication also meets the business need.

---

## 3. ⏳ Sync Communication: Imperative vs Reactive

There are two common ways to do sync communication.

| Approach | What the thread does | Thread use |
|---|---|---|
| **Imperative** | One thread is given to the call. It **stays blocked** until microservice 2 answers. | Wasteful |
| **Reactive** | One thread sends the call, then **goes back to the thread pool** for the next request. When the answer arrives, a thread from the pool picks it up. | Efficient |

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant T as Thread (imperative)
    participant R as Thread pool (reactive)
    participant M2 as Microservice 2
    rect rgba(37,99,235,0.25)
        T->>M2: call
        Note over T: blocked, waiting
        M2-->>T: response
    end
    rect rgba(5,150,105,0.25)
        R->>M2: call
        Note over R: thread returns to the pool
        M2-->>R: response (any free thread takes it)
    end
```

> ⚠️ **Reactive is still synchronous.** It uses threads better. But microservice 1 still does not move to the next step of its business logic until the response comes back. The temporal coupling stays.

### When sync is the right choice

Some business cases need an **immediate response** for the end user.

Example: a user opens the bank website and clicks to see the current balance. The user waits for the number on the screen. This call must be sync.

So we keep sync where the user waits. We use async everywhere else.

---

## 4. 📣 What Is an Event

An **event** is something that happens inside your microservices. It marks a **state change** or an **update** in the system.

When an event happens, we must tell the services that care about it.

### Example: an online shop

1. The user pays. The order is confirmed.
2. The order service must tell the delivery service.
3. The order service **sends an event**. The event is a notification.
4. The order service **does not wait** for the delivery to finish. It does not wait for a success response either.
5. Its only job is to send the notification. Then its job is done.

This is a classic event-driven microservice. The communication is **async**, because the sender does not wait for an answer.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant O as Order service
    participant B as Event broker
    participant D as Delivery service
    rect rgba(37,99,235,0.25)
        O->>B: event "order confirmed"
        Note over O: done, does not wait
    end
    rect rgba(217,119,6,0.25)
        B-->>D: deliver the event
        D->>D: start the delivery (later, at its own speed)
    end
```

| | Sync (REST) | Async (event) |
|---|---|---|
| Caller waits for an answer | Yes | No |
| Caller knows who handles it | Yes, it calls a URL | No, it only knows the broker |
| Slow receiver slows the caller | Yes | No |
| Good for | "Show me my balance now" | "Send a welcome email" |

---

## 5. 🔀 Two Event-Driven Models: Pub/Sub vs Event Streaming

The industry uses two main event-driven models.

### Publisher/subscriber (pub/sub) model

- The model is built around **subscriptions**.
- **Producers** create events.
- The broker sends each event to **all interested subscribers**.
- Once a subscriber gets and consumes an event, the event **cannot be replayed**.
- A subscriber that joins later **does not see past events**.

### Event streaming model

- Producers again publish events as they happen.
- The events are written to a **log**, in order, one after another.
- Consumers do not just subscribe. They can **read from any part** of the stream.
- So events **can be replayed**. A client can join at any time and still get all past events.

```mermaid
flowchart LR
    P1["Producer"] --> Q["Pub/sub broker<br/>(queue)"]
    Q -->|"consumed once,<br/>then removed"| C1["Subscriber"]
    P2["Producer"] --> L["Event stream<br/>(ordered log)"]
    L -->|"read from any<br/>position, replay"| C2["Consumer"]

    classDef prod fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef pubsub fill:#059669,stroke:#059669,color:#fff
    classDef stream fill:#0891B2,stroke:#0891B2,color:#fff
    classDef cons fill:#2563EB,stroke:#2563EB,color:#fff
    class P1,P2 prod
    class Q pubsub
    class L stream
    class C1,C2 cons
```

### How to choose

| Question | Pick |
|---|---|
| Consumers never need past events | **Pub/sub** |
| Consumers must read or replay past events | **Event streaming** |

Neither model is good or bad. Choose by your business case. In the event streaming model you can also turn off replay if you do not need it.

### Products

| Model | Popular product | In this course |
|---|---|---|
| Pub/sub | **RabbitMQ** | This part (part 10) |
| Event streaming | **Apache Kafka** | The next part (part 11) |

The two products are very different, so the course covers each in its own section.

---

## 6. 🏗️ What We Build: Accounts and Message

### Keep the old calls sync

Today, the end user does CRUD (Create, Read, Update, Delete) operations on accounts, cards and loans. Each call needs an immediate answer: did it work or not? These calls are critical to the business. So they **stay sync**. We do not change them.

### The new async scenario

When someone creates an account, two things must happen:

1. Save the new account in the database.
2. Tell the customer by **email** and **SMS** that the account is ready.

We do **not** put the email and SMS logic inside `accounts`. We build a new, separate **`message`** service for it. `accounts` only sends an event.

### The seven steps

```mermaid
flowchart LR
    U(["End user"])

    subgraph ACC["accounts microservice"]
        direction TB
        A1{{"2. Save the new account.<br/>Publish an event.<br/>Answer the user"}}
        A2{{"7. Read the event.<br/>Update the DB column:<br/>communication sent"}}
    end

    subgraph BRK["Event broker (RabbitMQ)"]
        direction TB
        Q1[("Queue that<br/>message subscribes to")]
        Q2[("Queue that<br/>accounts subscribes to")]
    end

    subgraph MSG["message service"]
        direction TB
        M1{{"4. Read the event.<br/>Send email and SMS"}}
        M2{{"5. Publish an event:<br/>communication sent"}}
    end

    U -->|"1. create account"| A1
    A1 -.->|"3. 201 Created"| U
    A1 -->|"3. account created"| Q1
    Q1 -->|"4. deliver"| M1
    M1 --> M2
    M2 -->|"6. communication sent"| Q2
    Q2 -->|"7. deliver"| A2

    classDef user fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef acc fill:#059669,stroke:#059669,color:#fff
    classDef q1 fill:#DC2626,stroke:#DC2626,color:#fff
    classDef q2 fill:#0891B2,stroke:#0891B2,color:#fff
    classDef msg fill:#D97706,stroke:#D97706,color:#fff
    class U user
    class A1,A2 acc
    class Q1 q1
    class Q2 q2
    class M1,M2 msg
```

| Step | Who | What | Sync or async |
|---|---|---|---|
| 1 | End user → `accounts` | Call the create API | Sync |
| 2 | `accounts` | Save the new account | — |
| 3 | `accounts` | Answer the user **and** send an event to the broker | Answer: sync. Event: async |
| 4 | `message` | Watches its queue. Reads the event. Sends email and SMS | Async |
| 5 | `message` | Publishes an event: "I sent the communication" | Async |
| 6 | `accounts` | Gets that event from its own queue | Async |
| 7 | `accounts` | Updates a database column: the communication is sent | — |

The email and SMS might go out one or two minutes later. The user already has the answer from step 3.

> 💡 **Why a reverse flow (steps 5–7)?** `accounts` must record that the customer got the message. So `message` reports back, also through the broker.

### What this gives us

- `message` can be slow, or even **fully down**. `accounts` is not affected.
- The two services **do not know each other**. Neither knows who sends or who reads the data.
- Each one only knows how to **push an event to the broker** or **read an event from the broker**.

The middleman between them is the **event broker**. Here it is RabbitMQ (the pub/sub model). With event streaming it would be Apache Kafka.

---

## 7. 🐰 RabbitMQ Basics

**RabbitMQ** is an open-source **message broker**. Many companies use it.

| Fact | Detail |
|---|---|
| Protocol | **AMQP** (Advanced Message Queuing Protocol) |
| Job | Flexible async messaging between two applications |
| Model | Pub/sub. Messages are not replayed by default |
| Language | Not tied to Java. One service can be in Python and another in Java |
| Default ports | 5672 (AMQP) and 15672 (management console, with the management image) |

> 💡 **RabbitMQ can now stream too.** Recent versions added event streaming, so messages can be replayed. But most teams still use Apache Kafka for streaming. Kafka was already the market leader when RabbitMQ added this.

### The terms

In a pub/sub broker, **event** and **message** mean the same thing. This note uses both.

| Term | Other name | Meaning |
|---|---|---|
| **Producer** | Publisher | The service that **sends** messages to the broker |
| **Consumer** | Subscriber | The service that **receives** messages from the broker and processes them. It subscribes to get told when a message arrives |
| **Message broker** | Middleman | Receives messages from producers and sends them to the right consumers |

```mermaid
flowchart LR
    P["Producer<br/>(publisher)"] -->|"send message"| MB["Message broker<br/>(RabbitMQ)"]
    MB -->|"deliver message"| C["Consumer<br/>(subscriber)"]

    classDef prod fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef broker fill:#D97706,stroke:#D97706,color:#fff
    classDef cons fill:#059669,stroke:#059669,color:#fff
    class P prod
    class MB broker
    class C cons
```

A broker is not limited to one producer and one consumer. It handles **any number** of both.

So how does the broker know where each message goes? The next section answers that.

---

## 8. 📬 Inside the Broker: Exchanges and Queues

The AMQP messaging model works with two things: **exchanges** and **queues**.

1. The producer **always** sends the message to an **exchange**. It never writes to a queue directly.
2. The exchange has **routing rules**. RabbitMQ uses them to pick which queue (or queues) gets a copy.
3. Consumers **subscribe to queues**. When a message lands in a queue, its consumer is told.
4. Once a consumer consumes the message, it is **removed** from the queue.

```mermaid
flowchart LR
    P["Producer"] --> E{"Exchange<br/>(routing rules)"}
    E -->|"rule A"| Q1["Queue 1"]
    E -->|"rule B"| Q2["Queue 2"]
    Q1 --> C1["Consumer 1"]
    Q2 --> C2["Consumer 2"]

    classDef prod fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef ex fill:#D97706,stroke:#D97706,color:#fff
    classDef q fill:#0891B2,stroke:#0891B2,color:#fff
    classDef cons fill:#059669,stroke:#059669,color:#fff
    class P prod
    class E ex
    class Q1,Q2 q
    class C1,C2 cons
```

### The rules to remember

| Rule | Detail |
|---|---|
| Many exchanges and queues | One broker can have any number of each |
| Many consumers per queue | Any number of consumers can subscribe to one queue |
| Many queues per consumer | One consumer can subscribe to any number of queues |
| Consumed means gone | After a consumer consumes a message, the queue removes it |

### Learn more

The official RabbitMQ website has good docs. Under **Get Started** there are tutorials:

- "Hello World", work queues and publish/subscribe.
- Routing and topics.
- Newer stream tutorials, because of the event streaming support.

> 💡 **Interview extra (not in the lecture).** AMQP has four exchange types. **Direct**: routing key must match exactly. **Fanout**: a copy goes to every bound queue. **Topic**: routing key matches a pattern like `order.*`. **Headers**: match on message headers. Spring Cloud Stream's RabbitMQ binder creates a **topic** exchange by default.

---

## 9. 🗺️ The Pieces in This Repo

The next notes build all of this. Here is how each idea maps to the code.

| Idea from this note | In this repo |
|---|---|
| Event broker | `rabbitmq` service in `docker-compose/compose.yml`, image `rabbitmq:4-management`, ports 5672 and 15672, login `guest` / `guest` by default |
| Producer (step 3) | `accounts`: `AccountService` sends an `AccountsMsgDto` with `streamBridge.send("sendCommunication-out-0", accountsMsgDto)` after it creates the account |
| Exchange for step 3 | `send-communication` (the binding's `destination`) |
| Queue for step 4 | `send-communication.message` (destination + `group: message`) |
| Consumer (step 4) | `message` service, port 9010: the `email` and `sms` functions, composed as `email|sms` |
| Producer (step 5) | `message`: `sms` returns the account number, published on binding `emailsms-out-0` |
| Exchange for step 5 | `communication-sent` |
| Queue for step 6 | `communication-sent.accounts` (group `accounts`) |
| Consumer (steps 6–7) | `accounts`: the `updateCommunication` consumer. It calls `AccountService.updateCommunicationStatus`, which sets `communicationSw` to `true` |

The event payload is a Java record. DTO = Data Transfer Object.

```java
public record AccountsMsgDto(Long accountNumber, String name, String email, String mobileNumber) {
}
```

### How to see it (after note 4)

1. Create an account through the gateway. In Postman, use **Gateway Server - Security** → **Accounts create - Client Credentials**. Use `Hari Om`, `hari@example.com`, mobile `1234567890`.
2. Watch the `accounts` and `message` logs.
3. Open the RabbitMQ console at http://localhost:15672 (login `guest` / `guest`).

> 💡 The `message` service has **no HTTP endpoints** for its functions. It only talks to RabbitMQ.

---

## 10. ⚖️ Course vs Repo

Lectures 01–04 are theory, so few things differ.

| Topic | Course (lectures) | This repo |
|---|---|---|
| Broker setup | Not shown yet (later lectures) | `rabbitmq:4-management` container with a health check, ports 5672 and 15672 |
| "Event broker puts the event in a queue" | Described at a high level | Spring Cloud Stream creates exchange `send-communication` and queue `send-communication.message`, and exchange `communication-sent` and queue `communication-sent.accounts` |
| Spring Boot version | 4.1 | 4.2.0 (Spring Cloud 2026.0.0, Java 25) |

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Loose coupling | Separate services, built, deployed and scaled on their own. We already have it |
| Temporal coupling | A caller waits for an immediate response. A slow receiver makes the caller slow |
| Cause | Sync communication (REST). Fix: async communication through a broker |
| Imperative vs reactive | Imperative blocks a thread. Reactive frees it. **Both are still sync** |
| When to stay sync | The user waits for the answer, for example "show my balance" |
| Event | A state change in the system. The sender notifies and does not wait |
| EDA | Services produce and consume events, async, through an event broker |
| Pub/sub | Subscribers get each event once. No replay. Late joiners miss past events. RabbitMQ |
| Event streaming | Events in an ordered log. Consumers read from any position and can replay. Apache Kafka |
| Our flow | accounts → `send-communication` → message (email, SMS) → `communication-sent` → accounts updates `communicationSw` |
| RabbitMQ | Open-source broker, AMQP, any language. Ports 5672 (AMQP) and 15672 (console) |
| Terms | Producer = publisher. Consumer = subscriber. Event = message |
| AMQP model | Producer → exchange → (routing rules) → queue → consumer. A consumed message leaves the queue |
| Many to many | Many consumers per queue, many queues per consumer, many exchanges per broker |

> 🎯 **Interview Tip:** "Loose coupling is not enough. Sync REST calls still give temporal coupling: the caller waits, so a slow service slows everyone. Reactive code frees the thread, but the call is still sync. So for side work like a welcome email, we use events. When `accounts` creates an account, it answers the user at once and publishes an event to RabbitMQ. The producer sends to an exchange. The exchange routes it to a queue, and the `message` service consumes it. Then `message` publishes a reply event, and `accounts` marks the communication as sent. If `message` is down, account creation still works. RabbitMQ is pub/sub with no replay by default. If consumers must replay past events, I would pick Kafka."
