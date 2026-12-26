# Cloud Native Applications

> 📝 Revision questions for this chapter: [04_Cloud_Native_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/04_Cloud_Native_QnA.md)

## Contents

1. [What Is a Cloud Native Application?](#1--what-is-a-cloud-native-application)
2. [Important Characteristics of Cloud Native Applications](#2--important-characteristics-of-cloud-native-applications)
3. [Cloud Native vs Traditional Enterprise Applications](#3--cloud-native-vs-traditional-enterprise-applications)
4. [Key Takeaways](#4--key-takeaways)

---

## 1. ☁️ What Is a Cloud Native Application?

"Cloud native" is a word you hear a lot in projects, blogs and podcasts. This section is a short theory section. It covers:

- the definition of a cloud native application,
- its main characteristics,
- the **12-factor** and **15-factor** methodologies (next file).

Every microservice developer should know these standards. Many concepts in the later sections are built on them.

### Simple definition (for a non-technical person)

> Cloud native applications are software applications that are **designed and developed for the cloud**. They use cloud computing principles and take full advantage of cloud technologies and services.

These applications are built and tuned to run in **any** cloud environment. They use cloud strengths such as:

- **scalability** — handle more load by adding more resources,
- **elasticity** — grow and shrink with the load,
- **flexibility** — change and move easily.

In short: cloud native apps are built for the cloud, so the company can use everything the cloud provider offers.

### Official definition (for a technical person)

The **Cloud Native Computing Foundation (CNCF)** gives the official definition. Its main points are:

| Part of the definition | What it means |
|---|---|
| "Cloud native technologies empower organizations to build and run scalable applications in modern, dynamic environments such as public, private, and hybrid clouds." | The cloud can be your own data center, a public cloud (AWS, GCP, Azure) or a mix of private and public (hybrid). The app works in all of them. |
| Containers, service meshes, microservices, immutable infrastructure and declarative APIs | These are the technologies that make this possible. They let the app run on any cloud, so there is **no vendor lock-in**. |
| Loosely coupled systems that are **resilient, manageable and observable** | **Resilient** = the system survives failures. **Manageable** = easy to manage. **Observable** = you can see how the app works and spot problems. |
| Combined with robust automation, engineers can make high-impact changes **frequently and predictably with minimal toil** | Teams can ship small changes fast, with fewer defects and regressions, because the parts are loosely coupled and easy to test. |

> 🎯 **Interview Tip:** First check who is asking. For a non-technical person, give the simple definition. For a technical person, give the CNCF definition and name its technologies: containers, service meshes, microservices, immutable infrastructure, declarative APIs.

> 💡 Observability gets its own section later in this course.

---

## 2. 🧩 Important Characteristics of Cloud Native Applications

If an application shows these characteristics, you can treat it as a cloud native application. Cloud native is the **broader topic**. Microservices are **one important part** of it.

```mermaid
flowchart LR
    CN["☁️ Cloud Native<br/>Application"]
    MS["Microservices"]
    CT["Containers"]
    SE["Scalability &<br/>Elasticity"]
    DO["DevOps<br/>Practices"]
    RF["Resilience &<br/>Fault Tolerance"]
    CS["Cloud Native<br/>Services"]
    CN --> MS
    CN --> CT
    CN --> SE
    CN --> DO
    CN --> RF
    CN --> CS
    classDef core fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef build fill:#0891B2,stroke:#0891B2,color:#fff
    classDef run fill:#059669,stroke:#059669,color:#fff
    classDef ops fill:#D97706,stroke:#D97706,color:#fff
    class CN core
    class MS,CT build
    class SE,RF run
    class DO,CS ops
```

| # | Characteristic | What it means | In our microservices |
|---|---|---|---|
| 1 | **Microservices** | Small, loosely coupled services. Teams build them in parallel and deploy and scale each one on its own. | accounts, loans and cards are three separate Spring Boot services. |
| 2 | **Containers** | Apps are packaged and deployed as containers (for example Docker). A container gives a light, consistent runtime. The same container works the same way on your laptop, AWS, GCP or Azure. A monolith needs much more effort to get this consistency. | accounts uses a `Dockerfile`, loans uses Buildpacks, cards uses Jib. All three images are `vikas9dev/<service>:s4`. |
| 3 | **Scalability and elasticity** | Microservices in containers scale **horizontally**: you add more instances to handle more traffic. Orchestration platforms like **Kubernetes** can do this automatically. | Auto-scaling with Kubernetes comes later in this course. |
| 4 | **DevOps practices** | Development and operations teams work together, with no blame game. They use continuous integration, continuous delivery and automated deployment pipelines. The company can choose CI only, continuous delivery, or full continuous deployment. | Not set up yet in this repo. |
| 5 | **Resilience and fault tolerance** | The app survives failures. It uses distributed architecture, load balancing and automated failure recovery for high availability. | Planned later in this course (resilience section, Kubernetes). |
| 6 | **Cloud native services** | The app uses services that the cloud provider runs and monitors. The team spends less time on infrastructure and more time on business logic. | Not used yet — the services run locally with Docker Compose. |

### Two examples of resilience

- **Many locations:** you deploy one microservice in several locations. One location goes down because of a power cut or a network problem. The service keeps working from the other locations.
- **Self-healing:** one instance stops working. Kubernetes shuts it down and starts a new instance automatically.

> 🎯 **Remember:** Microservices, containers, scalability and elasticity, DevOps, resilience, cloud native services. Each one is covered in a later section of this course.

---

## 3. ⚖️ Cloud Native vs Traditional Enterprise Applications

| Area | ☁️ Cloud native application | 🏢 Traditional enterprise application |
|---|---|---|
| **Behaviour** | ✅ **Predictable.** Logic is split into loosely coupled services, so you can quickly find where an error happens. | ❌️ **Unpredictable.** All logic sits together, so finding an error can mean debugging the whole code base. |
| **Operating system** | ✅ **OS abstraction.** Docker images and containers hide the OS, so the app runs on any OS. | ❌️ **OS dependent.** The app depends on the operating system it runs on. |
| **Capacity** | ✅ **Right-sized and independent.** Each service has the capacity it needs and works on its own. | ❌️ **Oversized.** All logic is in one code base, so the app is large and its parts depend on each other. |
| **Delivery** | ✅ **Continuous delivery** with DevOps and automation. Supports an Agile way of working. | ❌️ **Waterfall development.** Does not support an Agile way of working. |
| **Recovery and scaling** | ✅ **Rapid recovery and automated scaling.** Kubernetes replaces a broken instance and scales with the incoming traffic. | ❌️ **Slow recovery, manual scaling.** No containers, so platforms like Kubernetes cannot help. |

From this comparison, cloud native applications are the clear winner. That is why this course builds microservices.

This leads to the next question: **are there principles to follow while building cloud native apps?** Yes — the **12-factor** and **15-factor** methodologies. See [02_15_Factor_Methodology.md](02_15_Factor_Methodology.md).

---

## 4. 🎯 Key Takeaways

- A cloud native app is **designed for the cloud** and uses its scalability, elasticity and flexibility.
- The **CNCF definition** names five technologies: containers, service meshes, microservices, immutable infrastructure and declarative APIs. They give portability and avoid vendor lock-in.
- CNCF also says the result is **loosely coupled** systems that are **resilient, manageable and observable**.
- Six characteristics: **microservices, containers, scalability and elasticity, DevOps, resilience and fault tolerance, cloud native services**.
- Microservices are **one part** of cloud native, not the same thing.
- Compared with traditional apps, cloud native apps are **predictable, OS-independent, right-sized, continuously delivered and quick to recover and scale**.
- Our accounts, loans and cards services already cover microservices and containers. Scaling, resilience and observability come later in this course.
