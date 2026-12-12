# Service Discovery — Q&A

**Service Discovery — Q&A** | Interview questions on service discovery and registration, client-side vs server-side load balancing, Eureka server and clients, HTTP service clients with Spring Cloud LoadBalancer, self-preservation mode and running Eureka in Docker Compose.

- [1. Why Service Discovery](#why-discovery)
- [2. Client-Side vs Server-Side Discovery](#client-vs-server)
- [3. Eureka Server and Clients](#eureka-server-clients)
- [4. HTTP Service Clients, LoadBalancer and Self-Preservation](#http-clients-self-preservation)
- [5. Eureka in Docker Compose](#eureka-docker)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Why Service Discovery](#why-discovery) | 5 |
| 2 | [Client-Side vs Server-Side Discovery](#client-vs-server) | 5 |
| 3 | [Eureka Server and Clients](#eureka-server-clients) | 8 |
| 4 | [HTTP Service Clients, LoadBalancer and Self-Preservation](#http-clients-self-preservation) | 7 |
| 5 | [Eureka in Docker Compose](#eureka-docker) | 5 |
| | **Total** | **30** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [Service discovery concepts](../05_service_communication/08_service_discovery_and_registration/01_Service_Discovery_Concepts.md) · [Eureka server and clients](../05_service_communication/08_service_discovery_and_registration/02_Eureka_Server_and_Clients.md) · [HTTP service clients and self-preservation](../05_service_communication/08_service_discovery_and_registration/03_HTTP_Service_Clients_and_Self_Preservation.md) · [Eureka with Docker Compose](../05_service_communication/08_service_discovery_and_registration/04_Eureka_with_Docker_Compose.md)

---

<a id="why-discovery"></a>

## 1. Why Service Discovery

1. **🧭 What problem does service discovery solve in microservices? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Microservices have two kinds of traffic:

| Traffic | From → to | Handled by |
|---|---|---|
| **External** | Client (browser, mobile app) → API gateway → a service | API gateway |
| **Internal** | One service → another service, inside the network | **Service discovery** |

Example of internal traffic: accounts needs loan and card data. It must call loans and cards inside the network.

The problem: containers are created and deleted all the time. We scale up, scale down, and replace unhealthy containers. **Every new container gets a new IP address.** This raises three questions:

| Question | Solved by |
|---|---|
| ❓ How does accounts find the current address of loans? | **Service discovery** |
| ➕ How does a new loans instance tell others "I am here"? | **Service registration** |
| ⚖️ loans has five instances. Which one gets the next call? | **Load balancing** |

Without an answer, scaling gives nothing. Say we scale loans from one instance to five. accounts still knows only the first one, so the four new instances never get a request.

🎯 **Interview Tip:** "A service should call a **logical name** like `loans`, not an IP address. Something must turn that name into the live list of instances at runtime. That is service discovery."

---

</details>

---

2. **🏚️ Why can't we just hard-code IP addresses or use DNS names for internal calls? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Option | How it works | Why it fails for microservices |
|---|---|---|
| **Hard-coded IP** | accounts keeps the loans IP in its config | ❌️ Breaks when the IP changes. ❌️ Cannot handle more than one instance |
| **DNS name** | A name like `loans.example.com` maps to the IP(s), maybe with round robin | ⚠️ Someone must update DNS records by hand. Containers change many times a day, so DNS often points to old IPs |

DNS works well for monoliths and SOA systems. They have few services, and their servers have **static** IPs on long-running machines.

Containers are **ephemeral** (short-lived). They appear and disappear at any time. No person can keep DNS records correct at that speed.

🧠 **In Simple Words:** the list of addresses changes faster than any human can update it. So the services must keep the list correct **themselves**.

---

</details>

---

3. **⚠️ What are the problems with a traditional load balancer in front of microservices? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The classic setup: a client calls one DNS name. A **primary load balancer** looks up the real IP in a **routing table** that someone fills in by hand. A **secondary load balancer** takes over if the primary fails.

| Problem | Why it hurts |
|---|---|
| 📐 **Limited horizontal scaling** | Every IP must be in the routing table in advance. Dynamic scale up and down is not possible |
| 💰 **Licence cost** | Hardware and cloud load balancers are not free |
| 💥 **Single point of failure** | If both primary and secondary fail, all traffic stops. Every request also passes through one central place |
| ✍️ **Manual IP updates** | Someone must edit the table for every new or removed container |
| 🐳 **Not container-friendly** | Containers come and go at any time. The routing table cannot follow them |

💡 **Key Insight:** the core problem is the **manual** list of IPs. In a container world that list changes all the time.

---

</details>

---

4. **📒 Explain service registry, registration, heartbeat, eviction, deregistration and discovery. 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The service discovery pattern keeps a **live list** of all running instances in a **service registry**. The services update this list themselves.

| Term | What it means |
|---|---|
| 🗂️ **Service registry** | A central server (or a group of servers) that keeps the address of every running instance. Like the Config Server, but for addresses instead of properties |
| ➕ **Registration** | When an instance starts, **it** sends its name, IP and port to the registry |
| 💓 **Heartbeat** | After registering, the instance sends a small "I am alive" signal at a fixed interval |
| 🗑️ **Eviction** | No heartbeat for some time → the registry treats the instance as dead and removes it |
| 👋 **Deregistration** | On a normal shutdown, the instance removes itself from the registry |
| 🔍 **Discovery (lookup)** | A service asks the registry for the instances of another service, **by name** |

🛠️ **Example:**

1. Five loans instances start. Each one registers under the name `loans`.
2. accounts asks the registry for `loans` and gets five addresses.
3. accounts picks one (load balancing) and calls it.
4. One loans instance crashes. Its heartbeats stop. The registry evicts it.
5. The next lookup returns four addresses. accounts never calls the dead one.

✅ **Benefits:** no hard-coded IPs, auto-scaling works (new instances register by themselves), dead instances drop out, and the caller can spread the load.

---

</details>

---

5. **🔀 In service-to-service calls, which service is "upstream" and which is "downstream"? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

In the course's words, with accounts calling loans:

| Term | Service | Why |
|---|---|---|
| **Upstream** | accounts | It **depends on** another service |
| **Downstream** | loans | accounts depends on it |
| **Backing service** | loans | accounts cannot build a full response without it |

⚠️ **Caution:** not every tool uses these words the same way. Proxies such as Envoy and NGINX call the service **being called** the "upstream". This is the opposite meaning.

🎯 **Interview Tip:** do not rely on the word alone. Say "accounts **calls** loans" so there is no confusion.

---

</details>

---

<a id="client-vs-server"></a>

## 2. Client-Side vs Server-Side Discovery

1. **⚖️ What is the difference between client-side and server-side service discovery? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The lookup and the load balancing can run in the caller, or in something between the services.

| | Client-side discovery 🅰️ | Server-side discovery 🅱️ |
|---|---|---|
| **Who asks the registry** | The **calling service** (accounts) | A router or load balancer in the middle |
| **Who picks the instance** | The calling service | The router or platform |
| **Code in each service** | Yes — a discovery client and a load balancer library | Almost none — call one stable name |
| **Registry server** | You run it yourself (for example Eureka) | The platform provides it |
| **Typical example** | Eureka + Spring Cloud LoadBalancer | Kubernetes Service |
| **Load balancing strategy** | ✅ Flexible — choose or write your own | ⚠️ Fixed by the platform |
| **Cost** | ✅ Cheap — one small extra server | ⚠️ Needs a Kubernetes cluster and people to run it |

❌️ **Drawbacks of client-side discovery:**

- More work for developers. Every service needs code and config to register, look up and balance.
- One more server to deploy and keep alive (the registry).

👉 **Which to choose:** a team with a Kubernetes cluster and a platform team can use server-side discovery. A team without that budget can use client-side discovery with its own registry.

🎯 **Interview Tip:** "In client-side discovery, the caller asks the registry and picks the instance itself. In server-side discovery, the caller sends the request to one stable name and the platform picks the instance. Eureka is client-side. A Kubernetes Service is server-side."

---

</details>

---

2. **🔄 Walk through how client-side discovery and load balancing work, step by step. 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```mermaid
flowchart LR
    L1["loans instance 1"] -->|"1. register +<br/>heartbeats"| REG["Eureka server<br/>8070"]
    L2["loans instance 2"] -->|"1. register +<br/>heartbeats"| REG
    A["accounts"] -->|"2. where is loans?"| REG
    REG -->|"3. list of instances"| A
    A -->|"4. pick one + call"| L2

    classDef reg fill:#DC2626,stroke:#DC2626,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef caller fill:#059669,stroke:#059669,color:#fff
    class REG reg
    class L1,L2 svc
    class A caller
```

| Step | What happens |
|---|---|
| 0️⃣ | The **registry starts first**. It is a separate server inside the network |
| 1️⃣ | Each loans instance registers its name, IP and port, then sends heartbeats |
| 2️⃣ | accounts needs loans. It asks the registry for `loans` |
| 3️⃣ | The registry returns the list of loans instances |
| 4️⃣ | accounts applies a load balancing strategy, picks one instance and sends the request |

Steps 2–3 are **discovery**. Step 4 is **load balancing**. Both run inside accounts, the client. That is why it is called **client-side** discovery and load balancing.

<details>
<summary><strong>🤔 Doubt: Isn't the registry itself a single point of failure?</strong></summary>

It does not have to be one server. You can run several registry nodes. Together they form the **service discovery layer**:

- An instance registers with **one** node.
- That node copies the registration to the other nodes. Eureka does this with peer-to-peer replication (the course calls it the gossip protocol).
- Soon every node has the same list. Losing one node does not stop discovery.

Also, each client keeps a **local cache** of the registry. So even if every registry node is down for a short time, clients can still call the instances they already know.

📝 **Note:** in this repo, `eurekaserver` runs as **one** node (standalone mode). That is enough for local learning. Production runs several nodes.

---

</details>
<br/>

---

</details>

---

3. **💾 Why does the discovery client cache the registry, and what is the side effect? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

If 100 services asked the registry before **every** call, the registry would be overloaded. So the client keeps a **local copy**:

1. Before a call, accounts checks its cache for `loans` instances.
2. Cache empty → it asks the registry and stores the list in memory.
3. Later calls use the cached list. No trip to the registry.
4. The cache refreshes in the background, every **30 seconds** by default (`eureka.client.registry-fetch-interval-seconds`).
5. If a call to a cached address fails, the client can drop the entry and fetch a fresh list.

You write none of this. The Eureka client does it.

⚠️ **Side effect — the list is not real-time:**

- 🐢 A **new** instance can take up to about 30 seconds (plus its own registration time) before callers start to use it.
- 💀 A **dead** instance can stay in the cached list for a while. Calls to it fail until the cache refreshes.

💡 **Key Insight:** this is why a clean shutdown should **deregister** the instance, and why later chapters add retries and circuit breakers on top of discovery.

---

</details>

---

4. **📊 Which load balancing strategies exist, and which one does Spring Cloud LoadBalancer use by default? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

With client-side discovery, you choose the strategy:

| Strategy | How it picks an instance |
|---|---|
| 🔁 **Round robin** | Each instance in turn |
| 🏋️ **Weighted round robin** | In turn, but stronger instances get more requests |
| 🔗 **Least connections** | The instance with the fewest open connections |
| 🛠️ **Custom** | Your own algorithm |

**Spring Cloud LoadBalancer** uses **round robin** by default. Call 1 goes to instance 1, call 2 to instance 2, and so on. Spring Cloud LoadBalancer also ships a random strategy that you can switch to.

📝 **Note:** accounts lists `spring-cloud-starter-loadbalancer` in its `pom.xml`, next to the Eureka client starter. LoadBalancer is the part that picks the instance.

---

</details>

---

5. **🍃 Which Spring Cloud parts do service discovery, and what replaced Ribbon, Zuul and Hystrix? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Job | Spring Cloud part |
|---|---|
| 🗂️ Service registry | **Eureka server** (Spring Cloud Netflix) — the "service discovery agent" |
| ➕ Register + look up in each service | **Eureka client** — registers, sends heartbeats, fetches and caches the registry |
| ⚖️ Client-side load balancing | **Spring Cloud LoadBalancer** — picks one instance, round robin by default |
| 📞 The REST call | **HTTP service clients** (`@HttpExchange`, Spring Boot 4) — you write an interface, Spring creates the HTTP client |

**Old Netflix parts you may still see:**

| Old part | Job | Use instead |
|---|---|---|
| **Netflix Ribbon** | Client-side load balancing | Spring Cloud LoadBalancer |
| **Netflix Zuul** | API gateway | Spring Cloud Gateway |
| **Netflix Hystrix** | Circuit breaker | Resilience4j |

All three are removed from current Spring Cloud. **Eureka** is the one Netflix part that is still active.

**Other registries:** Consul (Spring Cloud Consul), Apache ZooKeeper (Spring Cloud Zookeeper), and etcd (used inside Kubernetes).

⚠️ **Caution:** if a blog or old project uses Ribbon or Zuul, it targets an old Spring Boot version. Do not add them to a new project.

---

</details>

---

<a id="eureka-server-clients"></a>

## 3. Eureka Server and Clients

1. **🏗️ How do you set up a Eureka server? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Step 1 — dependencies** (Spring Initializr):

| Initializr name | Maven artifact | Why |
|---|---|---|
| **Eureka Server** | `spring-cloud-starter-netflix-eureka-server` | Turns the app into the discovery agent |
| **Config Client** | `spring-cloud-starter-config` | Loads its own properties from the Config Server |
| **Actuator** | `spring-boot-starter-actuator` | Health endpoints, used later as a Docker healthcheck |

**Step 2 — enable it** on the main class:

```java
package com.knowprogram.eurekaserver;

@SpringBootApplication
@EnableEurekaServer
public class EurekaserverApplication {

    public static void main(String[] args) {
        SpringApplication.run(EurekaserverApplication.class, args);
    }

}
```

**Step 3 — config**, split in two places:

| File | Holds |
|---|---|
| Local `application.yml` | Only what it needs **before** it can reach the Config Server: `spring.application.name: eurekaserver`, `spring.config.import`, actuator settings |
| `eurekaserver.yml` in the config repo | Port **8070** and the Eureka settings |

Then open `http://localhost:8070` to see the **Eureka dashboard**. You write no code for it.

⚠️ **Caution:** do not mix up the two starters. **Eureka Server** goes only into `eurekaserver`. **Eureka Discovery Client** (`spring-cloud-starter-netflix-eureka-client`) goes into accounts, loans and cards.

---

</details>

---

2. **🚫 Why does the Eureka server set `registerWithEureka: false` and `fetchRegistry: false`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The server's `eurekaserver.yml`:

```yaml
server:
  port: 8070

eureka:
  instance:
    hostname: localhost
  client:
    fetchRegistry: false
    registerWithEureka: false
    serviceUrl:
      defaultZone: http://${eureka.instance.hostname}:${server.port}/eureka/
```

| Property | Default | Server value | Why |
|---|---|---|---|
| `registerWithEureka` | `true` | `false` | The server must not register **itself** in its own registry |
| `fetchRegistry` | `true` | `false` | The server never calls the services, so it needs no copy of the registry |
| `defaultZone` | — | `http://localhost:8070/eureka/` | The URL where the server offers its API. Clients use it to register and look up |

The Eureka server **contains** a Eureka client too. These two `false` values switch that client off. Together they make the server run in **standalone mode**: one server, no peers.

📝 **Note:** in a cluster of Eureka nodes, each node sets `defaultZone` to the **other** nodes' URLs and registers with them. That is how the nodes copy registrations to each other.

---

</details>

---

3. **🔌 How do you register a service (a Eureka client) with Eureka? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Step 1 — dependency** in `accounts/pom.xml` (the Spring Cloud BOM sets the version):

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-netflix-eureka-client</artifactId>
</dependency>
```

**Step 2 — properties** in `application.yml` (the same block in accounts, loans and cards):

```yaml
eureka:
  instance:
    preferIpAddress: true
  client:
    fetchRegistry: true
    registerWithEureka: true
    serviceUrl:
      defaultZone: http://localhost:8070/eureka/
```

| Property | Server | Client | Why the client value |
|---|---|---|---|
| `registerWithEureka` | `false` | `true` | accounts must appear in the registry |
| `fetchRegistry` | `false` | `true` | accounts needs the registry to find loans and cards |
| `defaultZone` | built from placeholders | `http://localhost:8070/eureka/` | Must be the **same URL** the server offers |

- 🏷️ The service registers under its `spring.application.name` (`accounts`, `loans`, `cards`). The dashboard shows it in upper case: `ACCOUNTS`.
- ✅ `true` is already the default for both client flags. The repo writes them to make the intent clear.
- 🧩 No annotation is needed. The starter on the classpath is enough.

<details>
<summary><strong>🤔 Doubt: Why `preferIpAddress: true`?</strong></summary>

- By default, a client registers with its **host name**.
- A host name works only if DNS can turn it into an address. A laptop or a container network often has no such DNS entry.
- With `preferIpAddress: true`, the client registers its **IP address**.
- So when another service asks Eureka for accounts, it gets an address it can really connect to.

---

</details>
<br/>

---

</details>

---

4. **💓 Describe the life of a Eureka client: register, heartbeat, deregister. 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```mermaid
sequenceDiagram
    participant A as accounts (8080)
    participant E as eurekaserver (8070)
    A->>E: register at startup
    E-->>A: 204
    loop every 30 seconds
        A->>E: heartbeat (PUT)
        E-->>A: 200
    end
    Note over A: graceful shutdown
    A->>E: deregister
    E-->>A: 200
```

| When | What the client does | Eureka response |
|---|---|---|
| 🚀 Startup | Registers (log: `registration status: 204`) | 204 |
| 💓 While running | Heartbeat every **30 seconds** — an HTTP **PUT** to `/eureka/apps/<APP>/<instanceId>` | 200 |
| 👋 Graceful shutdown | Deregisters (log: `Unregistering ...`) | 200 |

All three happen **automatically**. You only add the starter and a few properties.

🛠️ **Heartbeat demo:** stop the Eureka server while the services run. After about 30 seconds each service logs `was unable to send heartbeat!` and `Connection refused`. The service **keeps running** and tries again at the next interval.

🎯 **Interview Tip:** "Each service registers itself at startup and sends a heartbeat every 30 seconds. On a graceful shutdown it deregisters. If it crashes, Eureka removes it only after the heartbeats stop."

---

</details>

---

5. **🛑 What is the difference between a graceful shutdown and a killed process for Eureka? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Graceful shutdown ✅ | Killed process ❌️ |
|---|---|---|
| **How** | Actuator `POST /actuator/shutdown`, or a normal stop signal | IDE Stop button, `kill -9`, a crash |
| **Shutdown tasks run?** | Yes, during a short grace period | No |
| **Deregisters from Eureka?** | ✅ Yes, at once | ❌️ No |
| **When it leaves the registry** | Right away | Only after its heartbeats stop for long enough (90 s by default) and the eviction task runs |
| **Effect on callers** | None | They may still get the dead address for a while |

The repo turns on the actuator shutdown endpoint so the demo can stop a service gracefully:

```yaml
management:
  endpoint:
    shutdown:
      access: unrestricted
```

```bash
curl -X POST http://localhost:8080/actuator/shutdown
```

Response: `{"message":"Shutting down, bye..."}`. The endpoint accepts **POST only**, so a browser (GET) gets an error.

⚠️ **Caution:**

- The repo uses `access: unrestricted`, the Spring Boot 3.4+ key. The old `management.endpoint.shutdown.enabled: true` is **deprecated** in Spring Boot 3.5.
- Never expose `/actuator/shutdown` publicly in production. Anyone who can call it can stop your service. In production, the platform (Docker, Kubernetes) sends **SIGTERM** instead, and Spring Boot shuts down gracefully and deregisters. See [How production stops a service](../05_service_communication/08_service_discovery_and_registration/02_Eureka_Server_and_Clients.md#how-production-stops-a-service).

---

</details>

---

6. **⏱️ What are Eureka's default timings, and how long until a dead or new instance is noticed? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Property | Set on | Default | Meaning |
|---|---|---|---|
| `eureka.instance.lease-renewal-interval-in-seconds` | Client | `30` | How often an instance sends a heartbeat |
| `eureka.instance.lease-expiration-duration-in-seconds` | Client | `90` | No heartbeat for this long → the instance can be evicted |
| `eureka.client.registry-fetch-interval-seconds` | Client | `30` | How often a client refreshes its local copy of the registry |
| `eureka.server.eviction-interval-timer-in-ms` | Server | `60000` (60 s) | How often the eviction task runs |

**What this means:**

- 💀 **Crashed instance:** Eureka evicts it only after about 90 seconds without a heartbeat, at the next eviction run. Then clients see the change at their next cache refresh (up to 30 s more). So callers can keep using a dead address for **two minutes or more**.
- 🆕 **New instance:** it registers at startup, but callers see it only after their next refresh — up to about 30 seconds.

⚠️ **Caution:** these delays are why discovery alone is not enough. Callers also need timeouts, retries and circuit breakers (later chapters).

📝 **Note:** the repo sets **none** of these properties, so all defaults apply.

---

</details>

---

7. **🔍 How can you read the Eureka registry without the dashboard? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The dashboard (`http://localhost:8070`) is for people. Programs use the Eureka **REST API**:

| Request | Returns |
|---|---|
| `GET /eureka/apps` | Every application and every instance |
| `GET /eureka/apps/<name>` | One application, for example `/eureka/apps/loans` |

The default format is **XML**. For JSON, send a header:

```bash
curl -H "Accept: application/json" http://localhost:8070/eureka/apps/loans
```

Useful fields for each instance:

| Field | Example |
|---|---|
| `instanceId` | `<host>:loans:8090` |
| `ipAddr` | The IP, because of `preferIpAddress: true` |
| `app`, `status`, `port` | `LOANS`, `UP`, `8090` |
| `leaseInfo.renewalIntervalInSecs` | `30` |

💡 **Pro Tip:** to make instances easy to tell apart on the dashboard, add `info.app.name`, `info.app.description` and `info.app.version`, and set `management.info.env.enabled: true`. The instance link opens `/actuator/info` with these values.

---

</details>

---

8. **🔢 Why does the Eureka server depend on the Config Server, and what is the start order? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

In this repo, the Eureka server gets its port (8070) and its standalone settings from `eurekaserver.yml`, which the Config Server (8071) serves. So the start order is:

1. ⚙️ **configserver** (8071) — everyone reads config from it.
2. 🧭 **eurekaserver** (8070) — the services register with it.
3. 🚀 **accounts, loans, cards** (8080 / 8090 / 9000) — in any order.

No database containers to start: from part 05 the repo goes back to **H2** in memory, like the course, to keep RAM low (part 04 used MySQL).

Check that the Config Server serves the Eureka file:

```text
GET http://localhost:8071/eurekaserver/default
```

⚠️ **Caution — the `optional:` trap:** the local file has `spring.config.import: "optional:configserver:http://localhost:8071"`. If the Config Server is down, Eureka **still starts**, but without `server.port`. So it starts on the default port **8080**, which belongs to accounts.

📝 **Note:** there is **one** `eurekaserver.yml`, with no `-qa` or `-prod` version. Eureka behaves the same in every environment.

---

</details>

---

<a id="http-clients-self-preservation"></a>

## 4. HTTP Service Clients, LoadBalancer and Self-Preservation

1. **📞 What is an HTTP service client, and how does accounts use one to call loans? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

An **HTTP service client** is a declarative REST client from Spring itself. You write only a Java **interface**. Spring creates the implementation at runtime. In accounts, the code names no host and no port.

**Step 1 — dependencies** in `accounts/pom.xml`: `spring-boot-starter-restclient` and `spring-cloud-starter-loadbalancer` (next to the Eureka client starter).

**Step 2 — the interface**, in `com.knowprogram.accounts.service.client`:

```java
@HttpExchange("/api")
public interface LoansClient {

    @GetExchange(value = "/fetch", accept = "application/json")
    ResponseEntity<LoansDto> fetchLoanDetails(@RequestParam String mobileNumber);
}
```

**Step 3 — register it** on `AccountsApplication`. Each group gets its own base URL:

```java
@ImportHttpServices(group = "loans", types = LoansClient.class)
@ImportHttpServices(group = "cards", types = CardsClient.class)
```

**Step 4 — the base URL** in `application.yml`, under `spring:`:

```yaml
  http:
    serviceclient:
      loans:
        base-url: lb://loans
      cards:
        base-url: lb://cards
```

**Step 5 — inject and call it** like any bean:

```java
ResponseEntity<LoansDto> response = loansClient.fetchLoanDetails(mobileNumber);
```

This looks like a normal method call. In fact the client sends `GET /api/fetch?mobileNumber=...` to one loans instance.

- 🏷️ `lb://loans` uses a **logical name**. `lb://` makes Spring Cloud LoadBalancer pick an instance from the Eureka registry.
- 📄 The service name lives in YAML, not in an annotation.
- 🧠 Same idea as Spring Data JPA: you declare `findByMobileNumber(...)` and never write the query.
- 🔁 Only accounts changes. loans and cards stay the same, because only accounts calls the others.

💡 Older guides use **Spring Cloud OpenFeign** (`@FeignClient` + `@EnableFeignClients`). Same idea: an interface, a service name, LoadBalancer.

The result is `GET /api/fetchCustomerDetails?mobileNumber=...` on accounts (8080). It returns customer, account, loan and card data in one answer.

---

</details>

---

2. **🧩 What must match between an HTTP service client interface and the target controller? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The client method describes the **remote** API. Compare `LoansClient` with `LoansController` in loans:

| Item | Must match? | Note |
|---|---|---|
| Service name | ✅ Yes | `lb://loans` in YAML = loans' `spring.application.name` |
| HTTP method | ✅ Yes | `@GetExchange` on the client, `@GetMapping` on the controller |
| Path | ✅ Yes, the **full** path | `/api/fetch` (client: `@HttpExchange("/api")` + `@GetExchange("/fetch")`; controller: `@RequestMapping("/api")` + `@GetMapping("/fetch")`) |
| Parameters | ✅ Yes | `@RequestParam String mobileNumber` |
| Return type | ✅ Same JSON shape | `ResponseEntity<LoansDto>` |
| Method name | ❌️ No | Any name works |
| Validation (`@Pattern`) | ❌️ No | It stays on the controller |

⚠️ **Caution:**

- A typo such as `lb://loan` fails at **runtime**, not at startup, with a "No instances available" error.
- The class-level `@HttpExchange("/api")` and the method's `"/fetch"` join to give `/api/fetch`. Drop one, and the path is wrong.
- `accept = "application/json"` sets the `Accept` header of the request.

<details>
<summary><strong>🤔 Doubt: Why copy `LoansDto` and `CardsDto` into accounts instead of sharing a JAR?</strong></summary>

accounts cannot see the DTO classes of loans and cards, so it keeps its **own copy** in `com.knowprogram.accounts.dto`. Jackson maps JSON fields by name, so only the field names must match.

A shared DTO JAR would **couple** the services. One change in the JAR would force all services to rebuild and deploy together. That breaks the idea of independent deployment.

---

</details>
<br/>

---

</details>

---

3. **🔍 What happens inside accounts when `loansClient.fetchLoanDetails(...)` runs? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```mermaid
flowchart LR
    S["CustomerServiceImpl"] --> F["LoansClient proxy<br/>lb://loans"]
    F --> LB["Spring Cloud<br/>LoadBalancer"]
    LB --> C["Local registry copy<br/>(Eureka client)"]
    C -. "refresh every 30 s" .-> E["Eureka server<br/>8070"]
    LB --> I1["loans instance 1"]
    LB -. "next call" .-> I2["loans instance 2"]

    classDef app fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef proxy fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef lb fill:#D97706,stroke:#D97706,color:#fff
    classDef cache fill:#0891B2,stroke:#0891B2,color:#fff
    classDef eureka fill:#DC2626,stroke:#DC2626,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class S app
    class F proxy
    class LB lb
    class C cache
    class E eureka
    class I1,I2 svc
```

1️⃣ The `LoansClient` proxy has the base URL `lb://loans`. It has no fixed host or port.
2️⃣ It hands the request to **Spring Cloud LoadBalancer** with the name `loans`.
3️⃣ LoadBalancer asks the **Eureka client** for the instances of `loans`.
4️⃣ The Eureka client answers from its **local copy**. It does not call the Eureka server on every request.
5️⃣ LoadBalancer picks **one** instance, round robin by default.
6️⃣ The client sends the HTTP request (through `RestClient`) to that IP and port, and turns the JSON answer into `LoansDto`.

| You write | Spring does |
|---|---|
| `@HttpExchange` interface + `@ImportHttpServices` | Creates the implementation bean |
| `@GetExchange` + `@RequestParam` | Builds the URL and query string |
| `base-url: lb://loans` in YAML | Sends the call through LoadBalancer |
| Return type `ResponseEntity<LoansDto>` | Turns JSON into a Java object |
| Nothing | Looks up instances and picks one |

🎯 **Interview Tip:** "The `lb://` base URL gives the service name to Spring Cloud LoadBalancer. LoadBalancer reads the instance list from the Eureka client's local cache and picks one, round robin. No URL is hard-coded."

⚠️ **Caution:** right after startup, the call can fail with "No instances available for loans". accounts has not refreshed its registry copy yet. It does that every 30 seconds.

---

</details>

---

4. **🚨 What happens if loans returns 404 or is down when accounts calls it through the HTTP service client? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The service code checks only for an empty body:

```java
ResponseEntity<LoansDto> loansResponse = loansClient.fetchLoanDetails(mobileNumber);
if (loansResponse.getBody() != null) {
    customerAllDetailsDto.setLoansDto(loansResponse.getBody());
}
```

That check does **not** cover the real failure cases:

| Case | What the HTTP service client does | What the caller of accounts gets |
|---|---|---|
| 🔍 loans has no loan for this number → **404** | Throws `HttpClientErrorException.NotFound` (any 4xx gives an `HttpClientErrorException`) | **500** — the generic `Exception` handler in `GlobalExceptionHandler` catches it |
| 💥 loans is down / no instance | Throws an exception | **500** |

So one missing loan breaks the **whole** customer-details API, even though the account data is fine.

✅ **Common fixes** (standard practice; the repo does not have them yet):

- Catch `HttpClientErrorException.NotFound` and leave `loansDto` empty.
- Add a status handler on the `RestClient` (`defaultStatusHandler`) that maps remote errors to your own exceptions.
- Add a **fallback** with a circuit breaker (Resilience4j) so a down service gives a partial answer.

---

</details>

---

5. **🆚 Why use HTTP service clients (`@HttpExchange`), and how do they compare with OpenFeign? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The repo runs **Spring Boot 4.2.0** and **Spring Cloud 2026.0.0**. It uses Spring's **HTTP service clients**. Older guides use **Spring Cloud OpenFeign** for the same job. Both are interfaces that Spring turns into a client. Both use Eureka + Spring Cloud LoadBalancer in the same way.

| | HTTP service clients (this repo) | OpenFeign (older approach) |
|---|---|---|
| **Dependency** | `spring-boot-starter-restclient` + `spring-cloud-starter-loadbalancer` | `spring-cloud-starter-openfeign` |
| **Turn on** | `@ImportHttpServices(group = "loans", types = LoansClient.class)` | `@EnableFeignClients` |
| **Interface annotation** | `@HttpExchange("/api")` | `@FeignClient("loans")` |
| **Method annotation** | `@GetExchange("/fetch")` | `@GetMapping("/api/fetch")` |
| **Where the service name goes** | In YAML: `spring.http.serviceclient.loans.base-url: lb://loans` | In `@FeignClient` |
| **Needs** | `@HttpExchange` works from Spring Framework 6 (Boot 3). The automatic setup with `@ImportHttpServices` needs Spring Framework 7 / Boot 4 | Spring Boot 3.x works |
| **HTTP client underneath** | `RestClient`, `WebClient` or `RestTemplate` | Feign's own client |
| **Reactive** (`Mono`, `Flux`) | ✅ Yes, with `WebClient` | ❌️ No |
| **Status** | ✅ Recommended for new code | 📜 Feature-complete, maintenance mode |

You still see OpenFeign in many existing projects.

**Short interview answer:** "For a new Spring Boot 4 project I use HTTP service clients. They are part of Spring itself and still get new features. OpenFeign is stable but feature-complete. Moving between them changes only the client interface and its setup, not the code that calls it."

<details>
<summary><strong>🤔 Doubt: Can I use HTTP service clients on Spring Boot 3?</strong></summary>

Yes. `@HttpExchange` is in Spring Framework since 6.0. On Boot 3 you create each client by hand:

1. Make a `@LoadBalanced` `RestClient.Builder` bean, so calls go through Spring Cloud LoadBalancer.
2. Build a `RestClient` with base URL `http://loans` (the Eureka name).
3. Wrap it: `HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient)).build().createClient(LoansClient.class)`.

You need one bean per client interface. Boot 4's `@ImportHttpServices` does these steps for you.

---

</details>
<br/>

⚠️ **Caution:** with HTTP service clients, the `lb://` prefix sends the call through LoadBalancer. A plain `http://host:port` skips Eureka and LoadBalancer completely.

---

</details>

---

6. **🧘 What is Eureka self-preservation mode, and why does it exist? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Normal mode:** each instance sends a heartbeat every 30 seconds. No heartbeat for **90 seconds** → Eureka evicts the instance. This keeps the registry clean.

**The problem:** imagine a network problem between Eureka and the services for 5 minutes. The services are fine. Only the heartbeats do not arrive. Without protection, Eureka would evict **every** instance. The registry would be empty, and every client call would fail with "no instances available".

**The fix:** Eureka watches the **total** number of heartbeats:

| Heartbeats received | What Eureka thinks | What it does |
|---|---|---|
| A few missing | Those instances are probably dead | Evicts them (normal mode) |
| Many missing at once | Probably a network problem, not mass crashes | **Self-preservation:** evicts nothing |

In self-preservation mode, Eureka:

- 🛡️ **Keeps** all instances, even without heartbeats.
- 📤 Keeps serving that list. The problem may be only between Eureka and the services, so the services may still reach each other.
- 🔄 Leaves the mode by itself when heartbeats go back above the threshold.

💡 **Key Insight:** self-preservation chooses **availability over accuracy**. A list with a few dead instances is better than an empty list, because clients can retry another instance.

---

</details>

---

7. **🧮 How is the self-preservation threshold calculated, and should you turn the feature off? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

1. Eureka counts the **expected** heartbeats per minute. With a 30-second interval, each instance sends **2** per minute.
2. The **threshold** is 85% of that (`eureka.server.renewal-percent-threshold = 0.85`).
3. If the heartbeats in the last minute are **below** the threshold, Eureka enters self-preservation.
4. It recalculates the expected number every **15 minutes** (`renewal-threshold-update-interval-ms = 900000`).

🛠️ **Example — 5 loans instances:**

| | Value |
|---|---|
| Expected per minute | 5 × 2 = **10** |
| Threshold (85%) | **8.5** |
| 2 instances lose network | 3 × 2 = **6** per minute |
| 6 < 8.5 | **Self-preservation on.** Nothing is evicted |

**The dashboard warning:**

```text
EMERGENCY! EUREKA MAY BE INCORRECTLY CLAIMING INSTANCES ARE UP WHEN THEY'RE NOT.
RENEWALS ARE LESSER THAN THRESHOLD AND HENCE THE INSTANCES ARE NOT BEING EXPIRED JUST TO BE SAFE.
```

It means self-preservation is on. It is **not** a bug in your code. You often see it on a laptop: you start and stop services many times, and with few instances a small change moves the numbers a lot.

**Turning it off** (Eureka server config):

```yaml
eureka:
  server:
    enable-self-preservation: false
```

⚠️ **Caution:** do not turn it off in production. During a network glitch Eureka would evict every instance, and all service-to-service calls would fail. Some teams turn it off only in local development, so dead instances disappear faster.

---

</details>

---

<a id="eureka-docker"></a>

## 5. Eureka in Docker Compose

1. **🐳 Why does `defaultZone: http://localhost:8070/eureka/` fail inside Docker, and how do you fix it? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Inside a container, `localhost` means **the container itself**. Eureka is not there. In the Compose network, a container reaches another one by its **service name**. So the right URL is `http://eurekaserver:8070/eureka/`.

The repo does not change `application.yml`. It overrides the value with an environment variable in a shared template in `common-config.yml`:

```yaml
  microservice-eureka-config:
    extends:
      service: microservice-configserver-config
    environment:
      EUREKA_CLIENT_SERVICEURL_DEFAULTZONE: http://eurekaserver:8070/eureka/
```

- 🔤 Spring Boot's relaxed binding maps `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` to `eureka.client.serviceUrl.defaultZone`.
- 🥇 Environment variables win over `application.yml`.
- 🧩 accounts, loans and cards each `extends: microservice-eureka-config`, so the line is written once.

| Template | Extends | Adds |
|---|---|---|
| `network-deploy-service` | — | The `peoplebank` network |
| `microservice-base-config` | `network-deploy-service` | 700 MB memory limit |
| `microservice-configserver-config` | `microservice-base-config` | Profile, config server URL, DB user and password |
| `microservice-eureka-config` | `microservice-configserver-config` | The Eureka URL |

⚠️ **Caution:** `microservice-eureka-config` must extend `microservice-configserver-config`, not the base template. Otherwise the services lose the config server URL and the profile.

💡 **Pro Tip:** `docker compose config` prints the merged file. Check that every service has the Eureka variable before `up`.

---

</details>

---

2. **🔢 How does Compose start Eureka and the services in the right order? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

`depends_on` with `condition: service_healthy` makes Compose wait until a container reports **healthy**:

| Container | Waits for |
|---|---|
| `eurekaserver` | `configserver` |
| `accounts`, `loans`, `cards` | `configserver` and `eurekaserver` |

So the order is: configserver → eurekaserver → accounts, loans, cards. There are no database containers: each service runs its own H2 database in memory.

**Why Eureka must wait for the Config Server:** in Compose, `SPRING_CONFIG_IMPORT` is `configserver:http://configserver:8071/` with **no** `optional:` prefix. If the Config Server does not answer yet, Spring Boot stops and Eureka fails at startup.

**The Eureka healthcheck** calls `/actuator/health/readiness` on port **8070**. The Java 25 base image has no `curl` or `wget`, so the repo uses plain bash:

```yaml
healthcheck:
  test: ["CMD", "bash", "-c", 'exec 3<>/dev/tcp/localhost/8070 && printf "GET /actuator/health/readiness HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && grep -q UP <&3']
  interval: 10s
  timeout: 5s
  retries: 10
  start_period: 10s
```

The readiness endpoint exists because the Eureka server's `application.yml` sets `management.endpoint.health.probes.enabled: true`.

---

</details>

---

3. **🔁 How do you run two loans instances in Compose and see client-side load balancing? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Copy the `loans` block into a new service `loans1` (only for the test — it is **not** in the repo):

| Field | `loans` | `loans1` | Why |
|---|---|---|---|
| Service name | `loans` | `loans1` | Two services cannot share a name |
| `container_name` | `loans-ms` | `loans-ms1` | Two containers cannot share a name |
| Host port | `8090` | `8091` | One host port per container |
| Container port | `8090` | `8090` | **No change** — each container has its own network |
| `SPRING_APPLICATION_NAME` | `loans` | **`loans`** | Must stay the same |

⚠️ **Caution:** keep `SPRING_APPLICATION_NAME: "loans"`. Eureka groups instances by application name. With `loans1`, Eureka sees a **new** application, and the HTTP service client (which asks for `lb://loans`) never calls it.

**Check:** the dashboard now shows `LOANS` with **2** instances. Call `GET /api/fetchCustomerDetails` several times and watch `docker logs -f loans-ms` and `docker logs -f loans-ms1`. The SQL `select` lines appear in both logs, one call here and the next call there. That is **round robin** inside accounts.

Each loans instance has its **own** in-memory H2 database. A loan created on 8090 exists only in `loans-ms`:

| Call goes to | `fetchCustomerDetails` result |
|---|---|
| `loans-ms` (8090) | `200` with the loan |
| `loans-ms1` (8091) | Error — loans answers `404` ("loan not found") |

So the result switches between success and an error. That is how you **see** the load balancing.

💡 **Key Insight:** this is not the real-world case. In production, all instances of a service share one database (like MySQL in part 04), so any instance can answer any request.

---

</details>

---

4. **📏 Why doesn't `docker compose up --scale loans=2` work with this Compose file? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Problem | Why |
|---|---|
| `container_name: loans-ms` | A fixed container name can belong to one container only |
| `ports: "8090:8090"` | A fixed host port can belong to one container only. The second copy cannot bind 8090 |

To use `--scale`, remove `container_name` from `loans` and use a host port range such as `"8090-8091:8090"`. Compose then names the containers itself (for example `prod-loans-1`, `prod-loans-2`).

📝 **Note:** for a demo, a separate `loans1` service is simpler and keeps the repo's naming style.

---

</details>

---

5. **🏷️ In Compose, why do the dashboard instance links not open, and why must the image tag match? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Dashboard links:** each instance link uses the container's IP. That IP is valid only **inside** the Docker network. Your browser is outside it. Use `localhost` and the published host port instead, for example `http://localhost:8080/actuator/info`. The dashboard itself works at `http://localhost:8070` because Compose publishes port 8070.

**Image tag:** the tag lives in two places, and both must be `s8`:

| Place | Used by | Value |
|---|---|---|
| `<image>vikas9dev/${project.artifactId}:s8</image>` in each `pom.xml` | Jib, at build time | `s8` |
| `IMAGE_TAG` in `.env` / `qa.env` / `prod.env` | Compose: `vikas9dev/accounts:${IMAGE_TAG:-s8}` | `s8` |

If they differ, Compose does not find your local image. It tries to pull from Docker Hub, or it starts an **old** image without the Eureka changes.

- 🔨 `./build-scripts/build-images.sh --parallel` builds all five images: configserver, eurekaserver, accounts, loans, cards.
- ⚠️ Stop the stack with the **same** env file you started it with (`docker compose --env-file prod.env down`). Each env file sets its own `COMPOSE_PROJECT_NAME`, so a plain `down` looks in the wrong project.

---

</details>

---
