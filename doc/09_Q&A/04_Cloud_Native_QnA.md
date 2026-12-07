# Cloud Native Applications & 15-Factor Methodology — Q&A

**Cloud Native Applications & 15-Factor Methodology — Q&A** | Interview questions on cloud native applications and the 12-factor and 15-factor methodologies.

- [1. Cloud Native Basics](#cloud-native-basics)
- [2. 12-Factor vs 15-Factor](#twelve-vs-fifteen-factor)
- [3. Build, Config & Release](#build-config-release)
- [4. Runtime Factors](#runtime-factors)
- [5. Operations & Security](#operations-security)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Cloud Native Basics](#cloud-native-basics) | 4 |
| 2 | [12-Factor vs 15-Factor](#twelve-vs-fifteen-factor) | 3 |
| 3 | [Build, Config & Release](#build-config-release) | 5 |
| 4 | [Runtime Factors](#runtime-factors) | 5 |
| 5 | [Operations & Security](#operations-security) | 5 |
| | **Total** | **22** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [Cloud native applications](../02_containers_and_cloud_native/05_cloud_native_and_15_factor/01_Cloud_Native_Applications.md)

---

<a id="cloud-native-basics"></a>

## 1. Cloud Native Basics

1. **☁️ What is a cloud native application? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Simple definition (for a non-technical person):** cloud native applications are **designed and developed for the cloud**. They use cloud computing principles and take full advantage of cloud services. They run in **any** cloud and use its strengths:

- **Scalability** — handle more load by adding more resources.
- **Elasticity** — grow and shrink with the load.
- **Flexibility** — change and move easily.

**Official definition (for a technical person)** — from the **Cloud Native Computing Foundation (CNCF)**:

| Part of the CNCF definition | What it means |
|---|---|
| Build and run scalable apps in modern, dynamic environments: **public, private and hybrid clouds** | The app works in your own data center, in AWS / GCP / Azure, or in a mix. |
| **Containers, service meshes, microservices, immutable infrastructure, declarative APIs** | The technologies that make it possible. The app runs on any cloud, so there is **no vendor lock-in**. |
| **Loosely coupled** systems that are **resilient, manageable and observable** | Resilient = survives failures. Manageable = easy to manage. Observable = you can see how it works and spot problems. |
| With robust automation, make high-impact changes **frequently and predictably with minimal toil** | Teams ship small changes fast, with fewer defects, because the parts are loosely coupled and easy to test. |

🎯 **Interview Tip:** First check who is asking. For a non-technical person, give the simple definition. For a technical person, give the CNCF definition and name its five technologies.

---

</details>

---

2. **🧩 What are the main characteristics of a cloud native application? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

If an app shows these six characteristics, you can treat it as cloud native:

| # | Characteristic | What it means |
|---|---|---|
| 1 | **Microservices** | Small, loosely coupled services. Each one is built, deployed and scaled on its own. |
| 2 | **Containers** | Apps are packaged as containers (for example Docker). The same container works the same way on a laptop, AWS, GCP or Azure. |
| 3 | **Scalability and elasticity** | Services scale **horizontally** — add more instances. Kubernetes can do this automatically. |
| 4 | **DevOps practices** | Dev and ops work together, with CI, continuous delivery and automated deployment pipelines. |
| 5 | **Resilience and fault tolerance** | The app survives failures through distributed architecture, load balancing and automated recovery. |
| 6 | **Cloud native services** | The app uses services that the cloud provider runs and monitors, so the team spends more time on business logic. |

Two examples of resilience:

- **Many locations:** one location goes down (power cut, network problem). The service keeps working from the other locations.
- **Self-healing:** one instance stops working. Kubernetes shuts it down and starts a new one automatically.

---

</details>

---

3. **🔀 Are microservices and cloud native the same thing? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**No.** Cloud native is the **broader topic**. Microservices are **one important part** of it.

A cloud native app also needs containers, scalability and elasticity, DevOps practices, resilience and cloud native services. So an app split into microservices is not cloud native by default. For example, microservices that need an external Tomcat, keep state in memory and are deployed by hand miss several cloud native characteristics.

🧠 **In Simple Words:** microservices describe **how you split** the app. Cloud native describes **how the whole app is built, shipped and run** in the cloud.

---

</details>

---

4. **⚖️ How is a cloud native application different from a traditional enterprise application? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Area | ☁️ Cloud native | 🏢 Traditional enterprise |
|---|---|---|
| **Behaviour** | ✅ **Predictable** — logic is split into loosely coupled services, so you quickly find where an error happens | ❌️ **Unpredictable** — all logic sits together; finding an error can mean debugging the whole code base |
| **Operating system** | ✅ **OS abstraction** — containers hide the OS | ❌️ **OS dependent** |
| **Capacity** | ✅ **Right-sized and independent** — each service has the capacity it needs | ❌️ **Oversized** — one large code base whose parts depend on each other |
| **Delivery** | ✅ **Continuous delivery** with DevOps and automation; supports Agile | ❌️ **Waterfall development**; does not support Agile |
| **Recovery and scaling** | ✅ **Rapid recovery, automated scaling** — Kubernetes replaces broken instances and scales with traffic | ❌️ **Slow recovery, manual scaling** — no containers, so Kubernetes cannot help |

🎯 **Interview Tip:** Remember the five areas as **behaviour, OS, capacity, delivery, recovery**.

---

</details>

---

<a id="twelve-vs-fifteen-factor"></a>

## 2. 12-Factor vs 15-Factor

1. **🧭 Why do the 12-factor and 15-factor methodologies exist? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

They answer the question: **"How do I build a good cloud native application?"** They are guiding principles that come from years of real experience. An app that follows them gets:

| Benefit | What it means |
|---|---|
| **Ready for any cloud** | Deploy on any cloud platform without changes |
| **Scalability and elasticity** | Grows and shrinks with the load |
| **Portability** | Runs on different systems and environments without problems |
| **Continuous deployment and agility** | Ship changes often and quickly |

⚠️ If an app ignores these standards, it will run into problems. You should not call it a cloud native application.

---

</details>

---

2. **📜 What is the difference between the 12-factor and the 15-factor methodology? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | 12-factor app | 15-factor app |
|---|---|---|
| **Who** | The engineering team at **Heroku** | **Kevin Hoffman** |
| **When / where** | **2012**, published at `12factor.net` | His book ***Beyond the Twelve-Factor App*** |
| **What** | 12 principles for cloud native apps | Revised the original 12 and **added 3 new ones** |
| **Status today** | Still the best-known name. Some parts are dated | An extended version. The name is less known, but its 3 new factors are standard practice |

The **three new factors** are:

1. **API first**
2. **Telemetry**
3. **Authentication and authorization**

Why the update was needed: technology changes every day, so some areas needed a fresh look. The goal is apps that do not only *function* in the cloud, but *thrive* there.

🎯 **Interview Tip:** Say "Heroku, 2012" and "Kevin Hoffman, *Beyond the Twelve-Factor App*", then name the three new factors. That covers the whole question in two sentences.

---

</details>

---

3. **📋 Can you list all 15 factors? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| # | 15-factor name | One-line rule |
|---|---|---|
| 1 | One codebase, one application | Each service has its own code base, built only once |
| 2 | API first 🆕 | Design business logic as APIs from day one |
| 3 | Dependency management | Declare all dependencies in one manifest; a tool downloads them |
| 4 | Design, build, release, run | Four separate stages; builds and releases are immutable, with unique IDs |
| 5 | Configuration, credentials and code | Keep per-environment config and secrets out of the code |
| 6 | Logs | Write logs to stdout; an aggregator stores and searches them |
| 7 | Disposability | Start fast, shut down gracefully |
| 8 | Backing services | Databases, brokers and caches are attached resources, swapped by config |
| 9 | Environment parity | Keep all environments alike; close the time, people and tools gaps |
| 10 | Administrative processes | Admin tasks run as isolated, versioned processes in every environment |
| 11 | Port binding | Embed the server; expose the service on its own port |
| 12 | Stateless processes | No state in the instance; store it in a backing service |
| 13 | Concurrency | Handle many requests in parallel; scale out, not up |
| 14 | Telemetry 🆕 | Send logs, metrics, traces, health and events to one central place |
| 15 | Authentication and authorization 🆕 | Zero trust: check who the caller is and what it may do, on every call |

💡 Some original names changed: "Build, release, run" became "Design, build, release, run", "Config" became "Configuration, credentials and code", "Dev/prod parity" became "Environment parity", and "Processes" became "Stateless processes".

---

</details>

---

<a id="build-config-release"></a>

## 3. Build, Config & Release

1. **🏗️ What does "one codebase, one application" mean, and why build only once? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- There is a **one-to-one** link between an application and its code base. Each microservice has its **own** Git repository.
- **Shared code** is managed separately — as a **library**, or as a separate service that works as a backing service.
- **Build the code base only once.** Use that one artifact (for example a Docker image) in every environment.
- Config that changes per environment stays **outside** the code base and is injected at deploy time.

**Why build once?** With hundreds of microservices, building one package per environment (dev, test, prod) for each service creates a huge amount of work. It also means the thing you tested is not the thing you ship.

```mermaid
flowchart LR
    CB["Factor 1<br/>One codebase"]
    BLD["Factor 4<br/>Build once<br/>(immutable image)"]
    CFG["Factor 5<br/>Config per env"]
    DEV["Dev"]
    QA["Test"]
    PRD["Prod"]
    CB --> BLD
    BLD --> DEV
    BLD --> QA
    BLD --> PRD
    CFG -.-> DEV
    CFG -.-> QA
    CFG -.-> PRD
    classDef code fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef build fill:#0891B2,stroke:#0891B2,color:#fff
    classDef cfg fill:#D97706,stroke:#D97706,color:#fff
    classDef env fill:#059669,stroke:#059669,color:#fff
    class CB code
    class BLD build
    class CFG cfg
    class DEV,QA,PRD env
```

🎯 **Interview Tip:** Factors 1, 4 and 5 work together: **one code base → build once → inject config per environment.**

---

</details>

---

2. **🔌 What does "API first" mean? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Think "API first" right from the **design stage**. Put as much business logic as possible behind APIs.

Why it helps:

- Other services can call your logic, so your service can act as a **backing service** for them.
- Different teams can work on different APIs **at the same time**.
- The deployment pipeline can run **integration tests** against other systems, and deploy only if they pass.
- You can change the code **behind** the API without breaking the teams that use it.

**Example:** the loans team changes how it stores loan data. The REST contract stays the same, so the accounts team changes nothing.

---

</details>

---

3. **📦 What does the dependency management factor say? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- Declare **all** dependencies explicitly in **one manifest file** (for example `pom.xml`).
- A **dependency manager** downloads them from a central repository.
- At packaging time, all libraries go into **one artifact**.

How Maven does it:

1. You list the dependency in `pom.xml`. No manual download.
2. Maven checks the **local** Maven repository.
3. If the JAR is not there, Maven downloads it from **Maven Central** into the local repository.
4. At build time, Spring Boot packs all JARs into **one fat JAR**, which then goes into the Docker image.

The old way — downloading JARs by hand and adding them to the classpath — does not work with 100 microservices.

---

</details>

---

4. **🚦 Explain the "design, build, release, run" factor. 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Code moves to production through **four separate stages**:

| Stage | What happens |
|---|---|
| **Design** | Choose technologies, dependencies and tools. Includes development and unit testing. |
| **Build** | Compile and package the code with its dependencies into an **immutable** artifact with a **unique ID** (`1.0`, `2.0`). Nobody edits it by hand. |
| **Release** | Combine the build with the **config for one environment**. The result is an **immutable release** with its own ID (for example `6.1.5`, or a timestamp). Store releases centrally, so **rollback** is easy. |
| **Run** | Run one specific release in the target environment. |

Rules:

- Keep the stages **strictly separate**.
- **No code changes at runtime.** A change after the build creates a mismatch with the build.
- The same build and release always give the **same behaviour**, so problems are easy to reproduce.

**Example:** release `6.1.5` = build `s4` + production config. If `6.1.5` fails, you roll back by running release `6.1.4` again.

---

</details>

---

5. **🔐 How should configuration and credentials be handled in a cloud native app? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- **Configuration** = anything that may change between deployments (environments): database properties, messaging properties, third-party API credentials, feature flags.
- Many of these are **confidential** — the database username and password are secret and differ in dev, QA and production.
- **Never** put such config inside the code. You must be able to change config **without rebuilding** the app.
- Keep config in a separate place, and do not expose secrets there.
- **Default** config may stay inside the application.

**Example:** one code base → one Docker image → at deploy time, inject dev config into dev, test config into test and production config into production.

⚠️ If config sits inside the code, you need a **new Docker image for every environment**. That breaks this factor and also factor 1 (build once).

💡 In Spring Boot, the usual tool for this is **Spring Cloud Config Server**, which moves per-environment config out of the services.

---

</details>

---

<a id="runtime-factors"></a>

## 4. Runtime Factors

1. **📜 How should a cloud native app handle logs? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- In a monolith, the app writes logs to a **file** on the server. With 100 microservices, you cannot search 100 servers one by one.
- So log routing and storage are **not the app's job**. The app writes logs to **standard output (stdout)** as a **stream of events** in time order.
- An external **log aggregator** collects, stores and rotates the logs, and gives one UI to search them.

**Example:** a customer reports an error. The developer searches the aggregator UI once, instead of logging in to each server.

🧠 **In Simple Words:** the app just "speaks" to stdout. Someone else records and files what it says.

---

</details>

---

2. **♻️ What is disposability, and what is a graceful shutdown? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A monolith must always be running. In the cloud, apps are **ephemeral** (short-lived). If an instance stops responding, a platform like **Kubernetes** kills it and starts a new one. Under high load, it starts extra instances.

**Disposability** = instances can be started or stopped whenever needed. This needs two things:

| Need | Why |
|---|---|
| **Fast startup** | New instances must be ready quickly. This gives elasticity, robustness and resilience. |
| **Graceful shutdown** | Stop taking **new** requests, **finish** the requests in progress, then exit. A worker process returns pending jobs to its queue before it exits. |

**Example:** Spring Boot in a Docker container starts or stops in **seconds**. A monolith on a virtual machine can take **10 to 15 minutes**.

---

</details>

---

3. **🔗 What are backing services, and what does "attached resource" mean? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Backing services** are external resources the app depends on: databases, SMTP servers, FTP servers, caching systems, message brokers.

Treat them as **attached resources**:

- You can change or replace them **without changing the code**.
- The link is made through **resource binding** — the URL, username and password come from **external config**.
- You do not rebuild the Docker image to switch databases. You only give it new connection details.

**Example:** the app moves from a local database to an AWS database by changing only the URL and credentials (in Spring Boot: `spring.datasource.url`, `username`, `password`).

---

</details>

---

4. **🚪 What is port binding? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- A cloud native app is **self-contained**. It does not need an external server in the environment.
- A traditional Java web app is deployed by hand into a server such as **Tomcat, Jetty or Undertow**, and often **many apps share one server**.
- A cloud native app carries its server **as a dependency** (an embedded server). Each app has its own server.
- The app exposes its service through a **port**. Other services call it there, so it can act as a backing service.

**Example:** `docker run -p 8080:8080 vikas9dev/accounts:s4` maps the container port to a host port. Clients then reach the service on port 8080.

⚠️ Never build a cloud native app that needs an external Tomcat server. You would have to manage that server by hand everywhere the app runs.

---

</details>

---

5. **⚙️ What is the difference between stateless processes and concurrency? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

They are two separate factors. You need **both** for real scalability.

| | Stateless processes (factor 12) | Concurrency (factor 13) |
|---|---|---|
| **Question it answers** | Can I add or remove instances safely? | Can each instance serve many users at once? |
| **Rule** | **Shared-nothing** — instances keep no data. User, session and cache data go to a **backing service** (a database, Redis). | Each instance processes many requests **in parallel** — on the JVM, with **thread pools**. |
| **If you break it** | Data is **lost** when an instance stops, and instances disagree. | Ten instances handle only ten requests, one by one. |

Concurrency also says: prefer **horizontal** scaling over vertical scaling.

| Scaling type | How | Limit |
|---|---|---|
| **Vertical** (scale up) | More RAM and CPU on one machine | Stops at the machine's maximum |
| **Horizontal** (scale out) | More machines or containers with the same setup | **No limit** |

Processes are also grouped by **type**: **web processes** handle HTTP requests, **worker processes** run background jobs. You scale each type on its own.

**Example:** accounts instance 2 shuts down. A new instance starts and reads everything from the database, so no data is lost. During a sale, you run more web instances of a payment service, but the nightly report worker stays at one.

🎯 **Interview Tip:** Say "**stateless + concurrency + horizontal scaling** together give real scalability."

---

</details>

---

<a id="operations-security"></a>

## 5. Operations & Security

1. **🪞 What is environment parity, and which gaps does it close? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Keep all environments **as similar as possible**, and avoid costly shortcuts. If the environments look alike, the app behaves alike. The factor closes three gaps:

| Gap | Problem | Fix |
|---|---|---|
| **Time gap** | A code change takes a long time to reach production | Automation: **CI/CD pipelines** and continuous deployment |
| **People gap** | Developers build the app; operators deploy it | **DevOps** culture: "**you build it, you run it**" |
| **Tools gap** | Backing services differ between environments | Use the **same type and same version** of each backing service everywhere |

**Example (tools gap):** a developer uses **H2** locally, but production uses **PostgreSQL**. Code written and tested against H2 may not work on PostgreSQL. This is **not recommended**.

---

</details>

---

2. **🛠️ How should administrative processes be handled? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Admin tasks are things like **database migrations**, **batch jobs** that clean or update data, and other maintenance work.

- Treat each task as an **isolated process**, like the app's own process.
- Keep the task code in **version control**. Package it with the app and run it in the **same environment**.
- Run the tasks in **every** environment. Skipping them in dev or QA to save time can cause surprises in production.
- **Best option:** run each task as an **independent microservice**. It runs once, and then you discard it. The main service stays free of admin code.
- **Other option:** build the task into the app and trigger it through a special endpoint. The independent service is better.

**Example:** a one-time job that fixes old loan records runs as its own small service. When it finishes, you delete it.

---

</details>

---

3. **🛰️ What is telemetry, and how is it different from logs? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

With many containers, services and servers, you need **observability** — accurate and complete data from **every** component, in **one place**. Telemetry is how you get it.

**Logs are only one part of telemetry:**

| Telemetry data | Used for |
|---|---|
| **Logs** | Troubleshooting |
| **Metrics** | Measuring performance |
| **Traces** | Following a request across services |
| **Health status** | Checking that the system is well |
| **Events** | Capturing important moments |

Kevin Hoffman compares cloud native apps to **space probes**. Space agencies such as NASA and ISRO monitor and control probes from far away using telemetry. We must monitor and control our apps remotely in the same way.

**Example:** a dashboard shows one service's error rate rising (metrics). A trace then shows which downstream call is slow (traces). The logs of that service show the exact error (logs).

🧠 **In Simple Words:** logs tell you **what happened** inside one service. Telemetry tells you **how the whole system is doing**.

---

</details>

---

4. **🔑 What is the difference between authentication and authorization? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Authentication | Authorization |
|---|---|---|
| **Question** | **Who** is this user? | **What** is this user allowed to do? |
| **When** | First (for example, username and password) | After authentication |

**Example:** a user logs in (authentication). The system then checks whether this user may close an account (authorization).

The 15-factor rule:

- Follow a **zero-trust** approach. **Every** call inside the microservice network must follow security standards.
- The platform team handles HTTPS, SSL certificates and firewalls. **Authentication and authorization are the developer's job.**

💡 In this course, the APIs are secured later with **OAuth 2.1** and **OpenID Connect**.

---

</details>

---

5. **✅ How do the accounts, loans and cards services follow (or not yet follow) the 15 factors? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| # | Factor | Status | Today |
|---|---|---|---|
| 1 | One codebase | 🟡 Partly | All three live in **one** Git repository, only for easy learning. Each is built once into one image (`vikas9dev/<service>:s4`). |
| 2 | API first | ✅ Yes | Every operation is a **REST API**, documented with `springdoc-openapi`. |
| 3 | Dependency management | ✅ Yes | Each service has its own `pom.xml` (Spring Boot 3.5.16, Java 25); Maven builds one fat JAR. |
| 4 | Design, build, release, run | 🟡 Partly | Build creates an immutable, tagged image (`s4`) and Docker Compose runs it. The release stage (build + per-environment config) comes later. |
| 5 | Configuration, credentials and code | 🟡 Partly | `application.yml` holds H2 settings as a **default**. Spring Cloud Config Server comes later. |
| 6 | Logs | 🟡 Partly | Logs go to stdout (`docker logs <container>`). A log aggregator comes later. |
| 7 | Disposability | 🟡 Partly | Docker containers start in seconds. Kubernetes comes later. |
| 8 | Backing services | ✅ Yes | The database is found only through `spring.datasource.url`, `username` and `password`. |
| 9 | Environment parity | ❌️ Not yet | In-memory **H2** — exactly the tools-gap shortcut. MySQL comes later. |
| 10 | Administrative processes | ✅ Yes | A version-controlled `schema.sql` is packaged with each service and runs at startup in every environment. |
| 11 | Port binding | ✅ Yes | Embedded Tomcat; accounts **8080**, loans **8090**, cards **9000**, mapped in `compose.yml`. |
| 12 | Stateless processes | 🟡 Partly | No session in memory, but the in-memory H2 lives **inside** each instance — data is lost on restart. |
| 13 | Concurrency | 🟡 Partly | Embedded Tomcat uses a thread pool. Horizontal scaling with Kubernetes comes later. |
| 14 | Telemetry | 🟡 Partly | `spring-boot-starter-actuator` gives a health endpoint. Central logs, metrics and traces come later. |
| 15 | Authentication and authorization | ❌️ Not yet | No security yet. OAuth 2.1 and OpenID Connect come later. |

🎯 **Interview Tip:** Be honest about the gaps. Saying "factor 9 is broken because we use H2 locally, and we plan to move to a real database" shows you understand the factor better than claiming you follow all 15.

---

</details>

---
