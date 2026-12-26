# 12-Factor and 15-Factor Methodology

> 📝 Revision questions for this chapter: [04_Cloud_Native_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/04_Cloud_Native_QnA.md)

## Contents

1. [Why the Methodology Exists](#1--why-the-methodology-exists)
2. [From 12 Factors to 15 Factors](#2--from-12-factors-to-15-factors)
3. [Factors 1 to 5: Code, Build and Config](#3--factors-1-to-5-code-build-and-config)
4. [Factors 6 to 10: Run and Operate](#4--factors-6-to-10-run-and-operate)
5. [Factors 11 to 15: Scale, Observe and Secure](#5--factors-11-to-15-scale-observe-and-secure)
6. [Summary Table](#6--summary-table)
7. [Key Takeaways](#7--key-takeaways)

---

## 1. 🧭 Why the Methodology Exists

People who build cloud native apps or microservices often ask:

- How do I build a **good** cloud native application?
- Are there **guiding principles** I can follow?

Yes. The **12-factor** and **15-factor** methodologies give these principles. They come from years of real experience in building cloud native apps.

When you follow them, your applications get these benefits:

| Benefit | What it means |
|---|---|
| **Ready for any cloud** | You can deploy the app on any cloud platform without changes. |
| **Scalability and elasticity** | The app can grow and shrink with the load. |
| **Portability** | The app runs on different systems and environments without problems. |
| **Continuous deployment and agility** | You can ship changes often and quickly. |

> ⚠️ If an app ignores these standards, it will run into problems. You should not call it a cloud native application.

> 🎯 **Interview Tip:** Interviews rarely ask you to list all 15 factors in order. They ask about the practices: How do you manage config across environments? Why should a service be stateless? How do logs work in Kubernetes? What happens when a pod is killed? Know **why** each factor exists, with one example from our services. Use the list as a checklist.

---

## 2. 📜 From 12 Factors to 15 Factors

| | 12-factor app | 15-factor app |
|---|---|---|
| **Who** | The engineering team at **Heroku** | **Kevin Hoffman** |
| **When / where** | **2012**, published at [12factor.net](https://12factor.net) | His book ***Beyond the Twelve-Factor App*** |
| **What** | 12 development principles for cloud native apps | Revised the original 12 and **added 3 new principles** |
| **Status today** | Still the best-known name. Most engineers have heard of it. Some parts are dated (for example, scaling by processes instead of pods) | An extended version. Fewer people know the name "15-factor", but its 3 new factors are standard practice today |

The book's own description explains why it was needed. Heroku's 12 factors were an excellent start. But technology changes every day, so some areas needed a fresh look to match current best practice. The goal is apps that do not only *function* in the cloud, but also *thrive* there.

### How the factor names map

The section lists the 15 factors in the order below. The 12-factor names on the right come from [12factor.net](https://12factor.net). Each factor has its own page there, for example [12factor.net/config](https://12factor.net/config). Three factors have no 12-factor match. These are the three new ones.

| # | 15-factor name | Original 12-factor name |
|---|---|---|
| 1 | One codebase, one application | Codebase |
| 2 | API first | 🆕 *new* |
| 3 | Dependency management | Dependencies |
| 4 | Design, build, release, run | Build, release, run |
| 5 | Configuration, credentials and code | Config |
| 6 | Logs | Logs |
| 7 | Disposability | Disposability |
| 8 | Backing services | Backing services |
| 9 | Environment parity | Dev/prod parity |
| 10 | Administrative processes | Admin processes |
| 11 | Port binding | Port binding |
| 12 | Stateless processes | Processes |
| 13 | Concurrency | Concurrency |
| 14 | Telemetry | 🆕 *new* |
| 15 | Authentication and authorization | 🆕 *new* |

> 🎯 **Remember:** The three new factors are **API first, Telemetry, and Authentication and authorization**.

---

## 3. 🏗️ Factors 1 to 5: Code, Build and Config

These five factors cover how you organise code, build it once, and keep config outside it.

```mermaid
flowchart LR
    CB["Factor 1<br/>One codebase"]
    BLD["Factor 4<br/>Build once<br/>(immutable image)"]
    CFG["Factor 5<br/>Config per env<br/>(injected at runtime)"]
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

### Factor 1 — One Codebase, One Application

**What it means:**

- There is a **one-to-one** link between an application and its code base. Each microservice has its **own** code base (its own Git repository).
- **Shared code** is managed separately. Make it a **library**, or deploy it as a separate service that works as a backing service for the others.
- **Build the code base only once.** Use that one artifact (for example a Docker image) in every environment. Do not rebuild it per environment.
- Config that changes per environment (database details and so on) stays **outside** the code base. It is injected at deploy time.

**Example:** with hundreds of microservices, building one package per environment (dev, test, prod) for each service creates a huge amount of work. One build per service, deployed everywhere, avoids that.

✅ **In our microservices:** accounts, loans and cards live in **one** Git repository. This is only for easy access while learning. In a real project, each service would have its own repository. Each service is built once into one image (`vikas9dev/accounts:s4`, `vikas9dev/loans:s4`, `vikas9dev/cards:s4`).

### Factor 2 — API First

**What it means:** think "API first" right from the design stage. Write as much business logic as possible behind APIs.

**Why it helps:**

- Other APIs and microservices can call your logic. Your service can act as a **backing service** for them.
- Different teams can work on different APIs at the same time.
- The deployment pipeline can run **integration tests** against other systems. You deploy only if they pass.
- You can change the code **behind** the API without breaking the teams and apps that use it.

**Example:** the loans team changes how it stores loan data. The REST contract stays the same, so the accounts team does not need to change anything.

✅ **In our microservices:** every operation in accounts, loans and cards is a **REST API**. All three also use `springdoc-openapi` to document their APIs.

### Factor 3 — Dependency Management

**What it means:**

- Declare **all** dependencies explicitly in **one manifest file**.
- A **dependency manager** downloads them from a central repository.
- At packaging time, all libraries go into one artifact.

The old way was to download JAR files by hand and add them to the classpath. With 100 microservices, that becomes far too complex.

**How Maven resolves a dependency:**

1. The developer lists the dependency in `pom.xml`. No manual download.
2. Maven reads `pom.xml`.
3. Maven checks the **local** Maven repository.
4. If the JAR is not there, Maven looks in **Maven Central**.
5. Maven downloads the JAR into the local repository.
6. At build time, Maven copies the JARs into `target`. Spring Boot packs them into **one fat JAR**, which is then used to build the Docker image.

**Example:** you add `spring-boot-starter-webmvc` to `pom.xml`. Maven pulls it and everything it needs. You never copy a JAR by hand.

✅ **In our microservices:** each service declares its dependencies in its own `pom.xml` (Spring Boot 4.2.0, Java 25). Maven builds one fat JAR, for example `accounts-0.0.1-SNAPSHOT.jar`, which goes into the image.

### Factor 4 — Design, Build, Release, Run

**What it means:** code moves to production through **four separate stages**.

| Stage | What happens |
|---|---|
| **Design** | Choose the technologies, dependencies and tools. This stage also includes development and unit testing. |
| **Build** | Compile and package the code with its dependencies into an **immutable** artifact. Each build gets a **unique ID**, like a version number (`1.0`, `2.0`, `3.0`). Nobody edits the package by hand. |
| **Release** | Combine the build with the **config for one environment** (for example production database credentials and server properties). The result is an **immutable release** with its own unique ID, such as `6.1.5` or a date and timestamp. Store releases in a central repository, so a **rollback** is easy. |
| **Run** | Run the app in the target environment, using one specific release. |

**Rules:**

- Keep the stages **strictly separate**.
- **No code changes at runtime.** A change after the build stage creates a mismatch with the build.
- The same build and release always give the **same behaviour**. This makes problems easy to reproduce.

**Example:** release `6.1.5` = build `s4` + production config. If a new release fails, you roll back by running release `6.1.4` again.

✅ **In our microservices:** the build stage creates an immutable Docker image with a tag (`s4`). Docker Compose then runs that same image. Joining a build with per-environment config (the release stage) comes later in this course.

### Factor 5 — Configuration, Credentials and Code

**What it means:**

- **Configuration** = anything that may change between deployments (between environments).
- Examples: database properties, messaging system properties, credentials for third-party APIs, feature flags.
- Many of these are also **confidential**. For example, the database username and password are secret, and they are different in dev, QA and production.
- **Never** put such config inside the code. You must be able to change config **without rebuilding** the app.
- Keep config in a separate place, and do not expose secrets there.
- **Default** config may stay inside the application.

If config sits inside the code, you need a new Docker image for every environment. That breaks this factor.

**Example:** one code base → one Docker image → at deploy time you inject dev config into dev, test config into test, and production config into production.

✅ **In our microservices:** today each `application.yml` holds the H2 datasource settings (`jdbc:h2:mem:testdb`, user `sa`). This is fine as a **default** for local work. Later in this course, **Spring Cloud Config Server** will move per-environment config out of the services.

> 🎯 **Remember:** Factors 1, 4 and 5 work together: **one code base → build once → inject config per environment.**

---

## 4. ⚙️ Factors 6 to 10: Run and Operate

### Factor 6 — Logs

**What it means:**

- In a monolith, the app writes logs to a file on the server. Developers open the file for a date and look for the error.
- With 100 microservices, you cannot search 100 servers one by one.
- So log routing and storage are **not the app's job**. The app writes logs to **standard output** (stdout), as a stream of events in time order.
- An external **log aggregator** collects, stores and rotates the logs, and lets you search them.

```mermaid
flowchart LR
    A["accounts"]
    L["loans"]
    C["cards"]
    AGG["Log aggregator"]
    UI["One UI to search<br/>all logs"]
    A -->|stdout| AGG
    L -->|stdout| AGG
    C -->|stdout| AGG
    AGG --> UI
    classDef svc fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef agg fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef ui fill:#059669,stroke:#059669,color:#fff
    class A,L,C svc
    class AGG agg
    class UI ui
```

**Example:** a customer reports an error. The developer searches the aggregator UI once, instead of logging in to each server.

✅ **In our microservices:** the services set no log file, so Spring Boot writes logs to the console (stdout). `docker logs <container>` shows them. A log aggregator for all services comes later in this course.

### Factor 7 — Disposability

**What it means:**

- A monolith must **always** be running. Stopping it is not an option.
- In the cloud, apps are **ephemeral** (short-lived). If an instance stops responding, a platform like **Kubernetes** kills it and starts a new one. Under high load, it starts extra instances.
- **Disposability** = instances can be started or stopped whenever needed.

To make this work, design for two things:

| Need | Why |
|---|---|
| **Fast startup** | New instances must be ready quickly. This gives elasticity, robustness and resilience. |
| **Graceful shutdown** | Stop taking **new** requests, **finish** the requests in progress, then exit. A worker process must return pending jobs to its queue before it exits. |

**Example:** Spring Boot in a Docker container starts or stops in **seconds**. A monolith on a virtual machine can take **10 to 15 minutes**.

✅ **In our microservices:** all three services run as Docker containers and start in seconds. Kubernetes, which replaces instances automatically, comes later in this course.

### Factor 8 — Backing Services

**What it means:**

- **Backing services** are external resources the app depends on: databases, SMTP servers, FTP servers, caching systems, message brokers.
- Treat them as **attached resources**. You can change or replace them **without changing the code**.
- The link is made through **resource binding**: the URL, username and password come from **external config**.
- You do not rebuild the Docker image to switch databases. You only give it new connection details.

**Example:** dev, test and production usually use different databases. The app moves from a local database to an AWS database by changing only the URL and credentials.

✅ **In our microservices:** each service finds its database only through `spring.datasource.url`, `username` and `password`. To switch databases, you change these values, not the Java code.

### Factor 9 — Environment Parity

**What it means:** keep all environments **as similar as possible**, and avoid costly shortcuts. If the environments look alike, the app behaves alike. This factor closes three gaps:

| Gap | Problem | Fix |
|---|---|---|
| **Time gap** | A code change can take a long time to reach production. | Automation: **CI/CD pipelines** and continuous deployment. |
| **People gap** | Developers build the app, and operators deploy it. | **DevOps** culture: "**you build it, you run it**". |
| **Tools gap** | Backing services differ between environments. | Use the **same type and same version** of each backing service everywhere. |

**Example (tools gap):** a developer uses **H2** locally, but production uses **PostgreSQL**. Code written and tested against H2 may not work on PostgreSQL. This is **not recommended**.

✅ **In our microservices:** today all three services use an in-memory **H2** database. This is exactly the tools-gap shortcut above. It is fine for learning, but not for production. A real database (MySQL) comes later in this course.

### Factor 10 — Administrative Processes

**What it means:**

- Apps need management tasks: **database migrations**, **batch jobs** that clean or update data, other maintenance work.
- Treat each task as an **isolated process**, like the app's own process.
- Keep the task code in **version control**. Package it with the app and run it in the **same environment**.
- Run these tasks in **every** environment. Developers sometimes skip them in dev or QA to save time. This can cause surprises in production.
- Best option: run each task as an **independent microservice**. It runs once, and then you discard it. The main service stays free of admin code.
- Other option: build the task into the app and trigger it through a special endpoint. The independent service is better.

**Example:** a one-time job that fixes old loan records runs as its own small service. When it finishes, you delete it.

✅ **In our microservices:** each service has a `schema.sql` file. It is version-controlled, packaged with the app and runs at startup in every environment.

---

## 5. 🚀 Factors 11 to 15: Scale, Observe and Secure

### Factor 11 — Port Binding

**What it means:**

- A cloud native app is **self-contained**. It does not need an external server in the environment.
- A traditional Java web app is deployed by hand into a server such as **Tomcat, Jetty or Undertow**. Often **many apps share one server**.
- A cloud native app carries its server **as a dependency** (an embedded server). Each app has its own server.
- The app then exposes its service through a **port**. Other services and clients call it there, so it can act as a backing service for them.

> ⚠️ Never build a cloud native app that needs an external Tomcat server. You would have to manage that server by hand everywhere the app runs.

**Example:** `docker run -p 8080:8080 vikas9dev/accounts:s4` maps the container port to a host port. Clients then reach accounts on port 8080.

✅ **In our microservices:** `spring-boot-starter-webmvc` brings an **embedded Tomcat**. Each service binds its own port: accounts **8080**, loans **8090**, cards **9000**. `compose.yml` maps them as `"8080:8080"`, `"8090:8090"` and `"9000:9000"`.

### Factor 12 — Stateless Processes

**What it means:**

- Cloud native apps are built for high scalability. A key part is **stateless processes** and a **shared-nothing architecture**.
- When traffic is high, you add more instances of the same service (say, accounts). These instances must **not share anything** with each other.
- Instances are created and destroyed all the time. If an instance holds data, that data is **lost** when it stops.
- When the app must keep data (user data, session data, cache), it stores it in a **backing service**: a database, or **Redis** for cache.

**Example:** accounts instance 2 shuts down. A few minutes later a new instance starts. It reads everything from the database, so no data is lost.

✅ **In our microservices:** the services keep no user session in memory. But the in-memory H2 database (`jdbc:h2:mem:testdb`) lives **inside** each instance. Its data is lost on restart, and two instances would not share it. An external database (MySQL) fixes this later in this course.

### Factor 13 — Concurrency

**What it means:**

- Statelessness alone does not give scalability. The app must also serve **many users at the same time**.
- Ten instances must not handle just ten requests, one by one. Each must process many requests **in parallel**.
- In Java and the JVM, the program handles concurrency with **multiple threads** from **thread pools**.
- To scale, prefer **horizontal** scaling over vertical scaling.

| Scaling type | How | Limit |
|---|---|---|
| **Vertical** (scale up) | Add more RAM and CPU to one machine. | Stops at the machine's maximum CPU and RAM. |
| **Horizontal** (scale out) | Add more machines with the same setup (for example 2 GB RAM, 2 CPUs). Run containers or processes on them. | **No limit** — add as many machines and containers as you need. |

Processes are also grouped by **type**. **Web processes** handle HTTP requests. **Worker processes** run scheduled background jobs. You tune and scale each type on its own.

**Example:** during a sale, you run more web process instances of a payment service. The nightly report worker stays at one instance.

✅ **In our microservices:** the embedded Tomcat serves requests from a thread pool, so each instance handles many requests at once. Horizontal scaling with Kubernetes comes later in this course.

### Factor 14 — Telemetry

**What it means:**

- Monitoring one or two monolith servers is easy. With many containers, services and servers, you need **observability**.
- Observability is a **core characteristic** of cloud native apps. You need accurate and complete data from **every** component, in **one place**.
- Kevin Hoffman compares cloud native apps to **space probes**. Space agencies such as NASA and ISRO monitor and control probes from far away using telemetry. We must monitor and control our apps remotely in the same way.

| Telemetry data | Used for |
|---|---|
| **Logs** | Troubleshooting |
| **Metrics** | Measuring performance |
| **Traces** | Following a request across services |
| **Health status** | Checking that the system is well |
| **Events** | Capturing important moments |

**Example:** a dashboard shows one service's error rate rising. A trace then shows which downstream call is slow.

✅ **In our microservices:** all three services include `spring-boot-starter-actuator`, which gives a health endpoint. Sending logs, metrics and traces to one central place comes later in this course.

### Factor 15 — Authentication and Authorization

**What it means:**

- Security is critical, but it often gets less attention than it needs.
- Follow a **zero-trust** approach. **Every** call and interaction inside the microservice network must follow security standards.
- The platform team handles HTTPS, SSL certificates and firewalls. **Authentication and authorization** are the **developer's** job.

| | Authentication | Authorization |
|---|---|---|
| **Question** | **Who** is this user? | **What** is this user allowed to do? |
| **When** | First (for example, username and password) | After authentication |

**Example:** a user logs in (authentication). The system then checks whether this user has the right to close an account (authorization).

✅ **In our microservices:** the APIs have no security yet. Later in this course, we secure them with **OAuth 2.1** and **OpenID Connect**.

---

## 6. 📋 Summary Table

| # | Factor | One-line rule |
|---|---|---|
| 1 | One codebase, one application | Each service has its own code base, built only once. |
| 2 | API first | Design business logic as APIs from day one. |
| 3 | Dependency management | Declare all dependencies in one manifest; a tool downloads them. |
| 4 | Design, build, release, run | Keep the four stages separate; builds and releases are immutable and have unique IDs. |
| 5 | Configuration, credentials and code | Keep per-environment config and secrets out of the code; inject them at deploy time. |
| 6 | Logs | Write logs to stdout; a log aggregator stores and searches them. |
| 7 | Disposability | Start fast and shut down gracefully, so instances can come and go. |
| 8 | Backing services | Treat databases, brokers and caches as attached resources, swapped by config. |
| 9 | Environment parity | Keep all environments alike; close the time, people and tools gaps. |
| 10 | Administrative processes | Run admin tasks as isolated, versioned processes in every environment. |
| 11 | Port binding | Embed the server and expose the service on its own port. |
| 12 | Stateless processes | Keep no state in the instance; store it in a backing service. |
| 13 | Concurrency | Handle many requests in parallel; scale out, not up. |
| 14 | Telemetry | Send logs, metrics, traces, health and events to one central place. |
| 15 | Authentication and authorization | Zero trust: check who the caller is and what it may do, on every call. |

---

## 7. 🎯 Key Takeaways

- **12-factor:** Heroku, 2012, [12factor.net](https://12factor.net). **15-factor:** Kevin Hoffman, *Beyond the Twelve-Factor App*. It revises the 12 and adds 3.
- The 3 factors with no 12-factor match are **API first, Telemetry, and Authentication and authorization**.
- **One code base → build once → inject config per environment** (factors 1, 4 and 5).
- **Logs go to stdout**. An aggregator collects them, not the app.
- **Disposability** needs fast startup and graceful shutdown. Docker and Spring Boot start in seconds.
- **Environment parity** closes three gaps: **time, people and tools**. H2 locally with PostgreSQL in production is a tools gap.
- **Stateless + concurrency + horizontal scaling** together give real scalability.
- **Telemetry** = logs, metrics, traces, health status, events — think "space probe".
- Our services already follow factors 2, 3, 8 and 11 well. Config externalization, a real database, log aggregation, observability, Kubernetes and security come later in this course.
