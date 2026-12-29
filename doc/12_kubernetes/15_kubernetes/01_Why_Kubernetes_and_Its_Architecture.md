# Why Kubernetes and Its Architecture

> [!NOTE]
> 📖 **CONCEPT** — why many containers need an orchestrator, what Kubernetes is, and the parts inside a Kubernetes cluster.  
> ⬅️ Previous: [Spring Cloud Stream with Kafka and Docker Compose](../../11_event_driven_with_kafka/14_event_driven_with_kafka/03_Spring_Cloud_Stream_with_Kafka_and_Docker_Compose.md)  
> ➡️ Next: [Local Cluster, First Objects, ConfigMaps and Secrets](02_Local_Cluster_First_Objects_ConfigMaps_and_Secrets.md)

> 💡 **No new code in this note.** It is theory. The manifests for this part are in the `kubernetes/` folder (`00_namespace.yml` to `13_gateway.yml`). Notes 2 and 3 walk through them. Section 9 shows where each idea of this note appears in those files.

## Contents

1. [Where We Are](#1--where-we-are)
2. [What Orchestration Means](#2--what-orchestration-means)
3. [Three Problems with Many Containers](#3--three-problems-with-many-containers)
4. [Why Docker Compose Is Not Enough](#4--why-docker-compose-is-not-enough)
5. [What Kubernetes Is](#5--what-kubernetes-is)
6. [A Cluster and Its Two Node Types](#6--a-cluster-and-its-two-node-types)
7. [Inside the Control Plane](#7--inside-the-control-plane)
8. [Inside a Worker Node](#8--inside-a-worker-node)
9. [How the Ideas Map to This Repo](#9--how-the-ideas-map-to-this-repo)
10. [Course vs Repo](#10--course-vs-repo)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 🧭 Where We Are

Our journey so far has three steps:

1. Build Spring Boot applications.
2. Package each one as a Docker image.
3. Run the images as containers with Docker Compose.

PeopleBank now has 7 services (config server, Eureka, accounts, loans, cards, message, gateway). It also has 4 infrastructure containers (Redis, Grafana LGTM, Kafka, Keycloak). All of them run on **one machine**.

A real production system can have **more than 100** microservices. That means more than 100 different containers on the production servers. Someone must manage all of them. This new challenge is called **container orchestration**.

---

## 2. 🎼 What Orchestration Means

The word comes from a music orchestra.

| In an orchestra | In a microservice system |
|---|---|
| Many musicians play at the same time | Many containers run at the same time |
| Things go wrong easily without control | Things go wrong easily without control |
| A **conductor** in the centre gives signals with a baton | An **orchestrator** gives instructions to the containers |
| Some musicians sit idle and wait for a signal | Some containers wait until they are needed |

So **container orchestration** means: one component controls all our containers, based on our requirements. That component is **Kubernetes**.

---

## 3. 🧩 Three Problems with Many Containers

The lecture asks three questions. Each one shows a job that is too big to do by hand for 100 services.

> With a monolith there is one application, so you can live without automation. With microservices there are hundreds of applications, so you must automate every task.

### Problem 1 — Deployments, rollouts and rollbacks

| Term | Meaning |
|---|---|
| **Deployment** | Put a version of a service on the production servers |
| **Rollout** | Replace the running containers **one by one** with the new image, with **zero downtime** |
| **Rollback** | Go back to the previous working image, for example after you find a bug in production |

Big companies cannot accept downtime during a release. A rollout avoids it.

Example from the lecture: accounts runs 3 containers in production. You release a new image.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant O as Orchestrator
    participant Old as accounts v1 (3 containers)
    participant New as accounts v2
    rect rgba(37,99,235,0.25)
        O->>New: Start container 1 with the new image
        New-->>O: Container 1 is up and ready
        O->>Old: Stop one old container
    end
    rect rgba(5,150,105,0.25)
        O->>New: Start container 2 with the new image
        New-->>O: Container 2 is up and ready
        O->>Old: Stop the second old container
    end
    rect rgba(217,119,6,0.25)
        O->>New: Start container 3 with the new image
        New-->>O: Container 3 is up and ready
        O->>Old: Stop the last old container
    end
    Note over O,New: Users always reach at least 3 running containers.<br/>No downtime.
```

The key rule: an old container stops **only after** a new one is available. If v2 has a bug, a **rollback** runs the same steps in the other direction, back to v1.

### Problem 2 — Self-healing

A container can stop responding, or respond very slowly. We need a component that:

1. Checks the health of every running container again and again.
2. Kills a container that is not healthy.
3. Starts a new one in its place.

This is **self-healing**. Nobody has to wake up at night to restart a container.

### Problem 3 — Autoscaling

| Term | Meaning |
|---|---|
| **Horizontal scaling** | Add more containers (or more servers) when traffic grows |
| **Autoscaling** | The system decides by itself to scale up or down, based on metrics such as CPU (Central Processing Unit) usage |

Scaling every service by hand is not possible in practice.

The lecture's example is Netflix:

- Traffic is high on Friday night, Saturday and Sunday.
- Traffic also jumps without warning, for example on a long weekend or a holiday in the middle of the week.
- Netflix must add service instances at runtime, without people doing it, so streaming does not stop.

We need the same ability for our microservices.

> 💡 **Who runs Kubernetes at work?** Usually a separate platform team or DevOps team owns the cluster. But a microservice developer must know what Docker can do and what Kubernetes can do. This part covers Kubernetes from the developer's point of view.

---

## 4. 🐳 Why Docker Compose Is Not Enough

A fair question: "Why not keep Docker Compose for production?" The answer is no, for two reasons.

| Need | Docker Compose | Kubernetes |
|---|---|---|
| Where containers run | All containers on **one** server | Spread across **many** servers (nodes) in a cluster |
| 100+ microservices | Do not fit on one server | Fit, because you add nodes |
| Automatic deployment and rollout | ❌️ No | ✅ Yes |
| Rollback | ❌️ No | ✅ Yes |
| Self-healing | Only `restart` rules on the same server | ✅ Health checks, replace the container, move work off a failed node |
| Autoscaling | ❌️ No | ✅ Yes |

The lecture shows a meme here: "Containers don't solve all problems." With Docker alone, there is a lot of manual work in production. Containers package the app. They do not manage it.

---

## 5. ☸️ What Kubernetes Is

> **Kubernetes** is an open-source system for automating the deployment, scaling and management of containerized applications.

It is the most popular orchestration platform today.

### Cloud neutral

You can set up a Kubernetes cluster on your own laptop, on AWS (Amazon Web Services), on GCP (Google Cloud Platform) or on Azure. The concepts stay the same everywhere. That is why we call Kubernetes **cloud neutral**.

### A short history

| Year / period | Event |
|---|---|
| 15+ years | Google ran most of its products (YouTube, Gmail, Google Photos) on an internal system called **Borg** |
| 2014 | Google built Kubernetes on that experience and made it open source |

Very few applications get as much traffic as Google's products. So a tool built from that experience can handle the traffic of almost any company. Many companies adopted Kubernetes for microservices soon after its release.

### What Kubernetes gives you

| Feature | What it means |
|---|---|
| Automated scaling and failover | Adds or removes instances; moves work away from failed parts |
| Zero-downtime deployment patterns | Rollouts, as in section 3 |
| Service discovery and load balancing | Finds service instances and spreads requests over them |
| Container and storage orchestration | Controls any number of containers and their storage needs |
| Automated rollouts and rollbacks | Releases a new image step by step, and goes back if needed |
| Self-healing | Replaces unhealthy containers |
| Configuration and secret management | Stores the properties and secrets that services need |

### Kubernetes vs Eureka for load balancing

| | Eureka (what we use now) | Kubernetes Service |
|---|---|---|
| Who picks the instance | The **client** service (Spring Cloud LoadBalancer) | The **cluster** network |
| Type | Client-side load balancing | Server-side load balancing |

The lecture says that later sections remove the Eureka server and give load balancing to Kubernetes. This part does **not** do that yet: Eureka still runs as a pod (`08_eurekaserver.yml`).

### The name

| Fact | Detail |
|---|---|
| Origin | A Greek word meaning **helmsman** or **pilot**: the person who steers a ship |
| Logo | A ship's wheel |
| Why this name | A ship carries containers, and the helmsman controls the ship. Kubernetes controls the containers, whether they were built with Docker or another container tool |
| Short form **K8s** | K, then **8** letters (u-b-e-r-n-e-t-e), then s |

A later part uses a tool called **Helm**, which keeps the same ship theme.

---

## 6. 🏗️ A Cluster and Its Two Node Types

When we say "Kubernetes", we mean a **cluster**.

> A **cluster** is a set of servers or VMs (virtual machines) that work together to give the user the result they want. The machines can even be in different places in the world.

A Kubernetes cluster has two types of nodes:

| Node type | Other name | Job |
|---|---|---|
| **Master node** | **Control plane** | Controls and maintains the whole cluster |
| **Worker node** | — | Does the real work: runs our microservices and handles their traffic |

```mermaid
flowchart LR
    U["kubectl CLI<br/>or admin UI"]
    subgraph CP["Master node (control plane)"]
        API["kube-apiserver"]
        SCH["Scheduler"]
        CM["Controller manager"]
        ETCD[("etcd")]
    end
    subgraph W["Worker node"]
        KL["kubelet"]
        KP["kube-proxy"]
        POD["Pod<br/>accounts container"]
    end
    U -->|"YAML instructions"| API
    API <--> SCH
    API <--> CM
    API <--> ETCD
    API <--> KL
    KL --> POD
    KP -.->|"network rules"| POD

    classDef user fill:#2563EB,stroke:#2563EB,color:#fff
    classDef api fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef cp fill:#0891B2,stroke:#0891B2,color:#fff
    classDef store fill:#D97706,stroke:#D97706,color:#fff
    classDef worker fill:#059669,stroke:#059669,color:#fff
    classDef pod fill:#DC2626,stroke:#DC2626,color:#fff
    class U user
    class API api
    class SCH,CM cp
    class ETCD store
    class KL,KP worker
    class POD pod
```

The lecture's slide shows one master node and two worker nodes. A real cluster can have any number of both:

- An enterprise cluster often has **hundreds** of worker nodes.
- A large cluster usually runs **more than one** master node. Then the cluster keeps running when one master fails.

The lecture compares it to a project team. Ten developers do the work. A manager manages them. A big team may need more than one manager. In the same way, master nodes manage worker nodes.

---

## 7. 🧠 Inside the Control Plane

You talk to a cluster in two ways:

1. The **Kubernetes admin UI** (User Interface), also called the dashboard.
2. The **kubectl CLI** (Command Line Interface). You run `kubectl` commands in a terminal.

With YAML (YAML Ain't Markup Language) files you give instructions, for example: "Deploy this microservice with this many replicas, using this Docker image."

The control plane has four main parts.

| Component | Job | One-line memory hook |
|---|---|---|
| **kube-apiserver** | Exposes the Kubernetes API (Application Programming Interface). Receives every instruction from outside. Master and worker nodes also talk to each other through it | The front door |
| **Scheduler** | Decides **which worker node** runs a new workload. It checks which nodes have free capacity and which are already busy | The planner |
| **Controller manager** | Watches containers and nodes all the time. Makes the **actual state** match the **desired state** | The supervisor |
| **etcd** | The cluster's database. Stores all cluster data as key-value pairs | The brain / memory |

> 💡 The name **etcd** comes from the Linux `/etc` folder (where config files live) plus **d** for "distributed".

### Desired state vs actual state

This idea is the heart of Kubernetes.

- **Desired state:** what you asked for. Example: "Always run 3 instances of accounts."
- **Actual state:** what really runs right now.

The controller manager compares the two again and again:

```mermaid
flowchart LR
    D["Desired state<br/>3 accounts replicas<br/>(stored in etcd)"]
    C{"Controller manager:<br/>actual = desired?"}
    OK["Do nothing"]
    FIX["Replace the failed container,<br/>or move work to a<br/>healthy node"]
    D --> C
    C -->|"Yes"| OK
    C -->|"No"| FIX
    FIX --> C
    OK --> C

    classDef state fill:#D97706,stroke:#D97706,color:#fff
    classDef check fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef good fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class D state
    class C check
    class OK good
    class FIX bad
```

| What goes wrong | What the controller manager does |
|---|---|
| One accounts container has problems | Replaces it with a new healthy one |
| A whole worker node fails | Its workload moves to another healthy node |

### The flow for one request

What happens when you ask to deploy accounts with 3 replicas:

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant U as kubectl / admin UI
    participant API as kube-apiserver
    participant E as etcd
    participant S as Scheduler
    participant K as kubelet (chosen worker node)
    participant CM as Controller manager
    rect rgba(37,99,235,0.25)
        U->>API: YAML: deploy accounts, 3 replicas
        API->>E: Store the desired state
    end
    rect rgba(5,150,105,0.25)
        API->>S: Which worker node should run it?
        S-->>API: Worker node 2 has free capacity
        API->>K: Run accounts on this node
        K->>K: Start the containers inside pods
    end
    rect rgba(217,119,6,0.25)
        CM->>API: Read the desired state (from etcd)
        CM->>CM: Compare with the actual state, fix any gap
    end
```

Notice that every arrow goes through the **kube-apiserver**. The scheduler and the controller manager also read the desired state from etcd **through** the API server.

> 💡 The lecture says it is fine if these names do not stick on the first day. Come back to this section after you deploy the services in notes 2 and 3. Then the names will make sense.

---

## 8. ⚙️ Inside a Worker Node

All our microservices run on worker nodes. Each worker node has these parts.

| Component | Job |
|---|---|
| **kubelet** | An agent on every worker node. The master node sends instructions to the node through it (via the kube-apiserver). Example: "Deploy accounts with 3 replicas" |
| **Container runtime** | Runs the containers. Every worker node needs one installed |
| **Pod** | The **smallest deployment unit** in Kubernetes. Our container runs inside a pod |
| **kube-proxy** | Manages the network rules on the node. The rules decide if a container is open to the outside world, or reachable only from inside the cluster |

### Container runtime

The lecture's slide shows Docker as the runtime. Kubernetes also supports other well-known runtimes.

> 💡 Today's Kubernetes (since version 1.24) does not talk to Docker Engine directly. The kubelet uses a CRI (Container Runtime Interface) runtime such as containerd or CRI-O. Images built with Docker (or with Jib, as in this repo) still run, because they follow the standard OCI (Open Container Initiative) image format.

### Why pods?

A worker node is usually a big server or VM. Kubernetes does **not** put containers straight onto the node. It creates a **pod** on the node, and the container runs inside the pod.

The reason is isolation. When accounts, loans and cards run on the same node, each one runs in its own pod. So they stay separate from each other.

| Rule | Detail |
|---|---|
| Best practice | **One pod runs one microservice** |
| Exception | A pod can hold a second **helper** container next to the main one |
| Name of that exception | The **sidecar pattern** |

A sidecar is a helper or utility container that the main container (accounts, loans or cards) needs to do its job. It lives in the same pod.

### The full story in five steps

1. You give instructions to the master node (kubectl or the admin UI).
2. The kube-apiserver works with the scheduler, the controller manager and etcd.
3. The instructions reach the chosen worker node through the kubelet.
4. The container runtime starts the microservice container inside a pod.
5. kube-proxy sets the network rules, so the pod is reachable from outside or only inside the cluster.

---

## 9. 🗂️ How the Ideas Map to This Repo

The `kubernetes/` folder of this repo already uses most of these ideas. Notes 2 to 5 explain each file. Here is a first look:

| Idea from this note | Where it appears in `kubernetes/` |
|---|---|
| Desired state in YAML | Every file. Each Deployment says `replicas: 1` (one pod per service) |
| One pod runs one microservice | Each Deployment's pod template has **one** container. No sidecars |
| Self-healing (health checks) | Every Deployment from `03_redis.yml` to `13_gateway.yml` has a `livenessProbe`. The Spring services use `/actuator/health/liveness` and `/actuator/health/readiness` |
| Rollout | Deployments use the default rolling update. `05_kafka.yml` sets `strategy: type: Recreate`: a rolling update would run two separate one-broker "clusters" behind the same `kafka` Service for a short time |
| Configuration and secrets | `01_configmaps.yml` (`peoplebank-configmap`) and `02_secrets.yml` (`peoplebank-secrets`) |
| kube-proxy rules: outside vs inside | Service types. accounts, loans, cards, Redis and Kafka are **ClusterIP** (inside the cluster only). The gateway, Keycloak, Grafana, Eureka and the config server are **LoadBalancer** |
| Autoscaling | Not used in this part. Replica counts are fixed at 1 |
| One place for everything | `00_namespace.yml` creates the `peoplebank` namespace. Every other object lives in it |

The apply order follows the file numbers:

```bash
kubectl apply -f kubernetes/
kubectl get pods -n peoplebank -w
```

> ⚠️ These manifests were checked statically (the YAML parses, and every ConfigMap and Secret key, selector, Service port and probe port was cross-checked). They have **not** been run on a cluster yet. Any demo results in these notes are what the lectures show.

---

## 10. ⚖️ Course vs Repo

Lectures 01–03 are pure theory, so only a few points differ.

| Topic | Course (lectures) | This repo |
|---|---|---|
| Container runtime | The slide shows Docker on each worker node | Same idea. Modern Kubernetes uses a CRI runtime (for example containerd). The `vikas9dev/<service>:s14` images work unchanged |
| Eureka | "We will remove Eureka and use Kubernetes load balancing in later sections" | Eureka still runs in this part (`08_eurekaserver.yml`). Services keep client-side load balancing |
| Names | Course bank name and namespace | Namespace `peoplebank`, `peoplebank-configmap`, `peoplebank-secrets`, label `app.kubernetes.io/part-of: peoplebank` |
| Spring profile | `prod` | `SPRING_PROFILES_ACTIVE: "default"` |
| Versions | The versions current when the lectures were recorded | Spring Boot 4.2.0, Spring Cloud 2026.0.0, Java 25 |

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Container orchestration | One component controls many containers, like a conductor controls an orchestra |
| Three problems | Deployments, rollouts and rollbacks; self-healing; autoscaling |
| Rollout | Start a new container, wait until it is ready, then stop an old one. Zero downtime |
| Docker Compose limit | One server, no rollouts, no rollbacks, no autoscaling |
| Kubernetes | Open-source system to automate deployment, scaling and management of containers. Cloud neutral |
| History | Built by Google from 15+ years of Borg; open source since 2014 |
| Name | Greek for helmsman. K8s = K + 8 letters + s |
| Cluster | Master node (control plane) + worker nodes |
| kube-apiserver | The front door. Every instruction and every internal call goes through it |
| Scheduler | Picks the worker node with free capacity |
| Controller manager | Keeps the actual state equal to the desired state |
| etcd | Key-value store; the cluster's memory |
| kubelet | Agent on each worker node; receives instructions |
| Container runtime | Runs the containers (containerd, CRI-O; the slide shows Docker) |
| Pod | Smallest deployment unit. One pod, one microservice. Helper container = sidecar |
| kube-proxy | Network rules: open to the outside, or inside the cluster only |
| High availability | Many worker nodes, and more than one master node in large clusters |

> 🎯 **Interview Tip:** "Docker packages a service, but it does not manage 100 of them across many servers. Kubernetes does that. You describe the desired state in YAML, for example 3 replicas of accounts. The kube-apiserver stores it in etcd. The scheduler picks a worker node with free capacity, and the kubelet on that node starts the container inside a pod. The controller manager keeps comparing the actual state with the desired state. If a container or a whole node fails, it replaces the work somewhere healthy. That loop gives us self-healing, rolling updates with zero downtime, rollbacks and autoscaling."
