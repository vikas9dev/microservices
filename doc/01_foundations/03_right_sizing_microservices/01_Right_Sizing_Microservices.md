# How to Right-Size Microservices & Identify Their Boundaries

> 📝 Revision questions for this chapter: [02_Right_Sizing_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/02_Right_Sizing_QnA.md)

## Contents

1. [Approaches to Identify Microservice Boundaries](#1--approaches-to-identify-microservice-boundaries)
2. [How Small Is Too Small? Right-Sizing a Banking App](#2--how-small-is-too-small-right-sizing-a-banking-app)
3. [Why Right-Sizing Matters: An E-Commerce Migration](#3--why-right-sizing-matters-an-e-commerce-migration)
4. [Strangler Fig Pattern: A Safer Path from Monolith to Microservices](#4--strangler-fig-pattern-a-safer-path-from-monolith-to-microservices)
5. [Key Takeaways](#5--key-takeaways)

---

## 1. 📏 Approaches to Identify Microservice Boundaries

In the previous section we solved **challenge 1**: how to build microservices with REST APIs. Building REST APIs is not the hardest part. The real challenge starts now.

**Challenge 2:** how do we decide **what should become a microservice**? In other words, how do we find the right **service boundaries**? This decision is one of the biggest reasons why microservice projects succeed or fail.

### Why the size matters 👕

Think of T-shirt sizes. A person who wears **M** will not choose **XXL** (too loose), and a person who wears **XL** cannot wear **S** (too tight). Agile teams use the same idea when they size user stories as S, M, L or XL.

| Size | What goes wrong |
|---|---|
| ❌️ **Too large** | The service becomes a **mini-monolith**. You lose independent deployment and easy maintenance. |
| ❌️ **Too small** | Hundreds of tiny services. Each one needs deployment, monitoring, logging, configuration, security, networking and communication with others. This becomes an **operational nightmare**. |
| ✅ **Right size** | Not too big, not too small — the right size for the **business capability** it represents. |

Two common approaches help to find the right size: **domain-driven sizing** and **event storming sizing**.

### Approach 1: Domain-driven sizing

This is the most popular approach. Every organization has **business domains**. In our PeopleBank application, the domains are **accounts, loans and cards**. Each domain is a separate business capability, which is why we built three microservices.

Real applications are rarely this simple. In a very large bank, the loans department alone may have hundreds of developers working on dozens of products. One huge loans microservice may be the wrong choice there.

So organizations bring together **domain experts, architects, business analysts, product owners, developers and clients**. They study questions like:

- What possibilities does this domain have?
- Which teams work on it?
- Which business capabilities change independently?
- Which operations naturally belong together?

In large organizations these discussions can take **several months**. The team first proposes boundaries based on assumptions. After development starts, they keep refining them: sometimes they **split** a large service, sometimes they **merge** small ones.

> 💡 **Right-sizing is not a one-time activity. It is an ongoing process.**

**Limitation:** this approach depends heavily on people who know the business deeply. Finding all those experts and collecting their knowledge takes a lot of time.

### Approach 2: Event storming sizing

This approach starts from **business events**. Imagine about 20 stakeholders in one room — developers, testers, architects, business analysts, product owners and clients. Each one gets a stack of sticky notes.

1. **Events** — the facilitator asks: *"What events can happen in this application?"* People write events such as *customer created*, *payment completed*, *loan approved*, *card issued*, *money transferred*.
2. **Commands** — for each event, ask: *"What command triggers this event?"* For example, the customer clicks **Pay Now**, which triggers *payment completed*.
3. **Reactions** — after each event, ask: *"What happens next?"* For example: deduct money from the account, update the transaction history, send a notification. One reaction can become the command for another event, so the full business workflow appears naturally.
4. **Group by domain** — finally, group the events by business domain (accounts, loans, cards, payments). Each group points to a microservice boundary.

```mermaid
flowchart LR
    C["Command<br/>Customer clicks Pay Now"] --> E["Event<br/>Payment completed"]
    E --> R["Reaction<br/>Deduct money, notify"]
    R -. "can trigger" .-> C2["Next command"]
    E --> G["Group events<br/>by domain"]
    G --> B["Microservice<br/>boundaries"]

    classDef cmd fill:#0891B2,stroke:#0891B2,color:#fff
    classDef evt fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef react fill:#D97706,stroke:#D97706,color:#fff
    classDef result fill:#059669,stroke:#059669,color:#fff
    class C,C2 cmd
    class E evt
    class R react
    class G,B result
```

The steps of a real event storming workshop (from the [Lucid blog on event storming](https://lucid.co/blog/ddd-event-storming)):

1. Invite the right people.
2. Give them unlimited modeling space (colour-coded sticky notes).
3. Explore the business domain: identify domain events → connect them to commands → connect them to reactions.
4. Identify the domain (microservice) boundaries.

### Comparison

| | Domain-driven sizing | Event storming sizing |
|---|---|---|
| Starts from | Business domains and capabilities | Business events |
| Needs | Deep domain experts | Anyone who has seen the system work |
| Speed | Slow (can take months) | Fast |
| Style | Analysis and discussion | Interactive, visual workshop |
| Good for | Organizations with experts available | Mixed technical and non-technical groups |

> 🎯 **Interview tip:** "How would you identify the boundaries of a microservice?" is a common question. Explain both approaches, and describe event storming (events → commands → reactions → group by domain) with confidence. This [Lucid blog post on event storming](https://lucid.co/blog/ddd-event-storming) shows how these workshops run in real companies.

When you design microservices, don't start with *"How many microservices do we need?"*. Ask *"What is the right boundary for each business capability?"*

---

## 2. 🏦 How Small Is Too Small? Right-Sizing a Banking App

A bank has run a large monolith for years and now wants to move to microservices. Before writing any code, leadership must answer: **how many microservices should we build, and what should each one own?**

The CTO asks three independent architecture teams to study the business and propose boundaries.

| Team | Proposal | Services |
|---|---|---|
| **Team 1** | Group related capabilities to keep the count low | 2 — (Saving + Trading account), (Cards + Loans) |
| **Team 2** | One service per major business capability | 4 — Saving account, Trading account, Cards, Loans |
| **Team 3** | Split even further by product | Many — Saving, Trading, Debit card, Credit card, Home loan, Vehicle loan, Personal loan |

```mermaid
flowchart LR
    subgraph T1["Team 1: 2 services (too large)"]
        direction TB
        A1["Saving Account<br/>+ Trading Account"]
        B1["Cards + Loans"]
    end
    subgraph T2["Team 2: 4 services (right size)"]
        direction TB
        A2["Saving Account"]
        A3["Trading Account"]
        B2["Cards"]
        B3["Loans"]
    end
    subgraph T3["Team 3: 7 services (depends on the business)"]
        direction TB
        A4["Saving Account"]
        A5["Trading Account"]
        C1["Debit Card"]
        C2["Credit Card"]
        L1["Home Loan"]
        L2["Vehicle Loan"]
        L3["Personal Loan"]
    end

    %% invisible links keep the order: Team 1, then Team 2, then Team 3
    T1 ~~~ T2 ~~~ T3

    classDef large fill:#DC2626,stroke:#DC2626,color:#fff
    classDef right fill:#059669,stroke:#059669,color:#fff
    classDef small fill:#D97706,stroke:#D97706,color:#fff
    class A1,B1 large
    class A2,A3,B2,B3 right
    class A4,A5,C1,C2,L1,L2,L3 small
```

> 🖼️ *The three proposals side by side: red = too large, green = right size, amber = fine only if the products really differ.*

### You are the CTO — which one do you approve?

**Team 1 — ❌️ too large.** Saving and trading accounts become tightly coupled, and so do cards and loans. If the cards team releases a feature, the loans team may be affected too. Deployment independence drops and coordination between teams grows.

**Team 2 — ✅ the best fit for this bank.** Each major business capability has its own service. Each team can:

- develop and deploy independently,
- choose its own technology stack if needed,
- change without affecting unrelated domains.

This is the **loose coupling** we aim for.

**Team 3 — depends on the business.** It is not wrong. If debit and credit cards have completely different business rules, separate teams, different release cycles and different scaling needs, splitting them makes sense. The same goes for the three loan types. But in this bank, these products share most of their logic. Separate services would add **more deployments, monitoring, networking, configuration and maintenance** for very little benefit.

> 📝 The course builds only **accounts, loans and cards**, not separate saving and trading account services. The saving/trading split is only an example to explain right-sizing. More services would just repeat the same topics.

### There is no perfect design on day one

Microservice boundaries change as new products arrive and traffic patterns change. Splitting a large service or merging small ones are both normal. Ask **"Which design best fits our current business needs?"**, not "Which design is correct?". Keep the architecture flexible, so it can change with the business.

---

## 3. 🛒 Why Right-Sizing Matters: An E-Commerce Migration

### The early days: a monolith that worked well

A young e-commerce startup built a simple monolith. With a small team and few customers, this was the **right choice**.

- One backend server.
- The **mobile app** called it through **REST APIs**; the **website** was a traditional **MVC** web application on the same backend.
- All modules — **identity, catalog, orders, invoices, sales, marketing** — were packaged and deployed together.
- All modules shared **one relational database**.

It was easy to build, test, deploy and troubleshoot.

### A few years later: the monolith becomes a bottleneck

The startup grew to millions of daily customers and several engineering teams. The same architecture started to slow the business down.

| Problem | What happened |
|---|---|
| **Complexity** | Thousands of features; people left, new people joined. No single engineer understood the whole code base. |
| **Tight coupling** | A change in one module could break another, so every small change needed full regression testing. A tiny change could take weeks to reach production. |
| **Deployment** | A small bug fix in the invoice module meant rebuilding and redeploying the whole application. One unstable module could bring down everything. |
| **Technology lock-in** | A team could not easily adopt a new framework or database, because all modules shared one stack. |
| **Team organization** | Independent agile teams were hard to form; teams kept waiting on each other. |

At this point the architecture itself had become a **business problem**, so the company moved to microservices.

### The new architecture

```mermaid
flowchart LR
    subgraph CLIENTS["Client apps"]
        direction TB
        M["Mobile app"]
        W["Website<br/>Angular / React"]
    end

    subgraph HOST["Docker host"]
        direction LR
        GW["API Gateway"]
        subgraph SERVICES["Microservices, each with its own database"]
            direction TB
            ID["Identity MS<br/>RDBMS"]
            CAT["Catalog MS<br/>RDBMS"]
            ORD["Order MS<br/>MongoDB"]
            INV["Invoices MS<br/>MongoDB"]
            SAL["Sales MS<br/>Redis cache"]
            MKT["Marketing MS<br/>Redis cache"]
        end
        BUS["Event bus<br/>Kafka / RabbitMQ"]
    end

    M --> GW
    W --> GW
    GW --> ID & CAT & ORD & INV & SAL & MKT
    ID & CAT & ORD & INV & SAL & MKT <-. "events" .-> BUS

    classDef client fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef gateway fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef sql fill:#DC2626,stroke:#DC2626,color:#fff
    classDef nosql fill:#059669,stroke:#059669,color:#fff
    classDef cache fill:#0891B2,stroke:#0891B2,color:#fff
    classDef bus fill:#D97706,stroke:#D97706,color:#fff
    class M,W client
    class GW gateway
    class ID,CAT sql
    class ORD,INV nosql
    class SAL,MKT cache
    class BUS bus
```

> 🖼️ *Clients call only the API gateway. Each service owns its database (red = RDBMS, green = MongoDB, blue = Redis) and exchanges events through the event bus.*

- **API gateway** — all client requests pass through it. It is the single entry point. The gateway and the services run in containers on a Docker host.
- **Independent services** — identity, catalog, order, invoice, sales and marketing. Each owns one business capability.
- **Database per service** — each team picks the best storage: identity and catalog → relational DB (RDBMS), orders and invoices → NoSQL (MongoDB) for large transaction volume, sales and marketing → Redis for fast caching.
- **Asynchronous communication** — services publish events to an event bus such as **Kafka** or **RabbitMQ**. For example, a login event triggers OTP verification; an order-placed event sends an email or SMS. This makes the system faster, more scalable and more resilient. (We build this later in the course.)
- **Independent teams** — each team owns its service, so delivery is much faster.

### The key takeaway

All these benefits come **only because the boundaries were right**. If the company had created **50 tiny services** instead of 6 well-designed ones, it would have more deployments, networking, monitoring, configuration and infrastructure — new problems instead of solutions.

> 💡 Right-sizing matters when you **build a new system** and equally when you **migrate a monolith**. The boundaries decide whether the migration succeeds or becomes an operational nightmare.

---

## 4. 🌱 Strangler Fig Pattern: A Safer Path from Monolith to Microservices

The **Strangler Fig pattern** is a migration pattern to **gradually replace a legacy system** with a new one, **piece by piece**, without breaking the existing functionality.

### Why the name? 🌿

A **strangler fig** plant grows around an existing tree. Over time it covers the tree completely. In the end only the new plant remains, and the old tree is gone. Software migration with this pattern works the same way: the new system grows around the old one until the old one is no longer needed.

| Early stage — the first microservice | Later stage — the new system takes over |
|---|---|
| <img src="img/01-strangler-fig-early.jpg" alt="Young strangler fig roots growing down the trunk of a host tree" width="300"/> | <img src="img/02-strangler-fig-wrapping.jpg" alt="Thick strangler fig roots wrapped around and covering a host tree trunk" width="300"/> |
| Thin fig roots grow down the host tree. The host still does all the work — like a monolith with its first microservice beside it. | The fig's roots now wrap most of the trunk — like most traffic already going to the microservices. Finally the host dies and only the fig remains. |

> 🖼️ *Left: a young strangler fig starting on a host tree. Right: a strangler fig wrapping its host.*  
> Sources: [Tree with strangler fig, Lord Howe Island](https://commons.wikimedia.org/wiki/File:Tree_with_strangler_fig_Lord_Howe_Island.jpg) by Poyt448, Peter Woodard · License: [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) — [Strangler fig on a tree](https://commons.wikimedia.org/wiki/File:Strangler_fig_on_a_tree.jpg) by Vinayaraj · License: [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/). Both via Wikimedia Commons.

### When to use it

- ✅ You are modernizing a **large or complex** legacy system. (For a small system, this pattern is not needed.)
- ✅ You want to avoid the risk of a complete rewrite, called a **big bang migration** — switching from the old system to the new one on a single day.
- ✅ The legacy system must **keep running** during the move.

### Example: a banking monolith

A bank's monolith contains **accounts, cards and loans**.

1. Right-size the microservices first (for example, with domain-driven sizing).
2. Move **accounts** to a new microservice. Cards and loans stay in the monolith.
3. When accounts runs well in production, move **cards**.
4. When the team is happy with the results, move **loans**.
5. The monolith is no longer needed.

```mermaid
flowchart LR
    subgraph ST1["Stage 1"]
        direction TB
        M1["MONOLITHIC APP<br/>accounts + cards + loans<br/>(large)"]
    end
    subgraph ST2["Stage 2"]
        direction TB
        A2{{"accounts service"}}
        M2["Monolithic app<br/>cards + loans"]
        A2 ~~~ M2
    end
    subgraph ST3["Stage 3"]
        direction TB
        C3{{"cards service"}}
        A3{{"accounts service"}}
        M3["monolith<br/>loans"]
        C3 ~~~ A3 ~~~ M3
    end
    subgraph ST4["Stage 4"]
        direction TB
        L4{{"loans service"}}
        C4{{"cards service"}}
        A4{{"accounts service"}}
        L4 ~~~ C4 ~~~ A4
    end

    ST1 ==> ST2 ==> ST3 ==> ST4

    classDef mono fill:#D97706,stroke:#D97706,color:#fff
    classDef accounts fill:#059669,stroke:#059669,color:#fff
    classDef cards fill:#0891B2,stroke:#0891B2,color:#fff
    classDef loans fill:#7C3AED,stroke:#7C3AED,color:#fff
    class M1,M2,M3 mono
    class A2,A3,A4 accounts
    class C3,C4 cards
    class L4 loans
```

> 🖼️ *Over time the microservices stack up (hexagons) and the monolith (amber box) shrinks, until only microservices remain.*

### The four phases

| Phase | What happens |
|---|---|
| **1. Identification** | Decide how many microservices you need — right-size them (for example, with the domain-driven approach). |
| **2. Transformation** | Rewrite components of the legacy system as microservices, using newer technologies. |
| **3. Co-existence** | The monolith and the microservices run **side by side**. A **strangler facade** — usually an **API gateway** — routes traffic between them. |
| **4. Elimination** | Remove the legacy system. All traffic goes to the microservices. |

### Benefits

| Benefit | Why |
|---|---|
| **Minimal risk** | Only one piece moves at a time. Problems are small and easy to handle, and lessons from the first migration help with the next ones. |
| **Incremental migration** | No big bang. A big bang is hard to roll back and leaves little room to handle surprises. Small steps give time to learn and fix issues. |
| **Better testing and validation** | Both systems are live, so you can split traffic (for example **50/50**), compare the results of the legacy system and the microservice, and move to **100%** when confident. |
| **Easy rollback** | If the microservice misbehaves, send 100% of the traffic back to the monolith. |

> 📝 In practice, the migrated code (for example, accounts) often **stays inside the monolith** during co-existence. It is just **dead code**, because no traffic reaches it any more. This is what makes rollback possible.

> 🎯 **Interview tip:** "How would you migrate a legacy application to microservices?" — explain the Strangler Fig pattern: right-size first, move one domain at a time behind an API gateway (the strangler facade), shift traffic gradually, and retire the monolith at the end.

---

## 5. ✅ Key Takeaways

- Building REST APIs is the easy part. **Choosing service boundaries** is one of the most important architectural decisions.
- A service that is **too large** becomes a mini-monolith; services that are **too small** create operational overhead.
- **Domain-driven sizing** starts from business domains and needs experts; **event storming** starts from business events and is fast and collaborative.
- There is **no perfect design on day one**. Boundaries are refined over time — split or merge as the business changes.
- Right boundaries enable independent teams, independent deployment, a database per service and the freedom to choose technology.
- To migrate a monolith safely, use the **Strangler Fig pattern**: identification → transformation → co-existence (API gateway as the strangler facade) → elimination.
