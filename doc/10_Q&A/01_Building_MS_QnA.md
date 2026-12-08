# Building Microservices using Spring Boot — Q&A

**Building Microservices using Spring Boot — Q&A** | Interview questions from the course section on building the accounts, loans and cards microservices with Spring Boot.

- [1. Spring Boot](#spring-boot)
- [2. Configuration](#configuration)
- [3. REST API Basics](#rest-api-basics)
- [4. Data Layer](#data-layer)
- [5. Auditing](#auditing)
- [6. DTO Pattern](#dto-pattern)
- [7. Code Design](#code-design)
- [8. Exception Handling](#exception-handling)
- [9. Validation](#validation)
- [10. API Documentation](#api-documentation)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Spring Boot](#spring-boot) | 5 |
| 2 | [Configuration](#configuration) | 3 |
| 3 | [REST API Basics](#rest-api-basics) | 3 |
| 4 | [Data Layer](#data-layer) | 3 |
| 5 | [Auditing](#auditing) | 5 |
| 6 | [DTO Pattern](#dto-pattern) | 3 |
| 7 | [Code Design](#code-design) | 3 |
| 8 | [Exception Handling](#exception-handling) | 3 |
| 9 | [Validation](#validation) | 2 |
| 10 | [API Documentation](#api-documentation) | 2 |
| | **Total** | **32** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [Building microservices using Spring Boot](../01_foundations/02_building_microservices_using_spring_boot/01_introduction.md)

---

<a id="spring-boot"></a>

## 1. Spring Boot

1. **🍃 Why is Spring Boot a good fit for microservices? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The traditional way — package a WAR/EAR, install Tomcat, deploy by hand, restart — does not scale to hundreds of services. Spring Boot fixes this:

- **Auto-configuration** — sets sensible defaults from the dependencies you add.
- **Embedded server** — Tomcat/Jetty/Undertow is inside the app; no separate install.
- **Starter dependencies** — one starter brings all the matching libraries.
- **Actuator** — health, metrics and monitoring endpoints out of the box.
- **Cloud-ready** — easy to put in Docker, run on Kubernetes, deploy to the cloud.

---

</details>

---

2. **📦 What is a fat JAR (uber JAR / self-contained JAR)? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

One executable JAR that holds the **business logic + all dependencies + the embedded web server**. Copy it to any machine with Java and run `java -jar app.jar`. No server install needed.

---

</details>

---

3. **🏷️ What does `@SpringBootApplication` do? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

It combines three annotations:

| Annotation | Job |
|---|---|
| `@SpringBootConfiguration` | Marks the class as a configuration class |
| `@EnableAutoConfiguration` | Turns on auto-configuration |
| `@ComponentScan` | Finds beans in this package and its sub-packages |

If some classes live **outside** the main package, add `@ComponentScan`, `@EnableJpaRepositories` and `@EntityScan` with those packages.

---

</details>

---

4. **🛠️ Is Spring Boot DevTools safe in production? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Yes. DevTools gives fast restarts during **local development** only. Spring Boot disables it automatically when the app runs as a packaged JAR in production.

---

</details>

---

5. **🔨 Why does `mvn clean build` fail? Which Maven command builds the JAR? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Maven has **no phase called `build`**. `build` is a Gradle task name. So Maven stops with an error:

```
[ERROR] Unknown lifecycle phase "build". You must specify a valid lifecycle phase or a goal ...
```

Use one of the real lifecycle phases:

| Command | What it does |
|---|---|
| `mvn clean compile` | Compile only |
| `mvn clean test` | Compile and run the tests |
| `mvn clean package` | Compile, test and build the JAR in `target/`. **The usual one** |
| `mvn clean verify` | Like `package`, plus extra checks such as integration tests |
| `mvn clean install` | Like `package`, plus a copy of the JAR in the local `~/.m2` repository |
| `mvn clean package -DskipTests` | Build the JAR without running the tests |

- 🔗 A phase runs **every phase before it**. So `package` already runs `compile` and `test`.
- 🧹 `clean` is a separate lifecycle. It deletes the `target/` folder first.

🎯 **Interview Tip:** "Maven has three lifecycles: `clean`, `default` and `site`. The default lifecycle runs phases in order — `validate`, `compile`, `test`, `package`, `verify`, `install`, `deploy`. Running one phase runs all the phases before it."

<details>
<summary><strong>🤔 Doubt: Then why is the Jib command `mvn compile jib:dockerBuild`? 🛠️</strong></summary>

`jib:dockerBuild` is a plugin **goal**, not a phase. A goal runs only itself. So the command first runs the `compile` phase, then the Jib goal builds the image from the compiled classes. Jib comes later, in the Docker section.

---

</details>
<br/>

---

</details>

---

<a id="configuration"></a>

## 2. Configuration

1. **🌍 What does `port: ${SERVER_PORT:8081}` mean? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

It reads the value from the environment, with a fallback:

- If the system **has** a variable `SERVER_PORT`, that value is used.
- If it does **not**, the default after the `:` — `8081` — is used.

Without a default (`${SERVER_PORT}`), the app **fails to start** when the variable is missing. The same syntax works for any property (DB URL, logging pattern, etc.).

💡 **Why it matters:** the same JAR or Docker image runs in every environment; only the environment variables change. No rebuild to change a port or URL.

---

</details>

---

2. **📄 Why use `application.yml` instead of `application.properties`? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- Hierarchy by indentation — no repeated prefixes like `spring.datasource.`.
- Easier to read for nested config.
- Same format as Docker Compose, Kubernetes and most cloud tools.

⚠️ **Watch out:** indentation must use **spaces, never tabs**.

---

</details>

---

3. **🗄️ Why use H2 at the start? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

H2 is an **in-memory** database. No DB server to install, so you can focus on microservices. Data is lost on restart. Later (with Docker) it is replaced by MySQL, which is closer to production.

---

</details>

---

<a id="rest-api-basics"></a>

## 3. REST API Basics

1. **🔀 Which HTTP method should you use for each CRUD operation? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Operation | Method |
|---|---|
| Create | `POST` |
| Read | `GET` |
| Replace whole resource | `PUT` |
| Update some fields | `PATCH` |
| Delete | `DELETE` |

Never create data with `GET`, and never read or update with `DELETE`.

---

</details>

---

2. **✅ What are the four REST API best practices from this section? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

1. Use the **right HTTP method** for each operation.
2. **Validate input** — never trust the client.
3. **Handle exceptions** and return a meaningful error, not a generic 500.
4. **Document** the APIs (OpenAPI / Swagger).

---

</details>

---

3. **⏱️ Is REST synchronous or asynchronous? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Synchronous** — the caller waits for the response. For asynchronous communication, use Kafka or message queues (covered later).

---

</details>

---

<a id="data-layer"></a>

## 4. Data Layer

1. **🧬 Why `@MappedSuperclass` on `BaseEntity`? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

It is not a table itself. Its fields (`createdAt`, `createdBy`, `updatedAt`, `updatedBy`) become columns in **every** entity that extends it. This avoids repeating the audit columns in each entity.

---

</details>

---

2. **⚠️ Why avoid Lombok `@Data` on JPA entities? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

`@Data` generates `equals`, `hashCode` and `toString` over all fields. With JPA this can cause problems (lazy-loaded fields, changing IDs, endless loops in relations). Use `@Getter`, `@Setter`, `@ToString` on entities. `@Data` is fine on DTOs.

---

</details>

---

3. **🔁 Why do custom delete methods like `deleteByCustomerId` need `@Transactional` and `@Modifying`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A method that **changes data** must run inside a transaction. Custom repository methods do not get one by default, so add `@Transactional`; without it, the call fails with "No EntityManager with actual transaction available". Built-in methods like `deleteById` already have it.

`@Modifying` tells Spring Data the query changes data. It is **required** for a `@Query("UPDATE …" / "DELETE …")` method. For a derived `deleteBy…` method, `@Transactional` is the one that matters; the course adds `@Modifying` too, to make the intent clear.

---

</details>

---

<a id="auditing"></a>

## 5. Auditing

1. **🕒 What do `@CreatedDate`, `@CreatedBy`, `@LastModifiedDate` and `@LastModifiedBy` do? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

They are **Spring Data auditing annotations**, from the package `org.springframework.data.annotation`. You put them on entity fields. Spring then fills those fields **automatically** when the entity is saved, so you never call `setCreatedAt(...)` by hand.

| Annotation | Field in `BaseEntity` | Filled when | Value comes from |
|---|---|---|---|
| `@CreatedDate` | `createdAt` | First save (**insert**) | Current date-time |
| `@CreatedBy` | `createdBy` | First save (**insert**) | `AuditorAware.getCurrentAuditor()` |
| `@LastModifiedDate` | `updatedAt` | Every **update** | Current date-time |
| `@LastModifiedBy` | `updatedBy` | Every **update** | `AuditorAware.getCurrentAuditor()` |

🧠 **In Simple Words:**

- **Date** annotations → Spring uses the **clock**.
- **By** annotations → Spring asks **your `AuditorAware` bean** "who is making this change?"

In the accounts microservice:

```java
@CreatedDate
@Column(name = "created_at", nullable = false, updatable = false)
private LocalDateTime createdAt;

@CreatedBy
@Column(name = "created_by", nullable = false, updatable = false)
private String createdBy;

@LastModifiedDate
@Column(name = "updated_at", insertable = false)
private LocalDateTime updatedAt;

@LastModifiedBy
@Column(name = "updated_by", insertable = false)
private String updatedBy;
```

---

</details>

---

2. **👤 Where does the "who" value for `@CreatedBy` / `@LastModifiedBy` come from? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

From a bean that implements `AuditorAware<T>`. `T` is the type of the "by" field (here `String`).

```java
@Component("auditAwareImpl")
public class AuditAwareImpl implements AuditorAware<String> {

    @Override
    public Optional<String> getCurrentAuditor() {
        return Optional.of("ACCOUNTS_MS");
    }
}
```

- Right now it returns a fixed name, `"ACCOUNTS_MS"`, so every row says the accounts microservice made the change.
- In a real app with Spring Security, it returns the **logged-in user's name** (read from `SecurityContextHolder`).
- `@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")` tells Spring **which** bean to use. The name must match the `@Component("...")` name.
- If it returns `Optional.empty()`, the "by" fields stay `null`. Because `created_by` is `nullable = false`, the insert would then **fail**.

---

</details>

---

3. **🧩 What three things must be in place for the auditing annotations to work? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Missing any one of them → the fields silently stay `null` (and the insert fails on the NOT NULL columns).

| # | What | Where |
|---|---|---|
| 1 | `@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")` | Main application class — turns auditing on |
| 2 | `@EntityListeners(AuditingEntityListener.class)` | `BaseEntity` — the listener that fills the fields before insert/update |
| 3 | An `AuditorAware<String>` bean | `AuditAwareImpl` — only needed for `@CreatedBy` / `@LastModifiedBy` |

The two **date** annotations need only #1 and #2.

```mermaid
flowchart LR
    S["repository.save(entity)"] --> L["AuditingEntityListener<br/>@PrePersist / @PreUpdate"]
    L --> C["Clock<br/>@CreatedDate, @LastModifiedDate"]
    L --> A["AuditorAware bean<br/>@CreatedBy, @LastModifiedBy"]
    C --> E["Entity fields filled"]
    A --> E
    E --> DB[("INSERT / UPDATE")]

    classDef primary fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef secondary fill:#0891B2,stroke:#0891B2,color:#fff
    classDef success fill:#059669,stroke:#059669,color:#fff
    class S,L primary
    class C,A secondary
    class E,DB success
```

- Then remove all manual `setCreatedAt(...)` / `setCreatedBy(...)` code from the services.

---

</details>

---

4. **🔐 Why `updatable = false` on created fields and `insertable = false` on updated fields? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The annotations decide **what value goes into the Java field**. `@Column` decides **whether Hibernate writes it to the DB**.

- `createdAt` / `createdBy` → `updatable = false`: written once at insert, **never overwritten** by a later update.
- `updatedAt` / `updatedBy` → `insertable = false`: **not written at insert**, so they stay `NULL` until the first real update.

💡 **A detail worth knowing:** by default, Spring **also** sets `@LastModifiedDate` / `@LastModifiedBy` on the **first save**. (`@EnableJpaAuditing` has `modifyOnCreate = true` by default.) So right after a create, the Java object has `updatedAt` set, but `insertable = false` keeps it out of the DB. In the H2 console, `updated_at` shows `NULL` after a create and gets a value only after an update.

---

</details>

---

5. **🚫 When are the audit fields not filled automatically? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

They are filled by a **JPA entity listener** (`@PrePersist` / `@PreUpdate`), not by the database. So they work only when an **entity** is saved through JPA (`repository.save(...)`). They are **not** filled for:

- Native SQL (`@Query(nativeQuery = true)`) or bulk JPQL `UPDATE ... SET ...` queries — these skip the entity lifecycle.
- Rows inserted directly in the DB (for example, from `data.sql` or the H2 console).
- A `save(...)` where **nothing changed** — Hibernate sees no change, runs no `UPDATE`, so `updatedAt` stays the same.

---

</details>

---

<a id="dto-pattern"></a>

## 6. DTO Pattern

1. **📨 Why use DTOs instead of returning entities? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- **Hide internal fields** — IDs, audit columns, DB structure stay private.
- **Combine data** — one response can carry customer **and** account details.
- **Decouple** — the DB schema can change without breaking the API contract.
- Validation and API-doc annotations go on the DTO, not on the entity.

---

</details>

---

2. **🤔 Is using DTOs really a standard practice? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Yes — at the API boundary**, it is the standard in Spring / enterprise Java and in almost every microservices codebase. But it is a default with a real cost, not a law.

✅ **Why teams use DTOs — what goes wrong if you return or accept the entity directly:**

| Problem | What goes wrong |
|---|---|
| **Over-posting (mass assignment)** | The client sends `{"customerId": 5, "createdBy": "x"}` in a create request, and JPA saves fields the client should never set. A real security bug. |
| **Leaking internal fields** | IDs, audit columns and internal flags appear in the JSON response. |
| **API tied to the DB schema** | Rename a column and every client breaks. With a DTO, the API contract stays the same. |
| **Lazy loading / JSON errors** | Jackson serializing an entity can cause `LazyInitializationException`, extra queries, or endless loops with two-way relations. |
| **One response, several entities** | The fetch API returns customer **and** account. No single entity has that shape. |

⚠️ **The cost:**

- **More code** — a mapper plus two near-copies of each class (`Customer` and `CustomerDto` are almost the same).
- For a **small CRUD app or internal tool**, this cost can be bigger than the benefit. Some teams return entities directly there, or use **Spring Data REST** — a valid choice.

💡 **How modern teams reduce the cost:**

- **Java `record`s** for DTOs — short and immutable, no Lombok needed:

```java
public record AccountsDto(
        Long accountNumber,
        String accountType,
        String branchAddress) {
}
```

- **MapStruct** — generates mapper code at compile time. (The course writes mappers by hand to teach the idea.)
- **Spring Data projections** (interface or record) for read-only queries that need only some columns.

🎯 **Interview Tip:** Say it like this:

> "Yes, I use DTOs at the API boundary — mainly to decouple the API contract from the DB schema and to prevent over-posting, and to shape responses that combine several entities. For small internal CRUD services the mapping cost may not pay off. I keep the cost low with records and MapStruct."

---

</details>

---

3. **🔄 What is the job of a mapper class? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

It copies data between an entity and a DTO (`mapToCustomerDto`, `mapToCustomer`, …). In this section the mappers are written by hand with static methods.

---

</details>

---

<a id="code-design"></a>

## 7. Code Design

1. **📌 Constants: `interface` or `final` class with a `private` constructor — which is better? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**A `final` class with a `private` constructor.** An interface that only holds constants is a known anti-pattern — the **constant interface** (*Effective Java*, Item 22).

```java
public final class AccountConstants {

    private AccountConstants() {
        // restrict instantiation
    }

    public static final String SAVINGS = "Savings";
    public static final String STATUS_201 = "201";
}
```

❌️ **Why the interface is worse:**

| Problem | Explanation |
|---|---|
| Interfaces are meant to define a **type** | "A class that implements me *can do* X". A constants interface has no behaviour. |
| Anyone can `implements` it | Just to write `SAVINGS` instead of `AccountConstants.SAVINGS`. Nothing stops it. |
| Constants leak into that class's API | They become part of its public API and every subclass's — hard to remove later. |
| You cannot block it | A `final` class can't be extended; a `private` constructor stops instances. |

- The interface's only advantage is shorter code (fields are implicitly `public static final`). A **static import** gives the class version the same short names.
- Better still: related values (status code + message) can be an **enum**, and business data (a default branch address) belongs in **configuration**.
- All three microservices (accounts, loans, cards) now use the `final` class version.

📘 More: Java anti-patterns note → [§4.13 Constant interface](../../../java/2_design_patterns/14_Anti_Patterns_in_Java.md#413-constant-interface) (local link — works inside the velocity workspace).

---

</details>

---

2. **🧱 Is a service interface needed with only one implementation? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**No.** An `IAccountService` + `AccountServiceImpl` pair with a single implementation is a **habit**, not a requirement. It adds one more file and one more jump in the IDE (Ctrl+Click lands on the interface, not the code) and gives nothing back — YAGNI.

🧠 **Why the habit exists, and why it no longer holds:**

| Old reason | Still true? |
|---|---|
| Spring AOP (`@Transactional`) needed an interface — early Spring used JDK dynamic proxies, which work only through interfaces | ❌️ No. Spring uses **class-based (CGLIB) proxies**, and Spring Boot makes them the default (`proxyTargetClass = true`). |
| "You can't mock a class" in tests | ❌️ No. Mockito mocks concrete classes. |
| "Program to an interface" | Partly — it means depend on an abstraction **where variation is possible**, not wrap every class. |

✅ **When an interface *does* earn its place — even with one implementation:**

1. **An external dependency you may swap** — payment gateway, SMS provider, credit-bureau API. Define `PaymentGateway` in your own terms; switching providers, or plugging in a fake for local runs, touches one class.
2. **A module boundary** — in a multi-module or hexagonal ("ports and adapters") design, the core owns the interface and another module implements it (Dependency Inversion).
3. **A library used by other teams** — publish the interface, keep the implementation private.

📝 **Notes:**

- With **two** implementations (for example, two databases), the abstraction usually belongs one layer lower — at the **repository**, not the service.
- The `I` prefix (`IAccountService`) is a C#/.NET habit. Java style is plain names: `AccountService`.
- Adding an interface later is cheap: IntelliJ **Refactor → Extract Interface**. That is exactly why you do not need it up front.
- All three microservices (accounts, loans, cards) now use a single `@Service` class with no interface.

🎯 **Interview Tip:** Say it like this:

> "Not by default. An interface with one implementation adds indirection with no benefit — Spring proxies classes and Mockito mocks classes, so the old reasons are gone. I add one when there's real variation: an external provider I may swap, or a module boundary where the core shouldn't depend on the implementation. Extracting it later is a one-step refactor."

---

</details>

---

3. **💉 `@AllArgsConstructor` or `@RequiredArgsConstructor` for injection? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Constructor injection is right — but use `@RequiredArgsConstructor` with `private final` fields, not `@AllArgsConstructor`.** This holds even with only one dependency.

```java
@RestController
@RequestMapping(path = "/api", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class AccountsController {

    private final AccountService accountService;
}
```

✅ **Why constructor injection (instead of `@Autowired` on a field):**

- **`final` dependencies** — set once, never `null`, never replaced.
- **Easy unit tests** — `new AccountsController(mockService)`, no Spring, no reflection.
- **Fails at startup** if a bean is missing, not later with an NPE.
- **No `@Autowired` needed** — since Spring 4.3, a class with one constructor is autowired automatically.

⚠️ **Why not `@AllArgsConstructor`:**

| | `@AllArgsConstructor` | `@RequiredArgsConstructor` |
|---|---|---|
| Constructor parameters | **Every** non-static field | Only `final` (and `@NonNull`) fields |
| Risk | Add `private int retryCount = 3;` → it becomes a constructor parameter → Spring looks for an `int` bean → **startup fails** | A non-final helper field stays out of the constructor |
| Intent | "All fields are inputs" | "These `final` fields are my dependencies" |

- Keep `@AllArgsConstructor` where it fits: **entities and DTOs** (for example `new ResponseDto(STATUS_201, MESSAGE_201)`).
- All controllers and services in accounts, loans and cards now use `@RequiredArgsConstructor` + `private final` (the course uses `@AllArgsConstructor` or `@Autowired` fields).
- Field injection is covered as an anti-pattern in the Java anti-patterns note, §3.12.

🎯 **Interview Tip:** Say it like this:

> "Constructor injection with `private final` fields. With Lombok I use `@RequiredArgsConstructor`, not `@AllArgsConstructor` — that one turns every field into a constructor argument, so adding an ordinary field can break startup. With one constructor Spring needs no `@Autowired`, and the class is easy to unit-test with plain `new`."

---

</details>

---

<a id="exception-handling"></a>

## 8. Exception Handling

1. **🛡️ How does global exception handling work? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- Create a class with `@ControllerAdvice` (or `@RestControllerAdvice`).
- Add one method per exception with `@ExceptionHandler(SomeException.class)`.
- Each method returns a standard `ErrorResponseDto`: API path, error code, message, time.
- Add a handler for `Exception.class` as a **catch-all**, so any unexpected error returns a clean `500`.

```mermaid
flowchart LR
    R["HTTP request"] --> CT["Controller"]
    CT --> SV["Service"]
    SV -- "throws ResourceNotFoundException" --> GH["@RestControllerAdvice<br/>GlobalExceptionHandler"]
    GH --> ER["ErrorResponseDto<br/>+ 404"]
    GH --> CA["Catch-all Exception<br/>→ 500"]

    classDef primary fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef secondary fill:#0891B2,stroke:#0891B2,color:#fff
    classDef danger fill:#DC2626,stroke:#DC2626,color:#fff
    classDef warning fill:#D97706,stroke:#D97706,color:#fff
    class R,CT,SV secondary
    class GH primary
    class ER warning
    class CA danger
```

---

</details>

---

2. **⚖️ What do `@ResponseStatus` on an exception class and `@ExceptionHandler` do differently? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- `@ResponseStatus(HttpStatus.NOT_FOUND)` on the exception sets only the HTTP status if nothing else handles it.
- `@ExceptionHandler` in the global handler controls the **full response body and status**. When both exist, the handler wins.

---

</details>

---

3. **🚦 Should a failed update or delete return `417` or `500`? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**`500`** — not `417`. This project returns `500 INTERNAL_SERVER_ERROR` with `ResponseDto(STATUS_500, MESSAGE_500_UPDATE / MESSAGE_500_DELETE)`.

- `417 Expectation Failed` has one narrow meaning in RFC 9110: the server cannot meet the client's `Expect` request header (for example `Expect: 100-continue`). Some tutorials use it for business failures. That is a misuse, and clients and gateways will misread it.
- A more exact design picks the code from the **reason**: `400` for bad input, `404` when the record does not exist, `409` for a conflict, `500` for an unexpected error.
- Many teams drop the `boolean` return completely. The service succeeds or throws, and the global handler maps each exception to its code.

---

</details>

---

<a id="validation"></a>

## 9. Validation

1. **📍 Where do `@Valid` and `@Validated` go? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Annotation | Where | Why |
|---|---|---|
| `@Validated` | On the **controller class** | Enables validation of method parameters like `@RequestParam` |
| `@Valid` | Before `@RequestBody` | Validates the fields of the request DTO |
| `@Pattern`, `@NotEmpty`, … | On DTO fields, or directly on a `@RequestParam` | The actual rules |

---

</details>

---

2. **🧾 How do you return field-level validation errors? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Make the global handler extend `ResponseEntityExceptionHandler` and override `handleMethodArgumentNotValid(...)`. Read `ex.getBindingResult().getAllErrors()` and build a `Map` of **field name → message**. Return it with `400 BAD_REQUEST`.

> ⚠️ **Note:** this handles `@Valid` on `@RequestBody`. A broken rule on a `@RequestParam` (with `@Validated` on the class) throws a **different** exception: `ConstraintViolationException`. Without its own handler it goes to the catch-all `Exception` handler and returns **500**. So add an `@ExceptionHandler(ConstraintViolationException.class)` that loops over `getConstraintViolations()` and returns the same `{param: message}` map with 400. All three microservices have this handler.

---

</details>

---

<a id="api-documentation"></a>

## 10. API Documentation

1. **📚 How do you document REST APIs with springdoc-openapi? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- Add `springdoc-openapi-starter-webmvc-ui` (version must match your Spring Boot version).
- Open `/swagger-ui.html` — the UI is generated with no code.
- Improve it with annotations:

| Annotation | Where | Purpose |
|---|---|---|
| `@OpenAPIDefinition` | Main class | Title, version, contact, license, external docs |
| `@Tag` | Controller | Group name and description |
| `@Operation` | Endpoint | Summary and description |
| `@ApiResponse(s)` | Endpoint | Each status code the endpoint can return |
| `@Schema` | DTO class and fields | Name, description, example values |

---

</details>

---

2. **🔍 Why does `ErrorResponseDto` not appear in Swagger by default? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

springdoc reads the controller methods, and they only return success DTOs. Error responses come from the global handler, which springdoc does not see. Fix: add `content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))` to the `@ApiResponse` for `500` (and other error codes).

---

</details>

---
