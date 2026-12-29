# Service Mesh, Istio and mTLS

> [!NOTE]
> 📖 **CONCEPT** — theory only. No code, no demo cluster.  
> ⬅️ Previous: [Kubernetes Gateway API](01_Kubernetes_Gateway_API.md)  
> ➡️ Next: [Optimizing the Development Workflow](../20_developer_tips/01_Optimizing_Development_Workflow.md)

> 💡 **This note is theory only.** The course has no code for a service mesh, and the repo adds none. There are no Istio manifests in this repo. The note explains what a mesh would take over from the code that PeopleBank already has.

## Contents

1. [Where We Are](#1--where-we-are)
2. [North-South and East-West Traffic](#2--north-south-and-east-west-traffic)
3. [What a Service Mesh Is](#3--what-a-service-mesh-is)
4. [Mesh Features vs What We Built](#4--mesh-features-vs-what-we-built)
5. [The Sidecar Proxy](#5--the-sidecar-proxy)
6. [The Sidecar Pattern and Ambient Mode](#6--the-sidecar-pattern-and-ambient-mode)
7. [Data Plane and Control Plane](#7--data-plane-and-control-plane)
8. [Istio — istiod and Envoy](#8--istio--istiod-and-envoy)
9. [Mesh Products and Who Owns Them](#9--mesh-products-and-who-owns-them)
10. [TLS Basics — Keys and Certificates](#10--tls-basics--keys-and-certificates)
11. [The TLS 1.3 Handshake](#11--the-tls-13-handshake)
12. [From TLS to mTLS](#12--from-tls-to-mtls)
13. [How mTLS Works in a Mesh](#13--how-mtls-works-in-a-mesh)
14. [Identity, Policies and Mesh Certificates](#14--identity-policies-and-mesh-certificates)
15. [Why Organizations Use mTLS](#15--why-organizations-use-mtls)
16. [Course vs Repo](#16--course-vs-repo)
17. [Key Takeaways](#17--key-takeaways)

---

## 1. 🧭 Where We Are

The previous note covered the **Gateway API**. A gateway handles traffic that **enters the cluster** from the outside world.

But what about the traffic **between** our microservices inside the cluster? Who manages that? The answer is a **service mesh**.

---

## 2. 🚦 North-South and East-West Traffic

You will hear these words all the time as a microservices developer.

| Traffic | Direction | Other name | Who handles it |
|---|---|---|---|
| **North-south** | Into or out of the cluster | **Ingress** (coming in), **egress** (going out) | The gateway (edge server) |
| **East-west** | Between services inside the cluster, like accounts calling loans or cards | **Service-to-service** traffic | A **service mesh** |

```mermaid
flowchart LR
    U["Client<br/>(outside)"] -->|"north-south"| G["Gateway<br/>(edge)"]
    G --> A["accounts"]
    A -->|"east-west"| L["loans"]
    A -->|"east-west"| C["cards"]
    classDef ext fill:#D97706,stroke:#D97706,color:#fff
    classDef edge fill:#2563EB,stroke:#2563EB,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class U ext
    class G edge
    class A,L,C svc
```

In PeopleBank today, the north-south part is Spring Cloud Gateway (`gatewayserver`). The east-west part is plain HTTP. For example, accounts calls loans and cards through HTTP service clients with the base URLs `lb://loans` and `lb://cards`.

---

## 3. 🕸️ What a Service Mesh Is

> **A service mesh is a dedicated infrastructure layer that manages all communication between your microservices, on a platform like Kubernetes (K8s).**

Think of it as a smart network under your services. It does three big jobs for east-west traffic:

| Job | How |
|---|---|
| **Secure** | Encrypts every call, and checks the identity of both sides |
| **Reliable** | Retries, timeouts and circuit breaking |
| **Observable** | Collects metrics and traces for every request |

And the best part: **it does all this without any change to your application code.**

### Why internal services need security too

In the security part of the course (part 09), only the edge server was protected with OAuth2, OpenID Connect and Spring Security. The internal services were not. Why? Because internal services get **two layers** of protection:

| Layer | What protects them |
|---|---|
| 1 | They are **never exposed** to the outside world. Only the edge server and other internal apps can reach them. It is like a building where visitors enter only through the front desk |
| 2 | The **service mesh**. It encrypts every call between services with mTLS (mutual TLS, where TLS = Transport Layer Security), and both sides check each other's identity |

Layer 2 follows the **zero trust** idea: never assume a request is safe just because it came from inside the network. Sections 10–15 explain mTLS in detail.

---

## 4. ⚖️ Mesh Features vs What We Built

The lecture lists what a service mesh can do. **We already built every one of these in this course**, in the application code:

| Mesh feature | What PeopleBank uses today | Part |
|---|---|---|
| Service discovery | Eureka (client-side), then Spring Cloud Kubernetes (server-side) | 05, 14 |
| Load balancing | Spring Cloud LoadBalancer (`lb://`), then Kubernetes Services | 05, 14 |
| Circuit breaking, fault tolerance | Resilience4j: circuit breaker, retry, rate limiter, time limiter | 07 |
| Metrics and tracing | OpenTelemetry, Grafana and its supporting tools (LGTM) | 08 |
| Security | Spring Security with OAuth2 at the edge (Keycloak) | 09 |

A service mesh gives the **same features**, but at the **infrastructure level**, not in the code.

### So why learn the code way at all?

Because **not every organization runs a service mesh**:

| Reason | Detail |
|---|---|
| Skills | Setting up a mesh and keeping it healthy needs serious platform skills |
| Cost | Every proxy uses extra CPU and memory. This adds up across hundreds of pods |
| Overkill | Some microservices are low-critical. A mesh would be too much for them |

If your organization says "our mesh handles the non-business logic, just write business logic", that is the happy case. If you join a company **without** a mesh, you must handle all of it yourself. So you should know **both** ways.

---

## 5. 🏍️ The Sidecar Proxy

### Life without a mesh

The pods run the accounts, loans and cards containers. Each container holds the business logic, **plus** a lot of supporting logic:

- OpenTelemetry dependencies for observability.
- Resilience4j annotations for circuit breaker, rate limiter, time limiter and retry.
- In some companies, security code too.

The drawbacks: every service carries extra code and configuration. A change to security, tracing or resilience may touch every project. Developers must keep all of it consistent, and that time is taken from business logic, which is our real job.

### Life with a mesh

The accounts, loans and cards containers now hold **only business logic**. Security, metrics, tracing and resilience move into a **small proxy container** that runs next to the app, **inside the same pod**.

- The mesh **injects** this proxy automatically. We do not write it or deploy it.
- Every request into or out of our container passes through the proxy.
- So the proxy can encrypt traffic, retry failed calls, apply timeouts, and record metrics and traces. The app does not know.

This helper container is called a **sidecar proxy**.

```mermaid
flowchart LR
    subgraph POD["accounts pod"]
        P["Sidecar proxy<br/>security, retries,<br/>metrics, traces"]
        A["accounts container<br/>business logic only"]
    end
    IN["Incoming request"] --> P
    P --> A
    A -->|"outgoing call"| P
    P --> OUT["loans pod"]
    classDef proxy fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef app fill:#059669,stroke:#059669,color:#fff
    classDef ext fill:#0891B2,stroke:#0891B2,color:#fff
    class P proxy
    class A app
    class IN,OUT ext
```

---

## 6. 🧩 The Sidecar Pattern and Ambient Mode

### Where the name comes from

Picture a motorcycle with a sidecar. The motorcycle has the engine and does the driving. The sidecar adds a passenger seat, but it cannot go anywhere alone.

- The motorcycle = the accounts container. Its engine is the business logic.
- The sidecar = the sidecar proxy. It adds security, metrics, tracing and resilience.

### Three key traits of the sidecar pattern

| # | Trait | Detail |
|---|---|---|
| 1 | **Attached** to the parent app | It gives supporting features: security, metrics and so on |
| 2 | **Shares the parent's lifecycle** | It starts when the main container starts. It goes away when the main container goes away. Kubernetes now has built-in support for sidecar containers to manage this lifecycle |
| 3 | **Independent of the app's language and runtime** | Our services are Java and need a JRE (Java Runtime Environment). The sidecar can be in any language. The popular **Envoy** proxy is written in C++ |

### A modern update: sidecar-less meshes

Sidecars work well, but one proxy per pod has a cost:

- Extra CPU and memory in **every** pod.
- You must **restart pods** to upgrade the proxies.

So newer meshes also offer a **sidecar-less** option. Example: **Istio ambient mode**.

| | Sidecar mode | Istio ambient mode |
|---|---|---|
| Proxy location | One proxy in every pod | A shared, lightweight proxy on **each node** |
| Encryption | In the sidecar | In the node proxy |
| Advanced features (retries, traffic splitting) | In the sidecar | Optional extra proxies |

The goal stays the same: keep non-business logic out of your code. Only the plumbing under it changes.

---

## 7. ✈️ Data Plane and Control Plane

Proxies run next to every service. But who runs them, and who tells them what to do? Almost every service mesh has **two main parts**.

| Airport | Mesh part | Job |
|---|---|---|
| Airplanes carry the passengers | **Data plane** | Does the real work: moves the requests |
| The air traffic control tower never carries a passenger. It tells every plane where to go and when to take off, and watches all of them | **Control plane** | Manages the proxies. Never carries a request |

### Data plane

Each service instance gets a lightweight proxy next to it. The proxies intercept every request and response to and from the container. When accounts calls loans, that call also goes out through the proxy. In short, **the data plane is the layer made of all these proxies. It touches every request.**

### Control plane

There may be hundreds of proxies. Someone must manage them. The control plane is the **brain of the mesh**: it configures, manages and monitors all the proxies.

| Job | What it does |
|---|---|
| **Sidecar injection** | Adds a proxy to every new pod automatically |
| **Configuration** | Pushes routing, retry and security rules to every proxy. Change a rule once, and every proxy follows it |
| **Service discovery** | Tells every proxy which services exist and where their pods run |
| **Identity and certificates** | Issues the certificates the proxies use to secure traffic between services. This is the key to mTLS (section 13) |

> ⚠️ **The control plane never handles your real requests.** Like the control tower, it only gives directions.

---

## 8. ⛵ Istio — istiod and Envoy

Here is the same picture in a real cluster with **Istio**, one of the most popular meshes.

| Mesh part | In Istio |
|---|---|
| Control plane | **istiod** |
| Sidecar proxy | **Envoy** proxy |
| Data plane | All the Envoy proxies together |

When a pod is created, istiod adds an Envoy sidecar to it. istiod then sends configuration and certificates to every Envoy, no matter how many pods there are.

```mermaid
flowchart TB
    I["istiod<br/>(control plane)"] -->|"config + certificates"| E1["Envoy<br/>accounts pod"]
    I -->|"config + certificates"| E2["Envoy<br/>loans pod"]
    I -->|"config + certificates"| E3["Envoy<br/>cards pod"]
    E1 <-->|"traffic"| E2
    E1 <-->|"traffic"| E3
    classDef cp fill:#DC2626,stroke:#DC2626,color:#fff
    classDef dp fill:#7C3AED,stroke:#7C3AED,color:#fff
    class I cp
    class E1,E2,E3 dp
```

**One request:** a request for accounts never goes straight to the container. The Envoy proxy in that pod intercepts it first. Envoy checks security, records metrics and traces, and applies timeouts or retries. Only then does it forward the request to the accounts container. The same happens in loans, cards and every other service.

---

## 9. 🏷️ Mesh Products and Who Owns Them

A service mesh is a **concept, a pattern**. To use it, you need an implementation.

| Product | Note |
|---|---|
| **Istio** | The most popular mesh |
| **Linkerd** | Also among the most widely used |
| Consul, Kong Mesh, Cilium Service Mesh | Other options |
| Cloud meshes | Cloud providers like AWS (Amazon Web Services) and Azure have offered their own meshes |

The Istio website (`istio.io`) has the official docs. They cover Envoy and the control plane from this note.

### Gateway API inside the mesh: GAMMA

The previous note covered the Gateway API at the edge. Its mesh support is called **GAMMA** (Gateway API for Mesh Management and Administration). With GAMMA, the same **HTTPRoute** resources can also describe service-to-service traffic inside the mesh. So what you learned at the edge carries over.

### Who installs the mesh?

**Not the developer.** A mesh needs real expertise. It is usually the job of the **DevOps or platform team**.

So you do not need to be a mesh expert. But you should clearly know what a mesh is and what it can do. Interviewers love to ask: *"Are you using a service mesh in production?"*

### The classic interview question

> *"You secured your edge server with OAuth2 and Spring Security. Why are you not securing the internal microservices in your Kubernetes cluster?"*

The answer is **mutual TLS (mTLS)**. The certificates that the control plane hands to every proxy make mTLS possible. To understand mTLS, first understand TLS.

---

## 10. 🔑 TLS Basics — Keys and Certificates

### SSL vs TLS

| Protocol | Status |
|---|---|
| SSL (Secure Sockets Layer) | The original protocol. No longer secure. Deprecated |
| TLS 1.0, 1.1 | Deprecated |
| TLS 1.2 | Most of the web runs on it |
| **TLS 1.3** | The modern default. The handshake below is TLS 1.3 |

When someone says "SSL" today, they almost always mean TLS.

### Why TLS

When a client (like a browser) talks to a server, the data must travel **encrypted**. If not, anyone listening on the network can read it as plain text. Without HTTPS, your credit card number would travel from the browser to the server in plain text. **HTTPS is HTTP protected by TLS.**

### Public key and private key

TLS is built on a **key pair**:

| Key | Picture | Shared? | Can do |
|---|---|---|---|
| **Public key** | An open padlock. Anyone can put a message in a box and snap the padlock shut | Yes, with anyone | Lock a message. **Check** a signature |
| **Private key** | The only key that opens that padlock | Never. It stays on the server | Unlock the message. **Create** a digital signature that proves a message came from its owner |

Two different keys, so this is **asymmetric encryption**. The signature is how a server proves its identity.

### How a website gets a certificate

Take `amazon.com`:

1. The Amazon team makes a key pair. The private key stays on their server.
2. They send a **certificate request** to a **CA (Certificate Authority)**. It has only the **public key** and the **domain name**. They do not share the private key, not even with the CA.
3. The CA asks them to **prove they own** `amazon.com`. A stranger who asks for an `amazon.com` certificate is refused.
4. The CA signs and issues the certificate. Amazon installs it on its web server, with its private key.

### What is inside a certificate

It holds the domain (like `amazon.com`), the CA that issued it, the dates it is valid for, the website's **public key**, and the CA's **digital signature** ("I verified this").

❌️ It does **not** hold the private key. A certificate is public, so the private key stays on the server.

The lecture opens `spring.io` in a browser. The server sends its certificate, and the browser checks it. A valid certificate shows no warning. Click the icon next to the address and open the certificate: you see who issued it, the domain, and the public key.

> 💡 **A valid certificate alone is not enough.** The server must also **prove it owns** it, with its private key.

---

## 11. 🤝 The TLS 1.3 Handshake

All of this happens in a fraction of a second when you open a website.

### The session key, with paint

Client and server need the **same session key**, but they **never send it** over the network. The lecture explains how with colours:

| Step | Browser | Server |
|---|---|---|
| 1. Agree on a public common colour | Yellow | Yellow |
| 2. Pick a secret colour, never shared | Orange | Blue |
| 3. Mix secret into common, send the mix across | Sends yellow + orange | Sends yellow + blue (green) |
| 4. Add own secret colour to the mix received | green + orange = **brown** | (yellow + orange) + blue = **brown** |

Both end with **the same final colour**. That final colour is the **session key**. It never crossed the network. In TLS, maths does this, not paint. It is called **key agreement**.

### The six steps

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant B as Browser (client)
    participant S as Server (amazon.com)
    rect rgba(5,150,105,0.25)
        B->>S: 1. TCP handshake (connection set up)
        B->>S: 2. Client hello + browser's key share
        S->>B: 3. Server hello + server's key share
        Note over B,S: Both compute the same session key.<br/>It is never sent.
    end
    rect rgba(217,119,6,0.25)
        S->>B: 4. Certificate + signature made with private key
        Note over B: 5. Check certificate with CA root certificates.<br/>Check signature with the public key.
    end
    rect rgba(37,99,235,0.25)
        B->>S: 6. Encrypted data, both ways, with the session key
    end
```

TCP = Transmission Control Protocol. In step 5, the CA **root certificates** live in the OS (Operating System) or in the browser. Anyone can **check** a signature with the public key. No one can **make** a new signature with it.

> 💡 **Same idea as JWT (JSON Web Token) checks in part 09.** The gateway downloads Keycloak's public key at startup. Then it checks each JWT signature itself, without calling Keycloak.

### Why steps 4 and 5 are needed

Without them, an attacker in the middle could pretend to be the server:

1. You join a fake public Wi-Fi hotspot. The attacker sits between you and Amazon.
2. Your browser sends its hello and key share. The attacker answers with **its own** key share, as if it were Amazon.
3. Browser and attacker compute one session key. The browser is happy: "everything is encrypted".
4. The attacker opens a **second** connection to the real Amazon, with a second session key.
5. The attacker decrypts each message with key 1, reads your password or card number, encrypts it again with key 2, and forwards it. Neither side notices.

Steps 4 and 5 stop this. The browser waits until the server proves it is the real `amazon.com`. Only after step 5 does it send data.

Steps 2 to 5 take just **one round trip**. That is why TLS has no real performance problem, even with billions of handshakes on the web.

### TLS uses both kinds of encryption

| Kind | Keys | Speed | Used for |
|---|---|---|---|
| **Asymmetric** | Public key + private key | Slow | Proving identity and agreeing on the session key. Only at the start |
| **Symmetric** | One shared session key | Fast | All the data after that |

Example: you send 100 requests to `amazon.com` in 10 minutes. After the first one, the other 99 use only the fast symmetric encryption. The server does not prove its identity again for each request.

### Forward secrecy

In older TLS versions, the **browser made the session key**, encrypted it with the server's public key, and sent it. **TLS 1.3 removed this.** Now both sides derive the key by key agreement, like the paint example.

This gives **forward secrecy**: if the server's private key leaks one day, an attacker who recorded old traffic still cannot decrypt it.

---

## 12. 🔁 From TLS to mTLS

Look at who proves what in normal TLS:

- The browser **always** asks the server to prove its identity.
- The server **almost never** asks the browser.

Millions of users on millions of devices cannot each get a certificate. So websites check users in other ways: username and password, passkeys, or login with OAuth2. Client certificates exist, but they are rare on the public web.

Between microservices, this is not enough. Both sides are applications that call each other through APIs. Say loans is the server. **Loans must also know who is calling.** Is it really the accounts service?

> **mTLS (mutual TLS) is TLS where the check happens in both directions.** Both apps present a certificate. Both check the other's certificate before any data is exchanged.

| | TLS | mTLS |
|---|---|---|
| Who proves identity | Only the server | **Both** sides |
| Typical use | Browser to public website. Users log in, not with certificates | Apps that must trust each other |
| Examples | Any HTTPS website | Microservices in a K8s cluster with zero trust. Also outside K8s: B2B (business-to-business) APIs, banking integrations, IoT (Internet of Things) devices |

### Zero trust

You may think: "My services run in my own cluster. Nobody reaches them except through the edge server. Internal traffic needs no security." But:

- A **third-party library** in a container may have a vulnerability that lets an attacker read plain traffic in the cluster.
- One microservice may try to call a service it was **never supposed to** call.

**Zero trust** says: even for internal traffic, do not trust any user, device or request by default. Every component must prove its identity before it talks. mTLS is how a mesh does this.

---

## 13. 🔐 How mTLS Works in a Mesh

### The certificate problem

| Public certificates (normal TLS) | Why that fails for pods |
|---|---|
| Issued by a public CA | Pods are killed and recreated all the time |
| Last at most 200 days today. The limit shrinks to 47 days by 2029 | There may be hundreds or thousands of pods |
| Tied to a public domain name that must be verified | Asking a public CA each time a pod starts does not work |
| Some CAs charge a lot of money | |

We do not need a public CA. mTLS runs **entirely inside our organization**, so the organization can be its **own CA**. In a cluster with a mesh, that CA is the **mesh control plane**, for example **istiod**.

### The problem without a mesh

Accounts calls loans in the same cluster over **plain HTTP**. Two problems:

1. A rogue service or a compromised third-party library in the cluster could **read** the traffic.
2. Accounts just **assumes** it talks to loans. Something else could pretend to be loans.

So we need two things: the traffic is **encrypted**, and accounts is **sure** it talks to loans.

### The steps

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant CP as Control plane (istiod)
    participant A as accounts container
    participant PA as accounts proxy
    participant PL as loans proxy
    participant L as loans container
    rect rgba(124,58,237,0.25)
        CP->>PA: 0. certificate + mesh root certificate
        CP->>PL: 0. certificate + mesh root certificate
    end
    rect rgba(37,99,235,0.25)
        A->>PA: 1. plain HTTP request to loans
        PA->>PL: 2. TLS handshake, both present certificates
        Note over PA,PL: 3. Each checks the other's certificate<br/>locally with the mesh root certificate
        PA->>PL: 4. original request, encrypted
        PL->>L: 5. decrypt, forward as plain HTTP
        L-->>A: response returns the same way
    end
```

- **Step 0** happens before any request, when each pod starts. The control plane also **renews** the certificates automatically.
- In step 2, **both** sidecars present certificates. In normal TLS, only the server does.
- The response from loans back to accounts goes through the same steps.

> ⚠️ **Nobody calls the control plane during a request.** The control plane only issues certificates. It does not sit in the middle of your traffic.

### Why it is "mutual"

In the **same** handshake:

- The accounts proxy asks: "Are you really loans?"
- The loans proxy asks: "Are you really accounts?"

Both questions are answered before a single byte of data is exchanged, no matter which service starts the talk.

And the best part: **accounts and loans have no idea any of this happened.** They think they talk over plain HTTP. The sidecars do all the work.

---

## 14. 🪪 Identity, Policies and Mesh Certificates

### Identity and authorization policies

mTLS gives every microservice a **verified identity**. In Kubernetes, this identity is usually tied to the microservice's **service account**.

With trusted identities, the mesh lets you write **authorization policies** on top. The lecture's example:

| Caller | Target | Result |
|---|---|---|
| accounts | loans | ✅ Allowed |
| cards | loans | ❌️ Denied, even though cards is in the same cluster |

So you control exactly which microservice can talk to which.

### Public certificate vs mesh certificate

| | Public certificate | Mesh certificate |
|---|---|---|
| Issued by | A public CA | The mesh control plane |
| Lifetime | Up to 200 days today | Very short. **Istio default: 24 hours** |
| Trusted by | Every browser | Only services inside your mesh |
| Renewal | Done by the site owner | Automatic rotation by the mesh |

A 24-hour lifetime sounds scary, but it is a **strength**:

- A stolen certificate is useless within hours.
- The mesh rotates certificates automatically. Nobody renews anything by hand.
- You can configure how long certificates live and how soon they are renewed.

As developers, we do not configure any of this. We just need the concept.

---

## 15. ✅ Why Organizations Use mTLS

| # | Reason | What it means |
|---|---|---|
| 1 | **Mutual authentication** | Client and server check each other |
| 2 | **No impersonation** | No component can pretend to be loans or any other service. It cannot produce a valid certificate |
| 3 | **Fine-grained access control** | With mesh policies, you decide exactly which services may talk |
| 4 | **Protection against credential theft** | Even if a service password or API key is stolen, mTLS is a second layer. Without a valid certificate, the connection never happens |
| 5 | **Simple certificate management at scale** | The mesh issues and rotates certificates for any number of services, at no cost |
| 6 | **Compliance** | PCI DSS (Payment Card Industry Data Security Standard), HIPAA (Health Insurance Portability and Accountability Act) and GDPR (General Data Protection Regulation) expect sensitive data to be encrypted in transit. mTLS meets this inside the cluster too |

Above all, **mTLS is how we put zero trust into practice.** No component talks to another without proving its identity, even inside our own network.

---

## 16. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Service mesh | Theory and diagrams only | No mesh. No Istio manifests. Nothing to run |
| East-west traffic | Plain HTTP between services | Plain HTTP. accounts calls `lb://loans` and `lb://cards` through HTTP service clients |
| Resilience | Resilience4j annotations in the services | Same. A mesh would move retries, timeouts and circuit breaking into the proxy |
| Observability | OpenTelemetry and Grafana in each service | Same (part 08). A mesh would add metrics and traces from the proxies |
| Edge security | OAuth2 at the edge only | Same: `gatewayserver` is an OAuth2 resource server with Keycloak (part 09). Internal calls have no mTLS |

---

## 17. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| North-south vs east-west | Into or out of the cluster (gateway) vs service to service (mesh) |
| Service mesh | An infrastructure layer for service-to-service traffic: secure, reliable, observable, with no code change |
| Mesh vs code | A mesh gives discovery, load balancing, resilience, metrics, tracing and security at the infrastructure level. Not every company has one, so know both ways |
| Sidecar proxy | A proxy container in the same pod. Injected by the mesh. Every request in and out passes through it |
| Ambient mode | Istio's sidecar-less option: a shared proxy per node, plus optional proxies for advanced features |
| Data plane | All the proxies. Touches every request |
| Control plane | The brain: sidecar injection, configuration, discovery, certificates. Never carries a request |
| Istio | istiod = control plane. Envoy = sidecar proxy |
| TLS handshake | Key agreement gives a session key that is never sent. Certificate + signature prove the server's identity. One round trip |
| Forward secrecy | TLS 1.3 key agreement. A leaked private key does not expose old traffic |
| mTLS | TLS with checks in both directions. The mesh control plane is the CA |
| Mesh certificates | Short-lived (Istio default 24 hours), rotated automatically, trusted only inside the mesh |
| Authorization policies | Built on mTLS identities (service accounts). Example: accounts may call loans, cards may not |

> 🎯 **Interview Tip:** "We protect the edge with OAuth2 and Spring Security. Internal services get two more layers. First, they are never exposed outside the cluster. Second, a service mesh like Istio encrypts east-west traffic with mutual TLS. istiod acts as the certificate authority. It gives every sidecar a short-lived certificate, 24 hours by default in Istio, and rotates it automatically. When accounts calls loans, the two Envoy sidecars do a TLS handshake where both sides show certificates and check them against the mesh root. So the traffic is encrypted, and each side knows who the other is. On top of those identities, we can write policies like 'cards may not call loans'. That is zero trust inside the cluster, with no change to our code."
