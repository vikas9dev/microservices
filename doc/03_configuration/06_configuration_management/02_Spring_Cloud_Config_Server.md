# Spring Cloud Config Server — Setup, Backends and Encryption

> [!NOTE]  
> 🛠️ **PROCESS** — step-by-step, hands-on. Theory is in [01_Config_Basics_Profiles_and_Externalizing.md](01_Config_Basics_Profiles_and_Externalizing.md).

## Contents

1. [What Is Spring Cloud Config?](#1--what-is-spring-cloud-config)
2. [Create the Config Server Project](#2--create-the-config-server-project)
3. [Backend 1 — Classpath](#3--backend-1--classpath)
4. [Connect a Microservice as a Config Client](#4--connect-a-microservice-as-a-config-client)
5. [Backend 2 — File System](#5--backend-2--file-system)
6. [Backend 3 — GitHub Repository](#6--backend-3--github-repository)
7. [Encrypt Sensitive Properties](#7--encrypt-sensitive-properties)
8. [Secure the Config Server in Production](#8--secure-the-config-server-in-production)
9. [Key Takeaways](#9--key-takeaways)

---

## 1. ☁️ What Is Spring Cloud Config?

Spring Boot alone can externalize configuration. But each microservice still keeps its own properties. With many services and many environments, this does not scale.

**Spring Cloud Config** solves this. It is a Spring Cloud project for **centralized configuration** in distributed systems such as microservices. It moves configuration out of the application code and into one central place.

### Two core parts

| Part | What it does |
|---|---|
| **Central configuration repository** | Stores the properties of all services and all environments in one place. It can be a Git repo, a file system folder or a database. |
| **Config Server** | A Spring Boot app. It reads the repository and serves the properties to microservices over HTTP. |

Each microservice (accounts, loans, cards) is a **config client**. At startup it calls the Config Server and gets the properties for its name and its active profile.

```mermaid
flowchart LR
    REPO["Config repository<br/>Git / file system / classpath"] --> CS["Config Server<br/>port 8071"]
    CS -->|"/accounts/prod"| A["accounts<br/>8080"]
    CS -->|"/loans/prod"| L["loans<br/>8090"]
    CS -->|"/cards/prod"| C["cards<br/>9000"]

    classDef repo fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef server fill:#0891B2,stroke:#0891B2,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class REPO repo
    class CS server
    class A,L,C svc
```

### Benefits

| Benefit | What it means |
|---|---|
| **Central management** | All configuration lives in one place. |
| **Same values everywhere** | Every instance of a service gets the same properties for an environment (dev, QA, prod). |
| **Scale** | One server can serve configuration for hundreds of services. Nobody edits each service by hand. |
| **Security** | Secrets such as database passwords can be encrypted and access can be restricted. |

### The wider Spring Cloud family

Spring Cloud Config is one project in **Spring Cloud**. Other projects solve other cloud-native problems:

| Problem | Spring Cloud project / tool |
|---|---|
| Central configuration | Spring Cloud Config |
| Service registration and discovery | Eureka, Consul, Zookeeper |
| Routing | Spring Cloud Gateway |
| Client-side load balancing | Spring Cloud LoadBalancer |
| Messaging and config refresh | Spring Cloud Stream, Spring Cloud Bus |

> 🎯 **Interview Tip:** "Spring Cloud Config has two parts: a repository that holds the properties, and a Config Server that serves them. Each microservice is a config client. It asks for `/{application}/{profile}` at startup."

---

## 2. 🏗️ Create the Config Server Project

### Step 1 — Generate the project

Use [Spring Initializr](https://start.spring.io/) with these values:

| Field | Value |
|---|---|
| Group | `com.knowprogram` |
| Artifact | `configserver` |
| Java | 25 |
| Spring Boot | 4.2.0 |
| Dependencies | **Config Server**, **Actuator** |

Spring Cloud Config has two dependencies. Do not mix them up:

| Initializr name | Maven artifact | Used in |
|---|---|---|
| **Config Server** | `spring-cloud-config-server` | The Config Server project |
| **Config Client** | `spring-cloud-starter-config` | Each microservice (accounts, loans, cards) |

The repo's `configserver/pom.xml` uses Spring Cloud **2026.0.0** through the `spring-cloud-dependencies` BOM. It also has `spring-cloud-starter-bus-amqp` and `spring-cloud-config-monitor`. Those two are for refreshing configuration at runtime and come later.

> 💡 The Jib plugin (3.5.2) in the same `pom.xml` builds the image `vikas9dev/configserver:s6`, like the other services.

### Why two version numbers?

The `pom.xml` has a Spring Boot version (`4.2.0`) and a separate Spring Cloud version (`2026.0.0`). Spring Boot and Spring Cloud are two different projects. Each one has its own version numbers.

- Spring Initializr picks the matching Spring Cloud version for you.
- If you add Spring Cloud to an existing project, check the compatibility table on the [Spring Cloud project page](https://spring.io/projects/spring-cloud). It maps each release train to the Spring Boot versions it supports.
- Old release trains have names in alphabetical order (Dalston, Edgware, Finchley, Greenwich, Hoxton). They are London Tube stations. New ones use the year, such as `2025.0.x`.

### Step 2 — Enable the Config Server

Add `@EnableConfigServer` to the main class. Without it, the app is a plain Spring Boot app.

```java
package com.knowprogram.config_server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

@EnableConfigServer
@SpringBootApplication
public class ConfigServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }

}
```

### Step 3 — Set the port and the name

Rename `application.properties` to `application.yml`:

```yaml
server:
  port: 8071

spring:
  application:
    name: configserver
```

Why port **8071**? Without `server.port`, the server would start on the default port 8080. accounts already uses 8080, so the two apps would clash. Every later step in this repo expects the Config Server on 8071.

---

## 3. 📁 Backend 1 — Classpath

The Config Server can read properties from three kinds of places in this course:

| Backend | Profile on the server | Where the files are |
|---|---|---|
| **Classpath** | `native` | Inside the Config Server JAR (`src/main/resources/config`) |
| **File system** | `native` | A folder on the server machine |
| **Git (GitHub)** | `git` | A Git repository — the recommended choice |

We start with the classpath.

### Step 1 — Create the config folder

Under `configserver/src/main/resources`, create a folder named `config`.

### Step 2 — Add one file per service and profile

Copy each service's YAML files into `config`. Rename them as `<service>.yml` and `<service>-<profile>.yml`:

```
configserver/src/main/resources/
├── application.yml
└── config/
    ├── accounts.yml
    ├── accounts-prod.yml
    ├── accounts-qa.yml
    ├── cards.yml
    ├── cards-prod.yml
    ├── cards-qa.yml
    ├── loans.yml
    ├── loans-prod.yml
    └── loans-qa.yml
```

| File | Profile it serves |
|---|---|
| `accounts.yml` | `default` — and the base for every profile |
| `accounts-qa.yml` | `qa` |
| `accounts-prod.yml` | `prod` |

> ⚠️ The file name prefix must match the client's `spring.application.name` (`accounts`, `loans`, `cards`). If they differ, the client gets no properties.

> ⚠️ Use a **hyphen** between the name and the profile: `accounts-prod.yml`. ❌️ `accounts_prod.yml` does not work. The default profile file has no suffix: just `accounts.yml`.

### Step 3 — Keep only service-specific properties

Remove properties that belong to the service itself, such as `server.port` and the datasource settings. Keep only the values that change per environment: `build.version` and the `<service>.message`, `<service>.contactDetails` and `<service>.onCallSupport` keys.

### Step 4 — Turn on the native profile

Add this to the Config Server's `application.yml`:

```yaml
spring:
  profiles:
    active: native
  cloud:
    config:
      server:
        native:
          search-locations: classpath:/config
```

- `native` tells the server to read from the classpath or the file system (not Git).
- `search-locations` is the folder to read.

### Step 5 — Start and check the server

Start the Config Server. Then open these URLs:

| URL | Returns |
|---|---|
| `http://localhost:8071/accounts/prod` | accounts, `prod` profile |
| `http://localhost:8071/accounts/qa` | accounts, `qa` profile |
| `http://localhost:8071/accounts/default` | accounts, default profile |
| `http://localhost:8071/cards/qa` | cards, `qa` profile |

The response of `http://localhost:8071/cards/qa`:

```json
{
  "name": "cards",
  "profiles": [
    "qa"
  ],
  "label": null,
  "version": null,
  "state": null,
  "propertySources": [
    {
      "name": "classpath:/config/cards-qa.yml",
      "source": {
        "build.version": "2.0",
        "cards.message": "Welcome to PeopleBank cards related QA APIs ",
        "cards.contactDetails.name": "Rocco Jerry - QA Lead",
        "cards.contactDetails.email": "jerryl@peoplebank.com",
        "cards.onCallSupport[0]": "(310) 875-4367",
        "cards.onCallSupport[1]": "(201) 236-1267"
      }
    },
    {
      "name": "classpath:/config/cards.yml",
      "source": {
        "build.version": "3.0",
        "cards.message": "Welcome to PeopleBank cards related local APIs ",
        "cards.contactDetails.name": "Know Program Lech - Developer",
        "cards.contactDetails.email": "dragos@peoplebank.com",
        "cards.onCallSupport[0]": "(412) 419-3491",
        "cards.onCallSupport[1]": "(915) 382-1932"
      }
    }
  ]
}
```

> 💡 The server returns **two** property sources: `cards-qa.yml` first, then `cards.yml`. The first one wins. So the client gets `build.version` = `2.0`. Any key missing in `cards-qa.yml` comes from `cards.yml`.

> ⚠️ With the classpath backend, the files are inside the JAR. To change a value, you must rebuild and restart the Config Server.

---

## 4. 🔌 Connect a Microservice as a Config Client

Now the services must read their properties from the Config Server. The steps below are for **accounts**. Repeat them for loans and cards.

### Step 1 — Remove the moved properties from the service

The Config Server now holds these values, so the service must not keep its own copy:

1. Delete `application-qa.yml` and `application-prod.yml` from `accounts/src/main/resources`.
2. In `application.yml`, remove `build.version` and the `accounts.message`, `accounts.contactDetails` and `accounts.onCallSupport` keys.

What stays is local setup only: `server.port`, the H2 datasource, JPA and the active profile.

### Step 2 — Add the config client dependency

In `accounts/pom.xml`:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-config</artifactId>
</dependency>
```

### Step 3 — Add the Spring Cloud version and BOM

The BOM (bill of materials) picks matching versions for all Spring Cloud dependencies:

```xml
<properties>
    <java.version>25</java.version>
    <spring-cloud.version>2026.0.0</spring-cloud.version>
</properties>

<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-dependencies</artifactId>
            <version>${spring-cloud.version}</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>
```

> ⚠️ The Spring Cloud release train must match the Spring Boot version. Spring Cloud 2026.0.x works with Spring Boot 4.2.x. The older 2025.0.x works only with Spring Boot 3.5.x, so a Boot 4 upgrade also needs a new Spring Cloud version.

### Step 4 — Point the service to the Config Server

In `accounts/src/main/resources/application.yml`:

```yaml
spring:
  application:
    name: accounts
  profiles:
    active: prod
  config:
    import: "optional:configserver:http://localhost:8071/"
```

| Property | Meaning |
|---|---|
| `spring.application.name` | The name the client sends. The server looks for `accounts.yml` and `accounts-<profile>.yml`. |
| `spring.profiles.active` | The profile the client sends (`prod` here). |
| `spring.config.import` | Load properties from the Config Server at this URL. |
| `optional:` | If the Config Server is down, the service still starts (with its local values). Without `optional:`, startup fails. |

- `configserver:` is a **fixed keyword**. It tells Spring Boot that this import is a Config Server, not a file. It is always `configserver`, whatever name your Config Server app has.
- Keep the `/` at the end of the URL.
- Drop `optional:` when the service cannot work without these properties. Then it fails fast at startup instead of running with missing values.

### Step 5 — Run and test

Start the Config Server first, then accounts. The accounts startup log shows `The following 1 profile is active: "prod"`. It also shows `ConfigServerConfigDataLoader` lines that fetch the `accounts` environment from `http://localhost:8071/`.

Call:

```
GET http://localhost:8080/api/contact-info
GET http://localhost:8080/api/build-info
```

Both return the `prod` values that came from the Config Server. `build-info` returns `1.0`.

> 💡 `JAVA_HOME` is not in the config files. So `GET /api/java-version` still shows the `JAVA_HOME` of your local machine.

### Step 6 — Switch the profile from outside

`prod` is only the default. Override it at startup, as in [01_Config_Basics_Profiles_and_Externalizing.md](01_Config_Basics_Profiles_and_Externalizing.md) §5:

```bash
java -jar target/accounts-0.0.1-SNAPSHOT.jar --spring.profiles.active=qa
```

In IntelliJ, set **Active profiles** to `qa` in the run configuration. Now accounts asks the server for `/accounts/qa`. `build-info` returns `2.0` and `contact-info` returns the QA contact.

### Step 7 — Do the same for loans and cards

Repeat Steps 1–4 in `loans/` and `cards/`. Both also use `spring.profiles.active: prod` and the same `spring.config.import` line.

| Service | Test URLs | `build-info` with `prod` |
|---|---|---|
| loans | `http://localhost:8090/api/contact-info`, `http://localhost:8090/api/build-info` | `1.0` |
| cards | `http://localhost:9000/api/contact-info`, `http://localhost:9000/api/build-info` | `1.0` |

The steps are the same for 3 services or for 100.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant A as accounts (8080)
    participant CS as Config Server (8071)
    participant R as config files
    rect rgba(37,99,235,0.25)
        A->>CS: GET /accounts/prod
        CS->>R: read accounts-prod.yml + accounts.yml
        R-->>CS: properties
        CS-->>A: propertySources (prod first)
    end
    Note over A: starts with prod values
```

> 🎯 **Interview Tip:** "The client sends its `spring.application.name` and active profile. The server returns the profile file and the default file. The profile file wins on any key that both have."

---

## 5. 🗂️ Backend 2 — File System

Some projects keep configuration in a folder on the server machine, outside any JAR. Only the Config Server app needs access to that folder. This adds security, and you can change a value without rebuilding the server.

### Step 1 — Copy the files to a folder

Copy the `config` files to a folder on the machine.

### Step 2 — Change `search-locations`

Keep the `native` profile. Change only the location from `classpath:` to `file:///`:

```yaml
spring:
  profiles:
    active: native
  cloud:
    config:
      server:
        native:
          search-locations: file:///C:/workspace/microservices/configserver/src/main/resources/config
```

| OS | Path format |
|---|---|
| Windows | `file:///C:/config/` |
| macOS / Linux | `file:///home/<user>/config/` |

After `file:` come **three** slashes. Then use one `/` between each folder name. The repo keeps this line as a comment in `configserver/src/main/resources/application.yml`.

### Step 3 — Restart and test

Restart the Config Server first, then the services, so they read the properties again. Call the same URLs as before. The `name` in each property source now shows a `file:` path.

> 💡 A service keeps the profile it started with. If accounts still runs with `qa` from §4 Step 6, its `build-info` returns `2.0`, not `1.0`.

> ⚠️ The file system backend also needs `spring.profiles.active: native` on the Config Server. Without it, the server expects Git.

---

## 6. 🐙 Backend 3 — GitHub Repository

A Git repository is the **recommended** backend.

| Benefit | Why |
|---|---|
| **Security** | You control who can read the repo. |
| **Versioning and audit** | Every change is a commit. You see who changed what and when, and you can roll back. |
| **Scale** | Many services read from one repo. |

### Step 1 — Push the config files to a repo

Create a repository (this repo uses `https://github.com/vikas9dev/peoplebank-config`). Push the files for accounts, loans and cards to its `main` branch. Keep the same file names.

### Step 2 — Switch the Config Server to Git

The repo's `configserver/src/main/resources/application.yml` uses Git. The native lines stay as comments:

```yaml
spring:
  profiles:
    # active: native
    active: git
  cloud:
    config:
      server:
        # native:
          # search-locations: classpath:/config
        git:
          uri: https://github.com/vikas9dev/peoplebank-config.git
          default-label: main
          timeout: 5
          clone-on-start: true
          force-pull: true
```

| Property | Meaning |
|---|---|
| `active: git` | Use the Git backend. |
| `uri` | The repository URL. |
| `default-label` | The branch to read (`main`). A client can ask for another label. |
| `timeout` | Wait at most **5 seconds** for Git. Then fail fast with an exception. The team sees at once that GitHub is down or a property is wrong. |
| `clone-on-start` | Clone the repo when the server starts, not on the first request. A wrong URL shows up at startup. Without it, a failed clone shows up only when accounts, loans or cards ask for properties. The server looks healthy, but it cannot serve them. |
| `force-pull` | Throw away local changes in the cloned copy and always pull the latest version. |

### Step 3 — Start and test

1. Stop all services. Start the Config Server first, because every service depends on it. The logs show the `git` profile and the clone of the repository.
2. Open `http://localhost:8071/accounts/prod`. The property source `name` is now the Git URL.
3. Start accounts, loans and cards. Check that they get their properties, for example `GET http://localhost:9000/api/contact-info` for cards.

### Private repositories

A private repo needs authentication. Spring Cloud Config supports:

- **Username and password** (for GitHub, a personal access token instead of a password)
- **SSH keys**

The details are in the [Spring Cloud Config documentation](https://docs.spring.io/spring-cloud-config/reference/), under *Environment Repository* → *Git Backend* → *Authentication*.

> ⚠️ A config repo in a real project is **private**. Only a practice repo should be public.

### Other backends

| Backend | Use |
|---|---|
| File system / classpath (`native`) | Local folders |
| **Vault**, **AWS Secrets Manager** | Store secrets safely |
| **JDBC** | Store properties in a database table |
| **AWS Parameter Store**, **AWS S3**, **Google Secret Manager** | Cloud storage for properties |
| **Redis**, **MongoDB** | Other data stores |

All of them are listed in the official docs under *Environment Repository*. When you need a backend this note does not cover, read the docs first.

> 🎯 **Interview Tip:** "In production I use the Git backend. Every config change is a reviewed commit, so I get history, audit and rollback for free."

---

## 7. 🔐 Encrypt Sensitive Properties

Files in Git are **plain text**. Anyone who can read the repo can read a password in it. The Config Server can **encrypt** values before you commit them.

The Config Server decrypts each value before it sends it. So the services need no change: they get the plain value.

### Step 1 — Set an encryption key

Add a symmetric key to the Config Server's `application.yml`:

```yaml
encrypt:
  key: <a-long-random-secret>
  # Eg key: BXwrwO4bzJIrAcmD0VzGEe0lPdT2mi4h
```

> ⚠️ The repo's `configserver/application.yml` has a real-looking `encrypt.key` value. It is a **demo value** in a **public** repo, so treat it as known to everyone. In real projects never commit the key. Pass it as the environment variable `ENCRYPT_KEY`, or load it from a secret store (Vault, AWS Secrets Manager, Kubernetes Secret).

Use a long, random key — a short key is easy to brute-force. Restart the Config Server after you set the key.

### Step 2 — Encrypt a value with `/encrypt`

Send the plain value in the request body. In Postman, choose **Body → raw → Text**:

```
POST http://localhost:8071/encrypt
Body (raw text): test-email@example.com
```

The same call with `curl`:

```bash
curl --location 'http://localhost:8071/encrypt' \
  --header 'Content-Type: text/plain' \
  --data 'test-email@example.com'
```

> ⚠️ Use `--data`, not `--data-urlencode`. URL encoding can change characters, and then the server encrypts a different value.

The response is the cipher text, for example:

```
c13c6758fd5a7c1230d9a7b26f1f8a74b9c5e...
```

### Step 3 — Store the cipher text in the repo

Put the value in the config file with the `{cipher}` prefix:

```yaml
accounts:
  contactDetails:
    email: "{cipher}c13c6758fd5a7c1230d9a7b26f1f8a74b9c5e..."
```

> ⚠️ The `{cipher}` prefix is required. Without it, the server sends the cipher text as a normal string. Keep the double quotes in YAML, because `{` starts a YAML map.

Commit the change. The course video restarts the Config Server here. With the Git backend that is not required: the server reads Git on each request (see [03_Refreshing_Configuration_at_Runtime.md](03_Refreshing_Configuration_at_Runtime.md) §3).

### Step 4 — Check with `/decrypt`

```
POST http://localhost:8071/decrypt
Body (raw text): c13c6758fd5a7c1230d9a7b26f1f8a74b9c5e...
```

The same call with `curl`:

```bash
curl --location 'http://localhost:8071/decrypt' \
  --header 'Content-Type: text/plain' \
  --data 'c13c6758fd5a7c1230d9a7b26f1f8a74b9c5e...'
```

The response is the original plain value. Send the cipher text **without** the `{cipher}` prefix. The `/decrypt` endpoint already knows that the input is encrypted.

### Step 5 — Check the full flow

| Call | Expected result |
|---|---|
| `GET http://localhost:8071/accounts/prod` | The email shows as **plain text** — the server decrypted it. |
| `GET http://localhost:8080/api/contact-info` | accounts returns the plain email. |

```mermaid
flowchart LR
    DEV["Developer"] -->|"POST /encrypt"| CS["Config Server<br/>encrypt.key"]
    CS -->|"cipher text"| DEV
    DEV -->|"commit {cipher}..."| GIT["peoplebank-config<br/>Git repo"]
    GIT --> CS
    CS -->|"plain value"| A["accounts<br/>8080"]

    classDef person fill:#D97706,stroke:#D97706,color:#fff
    classDef server fill:#0891B2,stroke:#0891B2,color:#fff
    classDef repo fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class DEV person
    class CS server
    class GIT repo
    class A svc
```

> 🎯 **Interview Tip:** "The repo stores `{cipher}` values. The Config Server holds the key and decrypts them before it serves them. So the secret is safe at rest in Git, but the key itself must come from an environment variable or a secret store."

---

## 8. 🛡️ Secure the Config Server in Production

| Rule | Why |
|---|---|
| ❌️ Do not expose `/encrypt` and `/decrypt` publicly | Anyone could decrypt your secrets with `/decrypt`. |
| Run the Config Server behind a firewall, inside the private network | Only your services need to reach it. |
| Pass `encrypt.key` as an environment variable or a CLI argument | The key must never sit in a file in Git. |
| Add **Spring Security** to the Config Server | Clients must authenticate before they read configuration. |

> ⚠️ The Config Server decrypts before it serves. So `GET /accounts/prod` returns plain secrets. Any person who can call that URL sees them. This is why the server must be private and secured.

---

## 9. 🎯 Key Takeaways

- **Spring Cloud Config** = a central **repository** + a **Config Server** that serves it. Each microservice is a **config client**.
- Server dependency: `spring-cloud-config-server` + `@EnableConfigServer`. Client dependency: `spring-cloud-starter-config`. Both use the Spring Cloud **2026.0.0** BOM.
- In this repo the Config Server runs on port **8071**.
- File names follow `<application>.yml` and `<application>-<profile>.yml`, with a hyphen. The prefix must match the client's `spring.application.name`.
- The server URL is `/{application}/{profile}`, for example `http://localhost:8071/accounts/prod`. The profile file comes first and wins.
- Client setup: `spring.config.import: "optional:configserver:http://localhost:8071/"`. `configserver:` is a fixed keyword. `optional:` lets the service start when the server is down.
- Backends: **classpath** and **file system** use the `native` profile and `search-locations`. **Git** uses the `git` profile, `uri`, `default-label`, `timeout`, `clone-on-start` and `force-pull`.
- Git is the recommended backend: access control, history, audit and rollback.
- Encrypt secrets with `POST /encrypt`, store them as `"{cipher}..."`, check with `POST /decrypt`. The server decrypts before it serves.
- In production: hide `/encrypt` and `/decrypt`, keep the server private, add Spring Security, and pass the key as `ENCRYPT_KEY` — never commit it.

> 🎯 **Remember:** name + profile in, property sources out. Profile file wins. Secrets go in as `{cipher}`, the key stays out of Git.
