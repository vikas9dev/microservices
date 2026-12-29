# Kafka Producer and Consumer Stories

> [!NOTE]
> 📖 **PROCESS** — what happens, step by step, when a producer sends a message to Kafka, and when a consumer reads it.  
> ⬅️ Previous: [Apache Kafka vs RabbitMQ and Kafka Basics](01_Apache_Kafka_vs_RabbitMQ_and_Kafka_Basics.md)  
> ➡️ Next: [Spring Cloud Stream with Kafka and Docker Compose](03_Spring_Cloud_Stream_with_Kafka_and_Docker_Compose.md)

> 💡 **This note is theory.** It has no new code. Section 11 shows which part of the repo does each step: `accounts/src/main/resources/application.yml`, `message/src/main/resources/application.yml`, `AccountService.java` and `MessageFunctions.java`. Spring Cloud Stream does almost all of these steps for us.

## Contents

1. [Where We Are](#1--where-we-are)
2. [The Producer Story in Seven Steps](#2--the-producer-story-in-seven-steps)
3. [Producer Steps 1 and 2: Configure and Pick a Topic](#3--producer-steps-1-and-2-configure-and-pick-a-topic)
4. [Producer Steps 3 and 4: Send and Pick a Partition](#4--producer-steps-3-and-4-send-and-pick-a-partition)
5. [Producer Steps 5 and 6: Offset and Replication](#5--producer-steps-5-and-6-offset-and-replication)
6. [Producer Step 7: Acknowledgement and Retries](#6--producer-step-7-acknowledgement-and-retries)
7. [The Consumer Story in Seven Steps](#7--the-consumer-story-in-seven-steps)
8. [Consumer Steps 1 and 2: Join a Group and Get Partitions](#8--consumer-steps-1-and-2-join-a-group-and-get-partitions)
9. [Consumer Step 3: Offset Management](#9--consumer-step-3-offset-management)
10. [Consumer Steps 4 to 7: The Poll Loop](#10--consumer-steps-4-to-7-the-poll-loop)
11. [Who Does Each Step in Our Repo](#11--who-does-each-step-in-our-repo)
12. [Course vs Repo](#12--course-vs-repo)
13. [Key Takeaways](#13--key-takeaways)

---

## 1. 🧭 Where We Are

The previous note covered the Kafka words: producer, consumer, broker, cluster, topic, partition, offset, consumer group and replication.

This note puts those words in order. It tells two stories:

| Story | Question it answers |
|---|---|
| **Producer side** | What happens from "accounts wants to send an event" until Kafka says "stored"? |
| **Consumer side** | What happens from "message starts up" until it has processed the event and Kafka knows it? |

In our project the main flow is the same as in part 10:

| Event | Producer | Topic | Consumer group |
|---|---|---|---|
| New account created | accounts | `send-communication` | `message` |
| Email and SMS sent | message | `communication-sent` | `accounts` |

So each service is a producer for one topic and a consumer for the other.

---

## 2. 📤 The Producer Story in Seven Steps

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant P as Producer (accounts)
    participant L as Leader broker
    participant F as Follower brokers
    rect rgba(5,150,105,0.25)
        Note over P: 1. configure (brokers, serializer, batching)
        Note over P: 2. pick the topic
    end
    rect rgba(37,99,235,0.25)
        P->>L: 3. send (topic, serialized message, optional key)
        Note over L: 4. partition chosen
        Note over L: 5. offset assigned, message appended
        L->>F: 6. replicate (if enabled)
    end
    rect rgba(217,119,6,0.25)
        L-->>P: 7. acknowledgement or error
        Note over P: retry on error, or carry on
    end
```

| Step | What happens |
|---|---|
| 1. Configure | Set up the producer: broker address, serialization format, optional compression and batching |
| 2. Topic selection | Choose the topic. It can be created on the fly if it does not exist |
| 3. Send | Send the serialized message to the topic. A partition key is optional |
| 4. Partition assignment | The message goes to one partition of the topic |
| 5. Offset assignment | The message gets an offset and is appended to the partition |
| 6. Replication | If replication is on, the message is copied to other brokers |
| 7. Acknowledgement | Kafka tells the producer "stored" or sends an error |

---

## 3. ⚙️ Producer Steps 1 and 2: Configure and Pick a Topic

### Step 1: Configure the producer

Before a producer sends anything, the application must configure it. The lecture lists these settings:

| Setting | Why it is needed |
|---|---|
| Broker address | Where the Kafka broker runs. In our repo: `localhost:9092` |
| Serialization format | Kafka stores bytes. The producer must turn the Java object into bytes |
| Compression (optional) | Makes messages smaller on the network and on disk |
| Batching (optional) | Sends many messages in one request instead of one by one |

### Step 2: Select the topic

Every message goes to a **topic**. The producer must name it. In our repo, accounts sends to the topic `send-communication`.

If the topic does not exist, it can be created on the fly. This depends on the configuration.

> 💡 **Beyond the course: who creates the topic?** Two places can do it.
>
> - The broker: `auto.create.topics.enable` (default `true`) creates a topic on first use.
> - The Spring Cloud Stream Kafka binder: it checks the topic at startup and creates it with the Kafka admin client (binder property `auto-create-topics`, default `true`).
>
> In the repo's live test, the topics `send-communication` and `communication-sent` did not exist before. They appeared on first use. Neither the repo nor the course creates them by hand.

---

## 4. 📨 Producer Steps 3 and 4: Send and Pick a Partition

### Step 3: Send the message

The producer sends the message with the Kafka client library. It gives:

| Item | Required? |
|---|---|
| Target topic | Yes |
| Serialized message | Yes |
| Partition key | No. Optional |

### Step 4: Partition assignment

A topic has one or more partitions. Each message goes into exactly **one** of them. The lecture explains the rule like this:

| Case | Which partition |
|---|---|
| A partition key is given | The key decides the partition. The same key always goes to the same partition |
| No key is given | Kafka spreads the messages across the partitions, for example round robin or hashing |

Why does a key matter? **Order is kept only inside one partition.** If the events of one account must stay in order, use the account number as the key. Then they all land in one partition.

> 💡 **Beyond the course: the producer picks the partition.** The lecture says the broker assigns the partition. In the real Kafka client, the **producer's partitioner** picks it **before** sending. The producer then sends the message straight to the broker that leads that partition.
>
> | Case | Default rule in the Java client |
> |---|---|
> | Key given | Hash of the key (murmur2), modulo the number of partitions |
> | No key (Kafka 2.4+) | **Sticky** partitioning: fill one batch for one partition, then move to another. Not pure round robin |
>
> The broker's job starts at step 5: it gives the offset and stores the message.

> ⚠️ **Changing the partition count moves keys.** The hash is taken modulo the partition count. Add partitions later and the same key can map to a different partition. Old and new events of that key are then in two partitions, with no order between them.

---

## 5. 🔢 Producer Steps 5 and 6: Offset and Replication

### Step 5: Offset assignment

Now the broker knows the partition. It:

1. Gives the message the next **offset** in that partition (0, 1, 2, ...).
2. **Appends** the message to the end of the partition log.

The offset is the message's position. It never changes. Consumers use it later to say "I have read up to here".

### Step 6: Message replication

If replication is on, Kafka copies the message to other brokers. How many copies depends on the configuration.

The lecture explains the **leader replica**:

- Each partition has one **leader** replica on one broker. The message is written there first.
- The other replicas (**followers**) copy the message from the leader in the background.

```mermaid
flowchart LR
    P["Producer<br/>accounts"] --> L["Broker 1<br/>partition 0 LEADER"]
    L --> F1["Broker 2<br/>partition 0 follower"]
    L --> F2["Broker 3<br/>partition 0 follower"]

    classDef prod fill:#2563EB,stroke:#2563EB,color:#fff
    classDef lead fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef foll fill:#0891B2,stroke:#0891B2,color:#fff
    class P prod
    class L lead
    class F1,F2 foll
```

> 💡 **Beyond the course: ISR (in-sync replicas).** Followers that keep up with the leader form the **ISR**. Only an ISR member can become the new leader if the leader broker dies. So no stored message is lost when the leader fails, as long as the message reached the ISR.

> 💡 **In our repo there is one broker.** `docker-compose/compose.yml` runs a single Kafka broker in KRaft (Kafka Raft) mode. So every partition has just one copy and step 6 does nothing. The compose file sets `KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1` for the same reason. Real clusters use 3 brokers or more.

---

## 6. ✅ Producer Step 7: Acknowledgement and Retries

When the message is stored (and replicated, if needed), the broker sends an **acknowledgement** to the producer. If something went wrong, it sends an **error** instead.

| Producer gets | Producer does |
|---|---|
| Acknowledgement | Carries on with its next business logic. Kafka now owns the message and will hand it to a consumer |
| Error | Handles it in the business logic. It can **retry** the send several times |

The producer does not care **who** processes the message. That is the consumer side's job.

### How long does the producer wait?

The lecture gives two choices. The producer can wait for:

1. **All replicas** to store the message, or
2. **Only the leader** replica.

Kafka calls this setting `acks`:

| `acks` | Producer waits for | Speed | Risk of loss |
|---|---|---|---|
| `0` | Nothing | Fastest | High: the producer never knows if it failed |
| `1` | The leader only | Fast | A message can be lost if the leader dies before followers copy it |
| `all` (`-1`) | The leader and all in-sync replicas | Slowest | Lowest |

> 💡 **Beyond the course: today's defaults.** Since Kafka 3.0, the Java producer uses `acks=all` and `enable.idempotence=true` by default. Idempotence means a retry does not write the same message twice. So "retry on error" is safe by default.

> ⚠️ **`acks=all` works with `min.insync.replicas`.** This broker or topic setting says how many replicas must be in sync for a write. With `acks=all` and `min.insync.replicas=2`, a write fails if only one replica is alive. This protects you from a "stored on one broker only" write.

> 💡 **In our repo, the send does not wait.** `streamBridge.send(...)` returns `true` when the binder accepts the message. The Kafka binder sends **asynchronously** by default. So `true` does not prove that the broker stored it. The producer property `spring.cloud.stream.kafka.bindings.<binding>.producer.sync: true` makes the send wait for the broker. The course and the repo do not set it.

---

## 7. 📥 The Consumer Story in Seven Steps

The message is now stored safely in a partition. Next, a consumer must read it.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant C as Consumer (message)
    participant B as Kafka broker
    rect rgba(5,150,105,0.25)
        C->>B: 1. join group "message", subscribe to topic
        B-->>C: 2. assign partitions
        Note over C: 3. know the last processed offset
    end
    rect rgba(217,119,6,0.25)
        loop poll loop
            C->>B: 4. fetch request (topic, partition, offset, how many)
            B-->>C: 5. fetch response (messages + offsets + metadata)
            Note over C: 6. process the messages
            C->>B: 7. commit the offset
        end
    end
```

| Step | What happens |
|---|---|
| 1. Join and subscribe | The consumer joins a consumer group and subscribes to one or more topics |
| 2. Partition assignment | Kafka gives each consumer in the group some partitions |
| 3. Offset management | The consumer tracks how far it has read in each partition |
| 4. Fetch request | The consumer asks the broker for messages from an offset |
| 5. Fetch response | The broker sends the messages, their offsets and metadata |
| 6. Processing | The consumer runs the business logic |
| 7. Offset commit | The consumer tells the broker "processed up to here" |

Steps 4 to 7 repeat forever. This is the **poll loop**.

---

## 8. 👥 Consumer Steps 1 and 2: Join a Group and Get Partitions

### Step 1: Join a group and subscribe

Before a consumer reads anything, it must:

1. **Join a consumer group.**
2. **Subscribe** to one or more topics. The subscription says which topics the consumer wants to read.

In our repo:

| Service | Group | Subscribes to |
|---|---|---|
| message | `message` | `send-communication` |
| accounts | `accounts` | `communication-sent` |

### Step 2: Partition assignment

Kafka gives the partitions of the subscribed topics to the consumers of the group. The key rule:

> **Inside one group, each partition is read by only one consumer.**

This gives a balanced split of the work, and the consumers process in parallel.

```mermaid
flowchart LR
    T0["Partition 0"] --> C1["message<br/>instance 1"]
    T1["Partition 1"] --> C1
    T2["Partition 2"] --> C2["message<br/>instance 2"]
    T3["Partition 3"] --> C2

    classDef part fill:#D97706,stroke:#D97706,color:#fff
    classDef cons fill:#059669,stroke:#059669,color:#fff
    class T0,T1,T2,T3 part
    class C1,C2 cons
```

> 💡 **Beyond the course: more consumers than partitions.** A partition cannot be split between two consumers of one group. So if a topic has 4 partitions and the group has 5 consumers, one consumer gets nothing and stays idle. The partition count is the upper limit for parallel work inside one group.

> 💡 **Beyond the course: rebalance.** When a consumer joins or leaves the group, Kafka hands out the partitions again. This is a **rebalance**. If a message instance crashes, its partitions move to the instances that are still alive.

> 💡 **Two groups, two copies.** A different group gets its **own** copy of every message. If a new "audit" service subscribed to `send-communication` with group `audit`, it would read all the same events. The `message` group would not lose any.

---

## 9. 🔖 Consumer Step 3: Offset Management

The consumer must remember, for each partition, how far it has read. Without this, after a restart it would not know where to continue.

| Moment | Offset state |
|---|---|
| A new consumer has never read the partition | The lecture says the offset is **null** |
| The consumer processes messages | It **updates** the offset to track its progress |
| The consumer restarts | It continues from the last committed offset |

> 💡 **Beyond the course: where offsets live and what "null" means.**
>
> - Kafka stores committed offsets per **group**, per partition, in an internal topic named `__consumer_offsets`. So the offset belongs to the group, not to one consumer process. A new instance of the same group continues where the old one stopped.
> - The committed value is the **next** offset to read (last processed + 1).
> - "Null" means the group has no committed offset yet. Then the setting `auto.offset.reset` decides where to start: `earliest` (the oldest message) or `latest` (only new messages). Plain Kafka's default is `latest`.
> - The Spring Cloud Stream Kafka binder sets this for you. A binding **with** a `group` starts at `earliest`. An anonymous binding (no group) starts at `latest`. Our bindings set a group, so a new group reads from the start of the topic.

---

## 10. 🔁 Consumer Steps 4 to 7: The Poll Loop

### Step 4: Fetch request

The consumer sends a **fetch request** to the broker. It says:

| Field | Example |
|---|---|
| Topic | `send-communication` |
| Partition | `0` |
| Offset to start from | The last committed offset |
| How many messages | For example 100 |

The lecture stresses this point: a Kafka consumer can **read many messages in one request**. For example, 100 messages at a time. This makes Kafka fast with large amounts of data.

> 💡 **Beyond the course: pull, not push.** A Kafka consumer **pulls** messages with `poll()`. The broker never pushes. The client setting `max.poll.records` limits the messages one `poll()` returns. Its default is `500`.

### Step 5: Fetch response

The broker reads the requested messages from the partition **log**. It sends them back in a **fetch response** with:

- the messages,
- their offsets,
- metadata.

### Step 6: Process the messages

The consumer runs its business logic on each message. This can be a transform, an aggregation, a calculation or any other work. In our repo, the message service "sends" an email and an SMS. accounts updates the communication flag.

### Step 7: Commit the offset

After processing, the consumer **commits** the offset to the broker. It says: "I have processed all messages up to this offset."

This saves the consumer's progress in Kafka. After a failure or a restart, the consumer resumes from that point.

### The loop

Steps 4, 5, 6 and 7 repeat again and again. When a new message arrives in a partition, the consumer picks it up in near real time.

```mermaid
flowchart LR
    F["4. Fetch"] --> R["5. Response"]
    R --> P["6. Process"]
    P --> C["7. Commit offset"]
    C --> F

    classDef step fill:#0891B2,stroke:#0891B2,color:#fff
    classDef commit fill:#059669,stroke:#059669,color:#fff
    class F,R,P step
    class C commit
```

> ⚠️ **Beyond the course: at-least-once delivery.** Suppose the consumer processes a message and then crashes **before** it commits. On restart it reads from the last committed offset, so it processes that message **again**. This is called **at-least-once** delivery. Consumers must handle a repeat safely (be **idempotent**).
>
> In our repo, accounts' `updateCommunication` sets the communication flag of an account (`update accounts set … communication_sw=?`). Setting the same flag again gives the same result, so a repeat does no harm. A real email service would need a check, or the customer gets two emails.

> 💡 **Kafka keeps the message after the commit.** Unlike a RabbitMQ queue, a commit does not delete anything. The message stays in the topic until its retention time ends. Another group, or the same group after an offset reset, can read it again.

---

## 11. 🌱 Who Does Each Step in Our Repo

At the end of the lecture, the instructor says this sounds complex. How do we create topics, partitions and offsets ourselves? The answer: we do not. **Spring Cloud Stream** does the Kafka work. We keep writing plain functions, as in part 10.

### Producer side (accounts sends a new-account event)

| Step | Who does it in the repo |
|---|---|
| 1. Configure | `spring.cloud.stream.kafka.binder.brokers: [localhost:9092]` in `application.yml`. Spring Cloud Stream turns `AccountsMsgDto` into JSON bytes |
| 2. Topic | `sendCommunication-out-0` → `destination: send-communication` |
| 3. Send | `streamBridge.send("sendCommunication-out-0", accountsMsgDto)` in `AccountService` |
| 4. Partition | The Kafka client. The repo sets no key |
| 5. Offset | The Kafka broker |
| 6. Replication | Nothing to do: one broker, one copy |
| 7. Acknowledgement | The Kafka client, in the background. `send(...)` has already returned `true` |

The output binding in `accounts/src/main/resources/application.yml`:

```yaml
spring:
  cloud:
    stream:
      bindings:
        # Output: AccountService publishes a new-account event here with StreamBridge.
        sendCommunication-out-0:
          destination: send-communication
      kafka:
        binder:
          brokers:
            - localhost:9092
```

### Consumer side (message reads the event)

| Step | Who does it in the repo |
|---|---|
| 1. Join and subscribe | `emailsms-in-0` → `destination: send-communication`, `group: ${spring.application.name}` (= `message`) |
| 2. Partitions | The Kafka broker's group coordinator |
| 3. Offsets | Kafka (`__consumer_offsets`) plus the binder's start position for a new group |
| 4–5. Fetch | The Spring Kafka listener container that the binder creates. It runs the poll loop |
| 6. Process | Our `email\|sms` function: `email()` then `sms()` in `MessageFunctions` |
| 7. Commit | The listener container, after our function has processed the records |

The input binding in `message/src/main/resources/application.yml`:

```yaml
spring:
  cloud:
    function:
      definition: email|sms
    stream:
      bindings:
        # Binding names follow <function>-in-<index> / <function>-out-<index>.
        emailsms-in-0:
          destination: send-communication   # topic accounts publishes to
          group: ${spring.application.name} # consumer group "message"
```

Step 6 is the only part we wrote. It is a plain Java function with no Kafka code:

```java
@Bean
public Function<AccountsMsgDto, AccountsMsgDto> email() {
    return accountsMsgDto -> {
        log.info("Sending email with the details: {}", accountsMsgDto);
        return accountsMsgDto;
    };
}
```

The return path (`sms()` returns the account number → topic `communication-sent` → group `accounts` → `updateCommunication`) runs the same two stories again, with the roles swapped. Note 3 shows the full demo.

---

## 12. ⚖️ Course vs Repo

| Topic | Course (lecture) | This repo / this note |
|---|---|---|
| Spring Boot version | 4.1 | 4.2.0 (Spring Cloud 2026.0.0, Java 25, Kafka 4.3.1) |
| Who picks the partition | "The Kafka broker assigns the partition" | The producer client's partitioner picks it. The broker assigns the offset (section 4) |
| No-key distribution | "Round robin or hashing" | Modern Java clients use sticky partitioning for keyless messages (section 4) |
| Replication | "Asynchronous or synchronous, based on configuration" | Explained with `acks` (`0`, `1`, `all`) and the ISR. The repo has one broker, so no copies |
| Producer acknowledgement | The producer receives it, then continues | `StreamBridge.send` returns before the broker acknowledges (async by default) |
| Initial offset | "Null" | No committed offset → `auto.offset.reset`. The binder uses `earliest` for a named group |
| Batch fetch | Example: 100 messages per fetch | `max.poll.records` default 500 |
| Code | None. "Spring Cloud Stream makes it easy" | Section 11 maps each step to the repo's files |

---

## 13. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Producer steps | Configure → pick topic → send → partition → offset → replicate → acknowledge |
| Topic creation | Can be created on the fly. In the repo, `send-communication` and `communication-sent` appear on first use |
| Partition key | Optional. Same key → same partition → order kept for that key. Order exists only inside one partition |
| Who picks the partition | The producer's partitioner (hash of the key, or sticky when there is no key) |
| Offset | Position of a message in a partition. Given by the broker when it appends the message |
| Replication | One leader per partition, followers copy it. ISR = followers that keep up |
| `acks` | `0` none, `1` leader only, `all` leader + ISR. Kafka 3.0+ default: `all` with idempotence |
| Consumer steps | Join group + subscribe → get partitions → know offset → fetch → response → process → commit |
| Group rule | Inside one group, one partition → one consumer. Extra consumers stay idle |
| Offsets | Stored per group in `__consumer_offsets`. Restart resumes from the last commit |
| Poll loop | Steps 4–7 repeat. Consumers pull many messages per fetch |
| Delivery | Crash after processing but before commit → reprocess. At-least-once, so make consumers idempotent |
| In the repo | Spring Cloud Stream does every step. We only write the functions and the bindings |

> 🎯 **Interview Tip:** "On the producer side, the client serializes the message and its partitioner picks a partition: by the key's hash, or spread out if there is no key. The leader broker gives it the next offset, appends it, and the followers copy it. The producer gets an acknowledgement based on `acks`, and retries on error. On the consumer side, consumers join a group, and each partition goes to only one consumer in that group. The consumer polls batches from its committed offset, processes them, and commits the new offset to `__consumer_offsets`. A crash before the commit means the message is read again, so consumers must be idempotent. In my Spring project, Spring Cloud Stream does all of this. I only write the functions and the bindings."
