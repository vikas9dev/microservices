# Microservices

## 1. 🚀 Master Microservices with Spring Boot, Docker & Kubernetes

This course teaches Java developers to build **production-grade microservices** with **Spring Boot**, **Docker**, **Kubernetes** and other supporting tools.

### Why learn microservices?

Many companies are moving their monolithic applications to microservices. The reasons:

- Applications are **easier to scale** 📈.
- Teams can **develop faster** 🚀, and it is easier to try new ideas 💡.
- New features **reach the market sooner** ⏱️.

So microservices will stay an in-demand skill for the next few years 🎯.

### Course agenda

| # | Topic | Tools |
|---|---|---|
| 1 | What microservices are, and how they differ from monolith and SOA | — |
| 2 | Build microservices with production standards — REST API best practices, API docs, validation | Spring Boot |
| 3 | Right-size microservices and find their boundaries | — |
| 4 | Containerize microservices (a basic need for every microservice developer) | Docker 🐳 |
| 5 | Manage configuration | Spring Cloud Config Server |
| 6 | Service discovery and service registration | Eureka Server |
| 7 | Edge server — the single entry point into the microservice network | Spring Cloud Gateway |
| 8 | Make microservices resilient and fault-tolerant 💪 | Resilience4j patterns |
| 9 | Observability and monitoring 🔍📊 | Prometheus, Grafana |
| 10 | Security 🔐 — no microservice is production-ready without it | OAuth2 / OpenID Connect, Spring Security |
| 11 | Event-driven (asynchronous) microservices 📨 | RabbitMQ, Spring Cloud Function, Spring Cloud Stream, Kafka |
| 12 | Deploy all containers to a cluster (container orchestration) ☸️ | Kubernetes |
| 13 | Package Kubernetes deployments 📦 | Helm (Kubernetes package manager) |
| 14 | Create a Kubernetes cluster in the cloud and deploy everything there ☁️ | A cloud provider |

![Microservices What we are Going To Build](/doc/images/Microservices_What_we_are_Going_To_Build.png)

*Figure 1: What we are Going To Build?*

The course explains hard topics with visuals and gives all slides as a **PDF** for later revision 📘. Besides theory and best practices, it has a lot of **hands-on work**: we build several microservices and use the tools that real microservice developers use.

---

## 2. 🚀 From Monoliths to Microservices: The Evolution of Modern Web Architecture 🧱➡️🧩

**What is a microservice?** In simple words, it is **one style of architecture** — one way to design and build web applications.

A definition alone is easy to forget. So first, let's see **why** this architecture exists. The industry moved from one architecture to the next, and each new style was created to fix the pain of the one before it.

**Running example — EazyBank 🏦.** Like a real bank, EazyBank offers three products: **Accounts**, **Cards** and **Loans**. We build the same bank three ways, and use this example for the whole course.

### 🏗️ Monolithic Architecture: The Classic Approach

A few decades ago, the popular choice was a **monolith**. In a monolithic application, **all business features are packaged and deployed as one single unit**.

- **One server** holds everything: the presentation layer (HTML, CSS, JavaScript), the business logic for accounts, cards and loans, and the data access layer.
- **One database** stores all the data of the bank.
- All teams — accounts, cards, loans and UI/UX — work on **one shared code base**. It is packaged as one **WAR or EAR** file and deployed through one CI/CD tool (Jenkins, GitHub Actions).

Think of it as **one giant building**: every department shares the same walls, the same doors and the same foundation.

![Monolithic Architecture](/doc/images/Monolithic_Architecture.png)

#### ✅ Advantages of Monolithic Architecture

* **Simple development and deployment** — for a small team or a small app: one code base, deploy once, and the whole app is live 🚀.
* **Easy cross-cutting concerns** — security, logging and auditing are simple, because everything sits in one server. Nothing has to be wired across a network 🔐.
* **High performance** — when accounts needs something from loans, it is a method call inside the same server. No network hop, no web service, no latency ⚡.

#### ❌️ Disadvantages of Monolithic Architecture

* **Hard to adopt new technology** — the accounts team wants a new framework. The cards and loans teams share the same code base and push back. So the whole bank stays on old technology 🔄.
* **Limited agility** — any change touches the whole code base and needs full **regression testing**, even of features you did not change. The code is tightly coupled, so nobody is sure what will break 🐢.
* **Downtime on every deployment** — the loans team ships one tiny change. Because the app is one deployable unit, the whole app is redeployed and goes down. Accounts and cards customers also feel the downtime. For an app people use 24/7, this is a serious problem 🔧⏳.
* **No fault isolation** — if one part fails, it can take the whole app down 😬.
* **Scalability and availability problems** — you cannot scale one module on its own 💥.

The organization has almost no freedom to move fast. As customer demands grew, the industry looked for something better.

### 🔄 Service-Oriented Architecture (SOA): A Step Forward

SOA brought one big idea: **stop mixing the UI and the backend — split them**.

- **Server 1** — the presentation layer (UI).
- **Server 2** — the backend logic (accounts, cards, loans), exposed as **web services**.
- In the middle sits a middleware component called the **ESB (Enterprise Service Bus)** 🧠. Every request from the UI goes to the ESB first. The ESB decides where to route it — to accounts, cards or loans — and forwards it to the right service on Server 2.
- The UI/UX team has its own repo. All backend services share one backend repo. So there are **two separate deployments on two separate servers**.

This breaks the tight coupling between the frontend and the backend. That alone was a big win.

![SOA Architecture](/doc/images/SOA_Architecture.png)

#### ✅ Advantages of SOA

* **Parallel development** — the UI team and the backend teams can work at the same time 👨‍💻👩‍💻.
* **Reusable services** — dedicated account, card and loan services can be reused ♻️.
* **Better maintainability and reliability** 🧰.

#### ❌️ Disadvantages of SOA

* **Heavy protocols** — communication usually uses **SOAP over XML**, which is complex and bulky compared to REST 📜.
* **Costly ESB** — ESBs are commercial products (for example, Oracle ESB). They are expensive to license and maintain 💸.
* **An extra hop** — every call between the UI server and the backend server must pass through the ESB. Why maintain a whole separate product just for communication? 🔄

Early projects got real benefits from SOA. But over time, the industry found it still complex to run, with a high investment cost. The search for something better led to microservices.

### 🧩 Microservices Architecture: Modern and Modular

**Core idea:** build **many small services**, each built around **one business domain** — one for accounts, one for cards, one for loans. Each microservice has:

* Its own code base 🗃️
* Its own database 🛢️
* Its own server or **Docker container** 🐳 (Docker comes in later sections)
* Its own development and deployment lifecycle (through Jenkins or any CI/CD tool) 🚢
* Usually its own team 👥 — accounts, cards, loans and UI/UX

The UI logic lives on its own. On the backend, we can run as many microservices as we need, each with its own database.

Think of a **food court** — a row of independent stalls. Each stall has its own kitchen, its own menu and its own staff. If one stall closes for the night, the others keep serving. **That independence is the whole point.**

![Microservices Architecture](/doc/images/Microservices_Architecture.png)

#### ✅ Advantages of Microservices

* **Loosely coupled** — the accounts logic lives in its own small component. Rewrite it in a new framework, and cards and loans are not touched 🔄.
* **Teams work independently** — each team has its own changes, discussions and release schedule. Teams stop waiting for each other 💨.
* **Built around business domains** — accounts, cards, loans. The architecture matches how the business thinks.
* **Scale one service alone** — services run in Docker containers. If accounts gets heavy traffic while cards and loans stay quiet, scale only accounts. No resources are wasted on scaling the whole app 📈.
* **Freedom of technology** — each team picks the language, framework and database that fit its problem. For example: accounts uses a SQL database and loans uses NoSQL; accounts is in Python, loans in Java, cards in Go. No shared code base, nothing ties the teams together 🧪.

#### ❌️ Disadvantages of Microservices

* **Complexity** — with dozens of independent containers across servers and clusters, it is hard to make them find and talk to each other reliably 🛠️.
* **Infrastructure overhead** — with a monolith or SOA, you monitor one or two servers. With microservices, you monitor many servers and containers 📊.
* **Security concerns** — in a monolith, internal calls are in-process method calls. With microservices, backend services talk over the network with REST calls. Every network call is a new thing to secure 🔐⚠️.

> ⚠️ **Microservices are not a silver bullet.** Do not use them for every project. For a small team or a small application, they are overkill.

Companies still accept these challenges. They want agility, the freedom to change when they want, and a fast path to market — and microservices give exactly that. Every challenge above has proven solutions, which we cover in this course 🚀.

🔑 **Key Takeaway**: microservices give you **independent deployability**. When you deploy one microservice, it has **zero dependency on any other microservice**. Get this one principle right, and almost every other benefit of microservices follows from it.

---

## 3. 🔍 Comparing Monolithic, SOA, and Microservices Architectures 🚀

Now let's put the three patterns side by side and see which one wins where. Interviewers like to ask about this comparison.

### The difference in one line

* **Monolithic** = **single unit** — one block that cannot be split 🧱
* **SOA** = **coarse-grained** — it splits the UI from the backend. But the backend is still one big piece on one server, with one shared database and usually one code base. So SOA cannot build the backend around single business domains 🧩
* **Microservices** = **fine-grained** — the backend is split into small services, each aligned to one business domain, each with its own code base, its own database (RDBMS, NoSQL, Redis — whatever fits) and its own deployment lifecycle 🧬

> **SOA separates layers. Microservices separate domains.** That is the whole difference in one line.

### Feature-by-feature comparison

| Feature 🔍 | Monolithic 🧱 | SOA 🧩 | Microservices 🧬 | Winner 🏆 |
| --- | --- | --- | --- | --- |
| **Parallel Development** | ❌️ None | 😐 Partial | ✅ Full freedom | Microservices |
| **Agility** | ❌️ None | 😐 Some | ✅ High | Microservices |
| **Scalability** | ❌️ Painful | ❌️ Barely better (+ scale the ESB) | ✅ Easy and automated | Microservices |
| **Usability / Speed of Delivery** | ❌️ Slow | 😐 Medium | ✅ Days, sometimes minutes | Microservices |
| **Complexity & Operational Overhead** | ✅ Low (one server) | 😐 Medium (three parts) | ❌️ High (many services) | Monolith |
| **Security & Performance** | ✅ Best (in-process calls) | 😐 Medium | ❌️ Network latency, more to secure | Monolith |

### 👩‍💻 Parallel Development

* **Monolithic**: ❌️ None. Every team is stuck in the same code base 😩
* **SOA**: 😐 In the middle. At least the UI and backend teams can move on their own.
* **Microservices**: ✅ Total freedom. Every team develops, deploys and improves on its own schedule 🎉

### 🔄 Agility

* **Monolithic**: ❌️ None. You cannot adopt a new framework or language without a big, risky change across the whole code base 🐢
* **SOA**: 😐 Some agility.
* **Microservices**: ✅ High. Each service works on its own and upgrades on its own terms ⚡

### 📈 Scalability

* **Monolithic**: ❌️ Painful. The whole app is one big block. To handle more load, you copy the whole app to another big server and set up load balancing by hand — even if only one module is under pressure 🏗️
* **SOA**: ❌️ Barely better, and worse in one way: you must also scale the ESB in the middle.
* **Microservices**: ✅ Easy and automated. Scale one service at a time with Docker and Kubernetes. If accounts is busy, scale only accounts 🤖📦

### 🔧 Usability (Speed of Delivering Value)

* **Microservices**: ✅ When the accounts team has an idea for users, it does not need to agree with the cards or loans teams. It discusses the idea inside the team, gets client approval, and ships in days — sometimes minutes — through Docker and Kubernetes deployments 🚀
* Monolith and SOA are slower, because teams depend on each other.

So far microservices win every round. But **simplicity is also a feature**, and here the monolith wins.

### ⚙️ Complexity & Operational Overhead

* **Monolithic**: ✅ Simple. Exactly one server to run, watch and keep healthy 🧑‍🔧
* **SOA**: 😐 Three moving parts: the UI server, the backend server and the ESB.
* **Microservices**: ❌️ Hard. Some companies run thousands of microservices on hundreds of servers. The daily operational work is real. A big part of this course is the tooling that handles exactly this complexity 🤯

### 🔐 Security & Performance

* **Monolithic**: ✅ Services talk through in-process method calls. These calls are fast and stay inside one trust boundary 🛡️
* **SOA**: 😐 In the middle.
* **Microservices**: ❌️ Accounts, cards and loans live on different servers and talk over the network with REST APIs. That means network latency and a large number of API calls. Each call is one more thing to secure — more calls, more hops, more to lock down 🌐🔓

### Final score

It is not a clean sweep — and that is the point. There is no free lunch.

* **Microservices win** on agility, scalability, parallel development and speed to market.
* **Monolith wins** on simplicity, operational cost, security and raw performance.

### ➡️ Which one should you choose?

Microservices are not a silver bullet 🧙‍♂️. Today almost nobody starts a new project on SOA. The real choice is **monolith vs microservices**:

| Choose | When |
| --- | --- |
| **Monolith** 🧘 | The application is small, the organization is small, and you do not need frequent deployments. Simplicity is a real advantage, not a compromise. |
| **Microservices** ⚙️ | The application is large, and the organization needs frequent deployments and changes. Accept the operational complexity as the price of agility. |

If an interviewer asks about these patterns, you should be able to explain what each one is and where each one wins 🧠🔥.

---

## 4. 🧾 A Simple Yet Powerful Definition of Microservices 🔍

In an interview, or when a client or business stakeholder asks *"Can you define microservices?"*, you do not want to spend 20 minutes on monolith and SOA. You need a **short, professional and easy-to-understand** definition 🗣️💼.

One of the most widely accepted definitions comes from an article by **James Lewis and Martin Fowler** 🧠🖋️:

> **"Microservices is an approach to developing a single application as a suite of small services, each running in its own process and communicating with lightweight mechanisms, often an HTTP resource API. These services are built around business capabilities and independently deployable by fully automated deployment machinery."**

Now let's break it down, phrase by phrase, with EazyBank:

| Phrase | What it means |
| --- | --- |
| **A suite of small services** | Instead of one large app, build several small services — **Accounts**, **Cards**, **Loans** 💳🏦📄. Each one solves one business problem. |
| **Running in its own process** | Every service is independent 🔁. To restart, upgrade or scale one service, you do not restart the whole app. |
| **Communicating with lightweight mechanisms** | Services usually talk with **REST APIs** or other lightweight protocols 🌐. They call each other over the network, not with method calls inside one app. |
| **Built around business capabilities** | One of the most important points. Services are **not** split by technical layer. They are split by **business domain** — accounts, cards, loans, payments, customers, and so on. |
| **Independently deployable** | A developer changes the accounts microservice and pushes the code to GitHub. An automated **CI/CD pipeline** builds it, runs the tests and deploys **only** accounts — cards and loans are not affected 🚀. This is one of the main reasons companies adopt microservices. |

✨ If someone asks you for a simple definition of microservices, this is the one to remember. Do not worry if every phrase is not fully clear yet — each part comes to life through the practical examples in this course.

---
