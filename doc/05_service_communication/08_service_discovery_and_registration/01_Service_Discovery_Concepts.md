# Service Discovery Concepts

> [!NOTE]
> 📖 **CONCEPT** — why services cannot find each other by fixed addresses, and how service discovery solves it.  
> ⬅️ Previous: [MySQL with Docker Compose](../../04_mysql_database/07_mysql_database/02_MySQL_with_Docker_Compose.md)  
> ➡️ Next: [Eureka Server and Clients](02_Eureka_Server_and_Clients.md)

> 📝 Revision questions for this chapter: [07_Service_Discovery_QnA.md](../../10_Q%26A/07_Service_Discovery_QnA.md)

## Contents

1. [Internal and External Traffic](#1--internal-and-external-traffic)
2. [The Problem: How Services Find Each Other](#2--the-problem-how-services-find-each-other)
3. [Why Fixed Addresses and Traditional Load Balancers Fail](#3--why-fixed-addresses-and-traditional-load-balancers-fail)
4. [Service Discovery and Registration](#4--service-discovery-and-registration)
5. [Client-Side vs Server-Side Discovery](#5--client-side-vs-server-side-discovery)
6. [How Client-Side Discovery and Load Balancing Work](#6--how-client-side-discovery-and-load-balancing-work)
7. [Spring Cloud Support](#7--spring-cloud-support)
8. [Key Takeaways](#8--key-takeaways)

---

## 1. 🚦 Internal and External Traffic

So far we have three microservices: **accounts**, **loans** and **cards**. Each one holds business logic and its own data.

In a real project, outside clients do not call each service directly. We put all services inside one **microservices network**. A firewall surrounds this network. There is only **one entry point** into it.

This single entry point is the **API gateway** (some people just say "gateway"). Every request from outside must pass through it. So the gateway is the right place for security checks, auditing and logging.

This gives us two kinds of traffic:

| Traffic | From → to | Who handles it |
|---|---|---|
| **External** | Outside client (mobile app, browser, partner) → gateway → a service | API gateway (a later chapter, port 8072) |
| **Internal** | One service → another service, inside the network | **This chapter** |

```mermaid
flowchart LR
    C1["Client C1"] --> GW["API gateway<br/>single entry point"]
    C2["Client C2"] --> GW
    GW -->|"external traffic"| A["accounts<br/>8080"]
    A -->|"internal traffic"| L["loans<br/>8090"]
    A -->|"internal traffic"| CA["cards<br/>9000"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#DC2626,stroke:#DC2626,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class C1,C2 client
    class GW gw
    class A,L,CA svc
```

**Example of internal traffic:** a client asks accounts for the full customer details. To answer, accounts must also call loans and cards. Those two calls never leave the network.

This chapter is only about **internal** traffic. The gateway and external traffic come in the next chapter.

---

## 2. ❓ The Problem: How Services Find Each Other

This is the fifth microservices challenge in the course. It has three questions.

### Question 1 — How does one service locate another?

Each service has a host and a port. So why not just write the loans address into accounts?

In a monolith, that works. In microservices, it does not. We create and delete containers all the time:

- We **scale up** when traffic is high.
- We **scale down** when traffic is low.
- We **replace** a container that stops responding.

Every new container gets a **new IP address**. No person can track these addresses by hand.

### Question 2 — How does a new instance join the network?

Say production starts with one instance each of accounts, loans and cards. Traffic grows, so we scale loans and cards to five instances each.

- Accounts still thinks there is only **one** loans instance.
- The four new instances never get a request.
- So scaling up gives us nothing.

The same thing happens when we replace an unhealthy container. The new container has a new IP. If nobody tells the other services, they never call it.

### Question 3 — How do we spread the load?

Loans now has five instances. Accounts wants to call loans.

- Which of the five should it call?
- If accounts always calls the same one, that instance is overloaded. The other four do nothing.

### The answer

Three patterns solve these three questions together:

| Pattern | Answers |
|---|---|
| **Service registration** | How a new instance tells the network "I am here" |
| **Service discovery** | How a service finds the current addresses of another service |
| **Load balancing** | Which instance gets the next request |

---

## 3. 🏚️ Why Fixed Addresses and Traditional Load Balancers Fail

First, imagine we have **no** service discovery. We use the old monolith approach for internal calls.

### Upstream and downstream

Take one accounts instance and one loans instance.

| Term (as the course uses it) | Service | Why |
|---|---|---|
| **Upstream** | accounts | It **depends on** another service |
| **Downstream** | loans | Accounts depends on it |
| **Backing service** | loans | Accounts cannot build a full response without it |

> ⚠️ Not every tool uses these words the same way. Some proxies (for example Envoy and NGINX) call the service being called the **upstream**. In an interview, say who calls whom instead of only using the word.

### Option A — hard-code the IP address

Accounts keeps the loans IP (for example `127.54.37.23`) in its code or config.

- When the loans IP changes, accounts must change too.
- With more than one loans instance, it does not work at all.

### Option B — use a DNS name

The platform team maps a name (for example `loans.peoplebank.com`) to the loans IP. Accounts uses the name.

- When the IP changes, the team updates the DNS record. Accounts does not change.
- With several instances, the team can put several IPs on one name and use **round robin**.

This works well for monoliths and SOA systems. They have few services, and their servers have **static** IPs on long-running machines.

It does not work for microservices. Containers are **ephemeral** (short-lived). They appear and disappear many times a day. Nobody can keep the DNS records correct at that speed. So DNS often points to old IPs.

### Option C — a traditional load balancer

The classic setup puts a load balancer in front of the services:

1. A client calls one DNS name, for example `services.peoplebank.com/loans`.
2. A **primary load balancer** reads the path.
3. It looks up the real IP in a **routing table** that someone filled in by hand.
4. It forwards the request to that IP.
5. A **secondary load balancer** watches the primary. If the primary goes down, the secondary takes over.

```mermaid
flowchart TB
    CL["Clients (other services)<br/>services.peoplebank.com/accounts<br/>…/loans · …/cards"] --> DNS["One DNS name for the load balancers<br/>services.peoplebank.com"]
    DNS --> PLB["Primary load balancer"]
    PLB -->|"looks up IPs"| RT[("Routing table<br/>filled in by hand")]
    SLB["Secondary load balancer"] -->|"health checks"| PLB
    PLB --> A["accounts<br/>instances"]
    PLB --> L["loans<br/>instances"]
    PLB --> C["cards<br/>instances"]

    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef dns fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef lb fill:#DC2626,stroke:#DC2626,color:#fff
    classDef table fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class CL client
    class DNS dns
    class PLB,SLB lb
    class RT table
    class A,L,C svc
```

Every internal call goes through the same central primary load balancer. That is the weak point the table below explains.

### Problems with traditional load balancers

| Problem | Why it hurts in microservices |
|---|---|
| **Limited horizontal scaling** | You must know every IP in advance and put it in the routing table. Dynamic scale up and down is not possible. |
| **Licence cost** | Cloud and hardware load balancers are not free. |
| **Single point of failure** | There is a backup, but if both primary and secondary fail, all traffic stops. They do not scale out like a cluster. Every request also passes through one central place. |
| **Manual IP updates** | Someone must edit the routing table for every new or removed container. This is not possible at container speed. |
| **Complex, not container-friendly** | Containers are created and deleted at any time. The load balancer cannot follow them. |

> 💡 The core problem in one line: someone must **manually** keep the list of IPs up to date, and in a container world that list changes all the time.

---

## 4. 📒 Service Discovery and Registration

The **service discovery pattern** fixes this. The idea: keep a live list of all running instances in a **service registry**, and let the services update it themselves.

### The parts

| Part | What it does |
|---|---|
| **Service registry** | A central server (or a group of servers). It keeps the address of every running instance. It is like the Config Server, but it stores addresses instead of properties. |
| **Registration** | When an instance starts and is ready, **it** sends its name, IP and port to the registry. |
| **Heartbeat** | After it registers, the instance sends a small "I am alive" signal at a fixed interval. |
| **Eviction** | If the registry gets no heartbeat for some time, it treats the instance as unhealthy and removes it. |
| **Deregistration** | When an instance shuts down normally, it removes itself from the registry. |
| **Discovery (lookup)** | A service asks the registry for the addresses of another service, **by name**. |

### Example

1. Five loans instances start. Each one registers under the name `loans`.
2. Accounts wants to call loans. It asks the registry: "Give me the instances of `loans`."
3. The registry returns five addresses.
4. Accounts picks one (load balancing) and calls it.
5. One loans instance crashes. Its heartbeats stop. The registry removes it.
6. The next lookup returns four addresses. Accounts never calls the dead one.

Nobody edits a routing table. Nobody updates DNS. The services keep the registry correct on their own.

> 💡 The key change: a service no longer calls an **address**. It calls a **logical name** such as `loans`. The registry turns that name into real addresses at runtime.

### Why it matters

| Benefit | What it means |
|---|---|
| **No hard-coded IPs** | Services find each other by name. |
| **Supports auto-scaling** | New instances register by themselves and get traffic at once. |
| **Better reliability** | Dead instances are removed by the heartbeat check. |
| **Load balancing** | The caller spreads requests across all healthy instances. |

---

## 5. ⚖️ Client-Side vs Server-Side Discovery

The lookup and the load balancing can happen in two places.

| | Client-side discovery | Server-side discovery |
|---|---|---|
| Who asks the registry | The **calling service** (accounts) | A **router or load balancer** between the services |
| Who picks the instance | The calling service | The router or platform |
| Code in each service | Yes — a discovery client and a load balancer library | Almost none — the service calls one stable name |
| Separate registry server | You run it yourself (for example Eureka) | The platform provides it |
| Typical example | Eureka + Spring Cloud LoadBalancer | Kubernetes Service |
| Load balancing choice | Flexible — you choose or write the strategy | Fixed by the platform |
| Cost | Cheap. One small extra server | Needs a Kubernetes cluster and people who can run it |

### Advantages of client-side discovery

You choose the load balancing strategy:

| Strategy | How it picks an instance |
|---|---|
| **Round robin** | Each instance in turn |
| **Weighted round robin** | In turn, but stronger instances get more requests |
| **Least connections** | The instance with the fewest open connections |
| **Custom** | Your own algorithm |

### Drawbacks of client-side discovery

- **More work for developers.** Every service needs code and config to register, look up and balance.
- **One more server to run.** You must deploy and keep the registry server alive.

### Which one to choose

- A project that can pay for a Kubernetes cluster, and has a platform team to run it, can use **server-side** discovery.
- A project without that budget can use **client-side** discovery with its own registry server.

> 💡 This chapter builds **client-side** discovery with Eureka. There is no server-side discovery in this part. The course shows server-side discovery later, when it deploys the services to Kubernetes.

> 🎯 **Interview Tip:** "In client-side discovery, the caller asks the registry and picks the instance itself. In server-side discovery, the caller sends the request to one stable name, and the platform picks the instance. Eureka is client-side. A Kubernetes Service is server-side."

---

## 6. 🔄 How Client-Side Discovery and Load Balancing Work

### The flow

```mermaid
flowchart LR
    L1["loans instance 1"] -->|"1. register +<br/>heartbeats"| REG["Service registry<br/>(Eureka, 8070)"]
    L2["loans instance 2"] -->|"1. register +<br/>heartbeats"| REG
    A["accounts"] -->|"2. where is loans?"| REG
    REG -->|"3. list of IPs"| A
    A -->|"4. load balance +<br/>call one"| L2

    classDef reg fill:#DC2626,stroke:#DC2626,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef caller fill:#059669,stroke:#059669,color:#fff
    class REG reg
    class L1,L2 svc
    class A caller
```

| Step | What happens |
|---|---|
| 0 | The **registry starts first**. It is a separate server inside the network. |
| 1 | Each loans instance starts and registers its name, host, IP and port. Then it sends heartbeats. |
| 2 | Accounts needs loans. It does not know how many loans instances exist, or where. It asks the registry for `loans`. |
| 3 | The registry returns the list of loans addresses. In production this can be ten or more. |
| 4 | Accounts applies a load balancing strategy, picks one address, and sends the request. |

Steps 2 and 3 are the **discovery**. Step 4 is the **load balancing**. Both run inside accounts, the client. That is why the pattern is called **client-side service discovery and load balancing**.

### A discovery layer, not a single server

The registry does not have to be one server. You can run several registry nodes. Together they form the **service discovery layer**.

- An instance registers with **one** node.
- That node copies the registration to the other nodes (the course calls this the gossip protocol; Eureka does it with peer-to-peer replication).
- Soon every node has the same, up-to-date list.
- So losing one registry node does not stop discovery.

> 💡 In this repo, `eurekaserver` runs as **one** node (standalone mode, set in `eurekaserver.yml` in the [peoplebank-config](https://github.com/vikas9dev/peoplebank-config) repo). That is enough for local learning. Production would run several nodes.

### Client-side caching

If 100 services asked the registry before **every** call, the registry would be overloaded. So the client keeps a **local cache**:

1. Before a call, accounts checks its cache for `loans` addresses.
2. Cache empty → it asks the registry and stores the list in memory.
3. Later calls use the cached list. No trip to the registry.
4. The cache refreshes in the background every few seconds.
5. If a call to a cached address fails, the client drops the cached entry and gets a fresh list.

You do not write this code. The Spring Cloud libraries do it for you.

### Eureka defaults worth knowing

| Setting | Default | Meaning |
|---|---|---|
| `eureka.instance.lease-renewal-interval-in-seconds` | 30 | How often an instance sends a heartbeat |
| `eureka.instance.lease-expiration-duration-in-seconds` | 90 | No heartbeat for this long → the server may remove the instance |
| `eureka.client.registry-fetch-interval-seconds` | 30 | How often a client refreshes its local copy of the registry |

> ⚠️ Because of these intervals, a new or dead instance is not seen at once. It can take some seconds before every client has the new list. The heartbeat and self-preservation demos come in later notes of this chapter.

### What a service sends when it registers

In this repo, accounts, loans and cards each have this block in `application.yml`:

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

| Key | What it does |
|---|---|
| `preferIpAddress: true` | Register the **IP address**, not the host name. Container host names are often not resolvable by other services. |
| `registerWithEureka: true` | This service adds itself to the registry. |
| `fetchRegistry: true` | This service downloads the registry so it can find others. |
| `defaultZone` | Where the Eureka server lives. Port **8070** in this repo. |

The name it registers under is `spring.application.name` (`accounts`, `loans`, `cards`). In Docker Compose, the `microservice-eureka-config` template overrides the URL with `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE: http://eurekaserver:8070/eureka/`. The [next note](02_Eureka_Server_and_Clients.md) sets all of this up step by step.

---

## 7. 🍃 Spring Cloud Support

Building a registry and a load balancer yourself sounds hard. Spring Cloud gives you ready-made parts.

| Job | Spring Cloud part | Role |
|---|---|---|
| **Service registry** | **Spring Cloud Netflix Eureka** — the Eureka **server** | The central server for registration and discovery (the "service discovery agent") |
| **Registration + lookup in each service** | Eureka **client** (`spring-cloud-starter-netflix-eureka-client`) | Registers the service, sends heartbeats, fetches and caches the registry |
| **Client-side load balancing** | **Spring Cloud LoadBalancer** | Picks one instance from the list. The default strategy is round robin. |
| **Making the REST call** | **Spring Cloud OpenFeign** (this repo) | You write a Java interface. Spring creates the HTTP client. The call uses a logical name, so it is load balanced. |

How the three parts work together when accounts calls loans:

```mermaid
flowchart LR
    subgraph ACC["accounts"]
        F["OpenFeign client<br/>@FeignClient(&quot;loans&quot;)"] --> LB["Spring Cloud<br/>LoadBalancer"]
        LB --> EC["Eureka client<br/>cached registry"]
    end
    EC <-->|"fetch registry"| ES["Eureka server<br/>8070"]
    LB -->|"HTTP call to the<br/>chosen instance"| L1["loans<br/>instance 1"]
    LB -.-> L2["loans<br/>instance 2"]

    classDef feign fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef lb fill:#D97706,stroke:#D97706,color:#fff
    classDef eureka fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class F feign
    class LB lb
    class EC,ES eureka
    class L1,L2 svc
```

1. accounts calls a method on the Feign interface. It only knows the name `loans`.
2. LoadBalancer asks the Eureka client for the `loans` instances.
3. The Eureka client answers from its **cached** copy of the registry. It refreshes the copy from the Eureka server in the background.
4. LoadBalancer picks one instance, and the HTTP call goes straight to it.

### The REST client: OpenFeign in this repo

This repo uses **OpenFeign**. Accounts has `spring-cloud-starter-openfeign` in its `pom.xml` and `@EnableFeignClients` on `AccountsApplication`. Here is the loans client from `accounts/src/main/java/com/knowprogram/accounts/client/LoansFeignClient.java`:

```java
@FeignClient("loans") // microservice name
public interface LoansFeignClient {
    @GetMapping(value = "/api/fetch", consumes = "application/json")
    public ResponseEntity<LoansDto> fetchLoanDetails(@RequestParam String mobileNumber);
}
```

- `"loans"` is the **logical name**, not a URL. There is no IP and no port.
- At call time, the Eureka client gives the list of loans instances. Spring Cloud LoadBalancer picks one.

### OpenFeign vs Spring HTTP service clients

The latest course video does **not** use OpenFeign. It uses Spring's **HTTP service clients** (also called HTTP interfaces). The reason: Spring Cloud OpenFeign is now **feature-complete**. It is in maintenance mode, so it gets bug fixes but no new features. Spring recommends HTTP service clients for new code.

Both work the same way from the outside: you write an **interface**, and Spring creates the client at runtime. Both work with Eureka + Spring Cloud LoadBalancer.

| | Spring Cloud OpenFeign | Spring HTTP service clients |
|---|---|---|
| **Comes from** | Spring Cloud (built on the OpenFeign library) | Spring Framework itself (`spring-web`) |
| **Status** | Feature-complete, maintenance mode | Active, recommended for new code |
| **Interface annotation** | `@FeignClient("loans")` | `@HttpExchange("/api")` |
| **Method annotations** | Spring MVC ones: `@GetMapping`, `@PostMapping` | `@GetExchange`, `@PostExchange` |
| **HTTP client underneath** | Feign's own client | `RestClient`, `WebClient` or `RestTemplate` — you choose |
| **Reactive return types** (`Mono`, `Flux`) | ❌️ No | ✅ Yes, with `WebClient` |
| **Load-balanced call** | Automatic: the name in `@FeignClient` is the Eureka name | `lb://loans` base URL (Boot 4), or a `@LoadBalanced` `RestClient.Builder` (Boot 3) |
| **Setup in Spring Boot 4** | `@EnableFeignClients` | `@ImportHttpServices` + `spring.http.serviceclient.<group>.base-url` in YAML — no Java config |
| **Setup in Spring Boot 3** | `@EnableFeignClients` | Works, but you create each client by hand with `HttpServiceProxyFactory` |
| **Error handling** | `ErrorDecoder` | `RestClient` status handlers |

**Which one does this repo use?** OpenFeign. The repo runs Spring Boot **3.5.16**. `@ImportHttpServices` is only in Spring Framework 7 / Spring Boot 4. On Boot 3, HTTP service clients need more manual code, so the repo keeps OpenFeign for now.

**What to say in an interview:**

- For a **new** project on Spring Boot 4, choose HTTP service clients. They are part of Spring itself and are still being developed.
- For an **existing** project, OpenFeign is fine. Many companies still use it, and it is stable.
- Moving from one to the other is easy. You change the annotations on the interface. The code that **calls** the interface does not change.

> 💡 The code for both styles is side by side in [Feign Client and Self-Preservation](03_Feign_Client_and_Self_Preservation.md#2--two-ways-to-write-the-client).

### Older Netflix parts you may meet

| Old part | Job | Status | Use instead |
|---|---|---|---|
| **Netflix Ribbon** | Client-side load balancing | Maintenance mode, removed from Spring Cloud | Spring Cloud LoadBalancer |
| **Netflix Zuul** | API gateway | Removed from Spring Cloud | Spring Cloud Gateway (next chapter) |
| **Netflix Hystrix** | Circuit breaker | Removed from Spring Cloud | Resilience4j |

> ⚠️ If an old project or blog uses Ribbon or Zuul, it targets an old Spring Boot version. Do not add them to a new project. Eureka is the one Netflix part that is still active in Spring Cloud Netflix.

Netflix itself now builds on Spring Boot and Spring Cloud. Their story: [Netflix OSS and Spring Boot — Coming Full Circle](https://netflixtechblog.com/netflix-oss-and-spring-boot-coming-full-circle-4855947713a0).

### Other registries

Eureka is not the only choice:

| Registry | Note |
|---|---|
| **Eureka** | Spring Cloud Netflix. Used in this course |
| **Consul** | HashiCorp. Spring Cloud Consul supports it |
| **Apache ZooKeeper** | Spring Cloud Zookeeper supports it |
| **etcd** | Key-value store, used inside Kubernetes |

Since our services are Spring Boot apps, staying in the Spring Cloud family keeps the setup simple.

### Benefits of this setup

| Benefit | What it means |
|---|---|
| **No limit on availability** | You can run several discovery nodes. If one node goes down, the others still answer. |
| **Peer-to-peer between discovery nodes** | The nodes copy registrations to each other. No single node holds the only copy. |
| **Dynamic IPs, config and load balancing** | IPs and instance counts change at runtime. Nobody edits a routing table. The services keep talking. |
| **Fault-tolerant and resilient** | Dead instances drop out of the list. Later chapters add retries and circuit breakers on top. |

### What changes in this repo for this part

| Item | Value |
|---|---|
| New service | `eurekaserver`, port **8070**, package `com.knowprogram.eurekaserver` |
| Its config | `eurekaserver.yml` in `peoplebank-config`, served by the Config Server on 8071 |
| Image tag | `s8` (`IMAGE_TAG=s8` in `.env`, `qa.env`, `prod.env`) |
| Build | `build-scripts/build-images.sh` builds configserver, eurekaserver, accounts, loans and cards with Jib |
| Databases | Back to **H2** in memory (`jdbc:h2:mem:testdb`), like the course. Part 04 used MySQL ([MySQL notes](../../04_mysql_database/07_mysql_database/01_MySQL_Containers_and_Code_Changes.md)). From part 05 the repo goes back to H2 to keep RAM low, because more containers are added. |

---

## 8. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Two kinds of traffic | External: client → gateway → service. Internal: service → service, inside the network |
| The problem | Containers come and go, so IPs change. Callers cannot know where instances are or how many exist |
| Hard-coded IP | Breaks when the IP changes, and cannot handle more than one instance |
| DNS | Fine for static monolith servers. Too slow and manual for short-lived containers |
| Traditional load balancer | Manual routing tables, licence cost, single point of failure, not container-friendly |
| Service registry | Central server with a live list of all instances. Like the Config Server, but for addresses |
| Registration | The instance registers itself at startup and deregisters at shutdown |
| Heartbeats | Regular "I am alive" signals. No heartbeat for long enough → the instance is removed |
| Discovery | The caller asks for a **logical name** (`loans`), not an address |
| Client-side vs server-side | Client-side: the caller looks up and picks. Server-side: the platform (Kubernetes) does it |
| Client cache | The caller caches the list, refreshes it every few seconds, and refetches after a failure |
| Spring Cloud parts | Eureka server + Eureka client + Spring Cloud LoadBalancer + OpenFeign (this repo) |
| Retired parts | Ribbon → Spring Cloud LoadBalancer. Zuul → Spring Cloud Gateway. OpenFeign is feature-complete |
| This repo | `eurekaserver` on 8070, images tagged `s8`, back to H2 (no MySQL containers) |

> 🎯 **Interview Tip:** "In microservices, IPs change all the time, so we cannot hard-code them or keep DNS and load balancer tables up to date by hand. With service discovery, each instance registers itself in a registry like Eureka and sends heartbeats. The caller asks the registry by name, caches the list, and picks an instance with a client-side load balancer."
