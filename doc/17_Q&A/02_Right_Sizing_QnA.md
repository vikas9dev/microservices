# How to Right-Size Microservices & Identify Their Boundaries — Q&A

**How to Right-Size Microservices & Identify Their Boundaries — Q&A** | Interview questions on microservice boundaries, domain-driven sizing, event storming and the Strangler Fig migration pattern.

- [1. Right-Sizing Basics](#right-sizing-basics)
- [2. Finding Service Boundaries](#finding-service-boundaries)
- [3. Right-Sizing in Practice](#right-sizing-in-practice)
- [4. Strangler Fig Pattern](#strangler-fig-pattern)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Right-Sizing Basics](#right-sizing-basics) | 2 |
| 2 | [Finding Service Boundaries](#finding-service-boundaries) | 4 |
| 3 | [Right-Sizing in Practice](#right-sizing-in-practice) | 3 |
| 4 | [Strangler Fig Pattern](#strangler-fig-pattern) | 6 |
| | **Total** | **15** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [How to right-size microservices](../01_foundations/03_right_sizing_microservices/01_Right_Sizing_Microservices.md)

---

<a id="right-sizing-basics"></a>

## 1. Right-Sizing Basics

1. **📏 What is "right-sizing" a microservice, and why does it matter? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Right-sizing means choosing **what each microservice owns**, so that it matches one business capability.

| Size | Problem |
|---|---|
| ❌️ Too large | Becomes a **mini-monolith** — no independent deployment, hard to maintain |
| ❌️ Too small | Hundreds of services, each needing deployment, monitoring, logging, config, security and networking — an **operational nightmare** |
| ✅ Right size | Matches one business capability; teams work and deploy independently |

Building REST APIs is the easy part. Choosing the boundaries decides whether a microservice project succeeds or fails.

---

</details>

---

2. **🔄 Is right-sizing done once at the start of a project? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**No.** It is an **ongoing process**. The first boundaries are based on assumptions. As products, traffic and teams change, you **split** a large service or **merge** small ones. Both are normal. There is no perfect design on day one.

---

</details>

---

<a id="finding-service-boundaries"></a>

## 2. Finding Service Boundaries

1. **🧭 How would you identify the boundaries of a microservice? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Two common approaches:

1. **Domain-driven sizing** — start from the business domains (accounts, loans, cards). Domain experts, architects, business analysts, product owners and developers study which capabilities change independently and which operations belong together.
2. **Event storming sizing** — run a workshop and start from business events (see question 2.3 below).

Ask *"What is the right boundary for each business capability?"*, not *"How many microservices do we need?"*

🎯 **Interview Tip:** Mention both approaches, then describe event storming step by step. It shows you can find boundaries even without deep domain experts.

---

</details>

---

2. **⏳ What is the limitation of domain-driven sizing? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

It depends heavily on people with **deep business knowledge**. Finding all those experts and collecting their knowledge is slow — in large organizations it can take **months**.

---

</details>

---

3. **🗒️ How does an event storming workshop work? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

All stakeholders (developers, testers, architects, BAs, product owners, clients) get sticky notes.

1. **Events** — "What can happen in this application?" → *payment completed*, *loan approved*, *card issued*.
2. **Commands** — "What triggers this event?" → the customer clicks **Pay Now**.
3. **Reactions** — "What happens next?" → deduct money, update history, send a notification. A reaction can become the command for the next event.
4. **Group by domain** — group the events (accounts, loans, cards, payments). Each group points to a service boundary.

```mermaid
flowchart LR
    C["Command<br/>Customer clicks Pay Now"] --> E["Event<br/>Payment completed"]
    E --> R["Reaction<br/>Deduct money, notify"]
    R -. "can trigger" .-> C2["Next command"]
    E --> G["Group events<br/>by domain"]
    G --> B["Service<br/>boundaries"]

    classDef cmd fill:#0891B2,stroke:#0891B2,color:#fff
    classDef evt fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef react fill:#D97706,stroke:#D97706,color:#fff
    classDef result fill:#059669,stroke:#059669,color:#fff
    class C,C2 cmd
    class E evt
    class R react
    class G,B result
```

---

</details>

---

4. **⚖️ Domain-driven sizing vs event storming — what is the difference? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Domain-driven sizing | Event storming |
|---|---|---|
| Starts from | Business domains | Business events |
| Needs | Deep domain experts | Anyone who has seen the system work |
| Speed | Slow (months) | Fast |
| Style | Analysis and discussion | Interactive, visual workshop |

---

</details>

---

<a id="right-sizing-in-practice"></a>

## 3. Right-Sizing in Practice

1. **💳 A bank wants to split cards into debit-card and credit-card services. Good idea? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**It depends on the business.** Split them only if they have different business rules, separate teams, different release cycles or different scaling needs. If they share most of their logic, separate services just add deployments, monitoring, networking and config for little benefit.

The reverse mistake is grouping unrelated capabilities (for example cards + loans in one service). Then one team's release affects the other, and the teams are tightly coupled.

---

</details>

---

2. **🏚️ What problems push a growing company from a monolith to microservices? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Problem | Example |
|---|---|
| Complexity | No single engineer understands the whole code base |
| Tight coupling | A change in one module breaks another, so every change needs full regression testing |
| Deployment | A small invoice bug fix means redeploying the whole application |
| Technology lock-in | One stack for all modules; hard to adopt a new framework or database |
| Team organization | Teams depend on each other and cannot release independently |

A monolith is still the **right choice for a small startup** — easy to build, test and deploy. It becomes a problem only when the company and team grow.

---

</details>

---

3. **🗄️ Why does each microservice have its own database? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

So each team can change its data model without affecting others, and pick the best storage for its needs — for example a relational DB for the catalog, NoSQL for high-volume orders, Redis for fast caching. A shared database couples the services again.

---

</details>

---

<a id="strangler-fig-pattern"></a>

## 4. Strangler Fig Pattern

1. **🌱 How would you migrate a legacy monolith to microservices? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Use the **Strangler Fig pattern**: replace the monolith **piece by piece** while it keeps running.

1. Right-size the services first.
2. Move one domain (for example accounts) to a microservice.
3. Put an **API gateway** in front as the **strangler facade**, so it routes each request to the monolith or the new service.
4. Shift traffic gradually; when the service is stable, move the next domain.
5. When nothing is left in the monolith, retire it.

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

🎯 **Interview Tip:** This is the standard answer to "How are you migrating your legacy application to microservices?". Name the pattern, then walk through the four phases (see the next questions).

---

</details>

---

2. **🌳 Why is it called "Strangler Fig"? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A strangler fig plant grows around a host tree until it covers it completely, and the old tree is no longer needed. The new system grows around the old one in the same way.

---

</details>

---

3. **🪜 What are the four phases of the Strangler Fig pattern? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Phase | What happens |
|---|---|
| **Identification** | Right-size: decide which microservices you need |
| **Transformation** | Rewrite legacy components as microservices |
| **Co-existence** | Monolith and microservices run side by side; a strangler facade (usually an API gateway) routes the traffic |
| **Elimination** | Remove the legacy system; all traffic goes to the microservices |

---

</details>

---

4. **💥 What is a big bang migration, and why avoid it? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Switching from the old system to the new one **on a single day**, after a complete rewrite. It is risky: it is hard to roll back, and surprises are hard to handle. The Strangler Fig pattern migrates **incrementally** instead, so each step is small and the team learns as it goes.

---

</details>

---

5. **🧪 How does the Strangler Fig pattern make testing and rollback easier? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Both systems are live during co-existence, so you can:

- split traffic (for example **50/50**) between the monolith and the microservice,
- compare their results,
- move to **100%** on the microservice once you are confident,
- or send **100% back to the monolith** if the microservice misbehaves.

The migrated code often stays in the monolith as **dead code** (no traffic reaches it), which is what makes the rollback possible.

---

</details>

---

6. **🚫 When should you not use the Strangler Fig pattern? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

When the legacy system is **small**. Then a direct rewrite is simpler. The pattern pays off for **large or complex** systems, when you want to avoid a big bang migration, or when the old system must keep running during the move.

---

</details>

---
