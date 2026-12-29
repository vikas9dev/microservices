# Optimizing the Development Workflow with a BOM

> [!NOTE]
> 🛠️ **PROCESS** — hands-on. A shared BOM and parent POM for every service. All the code is in the repo.  
> ⬅️ Previous: [Service Mesh, Istio and mTLS](../19_gateway_api_service_mesh_istio/02_Service_Mesh_Istio_and_mTLS.md)  
> ➡️ Next: [Shared Libraries](02_Shared_Libraries.md)

> 💡 **Everything in this note is in the repo.** The BOM is `peoplebank-bom/pom.xml`. The six service `pom.xml` files use it as their parent. `build-scripts/` installs it before it builds the images.

## Contents

1. [Where We Are](#1--where-we-are)
2. [The Problem — Versions in Every pom.xml](#2--the-problem--versions-in-every-pomxml)
3. [What a BOM Is](#3--what-a-bom-is)
4. [The Parent Chain](#4--the-parent-chain)
5. [The peoplebank-bom pom.xml](#5--the-peoplebank-bom-pomxml)
6. [dependencyManagement vs dependencies](#6--dependencymanagement-vs-dependencies)
7. [Using the BOM in a Service](#7--using-the-bom-in-a-service)
8. [One Image Tag for All Services](#8--one-image-tag-for-all-services)
9. [When One Service Needs a Different Version](#9--when-one-service-needs-a-different-version)
10. [Build Order — Install the BOM First](#10--build-order--install-the-bom-first)
11. [Check That It Works](#11--check-that-it-works)
12. [Course vs Repo](#12--course-vs-repo)
13. [Key Takeaways](#13--key-takeaways)

---

## 1. 🧭 Where We Are

Parts 01–15 built six services: `accounts`, `loans`, `cards`, `configserver`, `gatewayserver` and `message`. Each one is its own Maven project with its own `pom.xml`.

This chapter is a set of **developer tips**. They do not add a feature. They make the code easier to maintain.

| Note | Tip |
|---|---|
| This note | Keep all versions in **one** shared `pom.xml` (a BOM) |
| [Shared Libraries](02_Shared_Libraries.md) | Keep shared Java code (like `ErrorResponseDto`) in **one** library |

> 💡 The course copies an older section (Kafka, no Kubernetes) into a new folder for this demo. The instructor wants to keep Kubernetes out of the topic. In this repo, part 16 changes the same branch. Nothing is copied.

---

## 2. 😣 The Problem — Versions in Every pom.xml

Before part 16, every service `pom.xml` had its own copy of the same settings. Here is the top of `accounts/pom.xml` at that time:

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.0</version>
    <relativePath/> <!-- lookup parent from repository -->
</parent>
...
<properties>
    <java.version>25</java.version>
    <opentelemetry-instrumentation.version>2.34.0-alpha</opentelemetry-instrumentation.version>
    <spring-cloud.version>2026.0.0</spring-cloud.version>
</properties>
```

The same values were repeated in six files:

| Value | Where it was repeated |
|---|---|
| Spring Boot `4.2.0` | `<parent>` of all six services |
| Java `25`, Spring Cloud `2026.0.0`, OpenTelemetry instrumentation `2.34.0-alpha` | `<properties>` of all six services |
| springdoc `3.2.1` | A fixed `<version>` in accounts, loans and cards |
| Jib `3.5.2` and image tag `s17` | The Jib plugin of all six services |
| `spring-cloud-dependencies` import | A `<dependencyManagement>` block in all six services |

Now think of a company with 30 or more services. To move to a new Spring Boot version, a developer must open **every** `pom.xml` and change the same number. It is slow, and it is easy to miss one file. Then two services run on different versions by mistake.

> ⚠️ **The goal:** change a version in **one** place, and every service gets it.

---

## 3. 📦 What a BOM Is

> **A BOM (Bill of Materials) is a special POM (Project Object Model) file. It holds the versions of a set of related dependencies, in one place.**

A BOM has no Java code. It only has versions and dependency details. So its packaging is `pom`, not `jar`.

The course compares it to a Java interface. An interface holds the common contract for all classes that implement it. A BOM holds the common versions for all services that use it.

You already use BOMs without writing one:

| BOM | Who writes it | What it manages |
|---|---|---|
| `spring-boot-dependencies` | Spring Boot | Versions of hundreds of libraries that work with one Boot release |
| `spring-cloud-dependencies` | Spring Cloud | Versions of all Spring Cloud projects (Config, Gateway, Stream, Kubernetes, …) for one release train |
| `peoplebank-bom` | Us | Our own versions, plus the two BOMs above |

There are two ways to use a BOM in Maven:

| Way | How | What you get |
|---|---|---|
| **Import** | `<type>pom</type>` + `<scope>import</scope>` inside `<dependencyManagement>` | Only the versions |
| **Parent** | `<parent>` in the child `pom.xml` | Versions, properties, plugin settings and shared dependencies |

`peoplebank-bom` uses **both**. It imports `spring-cloud-dependencies`. And it is the **parent** of every service. That is why people also call it a **parent POM**.

---

## 4. 🌳 The Parent Chain

Each service now inherits from `peoplebank-bom`. `peoplebank-bom` inherits from Spring Boot's own parent.

```mermaid
flowchart TB
    D["spring-boot-dependencies<br/>(Boot BOM)"] --> P["spring-boot-starter-parent<br/>4.2.0"]
    P --> B["peoplebank-bom<br/>(our BOM + parent POM)"]
    B --> C["common<br/>(module, shared jar)"]
    B --> A["accounts · loans · cards"]
    B --> O["configserver · gatewayserver<br/>· message"]
    classDef boot fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef bom fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef lib fill:#0891B2,stroke:#0891B2,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class D,P boot
    class B bom
    class C lib
    class A,O svc
```

| Level | Gives the children |
|---|---|
| `spring-boot-dependencies` | Versions of Boot-managed libraries (H2, Lombok, Micrometer, OpenTelemetry, Kafka, …) and properties like `${opentelemetry.version}` |
| `spring-boot-starter-parent` | Plugin settings: compiler `-parameters`, `maven.compiler.release` from `java.version`, resource filtering, plugin versions |
| `peoplebank-bom` | Java 25, Spring Cloud `2026.0.0`, versions of libraries Boot does not manage, the Jib version, the image tag, one shared test dependency |
| Each service | Only the dependencies it really needs, with **no** versions |

The `common` module is the shared library. The [next note](02_Shared_Libraries.md) covers it.

---

## 5. 🏗️ The peoplebank-bom pom.xml

The file is `peoplebank-bom/pom.xml`. Here are its main parts.

### 5.1 Parent, coordinates and packaging

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.0</version>
    <relativePath/> <!-- lookup parent from repository -->
</parent>
<groupId>com.knowprogram</groupId>
<artifactId>peoplebank-bom</artifactId>
<version>0.0.1-SNAPSHOT</version>
<!-- A BOM (bill of materials) holds no code: packaging must be pom. -->
<packaging>pom</packaging>
```

| Element | Why |
|---|---|
| `<parent>` = `spring-boot-starter-parent` 4.2.0 | The **only** place in the repo with the Spring Boot version |
| `<relativePath/>` (empty) | Do not look for Boot's parent on disk. Get it from the Maven repository |
| `groupId` / `artifactId` / `version` | The services use these three values to point to this parent |
| `<packaging>pom</packaging>` | Required. A parent POM or a BOM must have `pom` packaging. Without it, you cannot use the file as a BOM or parent |

### 5.2 Properties — every shared version

```xml
<properties>
    <java.version>25</java.version>
    <spring-cloud.version>2026.0.0</spring-cloud.version>
    <opentelemetry-instrumentation.version>2.34.0-alpha</opentelemetry-instrumentation.version>
    <springdoc.version>3.2.1</springdoc.version>
    <jib.version>3.5.2</jib.version>
    <!-- Docker image tag for all services (s20 = course section 20). -->
    <image.tag>s20</image.tag>
    <common-lib.version>1.0.0</common-lib.version>
</properties>
```

| Property | Used by |
|---|---|
| `java.version` | Boot's parent. It sets `maven.compiler.release` from it. Boot's default is 17, so we set 25 |
| `spring-cloud.version` | The `spring-cloud-dependencies` import (section 6) |
| `opentelemetry-instrumentation.version`, `springdoc.version` | `<dependencyManagement>` entries (section 6) |
| `jib.version`, `image.tag` | The Jib plugin in each service (section 8) |
| `common-lib.version` | The `common` library version (next note) |

> 💡 **Child services inherit these properties.** A service can write `${jib.version}` even though the value is not in its own file.

### 5.3 Modules

```xml
<modules>
    <module>common</module>
</modules>
```

`<modules>` makes `peoplebank-bom` a **multi-module** project. When you build the BOM, Maven also builds `common/`. The services are **not** modules. They only point to the BOM as their parent. So you still build each service on its own.

---

## 6. 🔀 dependencyManagement vs dependencies

This is the most important idea in the note. The two blocks look the same, but they do different things.

| Block | What it does | Does the child get the jar? |
|---|---|---|
| `<dependencyManagement>` | Sets the **version** to use **if** a child asks for the dependency | ❌️ No. The child must still declare it |
| `<dependencies>` | Adds the dependency to the parent, and so to **every** child | ✅ Yes, automatically |

### 6.1 dependencyManagement — versions only

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-dependencies</artifactId>
            <version>${spring-cloud.version}</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
        <dependency>
            <groupId>org.springdoc</groupId>
            <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
            <version>${springdoc.version}</version>
        </dependency>
        ...
    </dependencies>
</dependencyManagement>
```

The full block has five entries:

| Entry | Kind | Why it is here |
|---|---|---|
| `spring-cloud-dependencies` | BOM import (`type pom`, `scope import`) | Versions for every Spring Cloud starter |
| `opentelemetry-logback-appender-1.0` | Plain version | Boot does not manage it |
| `opentelemetry-api-incubator` | Plain version `${opentelemetry.version}-alpha` | Boot does not manage it. The version follows Boot's own OpenTelemetry version |
| `springdoc-openapi-starter-webmvc-ui` | Plain version | Boot does not manage it |
| `com.knowprogram:common` | Plain version | Our shared library (next note) |

Why must accounts still list `spring-boot-starter-data-jpa` when the versions are already there? Because Spring Boot has **hundreds** of libraries. accounts needs only a few. `<dependencyManagement>` does not add any of them. The child picks the ones it needs, and the parent gives the version.

> 💡 **`${opentelemetry.version}` is not defined in our files.** It comes from `spring-boot-dependencies`, through the parent chain. This works only because `peoplebank-bom` has Boot's parent.

### 6.2 dependencies — given to every child

```xml
<!-- Dependencies that every service really uses. Each child gets them without declaring them. -->
<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-actuator-test</artifactId>
        <scope>test</scope>
    </dependency>
</dependencies>
```

All six services used `spring-boot-starter-actuator-test`. So part 16 removed it from the six files and put it here **once**. Each service file now has only a comment:

```xml
<!-- spring-boot-starter-actuator-test comes from peoplebank-bom for every service. -->
```

> ⚠️ **Use `<dependencies>` in a parent with care.** Every child gets the jar, even a child that does not need it. Put a dependency here only when **every** service really uses it.

The course shows this trap step by step. It first puts the shared test dependency only in `<dependencyManagement>`, and deletes it from the services. The tests then fail to compile, because no child gets the jar. It moves the dependency to `<dependencies>`, and the errors go away.

---

## 7. 🔗 Using the BOM in a Service

Each service makes three changes. Here is `accounts/pom.xml` now.

### 7.1 The new parent

```xml
<!-- Part 16: the shared BOM is the parent. It holds the Spring Boot, Spring Cloud, Java and library versions. -->
<parent>
    <groupId>com.knowprogram</groupId>
    <artifactId>peoplebank-bom</artifactId>
    <version>0.0.1-SNAPSHOT</version>
    <relativePath>../peoplebank-bom/pom.xml</relativePath>
</parent>
```

| Element | Rule |
|---|---|
| `groupId`, `artifactId`, `version` | Must match the values in `peoplebank-bom/pom.xml` exactly |
| `relativePath` | The path from the service folder to the BOM file. `..` goes up to the repo root, then into `peoplebank-bom/` |

Why write `relativePath`? Maven's default is `../pom.xml`. The repo root has no `pom.xml`. So without `relativePath`, Maven skips the disk and looks only in the Maven repository. That works only if someone installed the BOM there earlier.

The course adds that an IDE often finds the parent on its own. A CI/CD (Continuous Integration / Continuous Delivery) tool does not. It needs the exact path. So always write it.

### 7.2 Remove what the parent now gives

| Removed from each service | Now comes from |
|---|---|
| `<properties>` (Java, Spring Cloud, OpenTelemetry versions) | `peoplebank-bom` properties |
| `<dependencyManagement>` with the `spring-cloud-dependencies` import | `peoplebank-bom` `<dependencyManagement>` |
| `<version>` on the OpenTelemetry and springdoc dependencies | `peoplebank-bom` `<dependencyManagement>` |
| `spring-boot-starter-actuator-test` | `peoplebank-bom` `<dependencies>` |

### 7.3 Dependencies with no version

Every dependency in a service now has only `groupId` and `artifactId`:

```xml
<dependency>
    <groupId>io.opentelemetry.instrumentation</groupId>
    <artifactId>opentelemetry-logback-appender-1.0</artifactId>
</dependency>
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
</dependency>
```

The same is true for Boot starters, Spring Cloud starters, H2 and Lombok. **No service `pom.xml` sets a dependency version any more.** The only `${...}` left in a service is in the Jib plugin.

---

## 8. 🏷️ One Image Tag for All Services

Before part 16, each service had the Jib version and the image tag fixed in its own file (`3.5.2` and `s17`). Now both come from the BOM:

```xml
<plugin>
    <groupId>com.google.cloud.tools</groupId>
    <artifactId>jib-maven-plugin</artifactId>
    <version>${jib.version}</version>
    <configuration>
        <to>
            <image>vikas9dev/${project.artifactId}:${image.tag}</image>
        </to>
    </configuration>
</plugin>
```

| Placeholder | Value for accounts |
|---|---|
| `${project.artifactId}` | `accounts` (from the service's own `pom.xml`) |
| `${image.tag}` | `s20` (from `peoplebank-bom/pom.xml`) |
| Result | `vikas9dev/accounts:s20` |

So the next tag change is a **one-line** change in `peoplebank-bom/pom.xml`.

The build script also reads the tag from the BOM. `build-scripts/build-images.sh` needs the image name for `docker push`. It takes `<image>` from the service file and `<image.tag>` from the BOM:

```bash
tag="$(grep -m1 -oE '<image.tag>[^<]*</image.tag>' "${BOM_DIR}/pom.xml" | sed -E 's#</?image.tag>##g')"
```

So the script and the images can never use different tags.

---

## 9. 🎛️ When One Service Needs a Different Version

Sometimes one service needs a different version from the rest. For example, loans may need an older springdoc. A BOM does not lock you in.

| Way | How | Scope |
|---|---|---|
| Write a `<version>` on the dependency | A version in the child wins over the parent's `<dependencyManagement>` | That one dependency in that one service |
| Override the property | Set the property again in the child `<properties>` | Every place that property is used in that service |

The first way looks like this. This is how every service looked before part 16:

```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>3.2.1</version> <!-- a fixed version here wins over the BOM -->
</dependency>
```

The course shows the first way with Lombok in loans. It then switches back to the BOM version, so all services stay the same.

> ⚠️ **Use this only when you must.** Every override is a service that does not follow the BOM. Write a comment that says why.

No service in this repo overrides a version today.

---

## 10. 🛠️ Build Order — Install the BOM First

From part 16 on, build in this order:

```bash
cd peoplebank-bom && mvn clean install && cd ..   # parent POM + common library, once
cd accounts
mvn clean package
```

Why install the BOM first, when `relativePath` already finds the parent on disk?

| Step | What `mvn clean install` in `peoplebank-bom/` does |
|---|---|
| 1 | Builds the `common` module into a jar |
| 2 | Copies the BOM `pom.xml` and the `common` jar into your local Maven repository (`~/.m2`) |

accounts, loans and cards depend on `com.knowprogram:common`. Maven gets every dependency from a repository, **not** from a folder on disk. So the `common` jar must be in `~/.m2` before these services can build.

> ⚠️ **Run the install again after every change in `peoplebank-bom/`.** Otherwise a service may build against the old `common` jar in `~/.m2`.

The build scripts do this for you. `build-images.sh` and `build-images.cmd` start with this step:

```bash
install_bom() {
  echo "==> Installing peoplebank-bom (parent POM + common library)"
  (cd "${BOM_DIR}" && mvn -q clean install)
}
```

If the install fails, the script stops, and no image is built. It installs the BOM even when you name only some services.

```mermaid
flowchart LR
    S["build-images.sh"] --> I["mvn clean install<br/>in peoplebank-bom"]
    I --> M["~/.m2<br/>(BOM + common jar)"]
    M --> J["mvn compile jib:dockerBuild<br/>per service"]
    J --> D["Docker images<br/>vikas9dev/*:s20"]
    classDef step fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef store fill:#0891B2,stroke:#0891B2,color:#fff
    classDef out fill:#059669,stroke:#059669,color:#fff
    class S,I,J step
    class M store
    class D out
```

---

## 11. ✅ Check That It Works

**The course demo.** The instructor starts the config server, and the log shows the Spring Boot version. He changes the version in the BOM, reloads Maven, and starts the config server again. The log shows the new version. He also builds the config server image with `mvn compile jib:dockerBuild`. He runs it with `docker run -p 8071:8071` and the `s20` tag. The course says the image size did not change.

> 💡 **If the IDE still shows the old version, the cause is the Maven cache.** The course advises you to reload Maven again or restart the IDE.

**In this repo**, you can check the same things from the command line:

| Check | Command (in a service folder, after the BOM install) |
|---|---|
| Final POM after inheritance | `mvn help:effective-pom` |
| Which version each dependency got | `mvn dependency:tree` |
| The image is built with the BOM tag | `mvn compile jib:dockerBuild`, then `docker images vikas9dev/accounts` shows `s20` |
| All images at once | `./build-scripts/build-images.sh` (from the repo root) |

---

## 12. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| BOM project | New IDE module, `src/` deleted, no code | `peoplebank-bom/`. It has a `common` module with code (next note) |
| BOM's parent | **None.** It imports `spring-boot-dependencies` with `<type>pom</type>` and `<scope>import</scope>` | `spring-boot-starter-parent` 4.2.0. An import gives only versions. The parent also keeps Boot's plugin settings: compiler `-parameters`, `maven.compiler.release`, resource filtering and plugin versions |
| Versions in services | Each service still writes `<version>${...}</version>` for third-party libraries (OpenTelemetry, Micrometer, H2, Lombok, springdoc) | Versions sit in the BOM's `<dependencyManagement>`. Services declare dependencies with **no** `<version>` |
| H2, Lombok, Micrometer | Version properties in the BOM. The course says you should pin every third-party version yourself | No properties. Spring Boot already manages a fixed version of each one for every Boot release |
| Build plugins in the BOM | Keeps the generated build section | No `<build>` in the BOM. A `spring-boot-maven-plugin` there would try to repackage the `common` jar, which has no main class. Each service declares the plugin itself |
| Shared test dependency | `spring-boot-starter-test` moved into the BOM's `<dependencies>` | `spring-boot-starter-actuator-test` moved into the BOM's `<dependencies>`. Every service used it |
| Java version properties | `java.version` plus `maven.compiler.source` and `target` | Only `java.version`. Boot's parent sets `maven.compiler.release` from it |
| Image tag | `image.tag` = `s20` | Same. Jib uses `vikas9dev/${project.artifactId}:${image.tag}` |
| Build scripts | Not covered | Both scripts install the BOM first, and read the tag from the BOM |
| Versions | Spring Boot 3.3.x, Java 21 | Spring Boot 4.2.0, Spring Cloud 2026.0.0, Java 25 |
| Starting code | Copies an older section into a new folder | Changes the part 16 branch in place. All six services use the BOM |

---

## 13. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| The problem | The same versions in many `pom.xml` files. An upgrade means editing every file |
| BOM | A POM with `pom` packaging and no code. It holds versions in one place |
| Import vs parent | An import gives only versions. A parent also gives properties, plugin settings and shared dependencies |
| Our parent chain | `spring-boot-dependencies` → `spring-boot-starter-parent` 4.2.0 → `peoplebank-bom` → each service |
| `<dependencyManagement>` | Versions only. The child must still declare the dependency, with no version |
| `<dependencies>` in the parent | Every child gets the jar. Use it only for what every service needs |
| `relativePath` | Points to `../peoplebank-bom/pom.xml`. Without it, Maven looks only in the repository |
| `<modules>` | Builds `common` together with the BOM |
| Image tag | One property, `image.tag` = `s20`, for every Jib image and the build scripts |
| Override | A `<version>` in the child wins. Use it rarely and say why |
| Build order | `mvn clean install` in `peoplebank-bom/` first, and again after every change there |

> 🎯 **Interview Tip:** "We keep all versions in one shared BOM, which is also the parent POM of every service. The BOM itself has Spring Boot's starter parent, so the Boot version is written once and we keep Boot's plugin settings. It imports the Spring Cloud BOM and manages the versions of libraries Boot does not cover, like springdoc. The services list only the dependencies they need, with no versions. The key point is `dependencyManagement` versus `dependencies`: the first only fixes versions, the second adds the jar to every child. So we put only truly shared things, like one test starter, in `dependencies`. A Spring Boot upgrade is now a one-line change, and so is the Docker image tag."
