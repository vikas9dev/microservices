# Kubernetes Gateway API

> [!NOTE]
> 📖 **CONCEPT** — theory only. No demo, no code in the repo.  
> ⬅️ Previous: [Deploying to Google Kubernetes Engine](../../15_deploying_to_cloud_kubernetes/18_cloud_kubernetes_deployment/01_Deploying_to_Google_Kubernetes_Engine.md)  
> ➡️ Next: [Service Mesh, Istio and mTLS](02_Service_Mesh_Istio_and_mTLS.md)

> 💡 **This part is theory.** The course has no code for the Gateway API, and the repo adds none. Every YAML block in this note is marked **example, not in the repo**. Read it to understand the idea. You do not need to memorize it.

## Contents

1. [Where We Are](#1--where-we-are)
2. [The Problem — One Load Balancer per Service](#2--the-problem--one-load-balancer-per-service)
3. [Ingress and Why It Was Replaced](#3--ingress-and-why-it-was-replaced)
4. [What the Gateway API Is — Four Ideas](#4--what-the-gateway-api-is--four-ideas)
5. [Three Resources, Three Roles](#5--three-resources-three-roles)
6. [Example — A Gateway and an HTTPRoute](#6--example--a-gateway-and-an-httproute)
7. [Gateway Controllers](#7--gateway-controllers)
8. [How a Request Flows](#8--how-a-request-flows)
9. [Benefit — TLS Termination at the Edge](#9--benefit--tls-termination-at-the-edge)
10. [Benefit — Path and Host Routing](#10--benefit--path-and-host-routing)
11. [Benefit — Load Balancing and Traffic Control](#11--benefit--load-balancing-and-traffic-control)
12. [Gateway API vs LoadBalancer Service vs Spring Cloud Gateway](#12--gateway-api-vs-loadbalancer-service-vs-spring-cloud-gateway)
13. [Traffic Directions — North-South and East-West](#13--traffic-directions--north-south-and-east-west)
14. [Course vs Repo](#14--course-vs-repo)
15. [Key Takeaways](#15--key-takeaways)

---

## 1. 🧭 Where We Are

Part 15 deployed PeopleBank to a real cloud cluster on GKE (Google Kubernetes Engine). This part is different. It covers a few **advanced DevOps ideas** that many companies use in production.

As a developer, you do not need to learn them in depth. A high-level picture is enough. It helps in two places:

| Where | How it helps |
|---|---|
| Interviews | You answer from the developer side, then add what usually happens in production. This shows depth |
| Daily work | You understand what the platform team talks about |

This note answers one question: **how does outside traffic enter a Kubernetes cluster, the modern Kubernetes way?** The answer is the **Gateway API**.

> **"Gateway again?"** The course already built a gateway with Spring Cloud Gateway (`gatewayserver`). The names are similar, but they are two different things. Section 12 compares them.

---

## 2. 🚪 The Problem — One Load Balancer per Service

A Kubernetes Service of type `LoadBalancer` exposes one microservice or component to the outside world. The cloud provider creates one load balancer for it.

Now do that for five services:

| Count | What you get |
|---|---|
| 5 Services of type `LoadBalancer` | 5 cloud load balancers |
| 5 load balancers | 5 public IP addresses |
| 5 public IPs | Higher cost, harder to manage, and clients must remember 5 addresses |

The repo has this problem today. Four Helm values files set `type: LoadBalancer`:

| Component | Values file | Port |
|---|---|---|
| `gatewayserver` | `helm/peoplebank-services/gatewayserver/values.yaml` | 8072 |
| `configserver` | `helm/peoplebank-services/configserver/values.yaml` | 8071 |
| Keycloak | `helm/peoplebank-platform/values.yaml` (`keycloak.service.type`) | — |
| Grafana LGTM | `helm/peoplebank-platform/values.yaml` (`grafanaLgtm.service.type`) | 3000 (UI) |

On a cloud cluster, that means four load balancers and four public IPs.

**What we really want:** one entry point into the cluster. One door takes every outside request and sends it to the right component inside.

### Two ways to build that door

| Approach | Who builds it | How |
|---|---|---|
| **Developer approach** | Java developers | A Spring Boot app with Spring Cloud Gateway. Routes and cross-cutting concerns are written by hand. This is our `gatewayserver` |
| **Kubernetes-native approach** | Platform / DevOps team | Kubernetes handles the entry point itself. No edge server app at all |

Some companies prefer the second one. That is the topic of this note.

---

## 3. 🏚️ Ingress and Why It Was Replaced

For many years, the Kubernetes answer was a resource called **Ingress**. You will still find thousands of tutorials on it online.

The important update:

| Fact | Detail |
|---|---|
| Successor | The Kubernetes community declared the **Gateway API** the successor to Ingress |
| Ingress status | It still works and is not being removed. But it is **feature-frozen**: no new features |
| New work | All new Kubernetes networking features go into the Gateway API |
| ingress-nginx | The most popular community Ingress controller has been **retired** |

So for anything new today, use the Gateway API.

### Ingress had two big limits

**1. One resource for everyone.** A single Ingress object mixed two kinds of detail:

- Infrastructure details: TLS (Transport Layer Security) certificates, ports.
- Application details: which path goes to which service.

So platform engineers and app developers often edited the **same file**. That works until two people change it at the same time.

**2. Too basic.** Ingress understood host names and paths, and not much more. Take a **canary release**: send 10% of traffic to a new version. Ingress has no standard way to say that.

So every Ingress controller added its own **annotations** for such needs. The result:

```mermaid
flowchart LR
    N["Need not in<br/>the standard"] --> A["Each controller adds<br/>its own annotations"]
    A --> T["Config tied to<br/>one controller"]
    T --> L["Vendor lock-in:<br/>switch = rewrite all"]
    classDef need fill:#D97706,stroke:#D97706,color:#fff
    classDef step fill:#2563EB,stroke:#2563EB,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class N need
    class A,T step
    class L bad
```

> **Concept vs implementation.** Ingress is a concept. ingress-nginx is one controller that implements it. In the same way, the Gateway API is a concept with many implementations (section 7).

---

## 4. 🧱 What the Gateway API Is — Four Ideas

> **The Gateway API is a family of Kubernetes resources.** They expose your services to the outside world, with richer traffic routing built in. You install it in the cluster as an add-on, in the form of CRDs (Custom Resource Definitions).

It is built on four ideas:

| Idea | Meaning |
|---|---|
| **Role-oriented** | Different teams own different pieces. This is the heart of the design (section 5) |
| **Portable** | The same config works across many Gateway API implementations |
| **Expressive** | Header matching, traffic splitting and similar features are part of the standard. No annotations needed |
| **Extensible** | Vendors can add extra features at fixed places, without breaking the standard |

---

## 5. 🏬 Three Resources, Three Roles

The lecture explains the role idea with a **shopping mall**:

| In the mall | Their job |
|---|---|
| The company that builds and runs the building | Decides what kind of building it is and who maintains it |
| The mall management team | Decides where the entrances are, which doors are open, which shops are allowed |
| Each shop owner | Cares about one thing: how customers reach **my** shop. Puts up their own sign boards |

Nobody gets in anybody's way. Each role owns its own piece.

The Gateway API works the same way, with three main resources:

| Resource | Mall analogy | What it does | Usually owned by |
|---|---|---|---|
| **GatewayClass** | Type of building | Says **which controller** implements our gateways. Created once, reused by everyone | Infrastructure provider / cluster admin |
| **Gateway** | Mall entrance | The real traffic-handling infrastructure: a cloud load balancer or a proxy in the cluster. Defines **listeners**: port, protocol, host name | Cluster operator / DevOps team |
| **HTTPRoute** | Sign boards | "A request with this host name and this path goes to this backend Service" | **Application developers — you** |

There is also a **GRPCRoute** for gRPC traffic. It works on the same idea. For our microservices, HTTPRoute is the one that matters.

```mermaid
flowchart TB
    IP["Infrastructure provider"] --> GC["GatewayClass<br/>which controller"]
    OP["Cluster operator"] --> GW["Gateway<br/>listeners: port, host"]
    DEV["App developer"] --> HR["HTTPRoute<br/>path → Service"]
    GC --> GW
    HR -->|"attaches to"| GW
    classDef role fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef infra fill:#0891B2,stroke:#0891B2,color:#fff
    classDef app fill:#059669,stroke:#059669,color:#fff
    class IP,OP,DEV role
    class GC,GW infra
    class HR app
```

Three people can work on their own piece **independently**. With Ingress this was not possible: everyone worked on one object.

---

## 6. 📝 Example — A Gateway and an HTTPRoute

The lecture shows a sample config for the bank. Here it is with the PeopleBank names.

### The Gateway (owned by DevOps)

```yaml
# Example, not in the repo.
apiVersion: gateway.networking.k8s.io/v1
kind: Gateway
metadata:
  name: peoplebank-gateway
spec:
  gatewayClassName: <gateway-class>   # links to the GatewayClass = which controller manages it
  listeners:
    - name: http
      protocol: HTTP
      port: 80
      hostname: peoplebank.com
```

| Part | Meaning |
|---|---|
| `gatewayClassName` | Links this Gateway to its GatewayClass, so to its controller |
| `listeners` | "Listen for HTTP traffic on port 80 for the host name `peoplebank.com`" — the front door |
| Routing rules | **None.** The Gateway has no routing logic at all |

### The HTTPRoute (owned by the accounts team)

```yaml
# Example, not in the repo.
apiVersion: gateway.networking.k8s.io/v1
kind: HTTPRoute
metadata:
  name: accounts-route
spec:
  parentRefs:
    - name: peoplebank-gateway     # must match the Gateway's name
  rules:
    - matches:
        - path:
            type: PathPrefix
            value: /accounts
      backendRefs:
        - name: accounts
          port: 8080
```

| Part | Meaning |
|---|---|
| `parentRefs` | The Gateway this route attaches to. The name must be the same as in the Gateway |
| `rules` | "If the path starts with `/accounts`, send the request to the `accounts` Service on port 8080" |

The loans and cards teams create **their own** HTTPRoutes. No team touches the Gateway or another team's route.

### Namespace safety

By default, a Gateway accepts routes **only from its own namespace**. If routes in other namespaces must attach, the Gateway owner has to allow it explicitly. So the Gateway owner stays in control of who plugs into the front door. You get this security feature for free.

> **The one idea to remember:** the Gateway is the door. Routes are the directions.

---

## 7. ⚙️ Gateway Controllers

Gateway API resources do **nothing on their own**. They only describe what we want. This is the same as Ingress, which needs an Ingress controller.

The worker is a **Gateway API implementation**, also called a **Gateway controller**:

1. It watches for Gateway and route resources.
2. It configures the real proxy or load balancer to match them.

Examples from the lecture: **Envoy Gateway, Istio, Cilium, Traefik, kgateway**. The full list is on the official Gateway API website.

**This is where portability pays off.** All of them follow the same standard. So your HTTPRoutes work the same way on each one. Switching the implementation does not mean rewriting all your routing rules, as it did with Ingress.

Choosing and installing the implementation is usually the platform or DevOps team's job. A developer does not need to study each one.

---

## 8. 🔄 How a Request Flows

The setup in the lecture:

- Pods for accounts, loans, cards, and other components like Keycloak and Grafana run in the cluster.
- **None of them** is exposed with a `LoadBalancer` Service.
- Each one sits behind a `ClusterIP` Service. Only components inside the cluster can reach them.

A client calls `peoplebank.com/accounts`:

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant C as Client
    participant D as DNS
    participant G as Gateway (load balancer)
    participant S as accounts Service (ClusterIP)
    participant P as accounts Pod
    rect rgba(8,145,178,0.25)
        C->>D: Resolve peoplebank.com
        D-->>C: IP of the Gateway
    end
    rect rgba(37,99,235,0.25)
        C->>G: GET /accounts
        Note over G: Match host + path to an HTTPRoute<br/>Apply extra rules (add/remove headers)
        G->>S: Forward request
        S->>P: Send to one Pod
        P-->>C: Response (back through the Gateway)
    end
```

- DNS gives the Gateway's IP. Usually this is a load balancer created automatically with the Gateway.
- Extra route rules, like adding or removing a header, run at the Gateway.

The same story works for loans, cards, Grafana, Keycloak and every other component. **One public entry point, many internal destinations.**

---

## 9. 🔐 Benefit — TLS Termination at the Edge

The lecture lists six benefits of the Gateway API:

| # | Benefit | Where in this note |
|---|---|---|
| 1 | Single entry point | Sections 2 and 8 |
| 2 | TLS termination | This section |
| 3 | Path-based and host-based routing | Section 10 |
| 4 | Load balancing across Pods | Section 11 |
| 5 | Advanced traffic control without vendor annotations | Section 11 |
| 6 | Clear ownership by role | Section 5 |

### Why TLS at all

With plain HTTP, anyone on the network path can read or change the request: password, account number, card details. With HTTPS, the data travels encrypted. Only the server holds the private key that decrypts it.

That is why browsers show HTTPS for every serious website.

### Why terminate at the edge

Encryption and decryption cost extra work. If every microservice handled TLS itself:

- Every team would manage its own certificates.
- Every service would spend effort on encryption.

So many companies **terminate TLS at the edge**:

```mermaid
flowchart LR
    C["Client"] -->|"HTTPS"| G["Gateway<br/>decrypts here"]
    G -->|"plain HTTP"| A["accounts"]
    G -->|"plain HTTP"| L["loans"]
    G -->|"plain HTTP"| K["cards"]
    classDef client fill:#2563EB,stroke:#2563EB,color:#fff
    classDef gw fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class C client
    class G gw
    class A,L,K svc
```

Certificates live in one place. The services stay simple.

### The honest trade-off

Traffic **inside** the cluster is now unencrypted. Many companies accept that, because the cluster network is private. If the security team wants encryption all the way, there are two standard answers:

| Option | What it does |
|---|---|
| **BackendTLSPolicy** | A Gateway API resource. It re-encrypts traffic from the Gateway to your Service |
| **Service mesh** | Encrypts service-to-service traffic with mTLS (mutual TLS). See the [next note](02_Service_Mesh_Istio_and_mTLS.md) |

### The config

```yaml
# Example, not in the repo. A listener added to the Gateway.
listeners:
  - name: https
    protocol: HTTPS
    port: 443
    hostname: peoplebank.com
    tls:
      mode: Terminate              # the Gateway decrypts traffic here
      certificateRefs:
        - name: peoplebank-tls     # a Kubernetes Secret with the certificate and private key
```

That is all. No annotations, no vendor-specific settings.

---

## 10. 🧭 Benefit — Path and Host Routing

The Gateway API supports two routing styles. You can also combine them.

| Style | Looks at | Example |
|---|---|---|
| **Path-based** | The URL path | `peoplebank.com/accounts` → accounts, `peoplebank.com/loans` → loans |
| **Host-based** | The host name (sub-domain) | `accounts.peoplebank.com` → accounts, `loans.peoplebank.com` → loans |

Path-based routing is the example in section 6. Here is host-based routing:

```yaml
# Example, not in the repo.
apiVersion: gateway.networking.k8s.io/v1
kind: HTTPRoute
metadata:
  name: accounts-host-route
spec:
  parentRefs:
    - name: peoplebank-gateway
  hostnames:
    - accounts.peoplebank.com
  rules:
    - backendRefs:
        - name: accounts
          port: 8080
```

All traffic for `accounts.peoplebank.com` goes to the `accounts` Service on port 8080.

> ⚠️ **The Gateway listener must also accept that host name.** A listener with `hostname: "*.peoplebank.com"` covers all the sub-domains.

### Compare with our gatewayserver

The repo's Spring Cloud Gateway uses **path-based** routing with a prefix. `/peoplebank/accounts/**` goes to `http://accounts:8080`, and a `rewritePath` filter removes the `/peoplebank/accounts` prefix first (`GatewayserverApplication.java`). An HTTPRoute can do the same kind of path match and URL rewrite in YAML.

---

## 11. ⚖️ Benefit — Load Balancing and Traffic Control

### Load balancing across Pods

Say the accounts microservice runs as three Pods. The Gateway spreads incoming requests across all three, so no single Pod gets overloaded.

Behind the scenes, many implementations look up the Pods behind the Service and send traffic **directly** to them. This skips an extra hop. Either way, you get load balancing without writing any code.

### Advanced traffic control — in the standard

This is where the Gateway API is much better than Ingress.

With Ingress, extras like URL rewrites, custom headers or authentication need **controller-specific annotations**. With the Gateway API, most of them are **part of the standard**:

| You can… | In the Gateway API standard? |
|---|---|
| Match requests on headers, query parameters or HTTP method | Yes |
| Split traffic by weight (canary releases) | Yes |
| Add, change or remove headers | Yes |
| Rewrite URLs and redirect requests | Yes |
| Watch the traffic that goes to a test version | Yes |
| Authentication | **Still evolving.** Today it usually comes from the implementation's own policy resources |

### The lecture's favourite example — a canary release

We built version 2 of the accounts microservice. We want to test it safely with real users.

```yaml
# Example, not in the repo.
apiVersion: gateway.networking.k8s.io/v1
kind: HTTPRoute
metadata:
  name: accounts-canary
spec:
  parentRefs:
    - name: peoplebank-gateway
  rules:
    - matches:
        - path:
            type: PathPrefix
            value: /accounts
      backendRefs:
        - name: accounts-v1
          port: 8080
          weight: 90     # 90% of requests stay on the old version
        - name: accounts-v2
          port: 8080
          weight: 10     # 10% try the new version
```

If everything looks good, you slowly raise the weight of `accounts-v2`. With Ingress this needed vendor annotations. Here you change two numbers.

---

## 12. 🆚 Gateway API vs LoadBalancer Service vs Spring Cloud Gateway

### Gateway API vs a plain LoadBalancer Service

| | Service of type `LoadBalancer` | Gateway API |
|---|---|---|
| Entry points | One load balancer and one public IP **per Service** | **One** entry point for all |
| Routing | None | Path, host, headers, weights |
| TLS and traffic management | None | Built in |
| Behind the scenes | — | A Gateway often creates **one** load balancer for itself |
| Good for | A small team with one or two low-risk services | A growing number of microservices |

### Gateway API vs Spring Cloud Gateway

Spring Cloud Gateway can do all of the same things: single entry point, path and host routing, load balancing, TLS termination, authentication and other cross-cutting concerns. So why learn the Gateway API?

Because some companies will tell you: *"We use the Kubernetes Gateway API, so developers do not need to worry about the edge server."* You should know what that means.

The lecture gives two points for choosing:

| Point | Leans to Spring Cloud Gateway | Leans to Gateway API |
|---|---|---|
| **1. Team structure** | Strong Java developers, comfortable building an edge server | Strong DevOps or platform team that knows Kubernetes well: Gateways, routes, security products |
| **2. Custom business logic** | You need logic that only makes sense in code. Write any custom filter in Java | Routing, traffic splitting, header changes and TLS are enough |

In the end, it is a question of **who owns exposing traffic to the outside world: the developers or the platform team.** The project's architects and leadership decide. Developers follow that decision. Neither approach is good or bad.

### Using both together

Many real projects use **both**:

```mermaid
flowchart LR
    C["Client"] --> KG["Kubernetes Gateway<br/>entry point, TLS, routing"]
    KG --> SCG["Spring Cloud Gateway<br/>app-specific logic"]
    SCG --> A["accounts"]
    SCG --> L["loans"]
    SCG --> K["cards"]
    classDef client fill:#2563EB,stroke:#2563EB,color:#fff
    classDef k8s fill:#0891B2,stroke:#0891B2,color:#fff
    classDef scg fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class C client
    class KG k8s
    class SCG scg
    class A,L,K svc
```

For PeopleBank this would mean (not done in the repo):

| Job | Today in the repo | With both together |
|---|---|---|
| Public entry point | `gatewayserver` Service of type `LoadBalancer` | The Kubernetes Gateway. `gatewayserver` becomes `ClusterIP` |
| TLS | Not set up | Terminated at the Kubernetes Gateway |
| OAuth2 token check with Keycloak (part 09) | `gatewayserver` | Still `gatewayserver` |
| Circuit breaker, retry, Redis rate limiter (part 07) | `gatewayserver` | Still `gatewayserver` — custom Java filters |

---

## 13. 🧭 Traffic Directions — North-South and East-West

Terms you will often hear in microservices discussions:

| Term | Meaning | Example |
|---|---|---|
| **Ingress traffic** | Traffic coming **into** the cluster from outside | A client calls `/accounts` |
| **Egress traffic** | Traffic **leaving** the cluster | A microservice calls an outside payment API |
| **North-south traffic** | Ingress + egress together: traffic entering or leaving the cluster | — |
| **East-west traffic** | Traffic **between** microservices inside the cluster | accounts calls cards and loans |

```mermaid
flowchart TB
    EXT["Outside world"] -->|"ingress<br/>(north-south)"| GW["Gateway"]
    GW --> A["accounts"]
    A -->|"east-west"| L["loans"]
    A -->|"east-west"| K["cards"]
    A -->|"egress<br/>(north-south)"| PAY["External<br/>payment API"]
    classDef ext fill:#D97706,stroke:#D97706,color:#fff
    classDef gw fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class EXT,PAY ext
    class GW gw
    class A,L,K svc
```

| Traffic | Who handles it |
|---|---|
| Incoming north-south | The Gateway API |
| Outgoing north-south | Handled separately, with things like an **egress gateway** and **network policies** |
| East-west | ? |

In the repo, east-west calls are plain HTTP inside the cluster. For example, accounts calls loans and cards with HTTP service clients (`LoansClient`, `CardsClient`) on `lb://loans` and `lb://cards`. Spring Cloud Kubernetes finds them by Service name (part 14).

**The open question:** the Gateway handles traffic entering the cluster. But who manages east-west traffic between microservices? Who secures it, retries it, and watches it? That is the **service mesh** — the [next note](02_Service_Mesh_Istio_and_mTLS.md).

---

## 14. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Code | None. Slides only | None. No Gateway API CRDs, Gateway or HTTPRoute files |
| Sample host | The course's own bank domain | `peoplebank.com` in this note's examples only |
| Edge server | Spring Cloud Gateway, built in earlier sections | `gatewayserver`: routes `/peoplebank/<service>/**`, OAuth2 resource server with Keycloak, circuit breaker / retry / Redis rate limiter |
| Exposure | `LoadBalancer` Services in the Helm charts | Same. `gatewayserver`, `configserver`, Keycloak and Grafana LGTM are `LoadBalancer` |
| TLS | Shown as a Gateway listener on slides | No TLS in the repo |
| YAML in this note | Described on slides | Field names (`apiVersion`, `PathPrefix`, `backendRefs`, `weight`) follow the Gateway API `v1` spec. Not run against a cluster |

---

## 15. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Problem | One `LoadBalancer` Service per microservice = many load balancers, many public IPs, high cost |
| Ingress | Still works but feature-frozen. ingress-nginx is retired. Gateway API is the successor |
| Ingress limits | One object mixed infra and app details. Too basic, so vendors added annotations → lock-in |
| Gateway API | A family of Kubernetes resources, installed as CRDs. Role-oriented, portable, expressive, extensible |
| GatewayClass | Which controller. Owned by the infrastructure provider / cluster admin |
| Gateway | The front door: listeners (port, protocol, host). Owned by the cluster operator / DevOps. No routing |
| HTTPRoute | Host + path → backend Service. Owned by app developers. Attaches with `parentRefs` |
| Namespaces | A Gateway accepts routes only from its own namespace unless the owner allows more |
| Controller | Resources do nothing alone. Envoy Gateway, Istio, Cilium, Traefik, kgateway implement them |
| TLS termination | HTTPS to the Gateway, plain HTTP inside. Re-encrypt with BackendTLSPolicy or a service mesh |
| Canary | Two `backendRefs` with `weight: 90` and `weight: 10`. No annotations |
| vs Spring Cloud Gateway | Choice depends on team structure and custom business logic. Often both are used together |
| Traffic directions | North-south = in/out of the cluster. East-west = between services. The mesh handles east-west |

> 🎯 **Interview Tip:** "In our project the edge server is Spring Cloud Gateway, built by the developers. In production, many teams put the Kubernetes Gateway API in front instead, or in front of it. It is the successor to Ingress, which is now feature-frozen. It splits ownership: the cluster admin picks the GatewayClass, DevOps owns the Gateway with its listeners and TLS, and each team writes its own HTTPRoute. Canary splits and header matching are part of the standard, so there is no vendor lock-in. I would keep Spring Cloud Gateway for custom Java logic like our rate limiter and circuit breaker. The Gateway API covers north-south traffic. East-west traffic between services is the job of a service mesh."
