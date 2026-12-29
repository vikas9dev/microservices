# Service Types and Manual Manifest Problems

> [!NOTE]
> 📖 **CONCEPT** — theory with short demos.  
> ⬅️ Previous: [k9s, Self-Healing and Rollouts](04_k9s_Self_Healing_and_Rollouts.md)  
> ➡️ Next: [Helm Basics and Chart Structure](../../13_helm/16_helm/01_Helm_Basics_and_Chart_Structure.md)

> 💡 **The repo already has the final Service types.** Look at the `type:` line in each file under `kubernetes/`. The NodePort and ExternalName YAML in this note is **demo only**. It is not in the repo. The course keeps its experiments in a copy folder `kubernetes-v1`; this repo has only `kubernetes/`.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Why a Service, and the Four Types](#2--why-a-service-and-the-four-types)
3. [ClusterIP — Inside the Cluster Only](#3--clusterip--inside-the-cluster-only)
4. [NodePort — A Port on Every Node](#4--nodeport--a-port-on-every-node)
5. [LoadBalancer — One Front Door](#5--loadbalancer--one-front-door)
6. [ExternalName — A Name for Something Outside](#6--externalname--a-name-for-something-outside)
7. [Final Service Types in This Repo](#7--final-service-types-in-this-repo)
8. [Problems with Hand-Written Manifests](#8--problems-with-hand-written-manifests)
9. [Demo — Delete Everything](#9--demo--delete-everything)
10. [The Fix: Helm](#10--the-fix-helm)
11. [Course vs Repo](#11--course-vs-repo)
12. [Key Takeaways](#12--key-takeaways)

---

## 1. 🧭 Where We Are

The earlier notes deployed the whole PeopleBank stack into the `peoplebank` namespace. Each component has a Deployment and (except message) a Service.

Two Service types are already in use:

| Type | Used by (in this repo) |
|---|---|
| `ClusterIP` | redis, kafka, accounts, loans, cards |
| `LoadBalancer` | grafana-lgtm, keycloak, configserver, eurekaserver, gatewayserver |

But why do we need different types at all? This note answers that question. Then it looks at a bigger problem: hand-written manifest files do not scale.

The plan:

1. Recap what a Service does.
2. Look at each of the four types, with a demo where the lecture has one.
3. List the problems of plain manifest files.
4. Delete everything from the cluster.
5. Meet the fix: Helm.

---

## 2. 🔌 Why a Service, and the Four Types

### Recap: why a Service exists

| Fact | Result |
|---|---|
| Every pod gets its own IP address | Clients could call the pod IP |
| Pods come and go | A new pod gets a **new** IP address |
| A Service gives a group of pods a stable name and a stable address | Clients call the Service. The pods behind it can change freely |

So every Service does the same basic job. The **type** answers only one question:

> **Who can reach this Service, and from where?**

### The four values of `spec.type`

| Type | Who can reach it | One-line summary |
|---|---|---|
| `ClusterIP` | Only pods inside the cluster | The default. Internal only |
| `NodePort` | Outside clients, on a fixed port of each node | A port (30000–32767) opens on every node |
| `LoadBalancer` | Outside clients, on one stable address | A real load balancer in front of the node ports |
| `ExternalName` | Pods inside the cluster | A DNS (Domain Name System) alias to something **outside** the cluster |

---

## 3. 🔒 ClusterIP — Inside the Cluster Only

**ClusterIP is the default type.** If a Service has no `type` line, Kubernetes makes it `ClusterIP`.

A ClusterIP Service gets an IP address that works only inside the cluster. Pods can call it by name (for example `accounts:8080`). Nothing outside the cluster can.

### The problem in the course setup

In the course, accounts, loans and cards were `LoadBalancer` Services. That is a **security hole**:

- Anyone can call `localhost:8080/api/create` directly.
- The call skips the gateway, so it skips the Keycloak token check.
- The caller can create data with no token at all.

The lecture proves it. In Postman it calls the accounts `CreateAccount` API directly, with a new mobile number. The response is a success.

### The demo

The lecture changes two files:

| File | Change |
|---|---|
| `09_accounts.yml` | Deletes the `type:` line (to show the default) |
| `10_loans.yml` | Sets `type: ClusterIP` |

Then it applies both files:

```bash
kubectl apply -f 09_accounts.yml -f 10_loans.yml
```

The output says each **deployment is unchanged** and each **service is configured**. Only the Service part of the file changed.

What the lecture shows next:

| Check | Result in the lecture |
|---|---|
| k9s, Services view | accounts and loans show a cluster IP, but **no external IP**. cards still has an external IP |
| Postman, direct call to accounts or loans | `Connection refused` |
| Postman, GET call through the gateway | Success. The gateway lets all GET requests through without a token |

The second row is the goal. The third row shows the normal path still works.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant C as Client (Postman)
    participant G as gatewayserver<br/>(LoadBalancer, 8072)
    participant A as accounts<br/>(ClusterIP, 8080)
    rect rgba(220,38,38,0.25)
        C->>A: POST localhost:8080/api/create
        A--xC: Connection refused (no outside access)
    end
    rect rgba(5,150,105,0.25)
        C->>G: GET localhost:8072/peoplebank/accounts/api/...
        G->>A: GET accounts:8080/api/... (inside the cluster)
        A-->>G: 200 OK
        G-->>C: 200 OK
    end
```

### In this repo

The repo never had this hole. accounts, loans and cards are `ClusterIP` from the start:

```yaml
spec:
  selector:
    app: accounts
  type: ClusterIP
  ports:
    - name: http
      protocol: TCP
      port: 8080
      targetPort: 8080
```

To call one service directly for a test, forward a local port to it:

```bash
kubectl port-forward -n peoplebank svc/accounts 8080:8080
```

This works only while the command runs, and only on your machine. It is a test tool, not a way to expose the service.

---

## 4. 🚪 NodePort — A Port on Every Node

With `NodePort`, Kubernetes opens **one fixed port on every worker node**. Traffic that arrives on that port, on any node, goes to the Service, and then to a pod.

So NodePort **does** allow outside traffic. But the traffic must come to that exact node port.

### The demo YAML (cards)

The lecture changes `11_cards.yml` like this. This is **not** in the repo:

```yaml
spec:
  selector:
    app: cards
  type: NodePort
  ports:
    - name: http
      protocol: TCP
      port: 9000
      targetPort: 9000
      nodePort: 32000
```

`nodePort` must be in the range **30000 to 32767**. The demo uses `32000`.

### Three ports — the part people mix up

| Key | Where it lives | Who uses it |
|---|---|---|
| `port` (9000) | On the **Service** | Other pods in the cluster: `cards:9000` |
| `targetPort` (9000) | On the **container** | The Service sends traffic here. It must match `containerPort` |
| `nodePort` (32000) | On **every node** | Clients outside the cluster |

`port` and `targetPort` do not have to be equal. Suppose `port` is `9010` and `targetPort` stays `9000`:

- Pods in the cluster call `cards:9010`.
- The Service sends the traffic on to the container at `9000`.

```mermaid
flowchart LR
    EXT["Outside client"] --> NP["nodePort 32000<br/>(on every node)"]
    POD2["Other pod<br/>in the cluster"] --> SP["Service port 9010<br/>(cards)"]
    NP --> SP
    SP --> TP["targetPort 9000<br/>(cards container)"]
    classDef ext fill:#D97706,stroke:#D97706,color:#fff
    classDef node fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef pod fill:#059669,stroke:#059669,color:#fff
    class EXT,POD2 ext
    class NP node
    class SP svc
    class TP pod
```

After the explanation, the lecture sets `port` back to `9000`, then applies the file:

```bash
kubectl apply -f 11_cards.yml
```

> 💡 **Tip from the lecture:** if `apply` gives an error when you change a Service type, delete the Service and apply the file again. For example: `kubectl delete service cards -n peoplebank`.

In k9s the cards Service now shows type `NodePort` and ports `9000:32000`. That means Service port 9000 and node port 32000.

### Why the demo call fails on Docker Desktop

The lecture calls the cards API in Postman on `localhost:32000`. The result is `Connection refused`.

The reason is how the local cluster was made:

| Docker Desktop cluster option | LoadBalancer on localhost | NodePort on localhost |
|---|---|---|
| **kind** (used in the lecture) | ✅ Yes | ❌️ No |
| **kubeadm** | ✅ Yes | ✅ Yes |

- With **kind**, Docker Desktop forwards only LoadBalancer Services to localhost.
- The lecture describes the worker node in k9s (press `d`). The node has only an **internal** IP address.
- That IP works only inside the kind Docker network. A call to it from your machine also gets no response.

In production, a cluster has many worker nodes. Each node has its own reachable IP address. A client calls `<node-ip>:32000`, and the call works.

### Limits of NodePort

| Limit | Why it hurts |
|---|---|
| Clients must know a node IP | Not user-friendly |
| Odd port numbers like 32000 | Not user-friendly either |
| Nodes get replaced | The node IP can change, and clients break |

So NodePort is mainly for testing and first simple setups. The lecture then sets cards back to `ClusterIP` and removes the `nodePort` line.

---

## 5. 🌐 LoadBalancer — One Front Door

A `LoadBalancer` Service gives the application **one stable external address**. Users need only that address. They do not need to know about nodes or node ports.

| Where the cluster runs | What `type: LoadBalancer` creates |
|---|---|
| Cloud (AWS (Amazon Web Services), Google Cloud, Azure) | A real cloud load balancer with a public IP address. It spreads traffic across the cluster nodes |
| Docker Desktop (local) | Docker Desktop plays the cloud load balancer. That is why the apps answer on `localhost` |

The repo's gateway Service:

```yaml
spec:
  selector:
    app: gatewayserver
  type: LoadBalancer
  ports:
    - name: http
      protocol: TCP
      port: 8072
      targetPort: 8072
```

### The hidden NodePort

In k9s, the lecture looks at the gateway Service. It has a cluster IP and an external IP. The ports column shows two numbers, like `8072:31273`.

The second number is a **node port**. Kubernetes picked it at random from the 30000–32767 range.

The three types are **layers**:

1. Kubernetes creates a **ClusterIP** (the base layer).
2. It opens a **NodePort** on every node (a door on each node).
3. It sets up the external **load balancer**, which sends traffic to those node ports (one front entrance).

Each type includes everything the type below it gives you.

```mermaid
flowchart TB
    U["Users"] --> LB["LoadBalancer<br/>one external address"]
    LB --> N1["NodePort on node 1"]
    LB --> N2["NodePort on node 2"]
    N1 --> CIP["ClusterIP<br/>stable internal address"]
    N2 --> CIP
    CIP --> P["Pods"]
    classDef user fill:#D97706,stroke:#D97706,color:#fff
    classDef lb fill:#DC2626,stroke:#DC2626,color:#fff
    classDef np fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef cip fill:#0891B2,stroke:#0891B2,color:#fff
    classDef pod fill:#059669,stroke:#059669,color:#fff
    class U user
    class LB lb
    class N1,N2 np
    class CIP cip
    class P pod
```

### Is LoadBalancer always best? No.

| Cost | Detail |
|---|---|
| One cloud load balancer per Service | Each one costs money |
| One public IP address per load balancer | The cloud charges for each IP too |
| 50 microservices | 50 load balancers and 50 public IPs. The bill grows fast |

So the rule is: **only the gateway is a LoadBalancer. Everything else is ClusterIP.** One front door for the whole application.

---

## 6. 🏷️ ExternalName — A Name for Something Outside

`ExternalName` is different from the other three.

- The other types send traffic to **pods inside** the cluster.
- ExternalName points to **no pods**. It gives an internal name to something **outside** the cluster.

Example: the database is a managed cloud database at `mydb.example.com`. This is **not** in the repo:

```yaml
apiVersion: v1
kind: Service
metadata:
  name: database
spec:
  type: ExternalName
  externalName: mydb.example.com
```

There is **no `selector`**, because there are no pods to select.

When a pod connects to `database`, the cluster DNS answers: "that is `mydb.example.com`".

| Benefit | Why |
|---|---|
| Microservices know only the name `database` | No real address in their config |
| The database moves to a new address | Change one line in this Service. No microservice config changes |

---

## 7. ✅ Final Service Types in This Repo

At the end of the lecture, the course reviews every Service. It keeps `LoadBalancer` only where someone outside must reach the app.

| Service | Course (end of lecture 15) | This repo | Why |
|---|---|---|---|
| redis | ClusterIP | ClusterIP | Only the gateway uses it |
| grafana-lgtm | LoadBalancer | LoadBalancer | You open Grafana to read logs, metrics and traces |
| kafka | ClusterIP | ClusterIP | Only accounts and message use it |
| keycloak | LoadBalancer | LoadBalancer (7080 → 8080) | You create clients, users and roles in the admin console |
| configserver | **ClusterIP** | **LoadBalancer** (8071) | See below |
| eurekaserver | **ClusterIP** | **LoadBalancer** (8070) | See below |
| accounts, loans, cards | ClusterIP | ClusterIP | Reach them through the gateway only |
| message | No Service | No Service | It only talks to Kafka |
| gatewayserver | LoadBalancer | LoadBalancer (8072) | The edge server for all microservices |

**The difference: config server and Eureka.** The course changes both to `ClusterIP`. Its reason: in a higher environment, nobody calls the config server from outside the cluster. In this repo they stay `LoadBalancer`, so you can open them on a local cluster:

- Eureka dashboard: `http://localhost:8070`
- Config server: `http://localhost:8071`

> ⚠️ For a real environment, follow the course here. Make config server and Eureka `ClusterIP`. The config server can return secrets, so it must not be open to the outside.

After the course edits the files, it applies them again:

```bash
kubectl apply -f 11_cards.yml
kubectl apply -f 07_configserver.yml -f 08_eurekaserver.yml
```

Postman needs no change. The gateway is still at `localhost:8072` and Keycloak at `localhost:7080`.

---

## 8. 😩 Problems with Hand-Written Manifests

The manifest files work. They create the namespace, the ConfigMap and Secret, the supporting components and the microservices, and they expose them. You can follow the same steps for any number of microservices.

But this basic approach has problems:

| # | Problem | Detail |
|---|---|---|
| 1 | **Writing** them | We have a handful of services. Real projects can have **hundreds**. Writing and keeping a file for each is a lot of work |
| 2 | **Applying** them | One `kubectl apply -f <file>` per service. Now do it for 100 services |
| 3 | **Many environments** | dev, QA (Quality Assurance) and production each have their own cluster and different needs |
| 4 | **Uninstalling** them | One `kubectl delete -f <file>` per service |

Problem 3 is the biggest. Replica counts are one example:

| Environment | accounts replicas |
|---|---|
| dev | 1 |
| QA | 3 |
| production | 5 or even 10, based on traffic |

So each environment needs its **own** copy of the manifest files. Hundreds of files, times the number of environments, can double or triple the file count.

```mermaid
flowchart LR
    S["100 microservices"] --> D["dev files"]
    S --> Q["QA files"]
    S --> P["prod files"]
    D --> T["300+ files<br/>to write, apply, delete"]
    Q --> T
    P --> T
    classDef src fill:#2563EB,stroke:#2563EB,color:#fff
    classDef env fill:#D97706,stroke:#D97706,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class S src
    class D,Q,P env
    class T bad
```

> 💡 The repo's apply step is a bit easier than the lecture: `kubectl apply -f kubernetes/` applies every file in the folder, in name order. It does not fix problems 1 and 3. You still keep every file by hand, and one copy per environment.

---

## 9. 🗑️ Demo — Delete Everything

### One file at a time

The basic way is `kubectl delete -f` with the manifest file. The lecture deletes the gateway:

```bash
kubectl delete -f 13_gateway.yml
```

The gateway Deployment and Service are gone. In k9s, there is no gateway Service any more.

### The whole namespace at once

A better way: delete the namespace. Every object inside it goes with it.

```bash
kubectl delete namespace peoplebank
```

What the lecture shows in k9s:

| Step | What you see |
|---|---|
| During the delete | Objects disappear one by one. It takes some time, because there are many |
| Pods view | Empty |
| Services view | Services go last. After a short wait they are gone too |
| Namespaces view | The namespace is gone |

The repo README lists both ways:

```bash
kubectl delete -f kubernetes/
# or, faster:
kubectl delete namespace peoplebank
```

> ⚠️ No volumes exist in this setup. After a delete (or even a pod restart), Keycloak loses its clients and roles. Create them again after the next deploy.

Deleting the namespace solves uninstalling. It does not solve writing and keeping hundreds of files for many environments.

---

## 10. ⛵ The Fix: Helm

The solution to these problems is **Helm**.

> **Helm is a package manager for Kubernetes.**

This lecture gives only that short introduction. The next part (Part 13) uses Helm to deploy the microservices.

### Where the files are

| Course repo | This repo |
|---|---|
| Manifest files in `kubernetes/` and the experiment copy `kubernetes-v1/` | Manifest files in `kubernetes/` only |
| A `kubernetes-docs/` folder with one Markdown file per manifest | One `kubernetes/README.md` for the whole folder, plus these notes |

---

## 11. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| accounts, loans, cards | Start as LoadBalancer (direct access is a security hole), then become ClusterIP | ClusterIP from the start. Test one with `kubectl port-forward` |
| configserver, eurekaserver | Changed to ClusterIP at the end of lecture 15 | Still LoadBalancer (8071, 8070), so you can open them locally |
| Experiment folder | `kubernetes-v1/` copy | None. NodePort and ExternalName YAML is in this note only |
| Docs folder | `kubernetes-docs/` with one file per manifest | `kubernetes/README.md` |
| Namespace | The course's own bank name | `peoplebank` |
| message Service | None | None (it has `containerPort` 9010 and probes, but no Service) |
| Keycloak Service | LoadBalancer | LoadBalancer, port 7080 → container 8080. The gateway uses `keycloak:7080` |
| Run status | Shown working in the lectures | Checked statically only (YAML parses, keys, selectors and ports cross-checked). Not yet run on a cluster |
| Versions | — | Spring Boot 4.2.0, Spring Cloud 2026.0.0, Java 25, images `vikas9dev/<service>:s14` |

---

## 12. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Why a Service | Pods change IPs. A Service gives a stable name and address |
| What the type decides | Who can reach the Service, and from where |
| ClusterIP | Default. Inside the cluster only. Use it for every internal service |
| NodePort | Opens a port (30000–32767) on every node. For tests and simple setups |
| Three ports | `port` = Service, `targetPort` = container, `nodePort` = every node |
| kind on Docker Desktop | Forwards LoadBalancer to localhost, but not NodePort |
| LoadBalancer | One stable external address. Built on NodePort, which is built on ClusterIP |
| Cost | One cloud load balancer and one public IP per Service. Keep only the gateway as LoadBalancer |
| ExternalName | A DNS alias to an outside address. No selector, no pods |
| Manual manifests | Too many files, one apply and delete per file, one copy per environment |
| Uninstall | `kubectl delete namespace peoplebank` removes everything inside it |
| Next | Helm, a package manager for Kubernetes |

> 🎯 **Interview Tip:** "A Service gives pods a stable name and address. Its type decides who can reach it. ClusterIP is internal only, and it is the default. NodePort opens a port from 30000 to 32767 on every node. LoadBalancer adds one external address on top of the node ports. ExternalName is just a DNS alias to something outside the cluster. In our setup, only the gateway is a LoadBalancer. accounts, loans and cards are ClusterIP, so no one can skip the gateway's token check. One LoadBalancer per service would also cost one cloud load balancer and one public IP each. Plain manifest files did not scale to many services and many environments, so the next step was Helm."
