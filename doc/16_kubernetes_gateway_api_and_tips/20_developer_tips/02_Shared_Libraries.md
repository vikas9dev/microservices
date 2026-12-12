# Shared Libraries in Microservices

> [!NOTE]
> 🛠️ **PROCESS** — hands-on: move duplicate code into a shared library module under the BOM.  
> ⬅️ Previous: [Optimizing the Development Workflow](01_Optimizing_Development_Workflow.md)  
> ➡️ Next: End of the course notes. Practise with the [Interview Q&A](../../17_Q%26A/)

> 💡 **Everything in this note is in the repo.** The library is `peoplebank-bom/common/`. The services that use it are `accounts/`, `loans/` and `cards/`.

## Contents

1. [Where We Are](#1--where-we-are)
2. [The Problem — Duplicate Code](#2--the-problem--duplicate-code)
3. [Three Ways to Share Code](#3--three-ways-to-share-code)
4. [The Course's Warning — Share or Duplicate?](#4--the-courses-warning--share-or-duplicate)
5. [What Belongs in a Shared Library](#5--what-belongs-in-a-shared-library)
6. [Step 1 — The common Module](#6--step-1--the-common-module)
7. [Step 2 — Register It in the BOM](#7--step-2--register-it-in-the-bom)
8. [Step 3 — Move ErrorResponseDto](#8--step-3--move-errorresponsedto)
9. [Step 4 — Use It in the Services](#9--step-4--use-it-in-the-services)
10. [Step 5 — Build Order](#10--step-5--build-order)
11. [Changing the Library Later](#11--changing-the-library-later)
12. [Course vs Repo](#12--course-vs-repo)
13. [Key Takeaways](#13--key-takeaways)

---

## 1. 🧭 Where We Are

The previous note built `peoplebank-bom`. BOM means **Bill of Materials**. It is one parent POM (Project Object Model) for every service. It holds the Spring Boot, Spring Cloud, Java and library versions in one place.

That note shared **versions**. This note shares **code**. We add a small library module under the same BOM. Then we move one duplicated class into it.

---

## 2. 🔁 The Problem — Duplicate Code

Microservice developers often write the same code in many services.

In PeopleBank, the example is the error DTO. DTO means **Data Transfer Object**. Each service had its own copy:

| Service | Class before part 16 |
|---|---|
| accounts | `com.knowprogram.accounts.dto.ErrorResponseDTO` |
| loans | `com.knowprogram.loans.dto.ErrorResponseDto` |
| cards | `com.knowprogram.cards.dto.ErrorResponseDto` |

The loans and cards copies were the same, line for line. The accounts copy had a different name and a slightly different shape (section 12).

The supporting services do not need this DTO:

- `configserver`
- `gatewayserver`
- `message`

The course adds: every **new** business service will need this DTO too. So the copies will grow.

The first idea is simple: create a common library, move the duplicate code into it, and import it in each service. The course says this is the basic idea, but **how** you build the library matters.

---

## 3. 🧱 Three Ways to Share Code

The course compares three approaches.

| # | Approach | What it looks like | Problem |
|---|---|---|---|
| 1 | **One shared Maven project** | Utility, security and logging code all in one library | It becomes a big "fat jar". A service that needs only the utilities still carries security and logging code in its Docker image |
| 2 | **Many small libraries** | One Maven project per topic: utility, security, logging | A real system ends up with 20 or 30 such projects. Each change needs its own pull request. Each project has its own version number to publish and track |
| 3 | **Multi-module project under the BOM** ✅ | One Maven project with many modules. Each module covers one topic: logging, security, auditing | None of the above. All modules share one parent (the BOM). They live in the same Git repo, so versions are easy to manage |

The course recommends approach 3. A service picks only the modules it needs, like in approach 2. But everything lives in one place, so there is no explosion of repos and versions.

```mermaid
flowchart TB
    BOM["peoplebank-bom<br/>(parent POM, packaging pom)"]
    C["common module<br/>ErrorResponseDto"]
    F["future modules<br/>(security, logging, ...)"]
    A["accounts"]
    L["loans"]
    CA["cards"]
    BOM -->|"module"| C
    BOM -.->|"module"| F
    C -->|"dependency"| A
    C -->|"dependency"| L
    C -->|"dependency"| CA
    classDef bom fill:#2563EB,stroke:#2563EB,color:#fff
    classDef lib fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef future fill:#6B7280,stroke:#6B7280,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class BOM bom
    class C lib
    class F future
    class A,L,CA svc
```

> 💡 `peoplebank-bom` is also the **parent** of every service. That arrow is not drawn, to keep the picture small. The previous note covers it.

---

## 4. ⚖️ The Course's Warning — Share or Duplicate?

The course gives a clear disclaimer. **Sharing code between microservices is a debated topic.** Some developers are against it. Others support it. There is no single right answer.

The course's simple rule:

| The shared code... | Course's advice |
|---|---|
| Brings **no** coupling problems and **no** deployment problems | Use a shared library. That is fine |
| Creates **tight coupling** between services | Think again. Is it really worth it? |
| Makes the **deployment process complex** | Think again |
| Is already causing problems | It is not worth it. In the instructor's opinion, keep the duplicate code in each service instead |

So duplication is not always bad. A little duplicate code is often cheaper than a library that ties services together.

### Why a shared library can hurt

These are the usual costs. The course names coupling and deployment. The rest follow from them.

| Cost | What happens |
|---|---|
| **Coupling** | Services that share a class now change together. One team's change can break another team's build |
| **Versioning** | Each library change needs a new version. Every service must decide when to move to it |
| **Release coordination** | A breaking change in the library forces every user of it to change, build and deploy |
| **Hidden weight** | A big library adds code and dependencies to every image, even unused ones (approach 1) |

And the main benefit: one fix lands in one place. Every service gets it on its next build.

---

## 5. 🧩 What Belongs in a Shared Library

The course lists common code like **utility classes, configurations, logging, security and auditing**. The demo moves one DTO.

A safe guide (general practice, not only the course):

| ✅ Good to share | ❌️ Keep out of a shared library |
|---|---|
| Small, stable, technical code | **Business logic.** Each service owns its own rules |
| A common error format, like `ErrorResponseDto` | **Domain models and entities**, like an `Accounts` or `Loans` entity. Sharing them ties the services' data models together |
| Cross-cutting setup: logging, security, auditing helpers | Code that changes often |
| Code that almost every business service needs | Code that only one or two services use |

The rule behind it: each microservice should own its data and its business rules. A shared library should only hold the "plumbing" that is the same everywhere.

The repo follows this. `common` holds one class, and its description says so: *"only code that every service needs"*.

---

## 6. 🛠️ Step 1 — The common Module

In the course, the instructor creates a new module named `common` inside the BOM project, with IntelliJ's "New Module" wizard. The settings are Java, Maven, packaging `jar`, with Spring Web and Lombok. Then he cleans up the generated `pom.xml`.

Here is the repo's `peoplebank-bom/common/pom.xml` (comments shortened):

```xml
<parent>
    <groupId>com.knowprogram</groupId>
    <artifactId>peoplebank-bom</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</parent>
<groupId>com.knowprogram</groupId>
<artifactId>common</artifactId>
<!-- Same value as common-lib.version in the parent pom. -->
<version>1.0.0</version>
<packaging>jar</packaging>

<dependencies>
    <!-- For HttpStatus in ErrorResponseDto. -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-webmvc</artifactId>
    </dependency>
    <dependency>
        <groupId>org.projectlombok</groupId>
        <artifactId>lombok</artifactId>
        <optional>true</optional>
    </dependency>
    <!-- For the OpenAPI @Schema annotations. -->
    <dependency>
        <groupId>org.springdoc</groupId>
        <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    </dependency>
</dependencies>
```

What to notice:

| Line | Why |
|---|---|
| Parent = `peoplebank-bom` | Not `spring-boot-starter-parent`. The module gets all versions from the BOM, like the services do |
| `<version>1.0.0</version>` | The library has **its own** version. It must equal the BOM property `common-lib.version` (section 7) |
| No versions on the dependencies | The BOM (and Spring Boot behind it) manages them |
| `spring-boot-starter-webmvc` | `ErrorResponseDto` uses `HttpStatus` from Spring Web |
| Lombok is `optional` | Lombok is only needed at compile time. `optional` stops it from flowing into the services through `common` |
| springdoc | The DTO has OpenAPI `@Schema` annotations |

### A plain library, not an app

The `common` module is **only a library**. Nobody should run it.

- The course deletes the generated `CommonApplication` main class. The repo's module has no main class at all.
- The repo's `<build>` section has **no** `spring-boot-maven-plugin`. So Maven builds a normal jar. It does not repackage it as a runnable Spring Boot app.
- The build only sets up Lombok as an annotation processor for the compiler.

```xml
<!-- A plain library jar: no spring-boot-maven-plugin, so the jar is not repackaged as an app. -->
<build>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-compiler-plugin</artifactId>
            <configuration>
                <annotationProcessorPaths>
                    <path>
                        <groupId>org.projectlombok</groupId>
                        <artifactId>lombok</artifactId>
                    </path>
                </annotationProcessorPaths>
            </configuration>
        </plugin>
    </plugins>
</build>
```

---

## 7. 📋 Step 2 — Register It in the BOM

Three changes in `peoplebank-bom/pom.xml`.

**1. A version property.** The library version lives here, next to the other versions.

```xml
<!-- Version of the shared library in common/. Keep it equal to the <version> in common/pom.xml. -->
<common-lib.version>1.0.0</common-lib.version>
```

**2. A `<modules>` list.** Now the parent knows about its child module. A build of the BOM also builds `common`.

```xml
<!-- Shared libraries, one module per topic. Add more modules (for example security) here. -->
<modules>
    <module>common</module>
</modules>
```

**3. A `<dependencyManagement>` entry.** Services can now add `common` without writing a version.

```xml
<dependency>
    <groupId>com.knowprogram</groupId>
    <artifactId>common</artifactId>
    <version>${common-lib.version}</version>
</dependency>
```

> ⚠️ **Two places hold the number `1.0.0`:** `common-lib.version` in the BOM, and `<version>` in `common/pom.xml`. They must match. If they do not, the services ask for a version that was never installed, and the build fails.

---

## 8. 📦 Step 3 — Move ErrorResponseDto

The shared class is `com.knowprogram.common.dto.ErrorResponseDto`:

```java
@Schema(name = "ErrorResponse", description = "Schema to hold error details")
@Data
@AllArgsConstructor
@Builder
public class ErrorResponseDto {
    @Schema(description = "API path invoked by client")
    private String apiPath;
    @Schema(description = "Error Code representing the error happened")
    private HttpStatus errorCode;
    @Schema(description = "Error Message representing the error happened")
    private String errorMessage;
    @Schema(description = "Time representing the error happened")
    private LocalDateTime errorTime;
}
```

It is the loans/cards version, moved as it is: `@Data @AllArgsConstructor @Builder` and four fields.

Then the three old copies are **deleted**:

- `accounts/src/main/java/com/knowprogram/accounts/dto/ErrorResponseDTO.java`
- `loans/src/main/java/com/knowprogram/loans/dto/ErrorResponseDto.java`
- `cards/src/main/java/com/knowprogram/cards/dto/ErrorResponseDto.java`

Now the class exists in only one place.

---

## 9. 🔌 Step 4 — Use It in the Services

If you build now, you get compile errors. The services do not know about `common` yet.

### pom.xml

accounts, loans and cards each add the dependency, without a version:

```xml
<!-- Shared library from peoplebank-bom/common (ErrorResponseDto). The BOM sets its version. -->
<dependency>
    <groupId>com.knowprogram</groupId>
    <artifactId>common</artifactId>
</dependency>
```

Only these three services add it. `configserver`, `gatewayserver` and `message` have the BOM as parent, but they do not depend on `common`. They do not need the DTO, so they do not carry it.

### Imports

Every class that uses the DTO changes its import:

| Service | Files changed |
|---|---|
| accounts | `AccountsController`, `CustomerController`, `GlobalExceptionHandler` |
| loans | `LoansController`, `GloabalExceptionHandler` |
| cards | `CardsController`, `GloabalExceptionHandler` |

In loans and cards, only the import line changes:

```java
// before
import com.knowprogram.cards.dto.ErrorResponseDto;

// after
import com.knowprogram.common.dto.ErrorResponseDto;
```

In accounts, the class name changes too: `ErrorResponseDTO` becomes `ErrorResponseDto`. The builder code stays the same:

```java
@ExceptionHandler(Exception.class)
public ResponseEntity<ErrorResponseDto> handleGlobalException(Exception exception, WebRequest webRequest) {
    ErrorResponseDto errorResponseDto = ErrorResponseDto.builder()
        .apiPath(webRequest.getDescription(false))
        .errorCode(HttpStatus.INTERNAL_SERVER_ERROR)
        .errorMessage(exception.getMessage())
        .errorTime(LocalDateTime.now())
        .build();
    return new ResponseEntity<>(errorResponseDto, HttpStatus.INTERNAL_SERVER_ERROR);
}
```

> 💡 In the course, IntelliJ did not fix every import by itself. The instructor opened each failing class and rebuilt. If your IDE does the same, just update the import line by hand.

---

## 10. 🏗️ Step 5 — Build Order

A service finds its **parent** POM through `relativePath` (`../peoplebank-bom/pom.xml`). But `common` is a normal **dependency**. Maven looks for dependencies in your local Maven repository (`~/.m2`). So the `common` jar must be installed there first.

```bash
cd peoplebank-bom && mvn clean install && cd ..   # parent POM + common library
cd accounts
mvn clean package
```

`mvn clean install` in `peoplebank-bom` builds the parent and the `common` module, and installs both into `~/.m2`.

| When | What to do |
|---|---|
| First build on a new machine | Install the BOM first |
| After any change under `peoplebank-bom/` | Install the BOM again |
| Build all images | `./build-scripts/build-images.sh` installs the BOM for you first. If that step fails, it builds no image |

The course checks the result by building the accounts image with Jib (`mvn compile jib:dockerBuild`). If that fails on your machine, the course says the `common` module is not installed yet. The fix is `mvn clean install`, as above.

---

## 11. 🔄 Changing the Library Later

Say you add a field to `ErrorResponseDto`. The steps:

1. Change the class in `peoplebank-bom/common/`.
2. Raise the version: `<version>` in `common/pom.xml` **and** `common-lib.version` in the BOM.
3. Run `mvn clean install` in `peoplebank-bom`.
4. Rebuild and redeploy each service that should get the change.

Keep two facts in mind:

- **The version is set in one place, the BOM.** So every service that rebuilds gets the new version. You cannot move one service to `1.1.0` and keep another on `1.0.0` without overriding the version in that service.
- **`ErrorResponseDto` is part of the public API.** It is the JSON body of every error from accounts, loans and cards. A change to it changes the error response of all three services. Clients may depend on that shape.

This is the coupling the course warns about (section 4). For a small, stable DTO it is fine. For fast-changing code, it would hurt.

---

## 12. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Module name | `common` under the course's BOM | `common` under `peoplebank-bom` |
| Group ID | The course's own group | `com.knowprogram` |
| Library version | A BOM property used inside the module's own `<version>` | `1.0.0` written directly in `common/pom.xml`, with a comment. The BOM property `common-lib.version` must match it. Maven warns when a project's own version is an expression |
| Web dependency | Spring Web starter | `spring-boot-starter-webmvc` (the Spring Boot 4 name) |
| Lombok | Version taken from the parent | No version (managed through the BOM), and marked `optional` |
| Build section | All build config removed. It comes from the parent | Only the compiler's Lombok annotation processor. No `spring-boot-maven-plugin`, so it is a plain library jar |
| Main class | Generated `CommonApplication` deleted | None |
| Shared DTO | One `ErrorResponseDto` | Same. It is the loans/cards version |
| accounts DTO | — | accounts had its own `ErrorResponseDTO`, with `@Schema` **example values** (for example `example = "/accounts/fetch"`) and no `@AllArgsConstructor`. The shared DTO has no example values. So the accounts OpenAPI docs no longer show those examples |
| Services that use it | accounts, loans, cards | Same. `configserver`, `gatewayserver` and `message` do not |
| Check | Build the accounts image with Jib | `build-scripts/` installs the BOM first, then builds every image (tag `s20`) |

---

## 13. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| The problem | The same class (`ErrorResponseDto`) was copied into accounts, loans and cards |
| Approach 1: one big library | Becomes a fat jar. Services carry code they never use |
| Approach 2: many small libraries | 20–30 projects, many pull requests and versions to manage |
| Approach 3: modules under the BOM ✅ | One parent, one Git repo, one module per topic. The course recommends it |
| Share or duplicate? | A debated topic. Share only if it brings no coupling or deployment problems. Otherwise the course prefers duplicate code |
| What to share | Small, stable, technical code. Never business logic or domain models |
| `common` module | Plain library jar: parent `peoplebank-bom`, no `spring-boot-maven-plugin`, Lombok `optional`, version `1.0.0` |
| BOM changes | `common-lib.version` property, `<modules>`, and a `dependencyManagement` entry |
| Who uses it | Only accounts, loans and cards |
| Build order | `cd peoplebank-bom && mvn clean install` before building a service |
| Changing it | Raise both version numbers, install, rebuild every user. The error JSON of all three services changes together |

> 🎯 **Interview Tip:** "Our accounts, loans and cards services each had a copy of the same error DTO. We moved it into a shared library. We did not build one big common jar, because every service would then carry code it never uses. We also did not create a separate repo for every small library, because of the many versions and pull requests. Instead, the library is a module under our parent BOM, in the same repo. Each service adds only the modules it needs, and the BOM sets the version. But I keep shared libraries small. They hold only stable, technical code like the error format. Business logic and domain models stay inside each service. If shared code would couple the services or make deployment harder, I would rather keep a little duplicate code."
