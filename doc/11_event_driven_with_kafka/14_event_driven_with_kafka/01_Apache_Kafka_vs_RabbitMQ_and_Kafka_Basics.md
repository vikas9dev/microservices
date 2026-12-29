# Apache Kafka vs RabbitMQ and Kafka Basics

> [!NOTE]
> 📖 **CONCEPT** — when to pick Kafka or RabbitMQ, and the core Kafka terms: producer, consumer, broker, cluster, topic, partition, offset, consumer group, replication and Kafka Streams.  
> ⬅️ Previous: [Two-Way Events and Docker Compose](../../10_event_driven_with_rabbitmq/13_event_driven_with_rabbitmq/04_Two_Way_Events_and_Docker_Compose.md)  
> ➡️ Next: [Kafka Producer and Consumer Stories](02_Kafka_Producer_and_Consumer_Stories.md)

> 💡 **What the repo has.** This note is theory. The code change comes in note 3. In short: `accounts` and `message` swap the RabbitMQ binder for the Kafka binder, and `docker-compose/compose.yml` runs a `kafka` container (`apache/kafka:4.3.1`) in place of `rabbitmq`. The functions, bindings and destinations from part 10 stay the same. Section 11 maps each idea in this note to the repo.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Kafka vs RabbitMQ](#2--kafka-vs-rabbitmq)
3. [How to Choose](#3--how-to-choose)
4. [An Analogy: the Home Theatre Receiver](#4--an-analogy-the-home-theatre-receiver)
5. [What Is Apache Kafka](#5--what-is-apache-kafka)
6. [Cluster, Brokers and Topics](#6--cluster-brokers-and-topics)
7. [Partitions](#7--partitions)
8. [Offsets](#8--offsets)
9. [Consumers and Consumer Groups](#9--consumers-and-consumer-groups)
10. [Replication and Kafka Streams](#10--replication-and-kafka-streams)
11. [The Pieces in This Repo](#11--the-pieces-in-this-repo)
12. [Course vs Repo](#12--course-vs-repo)
13. [Key Takeaways](#13--key-takeaways)

---

## 1. 🧭 Where We Are

In part 10, `accounts` and `message` talked **asynchronously** through **RabbitMQ**, a message broker.

This part builds the **same flow** with **Apache Kafka**:

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2'}}}%%
sequenceDiagram
    participant A as accounts
    participant K as Kafka
    participant M as message
    rect rgba(5,150,105,0.25)
        Note over A,M: send: accounts → Kafka → message
        A->>K: event on topic send-communication
        K-->>M: message reads it (group "message")
        M->>M: log "Sending email..." and "Sending sms..."
    end
    rect rgba(217,119,6,0.25)
        Note over A,M: reply: message → Kafka → accounts
        M->>K: account number on topic communication-sent
        K-->>A: accounts reads it (group "accounts")
        A->>A: set communicationSw = true
    end
```

| Part | Broker | Model |
|---|---|---|
| 10 | RabbitMQ | Pub/sub (publisher/subscriber). A consumed message leaves the queue |
| 11 (this part) | Apache Kafka | Event streaming. Events stay in an ordered log and can be replayed |

The plan for this part:

| Note | Topic |
|---|---|
| 1 (this note) | Kafka vs RabbitMQ, and the Kafka basics |
| 2 | What happens on the producer side and the consumer side, step by step |
| 3 | Install Kafka, switch the binder, demo locally and with Docker Compose |

---

## 2. ⚖️ Kafka vs RabbitMQ

Both are popular messaging systems. But their **design**, **architecture** and **use cases** are different.

| Area | Apache Kafka | RabbitMQ |
|---|---|---|
| **Design** | A distributed **event streaming platform** | A **message broker** |
| Built for | **Large volumes** of data | **Smaller volumes** with **complex routing** |
| **Data retention** | Stores the data **on disk** | Stores the data **in memory** (course view, see the box below) |
| What retention gives | Keeps any amount of data for **long periods** | Suits apps that need **very low latency** |
| **Performance** | Usually **faster**, mainly with large volumes | Can be **better** when the app needs complex routing |
| **Scalability** | **Highly scalable**. Add brokers to the cluster **horizontally** | **More limited** |
| **Maintenance** | Harder to maintain | **Easier** to maintain |

### Design

Kafka is built to move a lot of data. RabbitMQ is built to route messages in smart ways. In part 10 we saw this routing: exchanges, routing rules and queues.

RabbitMQ is also adding event streaming in recent versions. But the course says it still has a long way to go to match Kafka.

### Data retention

| | Kafka | RabbitMQ |
|---|---|---|
| Where the data lives | Disk | Memory |
| How much it can keep | Any amount | Limited by memory |
| How long | Long periods | Short |
| Strength | Big history, replay | Low latency |

> ⚠️ **"RabbitMQ stores data in memory" is a simple view.** RabbitMQ can also write messages to disk. Durable queues with persistent messages survive a restart, and quorum queues always store messages on disk. The real difference is this: RabbitMQ **removes** a message once it is consumed. Kafka **keeps** every message until its retention time or size limit is reached, whether anyone read it or not. *(Interview extra, not in the lecture.)*

### Scalability

Why is Kafka highly scalable? You can add **any number of brokers** to a Kafka cluster, horizontally. So there is no fixed limit on how much data you process or how many brokers you run.

With RabbitMQ there are more limits on how far you can scale.

---

## 3. 🤔 How to Choose

Both products are good. Both support async communication between microservices. The choice depends on your requirements.

| Your situation | Pick |
|---|---|
| High-performance messaging for **large volumes** of data | **Kafka** |
| **Small volume** of data per day | **RabbitMQ** |
| **Complex routing** rules between producers and consumers | **RabbitMQ** |
| You want the **easier** system to run and maintain | **RabbitMQ** |
| Consumers must **replay** past events | **Kafka** |

```mermaid
flowchart TD
    Q1{"Large volume<br/>of data?"} -->|"yes"| K["Apache Kafka"]
    Q1 -->|"no"| Q2{"Complex routing<br/>or easy upkeep?"}
    Q2 -->|"yes"| R["RabbitMQ"]
    Q2 -->|"need replay"| K

    classDef q fill:#D97706,stroke:#D97706,color:#fff
    classDef kafka fill:#0891B2,stroke:#0891B2,color:#fff
    classDef rabbit fill:#7C3AED,stroke:#7C3AED,color:#fff
    class Q1,Q2 q
    class K kafka
    class R rabbit
```

> 🎯 **In one line:** small amount of data every day → RabbitMQ is a good choice. Otherwise → Apache Kafka.

---

## 4. 📺 An Analogy: the Home Theatre Receiver

The course explains Kafka with a home theatre setup from 10 or 20 years ago.

1. You set up a **receiver**.
2. You connect the receiver to the **television** and the **speakers**.
3. You feed a movie into the receiver from a **DVD, Blu-ray or CD**.
4. The receiver reads the video and audio data.
5. It **streams** that data to the television and the speakers.

An **antenna** through a TV set-top box works the same way. So does a **USB stick** plugged into the receiver.

| Home theatre | Kafka |
|---|---|
| DVD, Blu-ray, CD, antenna, USB | **Producers** (the source of the data) |
| The receiver | **Broker** (Kafka) |
| Television and speakers | **Consumers** |
| The movie data flowing all the time | **A stream of events** |

```mermaid
flowchart LR
    D["DVD / Blu-ray / CD"] --> R["Receiver<br/>(broker)"]
    A["Antenna"] --> R
    U["USB"] --> R
    R --> T["Television"]
    R --> S["Speakers"]

    classDef prod fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef broker fill:#D97706,stroke:#D97706,color:#fff
    classDef cons fill:#059669,stroke:#059669,color:#fff
    class D,A,U prod
    class R broker
    class T,S cons
```

RabbitMQ is also a broker between producers and consumers. So why compare the receiver to Kafka and not to RabbitMQ? Because the receiver **streams** data without a stop. Kafka can stream **any amount** of data. The course says RabbitMQ can only handle a much smaller amount.

---

## 5. 🌊 What Is Apache Kafka

> **Apache Kafka** is an open-source, **distributed event streaming platform**.

| Property | Meaning |
|---|---|
| Large scale | Handles a very large amount of data |
| Real time | Streams the data as it arrives |
| High throughput | Moves many messages per second |
| Fault tolerant | Keeps working when a server fails (thanks to replication) |
| Scalable | Grows by adding brokers |

Kafka is mainly used to build **real-time streaming data pipelines**, and apps that react to those data streams.

- A producer sends data all the time. The format can be logs, JSON, XML or anything else.
- Kafka does not care about the format.
- On the other side, consumers take the data from Kafka and process it.

### The components

| Component | One-line meaning |
|---|---|
| **Producer** | An app that writes events to a topic |
| **Cluster** | A set of Kafka servers that work together |
| **Broker** | One Kafka server in the cluster |
| **Topic** | A named stream of data, for example `send-communication` |
| **Partition** | One slice of a topic. A topic is split into partitions |
| **Offset** | The position (ID) of a message inside one partition |
| **Replication** | Copies of the data on other brokers |
| **Consumer** | An app that reads events from a topic |
| **Consumer group** | A set of consumers that share the work of one topic |
| **Streams** | Kafka Streams, a client library for stream processing |

The next sections explain each one.

---

## 6. 🏢 Cluster, Brokers and Topics

### Producers

A **producer** is an app that **produces** data, or an event. That is why we call it a producer.

- An app can have **any number** of producers.
- Producers **connect to a Kafka cluster**.
- They **push** messages into the cluster all the time.

### Cluster and brokers

A **cluster** is a set of servers that work together to give one result.

A **broker** is one server in the Kafka cluster. It:

- accepts data from producers,
- **stores** the data and **replicates** it,
- gives each message an **offset**,
- **serves** the messages to consumers.

A cluster can have **any number** of brokers.

> 🎯 **Production rule from the course:** run **at least three brokers**. Then each message can be copied to at least two brokers. If one broker is lost, for example in a fire, the data is still safe on another broker.

The course also says brokers should not sit in one place. Spread them out, so the copies live in different locations.

> ⚠️ **"Different locations" in practice.** In real setups, the brokers of **one** cluster sit in different **racks** or **availability zones** in the same region. Kafka has a `broker.rack` setting for this, so that replicas land on different racks. To copy data to a far-away region, teams usually run a **second cluster** and copy data with a tool such as MirrorMaker 2. *(Interview extra, not in the lecture.)*

### Topics

Inside a broker we have **topics**.

- A topic is **like an exchange** in RabbitMQ.
- A producer connects to a topic and sends its messages to it.
- An organization has many topics, one per scenario. For example: "send communication" or "process the refund of a payment".
- You configure each producer to send to a specific topic.
- A broker can have **any number** of topics.

```mermaid
flowchart LR
    P1["Producer 1"] --> T1
    P2["Producer 2"] --> T2
    subgraph C["Kafka cluster"]
        subgraph B1["Broker 1"]
            T1["Topic<br/>send-communication"]
            T2["Topic<br/>refund-payment"]
        end
        B2["Broker 2"]
        B3["Broker 3"]
    end

    classDef prod fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef topic fill:#0891B2,stroke:#0891B2,color:#fff
    classDef broker fill:#D97706,stroke:#D97706,color:#fff
    class P1,P2 prod
    class T1,T2 topic
    class B2,B3 broker
    style C fill:#1E1E2E,stroke:#3B82F6,color:#fff
    style B1 fill:#1E1E2E,stroke:#D97706,stroke-width:2px,color:#fff
```

---

## 7. 🧩 Partitions

Producers send messages to a topic. But the data is **not** stored in "the topic" as one big block. Each topic has **partitions**: `P0`, `P1`, `P2`, `P3` and so on.

### Why partitions exist

Kafka can store any amount of data. But one broker cannot hold **all** the data of a big topic.

So the **same topic** is split into **different partitions**, and the partitions live on **different brokers**.

### The bank example

1. The bank sends an event each time a new account is created.
2. The event tells the customer about the new account.
3. The bank has **millions** of customers.
4. Putting all those messages into one partition on one broker is not a good idea. It may not even fit.

So you split the messages by a business rule:

| Customers from | Partition |
|---|---|
| New York | `P0` |
| Washington | `P1` |

```mermaid
flowchart LR
    P["Producer<br/>(bank app)"] --> T{"Topic<br/>send-communication"}
    T -->|"New York"| P0["Partition P0<br/>(broker 1)"]
    T -->|"Washington"| P1["Partition P1<br/>(broker 2)"]
    T -->|"other cities"| P2["Partition P2<br/>(broker 3)"]

    classDef prod fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef topic fill:#D97706,stroke:#D97706,color:#fff
    classDef part fill:#0891B2,stroke:#0891B2,color:#fff
    class P prod
    class T topic
    class P0,P1,P2 part
```

This gives you room to store **any amount** of data. When you need more space, you add brokers to the cluster.

> 💡 **How a producer picks the partition.** In code, you do this with the **message key**. Kafka hashes the key and maps it to a partition. All messages with the same key (for example the same city or the same account number) go to the **same partition**, so they stay **in order**. A message with no key is spread over the partitions. Kafka keeps order **only inside one partition**, not across the whole topic. *(Interview extra, not in the lecture.)*

---

## 8. 🔢 Offsets

When Kafka stores a message in a partition, it gives the message an **offset ID**: 0, 1, 2, 3, 4 and so on. The number keeps going up.

### What the offset is for

- It lets Kafka and the consumers **find one exact message**.
- A consumer can say: "I processed every message in `P0` up to offset 9." Then Kafka knows it has read all messages in `P0` up to that point.

> 💡 **Think of a database sequence.** A new row in a table gets the next sequence number. In the same way, a new message in a partition gets the next offset.

### "Offsets repeat across partitions. Is that a problem?"

`P0` has offsets 0, 1, 2… and `P1` also has offsets 0, 1, 2… So the same offset number appears twice.

This is **not** a problem. A consumer always looks at the **partition number** too. The combination below is always unique in Kafka:

> **topic + partition + offset** = one unique message

| Topic | Partition | Offset | Unique? |
|---|---|---|---|
| `send-communication` | 0 | 1 | ✅ |
| `send-communication` | 1 | 1 | ✅ (different partition) |

```mermaid
flowchart LR
    subgraph P0["Partition P0"]
        A0["0"] --> A1["1"] --> A2["2"] --> A3["3"]
    end
    subgraph P1["Partition P1"]
        B0["0"] --> B1["1"] --> B2["2"]
    end

    classDef p0 fill:#2563EB,stroke:#2563EB,color:#fff
    classDef p1 fill:#059669,stroke:#059669,color:#fff
    class A0,A1,A2,A3 p0
    class B0,B1,B2 p1
    style P0 fill:#1E1E2E,stroke:#2563EB,stroke-width:2px,color:#fff
    style P1 fill:#1E1E2E,stroke:#059669,stroke-width:2px,color:#fff
```

Once a message is stored in a partition and has its offset, it is ready for the consumers.

---

## 9. 👥 Consumers and Consumer Groups

On the other side we have **consumers**. They **pull** messages all the time from the topic and the partitions they registered for.

> 💡 **Pull, not push.** In RabbitMQ (part 10), the broker **pushes** a message to its consumer. In Kafka, the consumer **pulls** (polls) messages from the broker.

### Consumer groups

You can put consumers into a **consumer group**. The course diagram shows two: **consumer group A** and **consumer group B**.

What is a group for?

- A group is the set of consumers that processes the data of **one topic**.
- Example: one group pulls the messages of the topic `send-communication`. All messages in that topic are processed by the consumers of that group.
- A group lets you process messages **in parallel**:
  - consumer 1 processes the messages of partition 0,
  - consumer 2 processes the messages of partition 1.

So the consumers keep up as new messages arrive from the producers.

```mermaid
flowchart LR
    subgraph T["Topic send-communication"]
        P0["P0"]
        P1["P1"]
    end
    subgraph G["Consumer group A"]
        C1["Consumer 1"]
        C2["Consumer 2"]
    end
    P0 --> C1
    P1 --> C2

    classDef part fill:#0891B2,stroke:#0891B2,color:#fff
    classDef cons fill:#059669,stroke:#059669,color:#fff
    class P0,P1 part
    class C1,C2 cons
    style T fill:#1E1E2E,stroke:#0891B2,stroke-width:2px,color:#fff
    style G fill:#1E1E2E,stroke:#059669,stroke-width:2px,color:#fff
```

> 💡 **The group rules interviewers ask about.** *(Interview extra, not in the lecture.)*
>
> | Rule | Detail |
> |---|---|
> | Inside one group | Each partition goes to **only one** consumer of the group. So each message is processed **once per group** |
> | Across groups | **Each group** gets **every** message. Two groups = two independent readers of the same topic |
> | More consumers than partitions | The extra consumers sit **idle**. Partitions set the upper limit on parallel work |
> | A consumer joins or leaves | Kafka moves partitions between the group's consumers. This is a **rebalance** |
> | Where progress is saved | Each group saves its own **committed offset** per partition, in the internal topic `__consumer_offsets` |

### Compare with RabbitMQ (part 10)

| Idea | RabbitMQ (part 10) | Kafka (this part) |
|---|---|---|
| Where the producer sends | Exchange `send-communication` | Topic `send-communication` |
| Where a group reads | Queue `send-communication.message` | Consumer group `message` on topic `send-communication` |
| After the message is read | Removed from the queue | **Stays** in the log. Only the group's offset moves |
| Read it again later | ❌️ No (classic queue) | ✅ Yes. Reset the group's offset |

---

## 10. 🛡️ Replication and Kafka Streams

### Replication

Kafka **copies** your data to more than one broker.

- You save a message on broker 1.
- Kafka also copies it to another broker, like broker 2 or broker 3.
- If you lose the message on broker 1, you still have a copy on broker 2 or broker 3.

So Kafka data processing is **fault tolerant**. The data lives in more than one place. So the system is ready for **failover** and **high availability**.

```mermaid
flowchart LR
    P["Producer"] --> L["Broker 1<br/>P0 (leader)"]
    L -->|"copy"| F1["Broker 2<br/>P0 (copy)"]
    L -->|"copy"| F2["Broker 3<br/>P0 (copy)"]

    classDef prod fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef leader fill:#2563EB,stroke:#2563EB,color:#fff
    classDef follower fill:#059669,stroke:#059669,color:#fff
    class P prod
    class L leader
    class F1,F2 follower
```

> 💡 **Leaders, followers and ISR.** Replication works **per partition**. For each partition, one broker is the **leader**. Producers write to the leader, and consumers read from it by default. The other brokers hold **follower** copies. The **replication factor** is the number of copies (3 is common in production). The copies that are fully up to date form the **ISR** (in-sync replicas). If the leader fails, one ISR follower becomes the new leader. *(Interview extra, not in the lecture.)*

### Kafka Streams

The last component in the course is **Streams**.

The course describes **Kafka Streams** as client libraries for stream processing with Kafka:

- an app can produce data in real time and send it to the Kafka server,
- on the consumer side, any app can connect to the Kafka server, consume the data and process it.

> ⚠️ **More exactly.** Sending and reading records is done by the **Kafka producer and consumer clients**. **Kafka Streams** is a Java library built on top of them. It reads from topics, **transforms** the data (filter, map, join, count over a time window) and writes the result to other topics. This repo does not use Kafka Streams. It uses **Spring Cloud Stream**, a different project, which hides the producer and consumer clients behind a **binder**. *(Interview extra, not in the lecture.)*

### Only the basics

The course gives only the basics of Kafka. It is a microservices course, not a Kafka course. These basics are enough to add event streaming to our microservices.

---

## 11. 🗺️ The Pieces in This Repo

Note 3 builds this. Here is how each idea maps to the code.

| Idea from this note | In this repo |
|---|---|
| Cluster | **One** broker: the `kafka` service in `docker-compose/compose.yml`, image `apache/kafka:4.3.1` |
| Broker address | `localhost:9092` for programs on your machine. `kafka:29092` for other containers |
| Producer (new account) | `accounts`: `AccountService` calls `streamBridge.send("sendCommunication-out-0", accountsMsgDto)` |
| Topic 1 | `send-communication` (the `destination` of `sendCommunication-out-0` and `emailsms-in-0`) |
| Consumer group 1 | `message` (`group: ${spring.application.name}` in the message service) |
| Consumer, then producer | `message` service, port 9010: the composed function `email\|sms`. Its result goes out on `emailsms-out-0` |
| Topic 2 | `communication-sent` |
| Consumer group 2 | `accounts` (binding `updateCommunication-in-0`) |
| Replication | None. One broker means one copy. So the compose file sets the internal topics to one copy (`KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1` and others) |
| Topic creation | Kafka creates `send-communication` and `communication-sent` the first time they are used |

The event payload is the same Java record as in part 10. DTO = Data Transfer Object.

```java
public record AccountsMsgDto(Long accountNumber, String name, String email, String mobileNumber) {
}
```

The only config change in each service is the binder block. Here it is from `accounts/src/main/resources/application.yml`:

```yaml
      kafka:
        binder:
          brokers:
            - localhost:9092
          enable-observation: true
```

> 💡 **KRaft, not ZooKeeper.** The `kafka` container runs in **KRaft** (Kafka Raft) mode. The one node is both the **broker** and the **controller** (`KAFKA_PROCESS_ROLES: broker,controller`). The controller keeps the cluster metadata: which topics and partitions exist and which broker leads each partition. Older Kafka used a separate **ZooKeeper** cluster for this. Kafka 4.0 removed ZooKeeper support, so KRaft is the only mode now. Note 3 explains the container setup.

---

## 12. ⚖️ Course vs Repo

Lectures 01–02 are theory, so few things differ.

| Topic | Course (lectures) | This repo |
|---|---|---|
| Brokers | Production: at least three brokers | One broker (also the controller) in Docker Compose, for learning |
| Replication | Copies on broker 2 or broker 3 | Replication factor 1. There is no second broker to copy to |
| Partitions | Split by a business rule, for example by city | The code sends no message key and sets no partition count. With default settings each topic has one partition |
| Spring Boot version | 4.1 | 4.2.0 (Spring Cloud 2026.0.0, Java 25), Kafka 4.3.1 |

---

## 13. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Kafka vs RabbitMQ: design | Kafka = distributed event streaming platform. RabbitMQ = message broker |
| Volume vs routing | Kafka for large volumes. RabbitMQ for smaller volumes with complex routing |
| Retention | Kafka keeps data on disk for a long time, even after it is read. RabbitMQ removes a message once it is consumed |
| Performance | Kafka is usually faster at large volumes. RabbitMQ can be faster for complex routing |
| Scalability | Kafka scales horizontally: add brokers to the cluster |
| Maintenance | RabbitMQ is easier to run |
| Cluster and broker | A cluster is a set of brokers. Production: at least 3 brokers |
| Topic | A named stream of data. Like an exchange in RabbitMQ |
| Partition | A slice of a topic. Partitions spread a topic over brokers. Order holds only inside one partition |
| Offset | A rising ID per partition. Topic + partition + offset = one unique message |
| Consumer group | Consumers share a topic's partitions and work in parallel. Each group gets every message |
| Replication | Copies of each partition on other brokers. Gives fault tolerance and high availability |
| Kafka Streams | A library to transform streams. Not used here. The repo uses Spring Cloud Stream |
| This repo | One KRaft broker, topics `send-communication` and `communication-sent`, groups `message` and `accounts` |

> 🎯 **Interview Tip:** "Both RabbitMQ and Kafka give async communication. But RabbitMQ is a broker: it routes a message to a queue, and the message is gone once consumed. Kafka is an event streaming platform: it appends events to a log on disk and keeps them, so consumers can replay. A topic is split into partitions spread over brokers. Each message gets an offset, and topic + partition + offset is unique. Inside one consumer group, each partition goes to one consumer, so partitions set the limit on parallel work. Replication copies each partition to other brokers for fault tolerance. I pick RabbitMQ for small volume and complex routing, and Kafka for high volume or when consumers must replay events."
