# Apache Kafka — Q&A

**Apache Kafka — Q&A** | Interview questions on Kafka vs RabbitMQ, the Kafka basics (broker, topic, partition, offset, consumer group, replication), the producer and consumer flow with delivery guarantees, and Spring Cloud Stream with Kafka in Docker Compose.

- [1. Kafka vs RabbitMQ](#kafka-vs-rabbitmq)
- [2. Kafka Basics](#kafka-basics)
- [3. Producer and Consumer Flow, Delivery Guarantees](#flow-and-delivery)
- [4. Spring Cloud Stream with Kafka and Docker Compose](#scs-kafka-docker)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Kafka vs RabbitMQ](#kafka-vs-rabbitmq) | 3 |
| 2 | [Kafka Basics](#kafka-basics) | 5 |
| 3 | [Producer and Consumer Flow, Delivery Guarantees](#flow-and-delivery) | 5 |
| 4 | [Spring Cloud Stream with Kafka and Docker Compose](#scs-kafka-docker) | 5 |
| | **Total** | **18** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [Kafka vs RabbitMQ and Kafka basics](../11_event_driven_with_kafka/14_event_driven_with_kafka/01_Apache_Kafka_vs_RabbitMQ_and_Kafka_Basics.md) · [Kafka producer and consumer stories](../11_event_driven_with_kafka/14_event_driven_with_kafka/02_Kafka_Producer_and_Consumer_Stories.md) · [Spring Cloud Stream with Kafka and Docker Compose](../11_event_driven_with_kafka/14_event_driven_with_kafka/03_Spring_Cloud_Stream_with_Kafka_and_Docker_Compose.md) · From the RabbitMQ chapter: [Spring Cloud Function](../10_event_driven_with_rabbitmq/13_event_driven_with_rabbitmq/02_Spring_Cloud_Function_and_the_Message_Service.md) · [Spring Cloud Stream](../10_event_driven_with_rabbitmq/13_event_driven_with_rabbitmq/03_Spring_Cloud_Stream_and_Async_Communication.md)

---

<a id="kafka-vs-rabbitmq"></a>

## 1. Kafka vs RabbitMQ

1. **⚖️ What is the main difference between Apache Kafka and RabbitMQ? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Both sit between a producer and a consumer. Both give **asynchronous** communication. They differ in what they do with a message.

| | RabbitMQ | Apache Kafka |
|---|---|---|
| **What it is** | A **message broker** | A distributed **event streaming platform** |
| **Storage model** | A **queue** | An append-only **log** on disk |
| **After a consumer reads** | The message is **removed** | The message **stays** until its retention time ends |
| **Who tracks progress** | The broker, per message (ack) | Each consumer group, with one **offset** per partition |
| **Delivery** | The broker **pushes** to the consumer | The consumer **pulls** (polls) |
| **Routing** | Rich: exchanges, routing keys, bindings | Simple: topic and partition |
| **Replay of old messages** | ❌️ No (classic queue) | ✅ Yes |
| **Order** | Per queue (with one consumer) | Per partition |
| **Strong at** | Smaller volume, complex routing | Very large volume, many independent readers |

```mermaid
flowchart LR
    P1["Producer"] --> Q["RabbitMQ queue"]
    Q -->|"read once,<br/>then removed"| C1["Consumer"]
    P2["Producer"] --> L["Kafka log<br/>offsets 0, 1, 2, 3 ..."]
    L -->|"reads from<br/>offset 3"| C2["Consumer group A"]
    L -->|"replays from<br/>offset 0"| C3["Consumer group B"]

    classDef prod fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef queue fill:#D97706,stroke:#D97706,color:#fff
    classDef log fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef cons fill:#059669,stroke:#059669,color:#fff
    class P1,P2 prod
    class Q queue
    class L log
    class C1,C2,C3 cons
```

- 🔑 **Key Point:** a Kafka read deletes nothing. It only moves the group's offset. So a new group can read old events. An old group can also read them again.
- 📝 **Note:** "RabbitMQ keeps data in memory" is a simple view. A durable queue with persistent messages also writes to disk. The real difference is this: RabbitMQ deletes a message once it is consumed. Kafka keeps it until retention ends (7 days by default).

🎯 **Interview Tip:** "RabbitMQ is a smart broker. It routes each message to a queue and deletes it after the ack. Kafka is a log. It appends events to disk, and each consumer group tracks its own offset. So Kafka gives replay and many independent readers."

---

</details>

---

2. **🧭 When do you pick Kafka, and when RabbitMQ? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Choose by the requirement, not by which tool is more popular.

| Your need | Pick | Why |
|---|---|---|
| Very large volume: clicks, logs, metrics, database change events | **Kafka** | Partitions and the disk log scale by adding brokers |
| Consumers must **replay** past events | **Kafka** | Events stay in the log after they are read |
| A new service must read the **history** | **Kafka** | A new consumer group can start at the oldest offset |
| Many teams read the same events | **Kafka** | Each group has its own offset. No extra queues are needed |
| Strict order per key, for example per account | **Kafka** | The same key always goes to the same partition |
| Complex routing by pattern or header | **RabbitMQ** | Exchanges and bindings do this in the broker |
| A job queue: one job to one worker, ack or retry per message | **RabbitMQ** | Per-message ack, priority, delay and dead-letter are built in |
| Small volume, and a small team to run it | **RabbitMQ** | It is easier to run and maintain |

**When Kafka is the wrong tool:**

- 🐢 The volume is small, and nobody needs replay. Kafka adds work for no gain.
- 🎚️ You need per-message priority or a per-message TTL (time to live).
- 🧱 One failed message must not block the others. In Kafka, a message that always fails blocks its partition until you skip it.

📝 **Note:** in this repo the volume is tiny: one event per new account. Both brokers fit. The course builds the flow on RabbitMQ in part 10 and on Kafka in part 11, to show the swap.

🎯 **Interview Tip:** "For a job queue with complex routing and small volume, I pick RabbitMQ. For high volume, replay, or many independent consumers of the same events, I pick Kafka. Kafka costs more to run, so I do not use it by default."

---

</details>

---

3. **🚀 Why is Kafka so fast and so scalable? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

No single feature makes it fast. Several simple design choices work together.

| Design choice | Why it helps |
|---|---|
| 📜 **Append-only log** | The broker only writes at the end of a file. Sequential disk writes are fast |
| 🧠 **Page cache and zero-copy** | The OS caches the log files. The broker sends bytes from the file to the network socket without a copy into the application (`sendfile`) |
| 📦 **Batching and compression** | A producer sends many records in one request. A consumer fetches many records in one poll |
| 🧩 **Partitions** | A topic is split over many brokers. Producers and consumers work on partitions in parallel |
| 🎣 **Pull model** | Each consumer reads at its own speed. A slow consumer does not slow the broker |
| 🪶 **Light broker** | The broker does not track every message per consumer. It stores one offset per group and partition |

**How it scales:** for more data, add brokers and spread the partitions over them. For more read work, add consumers to the group.

⚠️ **Caution:** the same design has limits. Order holds only inside one partition. And the partition count is the upper limit for parallel work in one group.

---

</details>

---

<a id="kafka-basics"></a>

## 2. Kafka Basics

1. **🏢 Explain the main parts of Kafka: broker, cluster, topic, partition and offset. 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Term | Meaning | In this repo |
|---|---|---|
| **Producer** | An app that writes events to a topic | accounts (new account), message (the reply) |
| **Broker** | One Kafka server. It stores events and serves them | One `kafka` container |
| **Cluster** | A set of brokers that work together | One broker only |
| **Topic** | A named stream of events | `send-communication`, `communication-sent` |
| **Partition** | One ordered, append-only log. A topic has one or more | One per topic (the default) |
| **Offset** | The position of a message in its partition: 0, 1, 2 ... | Given by the broker |
| **Consumer** | An app that reads events from a topic | message, accounts |
| **Consumer group** | Consumers that share the work of a topic | `message`, `accounts` |
| **Replication** | Copies of a partition on other brokers | None. One broker means one copy |

**Three facts to remember:**

1. 🔢 **topic + partition + offset** = one unique message. The same offset number exists in every partition, and that is fine.
2. 📌 An offset never changes. New messages always get the next number.
3. 🗂️ The data lives in the **partitions**. A topic is only the name over them.

📝 **Note:** in production, run at least **three** brokers and keep three copies of each partition. Put the brokers in different racks or availability zones. Then one failure does not lose data.

---

</details>

---

2. **🧩 Why does a topic have partitions? How is the partition picked, and what does that mean for ordering? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Why partitions exist:** one broker cannot hold all the data of a big topic. Partitions spread it over brokers. They also allow parallel work: different consumers read different partitions at the same time.

**How the partition is picked.** The **producer** picks it, before it sends. The broker does not.

| Case | Default rule in the Java producer |
|---|---|
| A **key** is given | Hash of the key (murmur2), modulo the partition count. The same key always goes to the same partition |
| **No key** | Sticky: fill one batch for one partition, then move to another |
| You set the partition | The producer uses your choice |

**What it means for ordering:**

- ✅ Kafka keeps order **inside one partition**.
- ❌️ Kafka gives **no order across partitions**.
- 🔑 So events that must stay in order need the **same key**. Example: use the account number as the key. Then "account created" and "account closed" land in one partition, in that order.

⚠️ **Caution:** a **hot key** is one key with most of the traffic. It overloads one partition, and more consumers do not help. Pick a key with many different values.

📝 **Note:** this repo sends no key and sets no partition count. So each topic has one partition, and all events are in order.

<details>
<summary><strong>🤔 Doubt: What happens to the order if I add partitions later?</strong></summary>

The partition is `hash(key) % partition count`. Change the count, and the same key can map to a **different** partition.

- Old events of the key stay in the old partition.
- New events go to the new partition.
- Two partitions have no order between them. So the order of that key can break for a while.

So plan the partition count early, with room to grow. If it must change, create a **new topic** and move the producers and consumers to it. Kafka also cannot reduce the partition count of a topic.

---

</details>
<br/>

---

</details>

---

3. **👥 What is a consumer group? What happens with more consumers than partitions? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **consumer group** is a set of consumers with the same group ID. They share the work of a topic.

| Rule | Detail |
|---|---|
| Inside one group | Each partition goes to **only one** consumer. So each message is processed **once per group** |
| Across groups | **Every group** gets **every** message. Each group keeps its own offsets |
| More consumers than partitions | The extra consumers stay **idle**. The partition count is the limit for parallel work |
| Fewer consumers than partitions | One consumer reads several partitions |

The diagram shows an example topic with three partitions and two groups. Group `message` shares the work. Group `audit` gets its own copy of every message.

```mermaid
flowchart LR
    P0["Partition 0"] --> M1["message 1<br/>(group message)"]
    P1["Partition 1"] --> M1
    P2["Partition 2"] --> M2["message 2<br/>(group message)"]
    P0 -.-> AU["audit 1<br/>(group audit)"]
    P1 -.-> AU
    P2 -.-> AU

    classDef part fill:#D97706,stroke:#D97706,color:#fff
    classDef cons fill:#059669,stroke:#059669,color:#fff
    classDef other fill:#7C3AED,stroke:#7C3AED,color:#fff
    class P0,P1,P2 part
    class M1,M2 cons
    class AU other
```

🔑 **Key Point:** one tool gives both messaging styles. Consumers in the same group **share** the messages, like workers on a queue. Different groups each get **all** the messages, like pub/sub.

📝 **Note:** this repo has two groups. Group `message` reads the topic `send-communication`. Group `accounts` reads the topic `communication-sent`. Each group name comes from `group: ${spring.application.name}`.

<details>
<summary><strong>🤔 Doubt: What is a rebalance, and why can it hurt?</strong></summary>

A **rebalance** hands out the partitions of a group again.

**When it happens:**

- A consumer joins or leaves the group.
- A consumer crashes, so its heartbeats stop (`session.timeout.ms`).
- A consumer takes too long between two polls (`max.poll.interval.ms`, 5 minutes by default).
- The topic gets more partitions.

**Why it can hurt:**

- With the classic (eager) strategy, **all** consumers of the group stop reading until the new assignment is ready.
- Work that was processed but not committed is read **again** by the new owner. So duplicates appear.

**How to reduce it:**

1. Use **cooperative** rebalancing. It moves only the affected partitions.
2. Use **static membership** (`group.instance.id`). A quick restart then causes no rebalance.
3. Keep the work per poll short, for example with a smaller `max.poll.records`.

---

</details>
<br/>

---

</details>

---

4. **🛡️ How does replication work in Kafka? What are the leader, the followers and the ISR? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Replication works **per partition**. The **replication factor** is the number of copies. Three is common in production.

| Role | Job |
|---|---|
| **Leader** | One replica per partition. Producers write to it. Consumers read from it by default |
| **Follower** | Fetches new messages from the leader and appends them to its own log |
| **ISR** (in-sync replicas) | The leader plus the followers that are fully up to date |

A message is **committed** when every ISR member has it. Consumers can read only committed messages.

**What happens on a failure:**

| Failure | Result |
|---|---|
| A follower dies | It leaves the ISR. Writes go on. Later it catches up and joins again |
| The leader dies | A follower from the ISR becomes the leader. No committed message is lost |
| All ISR members die | The partition is offline until one of them comes back |

⚠️ **Caution:** Kafka can also let an out-of-date replica become the leader (`unclean.leader.election.enable`, `false` by default). The partition comes back sooner, but messages are lost.

📝 **Note:** this repo has one broker, so every partition has one copy. Kafka wants three copies of its internal offsets topic by default. So the Compose file sets `KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1`.

---

</details>

---

5. **🗳️ What is KRaft, and why did Kafka remove ZooKeeper? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A Kafka cluster needs **metadata**: which brokers are alive, which topics and partitions exist, and which broker leads each partition.

| | Old: ZooKeeper mode | New: KRaft mode |
|---|---|---|
| **Where the metadata lives** | In a separate ZooKeeper cluster | Inside Kafka, in an internal log (`__cluster_metadata`) |
| **Who manages it** | One broker acts as the controller | A small group of **controller** nodes |
| **How they agree** | ZooKeeper's own protocol | The **Raft** consensus protocol |
| **Systems to run** | Two | One |

**KRaft** means Kafka Raft. Why it is better:

- 🧰 One system to install, secure and monitor, not two.
- ⚡ Faster failover. The standby controllers already hold the metadata.
- 📈 A cluster can hold more partitions.

Kafka 4.0 removed ZooKeeper support. KRaft is now the only mode.

📝 **Note:** in this repo (image `apache/kafka:4.3.1`), one node has both roles: `KAFKA_PROCESS_ROLES: broker,controller`.

💡 **Pro Tip:** production clusters run three or five dedicated controllers. Raft needs a majority, so an odd number is used.

---

</details>

---

<a id="flow-and-delivery"></a>

## 3. Producer and Consumer Flow, Delivery Guarantees

1. **📤 What happens, step by step, when a producer sends a message? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Step | Where | What happens |
|---|---|---|
| 1️⃣ Serialize | Producer | The key and the value become bytes. Kafka stores only bytes |
| 2️⃣ Pick the partition | Producer | The partitioner uses the key's hash, or the sticky rule when there is no key |
| 3️⃣ Batch | Producer | The record waits in a buffer. A batch is sent when it is full (`batch.size`) or after a short wait (`linger.ms`) |
| 4️⃣ Send | Producer → broker | The batch goes straight to the **leader** of that partition |
| 5️⃣ Append | Leader | The leader appends the records to the log and gives each one the next **offset** |
| 6️⃣ Replicate | Followers | The followers copy the new records |
| 7️⃣ Acknowledge | Leader → producer | The leader answers "stored" or sends an error. The `acks` setting decides when |

Some errors pass by themselves, such as a leader change or a timeout. For these, the producer **retries** the batch.

⚠️ **Caution:** the producer picks the partition, not the broker. And `send()` does not wait for the broker. It returns when the record is in the buffer, and the result comes later.

📝 **Note:** in this repo, Spring Cloud Stream does all seven steps. Our code calls only `streamBridge.send("sendCommunication-out-0", accountsMsgDto)`. The binder turns the DTO (Data Transfer Object) into JSON bytes.

---

</details>

---

2. **✅ What does `acks` mean? How do `acks=all` and `min.insync.replicas` work together? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

`acks` is a **producer** setting. It says how many replicas must store a message before the producer gets "stored".

| `acks` | The producer waits for | Speed | Risk of loss |
|---|---|---|---|
| `0` | Nothing | Fastest | High. The producer never knows about a failure |
| `1` | The leader only | Fast | The leader can die before a follower copies the message |
| `all` (`-1`) | The leader and all in-sync replicas | Slowest | Lowest |

**The trap with `acks=all`.** "All in-sync replicas" can be only **one** replica, if the others fell behind. Then one broker failure still loses data.

`min.insync.replicas` closes this gap. It is a **broker or topic** setting. It says how many replicas must be in sync for a write to succeed.

| Setup | One broker down | Two brokers down |
|---|---|---|
| Replication factor 3, `min.insync.replicas=2`, `acks=all` | ✅ Writes go on. No data is lost | ❌️ Writes fail with an error. Reads still work |

So this setup prefers **safe data** over **always accepting writes**.

**How `acks=1` loses a message:** the leader answers "stored" and then dies before a follower copies the message. The new leader never got it. The producer thinks the message is safe, but it is gone.

💡 **Pro Tip:** since Kafka 3.0, the Java producer uses `acks=all` and `enable.idempotence=true` by default. With **idempotence**, the broker drops a batch that a retry sent twice. So retries create no duplicates and keep the order.

🎯 **Interview Tip:** "For data I cannot lose, I use replication factor 3, `min.insync.replicas=2` and `acks=all`. For metrics or logs, where a small loss is fine, `acks=1` gives lower latency."

---

</details>

---

3. **📥 How does a consumer read messages? Explain the poll loop and the offset commit. 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Step | What happens |
|---|---|
| 1️⃣ Join | The consumer joins a group and subscribes to topics |
| 2️⃣ Assignment | The group coordinator (a broker) gives it some partitions |
| 3️⃣ Start position | It starts at the group's **committed offset** for each partition |
| 4️⃣ Poll | It asks the broker for a batch of messages from that offset |
| 5️⃣ Process | It runs the business logic on each message |
| 6️⃣ Commit | It tells Kafka: "processed up to here" |

Steps 4 to 6 repeat forever. This is the **poll loop**.

**Facts about offsets:**

- 📍 The committed offset is the **next** offset to read (last processed + 1).
- 🗄️ Kafka stores it per **group and partition**, in the internal topic `__consumer_offsets`.
- 👥 It belongs to the **group**, not to one process. A new instance of the group continues where the old one stopped.
- 🧹 A commit deletes nothing. The message stays in the topic.

**No committed offset yet?** Then `auto.offset.reset` decides:

| Value | The group starts at | Default in |
|---|---|---|
| `earliest` | The oldest message in the partition | The Spring Cloud Stream Kafka binder, for a binding **with** a `group` |
| `latest` | Only new messages | Plain Kafka clients, and a binding with no group |

📝 **Note:** one `poll()` returns up to `max.poll.records` messages (500 by default). In this repo, the binder's listener container runs the poll loop. It commits after our function has processed the records.

⚠️ **Caution:** the plain Kafka client commits on a timer by default (`enable.auto.commit=true`). If your code processes records on another thread, the timer can commit a message before its work is done. Know which component commits in your stack, and when.

---

</details>

---

4. **🎯 Explain at-most-once, at-least-once and exactly-once. Why must a consumer be idempotent? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The guarantee depends on **when** the consumer commits the offset.

| Guarantee | Order of steps | After a crash in the middle |
|---|---|---|
| **At-most-once** | Commit, then process | The message is **lost**. It is never processed |
| **At-least-once** | Process, then commit | The message is processed **again** |
| **Exactly-once** | Kafka transactions, or at-least-once with an idempotent consumer | No loss, and no double effect |

Most systems choose **at-least-once**. A duplicate is easier to handle than a lost message.

**So the consumer must be idempotent.** Idempotent means: processing the same message twice gives the same result as once.

| Way to get it | Example |
|---|---|
| The operation is already safe to repeat | "Set the flag to `true`" |
| A table of processed IDs | Save the event ID with a unique constraint, in the **same** database transaction as the business change |
| An upsert or a version check | "Set the balance to 500 if the version is 7" |

📝 **Note:** in this repo, accounts' `updateCommunication` sets `communicationSw = true`. A second run changes nothing. But a real email sender needs a check. Without it, a repeat sends two emails.

<details>
<summary><strong>🤔 Doubt: Is exactly-once really possible in Kafka?</strong></summary>

**Inside Kafka: yes.**

- The **idempotent producer** removes duplicates that come from retries.
- A **transaction** writes the output records and commits the consumer's offset as one unit. Either both happen or none.
- Readers set `isolation.level=read_committed`. Then they never see records of a failed transaction.

This covers the pattern: read from a topic → process → write to another topic.

**Outside Kafka: no.** Kafka cannot undo an email, an HTTP call or a write to your database. For these, you still need an idempotent consumer.

So "exactly-once" really means **exactly-once effect**: a message may be delivered twice, but its result is applied once.

---

</details>
<br/>

---

</details>

---

5. **📉 What happens when a consumer is slow, down or crashes? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Case | What happens |
|---|---|
| 🛑 The whole consumer service is down | The producer is not affected. Events wait in the topic. After a restart, the group continues from its committed offset |
| 💥 One instance of many crashes | A rebalance moves its partitions to the live instances. Uncommitted messages are read again |
| 🐢 The consumer is slower than the producer | **Consumer lag** grows. Lag = log end offset − committed offset |
| ⏳ The consumer is down longer than the retention time | Kafka deletes the old events (after 7 days by default). This group never sees them |
| ☠️ One message always fails | It blocks its partition if you retry forever. Retry a few times, then send it to a **dead-letter topic** and go on. (The repo does not set one up) |

**Check the lag** of group `message` in this repo:

```bash
docker exec kafka /opt/kafka/bin/kafka-consumer-groups.sh \
    --bootstrap-server localhost:9092 \
    --describe \
    --group message
```

The output has the columns `CURRENT-OFFSET`, `LOG-END-OFFSET` and `LAG` for each partition.

**How to reduce lag:** add consumers to the group, up to the partition count. Make each message cheaper to process. If the consumers already match the partitions, the topic needs more partitions.

🔑 **Key Point:** this is **temporal decoupling**. Stop the message service and create an account. accounts still returns **201**. Start the message service again, and it reads the waiting event.

🎯 **Interview Tip:** "A dead consumer does not lose events. They stay in the log, and the group resumes from its committed offset. I watch consumer lag, and I alert on it."

---

</details>

---

<a id="scs-kafka-docker"></a>

## 4. Spring Cloud Stream with Kafka and Docker Compose

1. **🧱 What is Spring Cloud Stream? Explain binder, binding, destination and group. ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Spring Cloud Stream** is a framework for event-driven services. It does the broker work: it connects, creates topics, reads messages, calls your function and publishes the result. You write only the business logic.

| Term | Meaning | With RabbitMQ (part 10) | With Kafka (part 11) |
|---|---|---|---|
| **Binder** | The library that talks to one broker type | `spring-cloud-stream-binder-rabbit` | `spring-cloud-stream-binder-kafka` |
| **Binding** | A named link between your code and the broker. It is an **input** or an **output** | `emailsms-in-0` | `emailsms-in-0` (the same) |
| **Destination** | Where the data comes from or goes to | An exchange | A **topic** |
| **Group** | The consumers that share the work | A durable queue `send-communication.message` | A **consumer group** `message` |

**Binding names** follow a pattern: `<function>-in-<index>` and `<function>-out-<index>`. The index starts at 0.

The message service (`message/src/main/resources/application.yml`):

```yaml
spring:
  cloud:
    function:
      definition: email|sms
    stream:
      bindings:
        emailsms-in-0:
          destination: send-communication
          group: ${spring.application.name}
        emailsms-out-0:
          destination: communication-sent
```

🔑 **Key Point:** the **same destination** on both sides links two services. accounts writes to `send-communication`. message reads from `send-communication`.

⚠️ **Caution:** always set a `group` on an input binding. Without it, every instance gets its own random group. Then every instance processes every event. No progress is saved across restarts, and the instance reads only new messages (`latest`).

---

</details>

---

2. **🔧 How do plain Java functions become Kafka producers and consumers? What is `StreamBridge`? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Spring Cloud Function** lets you write logic as beans of three Java interfaces. Spring Cloud Stream then binds them to the broker.

| Interface | Input | Output | Role with a broker | In this repo |
|---|---|---|---|---|
| `Supplier<T>` | ❌️ | ✅ | Source: it only produces | Not used |
| `Function<T, R>` | ✅ | ✅ | Processor: it consumes, then produces | `email`, `sms` in message |
| `Consumer<T>` | ✅ | ❌️ | Sink: it only consumes | `updateCommunication` in accounts |

- `spring.cloud.function.definition` says which beans to bind.
- `|` **composes** functions: `email|sms` sends the output of `email` into `sms`.
- `;` lists **separate** functions. Each one gets its own bindings.

The `sms` function in `MessageFunctions` has no Kafka code:

```java
@Bean
public Function<AccountsMsgDto, Long> sms() {
    return accountsMsgDto -> {
        log.info("Sending sms with the details: {}", accountsMsgDto);
        return accountsMsgDto.accountNumber();
    };
}
```

Spring Cloud Stream takes the **return value** (the account number). It publishes it to the binding `emailsms-out-0`, so to the topic `communication-sent`.

**`StreamBridge`** is for code that is not a function. accounts creates an account in a REST call. So `AccountService` sends the event by hand:

```java
boolean result = streamBridge.send("sendCommunication-out-0", accountsMsgDto);
```

The first argument is the **binding name**, not the topic name.

<details>
<summary><strong>🤔 Doubt: <code>StreamBridge.send</code> returned <code>true</code>. Is the event safely in Kafka?</strong></summary>

No. `true` means the **binder accepted** the message.

- The Kafka binder sends **asynchronously** by default.
- The broker can still reject the message later, or be down.
- So `true` does not prove that the broker stored it.

To make the send wait for the broker, set `spring.cloud.stream.kafka.bindings.sendCommunication-out-0.producer.sync: true`. The send is then slower, but an error reaches your code. The course and the repo do not set it.

---

</details>
<br/>

---

</details>

---

3. **🔁 How did this repo move from RabbitMQ to Kafka? What changed, and what broke? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Where | Change |
|---|---|
| `pom.xml` of accounts and message | Remove `spring-boot-starter-amqp` and `spring-rabbit-stream`. Add `spring-boot-starter-kafka`. Swap `spring-cloud-stream-binder-rabbit` for `spring-cloud-stream-binder-kafka` |
| `application.yml` of both services | Delete the `spring.rabbitmq` block. Add the Kafka binder block |
| `docker-compose/compose.yml` | Replace the `rabbitmq` container with `kafka` |
| Java code | ✅ **No change** |
| `spring-cloud-stream` dependency | ✅ **No change**. It is the same project for both brokers |
| Bindings, destinations, groups | ✅ **No change** |

The new block in `application.yml`:

```yaml
spring:
  cloud:
    stream:
      kafka:
        binder:
          brokers:
            - localhost:9092
          enable-observation: true
```

**Why no Java change?** The functions and `StreamBridge` name **bindings**, not brokers. The binder maps the same names to Kafka objects.

**What broke: tracing.**

| Setup | Trace IDs for one request |
|---|---|
| RabbitMQ (part 10) | One |
| Kafka, without `enable-observation` | **Three**: accounts, message and the callback each start a new trace |
| Kafka, with `enable-observation: true` | One |

For Kafka, the binder's observation support is **off** by default. So the producer does not put the trace context into the record headers. The consumer then starts a new trace.

⚠️ **Caution:** the binder hides the API, not the behaviour. A queue became a log. Push became pull. After a broker swap, check tracing, ordering, retries and the handling of failed messages.

🎯 **Interview Tip:** "We moved from RabbitMQ to Kafka with no Java change. We swapped the binder dependency and the broker address. One thing broke: each service started a new trace. The fix was `enable-observation: true`."

---

</details>

---

4. **🔄 Walk through the event flow in this repo. What if the send fails after the account is saved? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```mermaid
sequenceDiagram
    participant C as Client
    participant G as Gateway :8072
    participant A as accounts :8080
    participant K as Kafka
    participant M as message :9010
    C->>G: POST /peoplebank/accounts/api/create
    G->>A: forward the request
    A->>A: save customer + account
    A->>K: StreamBridge → topic send-communication
    A-->>C: 201 Created (through the gateway)
    K-->>M: group "message" reads the event
    M->>M: email() then sms()
    M->>K: account number → topic communication-sent
    K-->>A: group "accounts" reads the event
    A->>A: updateCommunication sets communicationSw = true
```

The client gets **201** at once. It does not wait for the email. Each service is a producer for one topic and a consumer for the other.

**Failure cases:**

| Failure | Result in this repo | Production fix |
|---|---|---|
| The send to Kafka fails after the save | The account exists, but no event goes out. So no email is sent | **Transactional outbox** |
| message is down | Events wait in `send-communication` | Nothing to do. The group continues later |
| message crashes after the email, before the commit | The event is read again. A second email goes out | An idempotent consumer |
| accounts gets the reply twice | No harm. The flag is set to `true` again | Already idempotent |

The first row is the **dual-write problem**. One action writes to a database and to a broker. The two writes are not one transaction.

**Transactional outbox, in short:**

1. Save the account **and** an event row in an `outbox` table, in one database transaction.
2. A separate relay reads the table and publishes each row to Kafka. It can poll the table, or read the database log (change data capture).
3. The relay can publish a row twice. So the consumers must be idempotent.

📝 **Note:** the course and the repo do not use the outbox pattern.

---

</details>

---

5. **🐳 How does Kafka run in this repo's Docker Compose? Why does it need two listeners? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The `kafka` service uses the image `apache/kafka:4.3.1`. It runs in KRaft mode: one node is the broker and the controller.

**Why two listeners?** A Kafka client connects in two steps:

1. It connects to the address you gave it (the bootstrap address).
2. The broker answers with its **advertised** address. The client uses that address for all later calls.

So the advertised address must work from where the client runs.

| Listener | Port | Advertised as | Used by |
|---|---|---|---|
| `PLAINTEXT` | 29092 | `kafka:29092` | Containers in the Docker network (`accounts-ms`, `message-ms`) |
| `PLAINTEXT_HOST` | 9092 | `localhost:9092` | Programs on your machine (IDE, command line) |
| `CONTROLLER` | 29093 | Not advertised | The KRaft controller only |

```yaml
KAFKA_LISTENERS: PLAINTEXT://:29092,CONTROLLER://:29093,PLAINTEXT_HOST://:9092
KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092
```

One address cannot serve both. Inside a container, `localhost` is the container itself. On the host, the name `kafka` does not resolve.

**How the services connect:**

- accounts and message set `SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS: "kafka:29092"`. It overrides `spring.cloud.stream.kafka.binder.brokers`.
- Both wait for Kafka: `depends_on` with `condition: service_healthy`. The healthcheck is `nc -z localhost 9092`.
- Part 11 tags every service image `s14`.

⚠️ **Caution:** a wrong advertised address gives a confusing error. The first connection works. Then the client gets `localhost:9092`, tries it inside its own container, and fails.

🛠️ **Test:** list the topics and the groups from inside the container. You should see the topics `send-communication` and `communication-sent`, and the groups `message` and `accounts`.

```bash
docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
docker exec kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --list
```

---

</details>

---
