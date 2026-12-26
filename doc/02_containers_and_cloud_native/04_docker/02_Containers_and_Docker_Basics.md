# Containers & Docker Basics

> 📝 Revision questions for this chapter: [03_Docker_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/03_Docker_QnA.md)

## Contents

1. [The New Challenge: Deployment, Portability and Scalability](#1--the-new-challenge-deployment-portability-and-scalability)
2. [Virtual Machines vs Containers](#2--virtual-machines-vs-containers)
3. [Container, Image, Containerization and Docker](#3--container-image-containerization-and-docker)
4. [Docker Architecture: Client, Host and Registry](#4--docker-architecture-client-host-and-registry)
5. [Installing Docker Desktop and Creating a Docker Hub Account](#5--installing-docker-desktop-and-creating-a-docker-hub-account)
6. [Key Takeaways](#6--key-takeaways)

---

## 1. 🚧 The New Challenge: Deployment, Portability and Scalability

In the previous sections we built microservices and found their right size. The next challenge is to **run** them. A monolith has one JAR, WAR or EAR file. A microservice system may have dozens or even hundreds of services.

| Challenge | The question | Why it is harder with microservices |
|---|---|---|
| **Deployment** | How do we deploy many small services with less effort and cost? | We cannot buy 100 servers for 100 services. |
| **Portability** | How do we move services across environments with less effort and configuration? | Each service may need its own JDK version, web server, folder structure or database settings. Doing this by hand for 100 services is too much work. |
| **Scalability** | How do we scale one service up or down based on traffic? | We must scale a single service on demand, quickly and ideally with no manual work. |

Every application moves through many environments before it reaches users:

```mermaid
flowchart LR
    D["Developer<br/>machine"] --> G["Git<br/>repository"]
    G --> DEV["Dev"]
    DEV --> QA["QA / SIT / UAT"]
    QA --> PRE["Pre-production"]
    PRE --> PROD["Production"]

    classDef src fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef env fill:#0891B2,stroke:#0891B2,color:#fff
    classDef prod fill:#059669,stroke:#059669,color:#fff
    class D,G src
    class DEV,QA,PRE env
    class PROD prod
```

The old way of packaging (build a JAR/WAR, then deploy it into a web server or application server) does not solve these three problems alone. We need a new technique.

### The solution: containerization

**Containerization** means we package the application **together with the runtime and dependencies it needs** into a container. A container gives the application a self-contained, isolated environment. So the application runs the same way in every environment.

The tool we use to containerize our Maven-based Spring Boot services is **Docker**.

### The shipping container analogy 🚢

A cargo ship carries goods in containers. Why not just load the goods directly?

- **Space is used well** — containers stack neatly.
- **Each type of goods is isolated** — one container keeps apples cold, the next one holds electronics with no cooling.

Microservices are similar. One service may need Java 21, another Java 25, and a third may be written in Python. If we install all of this on one server by hand, it is a lot of work, and server resources are wasted. With containers, one server can run many services with different needs, because each container has its own isolated environment.

> 🎯 **Remember:** When you think of Docker, think of the cargo ship. Containers give **isolation** and **efficient use of resources** on shared hardware.

---

## 2. 🖥️ Virtual Machines vs Containers

### How we got here

1. **Physical servers** — companies bought hardware, installed an OS and deployed the app on a web server. The IP address was mapped to a domain name.
2. **Virtual machines (VMs)** — cloud providers (AWS, Azure, GCP) do not give one full physical server to one company. A server may have 64 GB of RAM and 4 TB of disk, which is too much for one customer. So they run a **hypervisor** on top of the hardware. The hypervisor splits one physical server into many VMs. Each VM has its own **guest OS** (Windows, Linux, and so on) and can go to a different customer.

### VM stack vs container stack

```mermaid
flowchart LR
    subgraph VMS["VIRTUAL MACHINES"]
        direction TB
        subgraph VM1["VM1"]
            direction TB
            VA1["Accounts<br/>service"] ~~~ VB1["Bins/libs"] ~~~ VG1["Guest OS"]
        end
        subgraph VM2["VM2"]
            direction TB
            VA2["Loans<br/>service"] ~~~ VB2["Bins/libs"] ~~~ VG2["Guest OS"]
        end
        subgraph VM3["VM3"]
            direction TB
            VA3["Cards<br/>service"] ~~~ VB3["Bins/libs"] ~~~ VG3["Guest OS"]
        end
        HV["Hypervisor"]
        VS["Server<br/>(physical hardware)"]
        VM1 ~~~ HV
        VM2 ~~~ HV
        VM3 ~~~ HV
        HV ~~~ VS
    end

    subgraph CTS["CONTAINERS"]
        direction TB
        subgraph C1["Container 1"]
            direction TB
            CA1["Accounts<br/>service"] ~~~ CB1["Bins/libs"]
        end
        subgraph C2["Container 2"]
            direction TB
            CA2["Loans<br/>service"] ~~~ CB2["Bins/libs"]
        end
        subgraph C3["Container 3"]
            direction TB
            CA3["Cards<br/>service"] ~~~ CB3["Bins/libs"]
        end
        CE["Container engine<br/>(Docker)"]
        HO["Host OS<br/>(shared)"]
        CS["Server<br/>(physical hardware)"]
        C1 ~~~ CE
        C2 ~~~ CE
        C3 ~~~ CE
        CE ~~~ HO ~~~ CS
    end

    VMS ~~~ CTS

    classDef app fill:#059669,stroke:#059669,color:#fff
    classDef libs fill:#0891B2,stroke:#0891B2,color:#fff
    classDef guest fill:#DC2626,stroke:#DC2626,color:#fff
    classDef engine fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef host fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef hw fill:#D97706,stroke:#D97706,color:#fff
    class VA1,VA2,VA3,CA1,CA2,CA3 app
    class VB1,VB2,VB3,CB1,CB2,CB3 libs
    class VG1,VG2,VG3 guest
    class HV,CE engine
    class HO host
    class VS,CS hw
```

The key difference is the **red boxes**: every VM carries its own **guest OS**. Containers have no guest OS. All of them share **one host OS** (blue) through the container engine.

### Problems with one VM per microservice

To deploy accounts, loans and cards on VMs, we create each VM, install the guest OS, install the binaries and libraries (JDK, web server, and so on), and only then deploy the service.

| Problem | Details |
|---|---|
| **Cost and complexity** | 100 services would mean 100 VMs. A VM is a large unit, too big for one small service. The cloud bill goes up. |
| **Dependency conflicts** | Put all services in **one** VM instead? Then cards may need Java 21, loans Java 25, and another service Python. They clash. |
| **Shared failure** | With one VM, a VM restart takes down accounts, loans and cards together. |
| **Slow scaling** | To go from 1 to 3 accounts instances, we must create VMs, install the OS and libraries, then deploy. This takes several minutes. By then the traffic spike may be over. Scaling down is also slow. |

### Why containers fix this

On the container side there is a host OS (Windows, Linux or macOS) and a **container engine** such as Docker. Docker creates many containers on that one host.

| Benefit | How |
|---|---|
| ⚡ **Lightweight and fast** | No guest OS per container. Create, restart and destroy take seconds, not minutes. |
| 🧱 **Isolated** | Container 1 can run Java 21, container 2 Java 25, container 3 Python — on the same server. Each has its own dependencies and network settings. |
| 🚚 **Portable** | The JDK and Spring Boot libraries are packed into the image. In a new environment you do not install Java again. You just run the image. |
| 🔒 **Secure by default** | One container cannot access another container's environment or resources unless we allow it. |

> 🎯 **Interview Tip:** One line answer: **"A VM virtualizes the hardware and carries a full guest OS. A container shares the host OS kernel and isolates only the process. So containers are much lighter and start in seconds."**

---

## 3. 📦 Container, Image, Containerization and Docker

As a microservice developer, you are expected to know containers, Docker and Kubernetes. Interviewers ask about them often. Here are the formal definitions.

### The four terms

| Term | Definition |
|---|---|
| **Container** | A loosely isolated environment inside a server, a VM or your laptop. It holds the application code and all its dependencies, so it runs quickly and reliably in any computing environment. |
| **Container image** | The packaged blueprint (code + libraries + file system + settings) from which containers are created. One image can create any number of containers. |
| **Containerization** | An **OS-level virtualization and isolation** technique. Many containers run on the same host OS, and each one behaves as if it has its own environment. |
| **Docker** | An open-source **platform** to build, package and run applications as containers. It also helps automate deployment, scaling and management of containerized apps. |

> 💡 **Image vs container = class vs object.** A Java class is a blueprint, and you create many objects from it. A container image is a blueprint, and you create many containers from it. **A container is a running instance of an image.**

> 🎯 **Remember:** **VMs virtualize hardware. Containers give OS-level isolation.** Containerization is the **concept**. Docker is a **platform** that implements it.

### How containers get isolation: namespaces and cgroups

Containers share the same OS kernel. Two Linux kernel features make this safe:

| Feature | Job | What it controls |
|---|---|---|
| **Namespaces** | **Isolation** — what a container can **see** | Each container gets its own set of namespaces: process (PID), network, mount (file system), IPC (inter-process communication), user. A process in one container sees only the resources in its own namespaces. |
| **cgroups** (control groups) | **Resource management** — how much a container can **use** | Limits and shares CPU, memory, disk I/O and network bandwidth. One container cannot eat all the resources and starve the others. |

> 💡 You will see cgroups in action later: the `deploy.resources.limits.memory: 700M` setting in our Docker Compose file is enforced by cgroups.

### Docker on Windows and macOS

Namespaces and cgroups are **Linux** features. So how does Docker run on a Mac or Windows laptop?

| Host OS | What happens |
|---|---|
| **Linux** | Docker uses the Linux kernel directly. No extra layer. |
| **macOS / Windows** | **Docker Desktop** installs the Docker **client** on your OS. Behind the scenes it runs the Docker **engine** (server/daemon) inside a **lightweight Linux VM**. |

So when you type a Docker command on Mac or Windows, the CLI talks to a Docker server that runs on a different (virtual) Linux machine. You can see this with `docker version`:

```bash
docker version
```

The output has two blocks (trimmed example, values differ per machine):

```text
Client:
 ...
 OS/Arch:           darwin/arm64     <- the CLI on your Mac (windows/amd64 on Windows)

Server: Docker Desktop
 Engine:
  ...
  OS/Arch:          linux/arm64      <- the engine runs inside a Linux VM
```

---

## 4. 🏗️ Docker Architecture: Client, Host and Registry

When you type a Docker command, who receives it? Where does the image come from? How is the container created? Docker has three main parts.

### 1. Docker client

The part we use to talk to Docker.

- **Docker CLI** — the most common way. Commands like `docker build`, `docker pull` and `docker run` send instructions to the Docker daemon. It is similar to how we use the Git CLI.
- **Docker API** — applications can call the daemon programmatically, for example to create or run containers without a human typing commands.

### 2. Docker host (Docker server)

"Server" does not have to mean a remote machine. In a local Docker Desktop setup, the Docker engine runs on your own system. Inside it runs the **Docker daemon** (`dockerd`). The daemon receives instructions and does the real work:

- **Builds images** — from a Dockerfile and the application files we give it.
- **Runs containers** — creates containers from images. Many containers can come from the same image (for example two accounts containers), and other images (for example MySQL) give other containers.
- **Manages** the images and containers on the host.

Once a container is running, we reach the app through its port and API path.

### 3. Docker registry

You built and tested an image locally. Now you want the same app in dev, staging and production. You should not rebuild the image in every environment. Instead, you **push** it to a registry once and **pull** it wherever you need it — just like source code in a remote Git repository.

| Registry type | Examples |
|---|---|
| **Public** | **Docker Hub** (Docker's own registry — we use it in this course) |
| **Private / cloud** | GitHub Container Registry, AWS Elastic Container Registry (ECR), Google Artifact Registry, Azure Container Registry (ACR) |

Organizations use private registries when they do not want their images to be public.

### How the three parts work together

```mermaid
flowchart LR
    C["Docker client<br/>docker run ..."] -->|"1. instruction"| D["Docker daemon<br/>(Docker host)"]
    D -->|"2. image local?<br/>no: pull"| R["Docker registry<br/>(Docker Hub)"]
    R -->|"3. image"| D
    D -->|"4. create"| K["Running<br/>container"]

    classDef client fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef daemon fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef reg fill:#D97706,stroke:#D97706,color:#fff
    classDef run fill:#059669,stroke:#059669,color:#fff
    class C client
    class D daemon
    class R reg
    class K run
```

1. The **client** sends an instruction, for example "run this image".
2. The **daemon** checks if the image is already on the host. If yes, it uses it.
3. If not, the daemon **pulls** the image from a registry such as Docker Hub.
4. The daemon **creates and starts the container** from the image. The application is now ready to use.

### A practical example: MySQL

| Old way | Docker way |
|---|---|
| Visit the MySQL website, download the installer, install, configure, start the server. | Pull the official MySQL image from Docker Hub and run a container from it. |

```bash
docker run -d --name mysql -e MYSQL_ROOT_PASSWORD=root -p 3306:3306 mysql
```

The same idea works for Redis, PostgreSQL, RabbitMQ and many other products.

---

## 5. 🛠️ Installing Docker Desktop and Creating a Docker Hub Account

From the next part we build images, run containers and use Docker Compose. So install Docker first.

### Step 1: Install Docker Desktop

**What it is:** the Docker application for your laptop. It contains the Docker CLI, the Docker engine (inside a Linux VM on macOS/Windows) and a dashboard UI.

1. Go to **docker.com** → Products → **Docker Desktop**, and download the build for your OS.
2. Read the install guide at **docs.docker.com** → Get Started → **Get Docker**, and pick your OS.
3. Check the **system requirements** — you need at least **4 GB of RAM**. A very old machine may not be able to run Docker Desktop.
4. If something fails, the docs have a **troubleshooting** page with common problems and fixes.
5. Open the Docker Desktop app after installing.

The **Docker Desktop dashboard** shows your local **images, containers and volumes**. You will use it a lot.

> 💡 On Linux you can install **Docker Engine** directly (no VM needed). Docker Desktop for Linux is also available if you want the UI.

### Step 2: Create a Docker account

1. On **docker.com**, click **Sign in** and create an account (Google or GitHub login also works).
2. **Remember your username.** It becomes part of every image name you push: `<username>/<image>:<tag>`. In this repo the username is `vikas9dev`, so the accounts image is `vikas9dev/accounts:s4`.
3. Sign in to **Docker Desktop** with the same account. The Docker Desktop app and the CLI then use it whenever an operation needs authentication — for example, pushing images or pulling private images.

### Step 3: Explore Docker Hub

**What it is:** Docker's container registry at **hub.docker.com** (same login as above).

**Why we need it:**

| Use | Details |
|---|---|
| **Find ready-made images** | Click **Docker Official Images** — Redis, Node, Python, Postgres, Ubuntu, Memcached, MySQL, MongoDB, httpd, RabbitMQ and more. No manual install and configuration. |
| **Store and share our own images** | **My Hub** lists the images you pushed. Later we push our accounts, loans and cards images here, so any environment can pull them. |

> ⚠️ **Pick the official image.** When you search (for example `mysql`), several results appear. Choose the one with the **Docker Official Image** badge. A very high download count (about one billion pulls for MySQL) is another good sign.

**Pricing:** Docker has four plans. The free **Docker Personal** plan includes **unlimited public repositories**, which is enough for this course. Real companies often pay for a plan with **private** repositories.

### Step 4: Verify the installation

Make sure Docker Desktop is running, then open a terminal:

```bash
docker version
```

You should see **both** a `Client` block and a `Server` block (see §3). If the server block shows an error, Docker Desktop (the engine) is not running.

---

## 6. 🎯 Key Takeaways

- Microservices bring three new challenges: **deployment**, **portability** and **scalability**. The answer is **containerization**, and the tool is **Docker**.
- **VM** = hypervisor + full guest OS per VM → heavy, slow to start (minutes). **Container** = shared host OS kernel + container engine → light, starts in seconds.
- Containers solve portability because the **runtime and dependencies are inside the image**. You do not install Java again in each environment.
- **Image = blueprint (class). Container = running instance (object).** One image → many containers.
- **Containerization** is the concept (OS-level isolation). **Docker** is the platform that implements it.
- Linux **namespaces** isolate what a container can see. **cgroups** limit what it can use (CPU, memory).
- On macOS/Windows, Docker Desktop runs the **engine inside a lightweight Linux VM**. `docker version` shows a client OS and a Linux server.
- Docker architecture: **client** (CLI/API) → **daemon** on the Docker host (builds images, runs containers) → **registry** (Docker Hub, ECR, ACR, GHCR) to push and pull images.
- Your **Docker Hub username** is the prefix of every image you push, for example `vikas9dev/accounts:s4`.
