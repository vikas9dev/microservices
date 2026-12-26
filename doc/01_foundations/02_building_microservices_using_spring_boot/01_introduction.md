# Building Microservices using Spring Boot — Introduction

## 📂 Files in This Section

The build work comes in **pairs**: a **task** document says *what* to build, and a **process** document shows *how* to build it, with code.

| File | Type | What it contains |
|---|---|---|
| `01_introduction.md` (this file) | Theory | Spring Boot, REST APIs and project setup |
| [02_Accounts_Microservices_Task.md](02_Accounts_Microservices_Task.md) | 📝 **Task** | What to build for the **Accounts** microservice, as a phase-by-phase checklist |
| [03_Accounts_Microservices_Creation.md](03_Accounts_Microservices_Creation.md) | 🛠️ **Process** | How to build the **Accounts** microservice, step by step |
| [04_Loans_and_Cards_Microservices_Task.md](04_Loans_and_Cards_Microservices_Task.md) | 📝 **Task** | What to build for the **Loans** and **Cards** microservices |
| [05_Cards_and_Loans_Microservices.md](05_Cards_and_Loans_Microservices.md) | 🛠️ **Process** | How the **Loans** and **Cards** microservices are built |
| [01_Building_MS_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/01_Building_MS_QnA.md) | Revision | Important questions and answers from this section |

> 💡 Suggested order: read the task file (02 or 04), try to build it yourself, then compare with the process file (03 or 05).

---

## 1. 🧩 How to Build Microservices?

We now know **what** microservices are and how they differ from monolith and SOA. The next question is: **how do we actually build them?**

This course follows one pattern. It shows a **real-world challenge** that teams face while building microservices, and then the best practices, tools and standards that experienced engineers use to solve it — one puzzle at a time.

### Challenge 1: How to build microservices?

The **traditional way** to build a Java web application:

1. Write the Java classes and compile the project.
2. Package everything into a **WAR or EAR** file.
3. Deploy it to **Tomcat** or another application server.
4. Wait for the deployment to finish.
5. Test the changes.

For **one** application, this is manageable. But some companies run **hundreds** of microservices — large ones even run around **2,000**. Packaging and deploying each service this way is slow, repetitive and almost impossible to manage.

**The solution: Spring Boot.** It:

- removes unneeded configuration,
- makes development simpler,
- creates **self-contained** applications,
- makes deploying microservices much easier.

Almost every microservice in this course is built with Spring Boot.

> ⚠️ **Prerequisite.** This course is about microservices, not Spring from scratch. If core Spring ideas — **beans, dependency injection, autowiring** — are new to you, learn those fundamentals first. Then the rest of the course will make much more sense.

---

## 2. 🌱 Introduction to Spring Boot: Less Configuration, More Coding

### Life before Spring Boot

Building a Java web app in the early 2000s:

1. Write the business logic.
2. Package it as a WAR or EAR file.
3. Install a web server such as **Tomcat** or **JBoss**.
4. Deploy the app **manually** and restart the server.
5. Wait for the deployment, then test.

Doing this every day was slow and full of manual work — and much worse once companies started building hundreds of microservices.

### What is Spring Boot?

Spring Boot is **built on top of the Spring Framework**. It makes it simple to develop and deploy Java applications, especially microservices. You focus on the **business logic**; Spring Boot takes care of configuration, packaging and server setup.

### Key features

| Feature | What it does |
|---|---|
| **Auto-configuration** | Spring Boot looks at the dependencies you added and configures the app with sensible defaults. For example, for a web app it sets up an **embedded web server** on the default port **8080**. You can change any default with **configuration properties**. |
| **Embedded web servers** | **Tomcat, Jetty or Undertow** become part of the app itself. When the app starts, the server starts. No separate install, no separate configuration, no deployment to an external server — just run the JAR. |
| **Production-ready features** | **Spring Boot Actuator** answers questions like: Is the app healthy? How much memory does it use? Does the DB connection work? How many requests does it handle? It gives health info, metrics, monitoring endpoints and externalized configuration out of the box. |
| **Starter dependencies** | Before, to connect to MySQL you had to find several Maven dependencies, check their versions and make sure they work together. Now you add **one starter**, and Spring Boot brings in all the needed libraries. |
| **Cloud-ready** | Spring Boot apps are easy to containerize with **Docker**, orchestrate with **Kubernetes**, and deploy to clouds like **AWS, Azure or Google Cloud**. We do all three later in this course. |

### Traditional development vs Spring Boot

```mermaid
flowchart LR
    subgraph T["Traditional"]
        direction TB
        T1["Install Java runtime"] --> T2["Install web server"]
        T2 --> T3["Package WAR / EAR"]
        T3 --> T4["Deploy manually<br/>into the server"]
    end
    subgraph S["Spring Boot"]
        direction TB
        S1["One executable JAR<br/>business logic + dependencies<br/>+ embedded server"] --> S2["java -jar<br/>runs anywhere"]
    end

    classDef danger fill:#DC2626,stroke:#DC2626,color:#fff
    classDef success fill:#059669,stroke:#059669,color:#fff
    class T1,T2,T3,T4 danger
    class S1,S2 success
```

Spring Boot packages the business logic, all dependencies and the embedded server into **one executable JAR**. Because everything needed to run is inside it, this JAR is called a **self-contained JAR**, **fat JAR** or **uber JAR**. Copy it to another machine and run it — no server install needed.

> 🎯 **Remember:** Spring Boot removes the complexity of traditional Java development. Developers focus on **business logic**, not on infrastructure and configuration.

---

## 3. 😄 A Short Break: Spring Boot Memes

A one-minute break before coding. The lessons behind the memes:

- **"Java development is so difficult." → "Go use Spring Boot."** Spring Boot removes a lot of repetitive work from Java development.
- **Many Java frameworks came and went** — Servlets, EJB, Struts, JSF. Today Spring and Spring Boot are the preferred choice for a very large number of companies.
- **"Everywhere I look, I see Spring Boot."** If you join a company building modern Java apps, you will very likely use Spring Boot.
- **Spring vs Spring Boot.** Both are good, and Spring Boot is built on Spring. But Spring Boot removes so much boilerplate configuration that most developers prefer it — all the power of Spring with much less effort.
- **"When did you become a Spring Boot expert?" → "Last night."** Not literally, but Spring Boot is quick to learn compared to many other technologies.
- ⚠️ **Do not skip Spring basics.** You *can* learn Spring Boot without the Spring Framework, but in the long run you will struggle. **Dependency injection, inversion of control (IoC), beans, autowiring and Spring MVC** are the foundation.
- 🧊 **The iceberg.** "Spring Boot developer" is only the visible tip. Under it sit Spring Framework, Spring Security, JPA, Hibernate, Docker, Kafka, RabbitMQ, Kubernetes, cloud platforms and more. Spring Boot works well with all of them, and this course covers many of them.

---

## 4. 🌐 Introduction to REST APIs: Concepts & Best Practices

When we build a microservice with Spring Boot, one of the first things we create is a **REST API**.

### Where REST shows up

- In a food delivery app, you tap **Place Order**, and the restaurant gets your order in seconds.
- In a banking app, the app does not hold your account data. It **sends a request** to a backend server and **waits for the response**.

Both usually happen through REST APIs.

A microservice owns one **business capability** — customers, payments, orders. A common way for it to expose that capability is a **REST API**.

### Synchronous vs asynchronous

- **REST = synchronous.** The caller sends a request and **waits for the response** before the next step.
- **Asynchronous** communication uses **Kafka** or **message queues**. The course covers it later.
- REST is the most widely used style, so we start with it.

### What is REST?

**REST (Representational State Transfer)** is an **architectural style** that usually uses the **HTTP** protocol. REST APIs usually exchange data as **JSON**, because JSON is light, easy to read and supported by almost every language. The app exposes **endpoints** that clients call to do specific operations.

### Common REST scenarios

```mermaid
flowchart LR
    M["📱 Mobile app"] -->|REST| B1["Backend /<br/>microservice A"]
    W["🌐 Web app<br/>React / Angular"] -->|REST| B1
    B1 -->|REST| B2["Microservice B"]

    classDef secondary fill:#0891B2,stroke:#0891B2,color:#fff
    classDef primary fill:#7C3AED,stroke:#7C3AED,color:#fff
    class M,W secondary
    class B1,B2 primary
```

Mobile app → backend, microservice → microservice, and web front end → backend: REST is often the bridge between them.

### REST API best practices

**1. Use the right HTTP method for each CRUD operation**

Most REST APIs let clients **C**reate, **R**ead, **U**pdate and **D**elete data (**CRUD**). HTTP already has a standard method for each:

| Operation | HTTP method | Use |
|---|---|---|
| Create | `POST` | Create a new resource |
| Read | `GET` | Read data |
| Update | `PUT` | Replace an existing resource |
| Update (partial) | `PATCH` | Update only some fields |
| Delete | `DELETE` | Remove a resource |

A **resource** is a database record or any other data that the backend stores. Following these conventions makes APIs easy to understand without extra explanation.

> ❌️ **Never** use `GET` to create data, and never use `DELETE` to update or read data.

**2. Validate input.** Never assume the client already validated the data. A mobile app, a React app or another backend service can send wrong or incomplete data. **Always validate requests before processing them** — this protects the app and keeps the data correct.

**3. Handle exceptions properly.** Do not return a generic server error. Return a **meaningful response** that tells the client what went wrong — for example, *the email is invalid* or *a required field is missing* — so the client can fix it without guessing.

**4. Document the APIs.** A company can have hundreds or thousands of APIs. Without docs, every developer must ask the API owners how to call each endpoint. **OpenAPI** and **Swagger** generate clear, interactive documentation, so front-end, mobile and third-party teams can use the APIs easily.

In this section we build REST APIs with Spring Boot that follow all four practices.

> 💡 If you already know REST APIs in Spring Boot, watch these lectures at 1.5x or 2x speed — but do not skip them. The next sections build on the microservices created here.

---

## 5. 🛠️ Creating a Spring Boot Project

### Step 1: Generate the project with Spring Initializr

Go to **[start.spring.io](https://start.spring.io)** — the official **Spring Initializr**. It creates the whole project structure in a few minutes, so you do not create folders, configure Maven or add dependencies by hand.

| Setting | Value | Why |
|---|---|---|
| **Project** | Maven | The build tool used in the whole course |
| **Language** | Java | — |
| **Spring Boot** | 4.2.0 | Use **4.2.0 or a newer 4.x**. The course also uses Spring Boot 4. See the note below the table |
| **Group** | `com.knowprogram` | Base package for the whole course |
| **Artifact** | `accounts` | First of the three microservices (accounts, loans, cards) |
| **Name** | `accounts` | — |
| **Description** | `Microservice for accounts` | — |
| **Package name** | `com.knowprogram.accounts` | Generated from group + artifact — keep it |
| **Packaging** | **Jar** | The app will later run in a Docker container and on Kubernetes |
| **Configuration** | **YAML** | All properties are written in YAML |
| **Java** | 25 | The latest LTS. Spring Boot 4 needs at least Java 17. Do not use Java 8 or 11 — they force an old Spring Boot version |

> 💡 **What is new in Spring Boot 4 for this project?** Spring Initializr handles most of it for you:
>
> | Change | Spring Boot 3 | Spring Boot 4 |
> |---|---|---|
> | Web starter | `spring-boot-starter-web` | `spring-boot-starter-webmvc` (Initializr still calls it **Spring Web**) |
> | H2 console | Part of Spring Boot | Separate module `spring-boot-h2console`. Initializr adds it when you pick Spring Web + H2 |
> | Test starters | One `spring-boot-starter-test` | One test starter per technology, for example `spring-boot-starter-webmvc-test` |
> | springdoc-openapi | 2.x | **3.x** |
> | JSON library | Jackson 2 | **Jackson 3**. It sorts JSON fields **alphabetically** by default, so a response can list `accountDTO` before `name` |
>
> The Java code (controllers, entities, validation, Swagger annotations) does not change.

> 💡 Use the **same package names, class names and project structure** in every microservice. Then it is easy to compare your code with the reference code and find a problem yourself.

We start with **accounts**. Once it follows all the standards and best practices, loans and cards are much easier to build.

### Step 2: Add dependencies

| Dependency | Why we need it |
|---|---|
| **Spring Web** | Starter for building REST APIs. Brings **Spring MVC** and the **embedded Apache Tomcat** server. |
| **H2 Database** | Lightweight **in-memory** database. No need to install MySQL, PostgreSQL or Oracle to get started. Later, with Docker, we replace H2 with **MySQL** to be closer to production. |
| **Spring Data JPA** | Persistence framework. Work with the DB through **entities and repositories** instead of long JDBC code. |
| **Spring Boot Actuator** | Built-in endpoints to **monitor and manage** the app — health, metrics, operational info — with no custom code. Important for observability. |
| **Spring Boot DevTools** | Faster restarts during development — it reloads only the changed parts. **Local development only**: Spring Boot disables it in production automatically. |
| **Lombok** | Annotations that generate getters, setters, constructors, `equals`, `hashCode` and `toString` at **compile time**. Removes boilerplate. |
| **Validation** | Validate incoming request data — mandatory fields, valid emails, numbers in an allowed range. |

Click **Generate**. The `accounts` Maven project downloads as a ZIP file.

### Step 3: Organize and import the project

1. Create a `microservices` folder, and inside it a `section2` folder. (Section 1 was only theory, so code starts in section 2.)
2. Extract the ZIP and move the `accounts` folder into `section2`.
3. The project already has the full Maven structure: `src`, `pom.xml`, the **Maven wrapper** files and a few config files.
4. Open **IntelliJ IDEA** → **Open** → select the **`section2`** folder, not `accounts`. Later, loans and cards also go into `section2`, so one workspace shows all three microservices.
5. Click **Trust Project**. When IntelliJ shows *"Maven build script found"*, click **Load**. Maven downloads all dependencies the first time — this can take a minute or two.
6. Check the import: open the **Maven tool window** (right side). If `accounts` is listed, the import worked.

> 💡 **IntelliJ Community (free)** is enough for this whole course. **Ultimate (paid)** has more advanced options; use it if your company gives you a licence. Eclipse, NetBeans or any other Java IDE also works — the code is the same.

### Step 4: Understand the entry point

Under `src/main/java`, Spring Initializr created `AccountsApplication` — the **entry point**. Every run starts here.

```java
@SpringBootApplication
public class AccountsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AccountsApplication.class, args);
    }
}
```

`@SpringBootApplication` is one of the most important annotations in Spring Boot. It combines several annotations:

| Annotation inside it | What it does |
|---|---|
| `@SpringBootConfiguration` | Marks the class as a Spring Boot configuration class |
| `@EnableAutoConfiguration` | Turns on auto-configuration |
| `@ComponentScan` | Scans packages so Spring finds all the beans we create |

### Step 5: Build the project

1. **Build → Build Project** (or the shortcut for your OS). This compiles the code and checks all dependencies.
2. If there are errors, open the **Maven** window → **Reload All Maven Projects** to download any missing dependencies.
3. Use the **download** icon in the Maven window → **Download Sources and Documentation**. Then, when you open a framework class such as `SpringApplication`, you see the real source code instead of compiled code.

The project is ready, but it **does not expose any REST API yet**. The next step is to build the first REST API.

---
