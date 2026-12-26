# Docker — Q&A

**Docker — Q&A** | Interview questions on containers, Docker architecture, building images (Dockerfile, Buildpacks, Jib), registries and Docker Compose.

- [1. Containers vs VMs](#containers-vs-vms)
- [2. Docker Architecture & Images](#docker-architecture-images)
- [3. Building Images — Dockerfile](#building-images-dockerfile)
- [4. Buildpacks & Jib](#buildpacks-jib)
- [5. Running Containers & Ports](#running-containers-ports)
- [6. Registries & Docker Hub](#registries-docker-hub)
- [7. Docker Compose](#docker-compose)
- [8. Commands & Troubleshooting](#commands-troubleshooting)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Containers vs VMs](#containers-vs-vms) | 5 |
| 2 | [Docker Architecture & Images](#docker-architecture-images) | 5 |
| 3 | [Building Images — Dockerfile](#building-images-dockerfile) | 5 |
| 4 | [Buildpacks & Jib](#buildpacks-jib) | 6 |
| 5 | [Running Containers & Ports](#running-containers-ports) | 3 |
| 6 | [Registries & Docker Hub](#registries-docker-hub) | 3 |
| 7 | [Docker Compose](#docker-compose) | 4 |
| 8 | [Commands & Troubleshooting](#commands-troubleshooting) | 3 |
| | **Total** | **34** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [Docker](../02_containers_and_cloud_native/04_docker/01_introduction.md)

---

<a id="containers-vs-vms"></a>

## 1. Containers vs VMs

1. **🚧 Which three challenges do microservices bring, and how does Docker solve them? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A monolith has one JAR, WAR or EAR file. A microservice system may have dozens or hundreds of services. This creates three challenges:

| Challenge | The question | How containers help |
|---|---|---|
| **Deployment** | How do we deploy many small services with less effort and cost? | Many containers share one server. We do not need 100 servers for 100 services. |
| **Portability** | How do we move services across environments (Dev → QA → Pre-prod → Prod) with less setup? | The JDK, libraries and settings are **inside the image**. You do not install Java again in each environment. |
| **Scalability** | How do we scale one service up or down quickly? | A new container starts in **seconds**, not minutes. |

The answer is **containerization**: package the app **together with its runtime and dependencies** into a container. Docker is the tool that does it.

🧠 **In Simple Words:** Think of a cargo ship. Goods travel in containers. Containers stack well (good use of space) and keep each type of goods separate (isolation). Docker does the same for services.

---

</details>

---

2. **🖥️ What is the difference between a virtual machine and a container? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Virtual machine | Container |
|---|---|---|
| Layer below the app | **Hypervisor** on the physical server | **Container engine** (Docker) on the host OS |
| Operating system | Each VM has its **own guest OS** | All containers **share the host OS kernel** |
| What is virtualized | The **hardware** | Only the **process** (OS-level isolation) |
| Size | Large (a full OS per VM) | Small (app + its libraries only) |
| Start / restart time | **Minutes** | **Seconds** |
| Isolation | Strong — a separate OS | Process-level — each container has its own dependencies and network settings |

Stack, bottom to top:

- **VM:** physical server → hypervisor → guest OS (per VM) → bins/libs → app
- **Container:** physical server → host OS (shared) → Docker → bins/libs (per container) → app

🎯 **Interview Tip:** One line answer: *"A VM virtualizes the hardware and carries a full guest OS. A container shares the host OS kernel and isolates only the process. So containers are much lighter and start in seconds."*

---

</details>

---

3. **🧳 Why not deploy one VM per microservice, or put all services in one VM? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Both options have problems.

| Option | Problem |
|---|---|
| **One VM per service** | **Cost and complexity.** 100 services means 100 VMs. A VM is too big a unit for one small service, so the cloud bill goes up. |
| **One VM per service** | **Slow scaling.** To go from 1 to 3 instances, you create VMs, install the OS and libraries, then deploy. This takes minutes. The traffic spike may be over by then. |
| **All services in one VM** | **Dependency conflicts.** cards may need Java 21, loans Java 25, another service Python. They clash. |
| **All services in one VM** | **Shared failure.** A VM restart takes down accounts, loans and cards together. |

Containers fix all four. Many containers run on one host, each with its own isolated dependencies, and each starts in seconds.

---

</details>

---

4. **🧱 How do containers get isolation if they share one kernel? (namespaces vs cgroups) 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Two Linux kernel features make it safe:

| Feature | Job | What it controls |
|---|---|---|
| **Namespaces** | **Isolation** — what a container can **see** | Each container gets its own process (PID), network, mount (file system), IPC and user namespaces. A process sees only the resources in its own namespaces. |
| **cgroups** (control groups) | **Resource management** — how much a container can **use** | Limits CPU, memory, disk I/O and network bandwidth. One container cannot eat all the resources and starve the others. |

🧠 **In Simple Words:** Namespaces = **walls** (you cannot see your neighbour). cgroups = **quotas** (you cannot use more than your share).

💡 The `deploy.resources.limits.memory: 700M` setting in our Docker Compose file is enforced by cgroups.

---

</details>

---

5. **🍎 Namespaces and cgroups are Linux features. How does Docker run on macOS or Windows? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Host OS | What happens |
|---|---|
| **Linux** | Docker uses the Linux kernel directly. No extra layer. |
| **macOS / Windows** | **Docker Desktop** installs the Docker **client** on your OS. It runs the Docker **engine** (daemon) inside a **lightweight Linux VM**. |

So the CLI on your Mac talks to a Docker server on a different (virtual) Linux machine. You can see this with `docker version`:

```text
Client:
 OS/Arch:           darwin/arm64     <- the CLI on your Mac
Server: Docker Desktop
 Engine:
  OS/Arch:          linux/arm64      <- the engine runs in a Linux VM
```

⚠️ If the `Server` block shows an error, the Docker engine is not running. Commands that need the engine will fail.

---

</details>

---

<a id="docker-architecture-images"></a>

## 2. Docker Architecture & Images

1. **📦 What is the difference between a Docker image and a container? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Term | Meaning |
|---|---|
| **Image** | A reusable, read-only **blueprint**: code + libraries + file system + settings. It does nothing on its own. |
| **Container** | A **running instance** created from an image. One image can create any number of containers. |

🧠 **In Simple Words:** Image vs container = **class vs object**. A Java class is a blueprint, and you create many objects from it. An image is a blueprint, and you create many containers from it.

Example: we ran two containers (`accounts-8080` and `accounts-8081`) from one image, `vikas9dev/accounts:s4`.

---

</details>

---

2. **🏷️ What is the difference between containerization and Docker? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Term | What it is |
|---|---|
| **Containerization** | The **concept** — an OS-level virtualization and isolation technique. Many containers run on the same host OS, and each behaves as if it has its own environment. |
| **Docker** | A **platform** that implements it — an open-source tool to build, package and run apps as containers. It also helps automate deployment, scaling and management. |

🎯 **Interview Tip:** *"VMs virtualize hardware. Containers give OS-level isolation. Containerization is the concept. Docker is one platform that implements it."*

---

</details>

---

3. **🏗️ Explain the Docker architecture. 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Docker has three main parts:

| Part | What it does |
|---|---|
| **Docker client** | How we talk to Docker. The **CLI** (`docker build`, `docker pull`, `docker run`) is the common way. Apps can also use the **Docker API**. |
| **Docker host** | Runs the **Docker daemon** (`dockerd`). The daemon does the real work: it **builds images**, **runs containers** and **manages** both. "Host" can be your own laptop. |
| **Docker registry** | Stores images so you can **push** once and **pull** anywhere. Public: **Docker Hub**. Private / cloud: GHCR, Amazon ECR, Google Artifact Registry, Azure ACR. |

The client never builds or runs anything itself. It only sends instructions to the daemon.

---

</details>

---

4. **▶️ What happens when you run `docker run vikas9dev/accounts:s4`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```mermaid
flowchart LR
    C["Docker client<br/>docker run ..."] -->|"1. instruction"| D["Docker daemon<br/>(Docker host)"]
    D -->|"2. image local?<br/>no: pull"| R["Registry<br/>(Docker Hub)"]
    R -->|"3. image"| D
    D -->|"4. create + start"| K["Running<br/>container"]

    classDef client fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef daemon fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef reg fill:#D97706,stroke:#D97706,color:#fff
    classDef run fill:#059669,stroke:#059669,color:#fff
    class C client
    class D daemon
    class R reg
    class K run
```

1. The **client** sends the instruction "run this image" to the daemon.
2. The **daemon** checks if the image is already on the host. If yes, it uses it.
3. If not, the daemon **pulls** the image from a registry (Docker Hub by default).
4. The daemon **creates a new container** from the image and **starts** it. The `ENTRYPOINT` (`java -jar ...`) runs, and the app is ready.

💡 The same idea gives you MySQL, Redis or RabbitMQ with one command, without a manual install:

```bash
docker run -d --name mysql -e MYSQL_ROOT_PASSWORD=root -p 3306:3306 mysql
```

---

</details>

---

5. **🧅 What are image layers, and why do they help? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

An image is not one big file. It is a **stack of layers**:

- The base image brings its own layers (OS + Java).
- Each Dockerfile instruction, like `COPY`, adds a layer on top.

**Why this helps:** if the loans or cards image uses the **same base image**, Docker does not download it again. It **reuses** the base layers it already has. This saves disk space and makes builds faster.

You can see the layers with:

```bash
docker image inspect vikas9dev/accounts:s4
docker history vikas9dev/accounts:s4
```

`inspect` lists them under `RootFS.Layers`. `history` shows each layer and its size, which helps you find what makes an image large.

---

</details>

---

<a id="building-images-dockerfile"></a>

## 3. Building Images — Dockerfile

1. **🧭 What are the ways to build a Docker image for a Spring Boot app? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Three common ways. The course uses one per microservice:

| Approach | Microservice | Needs a Dockerfile? | Main idea |
|---|---|---|---|
| **Dockerfile** | accounts | ✅ Yes | You write every instruction yourself. Most explicit. |
| **Cloud Native Buildpacks** | loans | ❌️ No | One Maven command (`mvn spring-boot:build-image`). Best practices are built in. |
| **Google Jib** | cards | ❌️ No | A Maven plugin for **Java** apps (`mvn compile jib:dockerBuild`). |

The Dockerfile flow is: **source → JAR (`mvn clean package`) → image (`docker build`) → container (`docker run`)**.

---

</details>

---

2. **🫙 What is inside a Spring Boot executable (fat) JAR, and what is not? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Inside the JAR | Not inside the JAR |
|---|---|
| Our application classes | The **Java runtime** (JRE / JDK) |
| Spring Boot libraries and other dependencies | |
| The embedded Tomcat server | |

So the JAR alone cannot run on a machine without Java. In Docker, the **base image** (`FROM`) provides the Java runtime, and the JAR is copied on top.

💡 We do not install Maven inside the image. The container runs the already-built JAR with `java -jar`.

---

</details>

---

3. **📝 Explain each instruction in this Dockerfile. 🔥**

```dockerfile
FROM eclipse-temurin:25-jre
COPY target/accounts-0.0.1-SNAPSHOT.jar accounts-0.0.1-SNAPSHOT.jar
ENTRYPOINT [ "java", "-jar", "/accounts-0.0.1-SNAPSHOT.jar" ]
```

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Instruction | What it does |
|---|---|
| `FROM` | Sets the **base image**. Our image starts on top of an image that already has the Java 25 runtime (JRE). |
| `COPY` | Copies a file **from the build context** (the `accounts` folder) **into the image**. First part = source on our machine. Second part = destination in the image (the root `/`). |
| `ENTRYPOINT` | Sets the command that runs **when a container starts**. The path is `/accounts-…jar` because `COPY` put the JAR at the image root, not in `target/`. |

So the image has the two things the app needs: a **Java runtime** (from `FROM`) and the **app code** (from `COPY`).

💡 The JSON array form of `ENTRYPOINT` is the **exec form**. Docker runs the command directly, without a shell.

⚠️ The base image's Java version must be the same as, or newer than, the version the JAR was compiled for (25 here). Avoid the deprecated `openjdk` image. A JRE image is enough, because the app is already compiled.

⚠️ `MAINTAINER` is deprecated. Use `LABEL` for metadata.

---

</details>

---

4. **🔨 In `docker build -t vikas9dev/accounts:s4 .`, what do the username and the `.` mean? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Part | Meaning |
|---|---|
| `-t` | Gives the image a name and a **tag**. |
| `vikas9dev` | The Docker Hub **username** (namespace). |
| `accounts` | The image name. |
| `s4` | The tag ("section 4"). A tag is just a label to tell images apart. It does not have to be a version. |
| `.` | The **build context** — the current folder. `COPY` looks for `target/accounts-0.0.1-SNAPSHOT.jar` inside it. |

**Why the username?** Docker builds the image without it. But then you **cannot easily push** it to Docker Hub. So always put your username in the image name.

Because no registry is given, Docker names the image `docker.io/vikas9dev/accounts:s4` (Docker Hub is the default).

💡 `docker build` looks for a file named exactly `Dockerfile` (no extension). For another name, use `-f <file>`.

---

</details>

---

5. **🧗 What are the disadvantages of the Dockerfile approach? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Challenge | Details |
|---|---|
| **You must learn Docker well** | A real, optimized Dockerfile needs multi-stage builds, layers, caching and security. Why should an app developer be a Docker expert? |
| **You must follow best practices yourself** | Keep images small, use layer caching for faster builds, scan images for known vulnerabilities. A Dockerfile that "works" is not enough. |
| **It does not scale to many services** | 50 or 100 services need 50 or 100 Dockerfiles. Each must stay consistent and up to date as Java versions and base images change. |

**The alternative:** Buildpacks and Jib build images with almost no Docker-specific setup.

---

</details>

---

<a id="buildpacks-jib"></a>

## 4. Buildpacks & Jib

1. **🧱 What are Cloud Native Buildpacks, and how are they related to Paketo? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Buildpacks** turn your **source code** into a **container image** with no Dockerfile. The image runs on any OCI-compatible runtime (OCI = Open Container Initiative).

- **Heroku** created the first Buildpacks in **2011**. **Pivotal + Heroku** then started the **Cloud Native Buildpacks** project. It is now part of the **CNCF**.
- The goal: put container best practices into one standard, so each developer does not write them again.

| Name | What it is |
|---|---|
| **Cloud Native Buildpacks** | The **ecosystem and specification** |
| **Paketo Buildpacks** | One **implementation** of it. Spring Boot uses Paketo by default. Supports Java, Go, Node.js, Python, Ruby, PHP and more. |

What you get for free: **layering**, **caching**, **reproducibility** and **security practices**.

---

</details>

---

2. **🏦 How do you build an image with Buildpacks, and why is the first build slow? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Step 1** — add the image name to the existing `spring-boot-maven-plugin`:

```xml
<configuration>
    <image>
        <name>vikas9dev/${project.artifactId}:s4</name>
    </image>
</configuration>
```

**Step 2** — run one command:

```bash
mvn spring-boot:build-image
```

**Step 3** — run it:

```bash
docker run -d -p 8090:8090 vikas9dev/loans:s4
```

No Dockerfile and no `mvn clean package` first.

**Why is the first run slow?** It downloads the **builder image**, the Paketo Buildpacks and runtime parts. One run took about **58 seconds**. These are downloaded **only once**, so later builds are much faster.

⚠️ **Docker must be running** — the plugin uses the local Docker daemon. On a corporate laptop, a firewall or antivirus can block the downloads.

---

</details>

---

3. **☕ What is Google Jib, and why are its rebuilds fast? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Jib** is an open-source tool from Google. It builds container images **only for Java** apps, with no Dockerfile. It works with Maven and Gradle.

Add the plugin **next to** `spring-boot-maven-plugin` (do not replace it):

```xml
<plugin>
    <groupId>com.google.cloud.tools</groupId>
    <artifactId>jib-maven-plugin</artifactId>
    <version>3.5.2</version>
    <configuration>
        <to>
            <image>vikas9dev/${project.artifactId}:s4</image>
        </to>
    </configuration>
</plugin>
```

⚠️ With Java 25, use **Jib 3.5.x**. Jib 3.4.x cannot read Java 25 class files and picks base images only up to Java 21.

Then build into local Docker (note the capital **B**):

```bash
mvn compile jib:dockerBuild
```

**Why rebuilds are fast:**

- **Layered images** — dependencies and your classes go into **separate layers**.
- **Incremental builds** — when you change only your code, Jib rebuilds only that layer. Unchanged layers are reused.

It also gives **reproducible images**: the same input gives the same image.

---

</details>

---

4. **🚀 What is the difference between `jib:dockerBuild` and `jib:build`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Goal | Needs Docker daemon? | Where the image goes |
|---|---|---|
| `mvn compile jib:dockerBuild` | ✅ Yes | Your **local** Docker (`docker images` shows it) |
| `mvn compile jib:build` | ❌️ **No** | Straight to a **remote registry** (Docker Hub, ECR, ACR, JFrog …). Never stored locally. |

For a private registry, `jib:build` needs **credentials**.

**Why it matters:** a CI/CD pipeline builds the app, builds the image and pushes it. With a Dockerfile or Buildpacks, the pipeline machine needs Docker installed and running. With `jib:build` it does not. This makes the pipeline simpler.

🎯 **Interview Tip:** *"Jib can build and push an image without a Docker daemon. That is useful in CI/CD, where running Docker inside the build agent is extra work."*

---

</details>

---

5. **📊 Compare Dockerfile, Buildpacks and Jib. When is a Dockerfile the right choice? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Dockerfile | Buildpacks | Jib |
|---|---|---|---|
| **Write a Dockerfile?** | ✅ Yes | ❌️ No | ❌️ No |
| **Docker needed to build?** | ✅ Yes | ✅ Yes | `dockerBuild`: yes · `build`: **no** |
| **Languages** | Any | Many | **Java only** |
| **Build speed** | Fast, but run `mvn clean package` first | Slow first run, faster later | Fast; incremental builds |
| **Control** | **Full** | Less | Less |
| **Best practices built in** | ❌️ You apply them | ✅ Yes | ✅ Yes |
| **Maintenance** | One Dockerfile per service | Plugin config only | Plugin config only |

**Pick a Dockerfile** when you need **custom steps**: install an OS package, set a special environment variable, copy extra files, or change the startup. But then **you** handle the base image, layers, caching, security and size — for every service.

🧠 **In Simple Words:** Dockerfile = control. Buildpacks = many languages, standard best practices. Jib = Java, fast, works without Docker.

💡 The course picks **Jib**: faster builds, fewer local resources (no large builder download, works behind firewalls), and all services are Java.

**In real projects:**

- All services in Java, built in CI → **Jib**.
- You need OS-level control → a **multi-stage Dockerfile** (JRE base image, layered JARs, non-root user).
- Many languages, or a platform team → **Buildpacks** (one build for every language, plus **rebasing**: patch the OS layer of many images without rebuilding them).
- The company already has a standard → follow it.

🎯 **Interview Tip:** *"For Java services I would use Jib in CI. It needs no Docker daemon, rebuilds are fast because of layering, and the images are reproducible. If we need OS-level control, I would write a multi-stage Dockerfile with layered JARs and a non-root user. Buildpacks make sense when a platform team builds many languages the same way, mainly because of rebasing."*

<details>
<summary><strong>🤔 Doubt: In the course, the Buildpacks image was the smallest. So does Buildpacks always make smaller images?</strong></summary>

**No.** In the example the sizes were about 452 MB (Dockerfile), 389 MB (Buildpacks) and 424 MB (Jib). But size depends on the base image, the dependencies, the layers, the runtime settings and how the Dockerfile is written. Image size alone is not a good way to compare the three approaches. The **base image** decides most of the size. A multi-stage Dockerfile on a small JRE or distroless base image can be smaller than all three.

---

</details>
<br/>

---

</details>

---

6. **🌐 Your company has 6 Java, 2 Python and 2 Node.js services. Buildpacks or Jib? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Buildpacks.** Its big feature is **multi-language** support. It builds all 10 services the same way. Jib is Java-only, so you would need another tool for the 4 non-Java services. This is why **polyglot** organizations often prefer Buildpacks.

If all services are Java, Jib is a strong choice.

⚠️ The Buildpacks "Features" page shows Jib without some ticks (multi-language, rebasing, modularity…). That page checks only the features the Buildpacks project chose. It does **not** mean Jib is bad. Pick by your real needs, not by counting ticks.

---

</details>

---

<a id="running-containers-ports"></a>

## 5. Running Containers & Ports

1. **🔁 What is the difference between `docker run` and `docker start`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Command | What it does |
|---|---|
| `docker run <image>` | Always **creates a new** container from an image, then starts it. |
| `docker start <container>` | Starts an **existing, stopped** container. It does not create a new one. |

Useful flags for `docker run`:

```bash
docker run -d --name accounts-8080 -p 8080:8080 vikas9dev/accounts:s4
docker logs -f accounts-8080
```

- `-d` = detached (background). Docker prints the container ID and gives your terminal back.
- `--name` = a meaningful name instead of a random one.
- `docker logs -f` follows the logs. `Ctrl + C` stops following, not the container.

<details>
<summary><strong>🤔 Doubt: I stopped a container and it disappeared from `docker ps`. Is it deleted?</strong></summary>

**No.** `docker ps` shows only **running** containers. `docker ps -a` shows **all** containers, running and stopped. The stopped container is still there. You can `docker start` it again, or delete it with `docker rm`.

---

</details>
<br/>

---

</details>

---

2. **🔌 What does `-p 8081:8080` mean? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The syntax is `-p <host-port>:<container-port>`. Port **mapping**, **forwarding** and **publishing** all mean the same thing.

| Side | Who decides it | Here |
|---|---|---|
| **Host port** (before the colon) | You pick any **free** port on your machine | `8081` |
| **Container port** (after the colon) | **The app** decides — the port it listens on (`server.port: 8080`) | `8080` |

So a request to `localhost:8081` reaches the accounts app on port 8080 inside the container.

A container runs in its own isolated network. Without `-p`, your machine **cannot reach** it.

| Command | Result |
|---|---|
| `-p 9090:8080` | ✅ App at `localhost:9090` |
| `-p 8080:9000` | ❌️ No response — the app listens on 8080, not 9000 |
| no `-p` | ❌️ Not reachable from your machine |

---

</details>

---

3. **👯 Can two containers both use port 8080? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**The container port — yes. The host port — no.**

```bash
docker run -d --name accounts-8080 -p 8080:8080 vikas9dev/accounts:s4
docker run -d --name accounts-8081 -p 8081:8080 vikas9dev/accounts:s4
```

- Each container has its own **network namespace**. So container port 8080 can be used by 2 containers, or by 100.
- The **host port** cannot repeat on one host. If both use `-p 8080:8080`, the second one **fails**: host port 8080 is already in use.

This is the basic idea of **horizontal scaling**: run many instances from one image. In production, a load balancer or a container orchestrator spreads the traffic across them.

---

</details>

---

<a id="registries-docker-hub"></a>

## 6. Registries & Docker Hub

1. **🏪 What is a container registry, and why do we need one? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A registry is a **central place to store and share** container images — like GitHub, but for images.

You built and tested an image locally. You should not rebuild it in every environment. Instead, you **push** it once and **pull** it in Dev, QA and Production. The flow is always: **build → push to registry → deploy from registry**.

| Registry | Provider |
|---|---|
| **Docker Hub** | Docker (used in the course) |
| **Amazon ECR** | AWS |
| **Artifact Registry** | Google Cloud |
| **Azure Container Registry** (ACR) | Microsoft Azure |
| **GitHub Container Registry** (GHCR) | GitHub |

Organizations use private registries when their images must not be public. On Docker Hub, a repository is **public** by default.

🎯 **Interview Tip:** In a real project, the **CI/CD pipeline** builds the image and pushes it. Dev, QA and Production pull the **same tagged image**. This is why one image behaves the same everywhere.

---

</details>

---

2. **🏷️ Break down the image name `docker.io/vikas9dev/accounts:s4`. ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The format is `[registry/]username/repository:tag`.

| Part | Meaning |
|---|---|
| `docker.io` | The **registry**. Optional — without it, Docker uses Docker Hub. |
| `vikas9dev` | The Docker Hub **username** (namespace) |
| `accounts` | The **repository** (image) name |
| `s4` | The **tag** — one version or variant of the image |

For another registry, put its host first: `<registry-url>/<username>/<image-name>:<tag>`.

⚠️ You can push only into **your own** namespace. If your username is `john123`, the name must be `john123/accounts:s4`.

💡 If the local image has another name, rename it before the push:

```bash
docker image tag accounts:latest vikas9dev/accounts:s4
```

---

</details>

---

3. **🔄 What is the difference between `docker push` and `docker pull`, and how does Docker know you may push? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Command | Direction |
|---|---|
| `docker image push vikas9dev/accounts:s4` | **From** your machine **to** the registry |
| `docker pull vikas9dev/cards:s4` | **From** the registry **to** your machine |

`docker push` is a short form of `docker image push`.

**Authentication:**

- If you are **signed in to Docker Desktop**, your credentials are saved in the OS keychain (credential store). The CLI uses them.
- If not, the push fails with an authentication error. Run `docker login` first.

Anyone can pull a **public** repository with no login. A **private** one needs an allowed, logged-in user.

---

</details>

---

<a id="docker-compose"></a>

## 7. Docker Compose

1. **🧩 Why do we need Docker Compose? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Three services need three long `docker run` commands — each with ports, memory limits, environment variables and networks. For 30 or 100 services, this does not scale.

**Docker Compose** lets you **define and run many containers from one YAML file**.

| Without Compose | With Compose |
|---|---|
| One long `docker run` per service | All services in one file |
| Settings live in your shell history | Settings live in Git, next to the code |
| Start and stop each container by hand | `docker compose up -d` / `docker compose down` for all |

💡 Use Compose **v2**: `docker compose` (with a space). The old stand-alone tool was `docker-compose` (with a hyphen). Compose finds `compose.yaml`, `compose.yml`, `docker-compose.yaml` or `docker-compose.yml` by itself (this repo uses `compose.yml`). Any other name needs `-f <file>`.

🎯 **Interview Tip:** Call Compose *"infrastructure as code for a local stack"*. All services, ports, limits and networks are in one versioned file. One command brings the whole app up the same way on every machine.

---

</details>

---

2. **🔄 What is the difference between `up` and `start`, and between `stop` and `down`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Command | Creates containers? | Removes containers? |
|---|---|---|
| `docker compose up -d` | ✅ Yes, if missing (recreates them if the config or image changed) | ❌️ No |
| `docker compose start` | ❌️ No — only starts **existing** stopped containers | ❌️ No |
| `docker compose stop` | ❌️ No | ❌️ No — keeps them |
| `docker compose down` | ❌️ No | ✅ Yes — removes containers **and** the Compose network |

🧠 **In Simple Words:**

- **up** = "make sure my services are created and running."
- **start** = "the containers already exist — just start them."
- **stop** = stop, but keep the containers.
- **down** = stop and remove everything Compose created.

⚠️ After `down`, `docker compose start` **fails** — there are no containers left. Use `up -d` instead.

---

</details>

---

3. **🌐 How do services in Docker Compose talk to each other? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Services on the **same network** reach each other by **service name**. Docker gives each service a DNS name equal to its service name. So `accounts` can call `http://loans:8090` — no container IP address needed.

```mermaid
flowchart TB
    F["compose.yml"] -->|"docker compose up -d"| N
    subgraph N["peoplebank network (bridge)"]
        A["accounts<br/>8080 · 700M"]
        L["loans<br/>8090 · 700M"]
        C["cards<br/>9000 · 700M"]
    end
    A <-->|"http://loans:8090"| L
    L <-->|"http://cards:9000"| C

    classDef file fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class F file
    class A,L,C svc
```

In our file, each service lists `networks: - peoplebank`, and the top level defines it:

```yaml
networks:
    peoplebank:
        driver: bridge
```

`bridge` = a private virtual network on one Docker host.

<details>
<summary><strong>🤔 Doubt: Compose creates a default network anyway. Why define peoplebank ourselves?</strong></summary>

- **Clear:** anyone reading the file sees which services can talk to each other.
- **Control:** you choose who joins. A service that does not list `peoplebank` cannot reach the others on that network.

💡 Compose adds the project name in front: with the folder `accounts`, the network is `accounts_peoplebank` (see `docker network ls`).

---

</details>
<br/>

---

</details>

---

4. **🧠 What does `deploy.resources.limits.memory: 700M` do, and why use it? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

It sets the **most memory** the container may use: 700 MB. Linux **cgroups** enforce it.

```yaml
deploy:
    resources:
        limits:
            memory: 700M
```

**Why:** many Java containers on a laptop with 8–16 GB RAM fill memory fast. A limit stops one container from eating all the memory and starving the others.

---

</details>

---

<a id="commands-troubleshooting"></a>

## 8. Commands & Troubleshooting

1. **🛑 What is the difference between `docker stop`, `docker kill` and `docker pause`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Command | What happens | When to use |
|---|---|---|
| `stop` | Docker sends `SIGTERM`. The app gets time to close DB connections and free resources. After the grace period (10 s by default, change it with `-t`), Docker sends `SIGKILL`. | ✅ Normal shutdown |
| `kill` | Docker sends `SIGKILL` at once. No cleanup. | The container hangs and `stop` does not work |
| `pause` | All processes are **frozen** in memory. Nothing is shut down. `unpause` resumes it. | A short freeze |

🎯 **Interview Tip:** Spring Boot handles `SIGTERM` with a graceful shutdown. So `docker stop` lets in-flight requests finish. `docker kill` cuts them off.

---

</details>

---

2. **🧹 What is the difference between `docker image prune` and `docker system prune`? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Command | What it removes |
|---|---|
| `docker container prune` | All **stopped** containers |
| `docker image prune` | **Dangling** images — images with no name or tag |
| `docker image prune -a` | **All** images that no container uses |
| `docker system prune` | Stopped containers, unused networks, dangling images and unused build cache |
| `docker system prune --volumes` | All of the above, **plus** unused volumes |

⚠️ `prune` deletes many objects at once. Read the confirmation prompt. `docker system prune` does **not** delete volumes unless you add `--volumes`.

---

</details>

---

3. **🐚 Why can `docker exec -it <container> sh` fail, and what do you do then? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

`docker exec` runs a command in a container that is **already running**. `-i` keeps stdin open, and `-t` gives a terminal.

It can fail for two reasons:

1. **The container is not running.** `exec` works only on a running container.
2. **The image has no shell.** Very small images (for example, **distroless** images) have no `sh` or `bash`.

What to do instead:

```bash
docker logs -f <container>
docker container inspect <container>
docker exec <container> env
```

- `logs` shows what the app wrote.
- `inspect` shows the config, env, network and IP address.
- `exec <container> env` runs one command the image **does** have, without a shell.

💡 Learn these CLI commands, not only Docker Desktop. Remote Linux servers and CI/CD runners have only the CLI.

---

</details>

---
