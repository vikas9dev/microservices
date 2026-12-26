# Configuration Management — Q&A

**Configuration Management — Q&A** | Interview questions on Spring Boot configuration, profiles, Spring Cloud Config Server, refreshing config at runtime and running the config server in Docker Compose.

- [1. Config Basics & Reading Properties](#config-basics)
- [2. Profiles & Externalizing Config](#profiles-externalizing)
- [3. Spring Cloud Config Server](#config-server)
- [4. Refreshing Config at Runtime](#runtime-refresh)
- [5. Config Server in Docker Compose](#config-docker)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Config Basics & Reading Properties](#config-basics) | 5 |
| 2 | [Profiles & Externalizing Config](#profiles-externalizing) | 5 |
| 3 | [Spring Cloud Config Server](#config-server) | 7 |
| 4 | [Refreshing Config at Runtime](#runtime-refresh) | 6 |
| 5 | [Config Server in Docker Compose](#config-docker) | 6 |
| | **Total** | **29** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [Config basics, profiles and externalizing](../03_configuration/06_configuration_management/01_Config_Basics_Profiles_and_Externalizing.md) · [Spring Cloud Config Server](../03_configuration/06_configuration_management/02_Spring_Cloud_Config_Server.md) · [Refreshing configuration at runtime](../03_configuration/06_configuration_management/03_Refreshing_Configuration_at_Runtime.md) · [Config server with Docker Compose](../03_configuration/06_configuration_management/04_Config_Server_with_Docker_Compose.md)

---

<a id="config-basics"></a>

## 1. Config Basics & Reading Properties

1. **🧩 Why must configuration live outside the code in microservices? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The main rule is: **keep configuration separate from business logic.** Microservices must answer three questions:

| Question | Why it matters |
|---|---|
| **How do we separate config from code?** | If config is inside the code, every environment needs its own Docker image. One image must work everywhere. |
| **How do we inject config at runtime?** | Values like credentials must not be hardcoded. We inject them when the service starts. |
| **How do we manage config centrally?** | With hundreds of services, tracking config by hand does not work. We need one store with version control. |

| | Traditional (monolith) | Microservices |
|---|---|---|
| **Where config lives** | Bundled with the source code | **Externalized** — outside the code |
| **Changing a value** | Rebuild and redeploy | Inject a new value at startup |
| **Artifact per environment** | Often different builds | **One immutable artifact** (Docker image) for all |

The 12-factor and 15-factor methods say the same. Values that change between deployments (credentials, URLs) are **stored separately**. They are **injected at runtime**.

Three solutions, from simple to advanced:

1. 📄 **Basic** — `application.yml` plus Spring Boot profiles.
2. 🚀 **External** — command-line arguments, JVM system properties, environment variables.
3. ☁️ **Spring Cloud Config Server** — one central server for the config of every service.

🎯 **Interview Tip:** Say "**build once, configure per environment**". The image you tested is the image you ship.

---

</details>

---

2. **⚖️ Where does Spring Boot read properties from, and which source wins? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Spring Boot reads properties from property and YAML files, environment variables, command-line arguments, Java system properties, and servlet init parameters. When the **same key** is set in several places, the higher-priority source wins:

| Priority | Source | Example |
|---|---|---|
| **1** (highest) | Command-line arguments | `--build.version=5.9` |
| **2** | Java system properties | `-Dbuild.version=9.9` |
| **3** | OS environment variables | `BUILD_VERSION=8.7` |
| **4** (lowest) | `application.yml` / `application.properties` on the classpath | `build.version: "3.0"` |

📝 **Note:** This is a short version. Spring Boot's full list also has test properties, `SPRING_APPLICATION_JSON`, JNDI and more.

🛠️ **Example:** activate `prod` (its file has `build.version: "1.0"`). Then set the value in three places and remove them one by one:

| Command line | `-D` | Env variable | `GET /api/build-info` returns |
|---|---|---|---|
| `1.3` | `1.1` | `1.8` | `1.3` — command line wins |
| — | `1.1` | `1.8` | `1.1` — `-D` beats env |
| — | — | `1.8` | `1.8` |
| — | — | — | `1.0` — from the `prod` profile file |

🎯 **Interview Tip:** "Command line beats JVM `-D`, which beats environment variables, which beat `application.yml`." Say it in this order.

---

</details>

---

3. **📥 What is the difference between `@Value`, `Environment` and `@ConfigurationProperties`? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | `@Value` | `Environment` | `@ConfigurationProperties` |
|---|---|---|---|
| **Reads** | One property per field | Any property, by name, at runtime | A **group** of properties under one prefix |
| **Example** | `@Value("${build.version:unknown}")` | `environment.getProperty("JAVA_HOME")` | `@ConfigurationProperties(prefix = "accounts")` |
| **Type safety** | ⚠️ One field at a time | ❌️ Returns a `String` you fetch by hand | ✅ Binds to typed fields, `Map` and `List` |
| **Scales to many keys** | ❌️ You hardcode each name | ❌️ You fetch each name | ✅ Yes — the recommended way |
| **Re-bound on refresh** | ❌️ Only with `@RefreshScope` | ✅ Always reads the current value | ✅ Yes, if the class has setters |
| **Best for** | One or two values | Values from environment variables | Related settings |

Our `AccountsController` uses all three:

```java
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@EnableConfigurationProperties(AccountsContactDto.class)
public class AccountsController {

    private final AccountService accountService;
    private final Environment environment;
    private final AccountsContactDto contactDto;

    @Value("${build.version:unknown}")
    private String buildVersion;
}
```

- 💡 In `${build.version:unknown}`, the text after `:` is the **default value**. Without a default, a missing property **stops the app from starting**.
- ⚠️ Import `@Value` from `org.springframework.beans.factory.annotation` (not Lombok). Import `Environment` from `org.springframework.core.env` (not the Hibernate class with the same name).
- 🔗 Test URLs: `GET http://localhost:8080/api/build-info`, `/api/java-version`, `/api/contact-info`.

<details>
<summary><strong>🤔 Doubt: Why does the controller use `@RequiredArgsConstructor` and not `@AllArgsConstructor`?</strong></summary>

`@AllArgsConstructor` puts **every** field in the constructor, also the `String buildVersion` field. Spring then looks for a `String` bean, finds none, and the app fails to start.

`@RequiredArgsConstructor` uses only the `final` fields. The `@Value` field is not `final`, so Spring fills it after it creates the object.

---

</details>
<br/>

---

</details>

---

4. **🗂️ How does `@ConfigurationProperties` bind properties, and how do you register the class? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Step 1 — put the properties under one prefix:**

```yaml
accounts:
  message: "Accounts Microservice"
  contactDetails:
    name: "Accounts Microservice - Developer"
    email: "0V7ZD@example.com"
  onCallSupport:
    - (555) 555-5555
    - (555) 555-5556
```

**Step 2 — write a class with the same structure:**

```java
@ConfigurationProperties(prefix = "accounts")
@Setter
@Getter
public class AccountsContactDto {
    private String message;
    private Map<String, String> contactDetails;
    private List<String> onCallSupport;
}
```

- 🔗 `prefix = "accounts"` maps each key under `accounts:` to the field with the same name.
- 🗺️ A YAML map becomes a `Map`. A YAML list becomes a `List`.
- ⚠️ A wrong field name is **not** an error. The field just stays `null`.

**Step 3 — register the class:**

| Option | How | Note |
|---|---|---|
| **`@EnableConfigurationProperties(X.class)`** | On a `@Configuration` class, the main class or (like our code) the controller | Our code uses this. The DTO has no `@Component`. |
| **`@Component` on the DTO** | Next to `@ConfigurationProperties` | Works only for a mutable class with setters. Component scanning finds it. |

📝 **Note:** loans and cards have the same class, named `ContactDto`, with `prefix = "loans"` and `prefix = "cards"`.

<details>
<summary><strong>🤔 Doubt: Is `@EnableConfigurationProperties` a must for `@ConfigurationProperties` to work?</strong></summary>

**No.** The class must be **registered as a bean**. `@EnableConfigurationProperties` is only one of four ways to do that:

| Way | How | Works for a record? |
|---|---|---|
| **`@EnableConfigurationProperties(X.class)`** | On the main class, a `@Configuration` class, or (like our code) the controller | ✅ Yes |
| **`@ConfigurationPropertiesScan`** | On the main class. It finds every `@ConfigurationProperties` class in that package and its sub-packages | ✅ Yes |
| **`@Component` on the class** | Next to `@ConfigurationProperties` | ❌️ No, only a mutable class with setters |
| **`@Bean` method** | A `@Bean` method that also has `@ConfigurationProperties(prefix = "accounts")` and returns a new object | ❌️ No, only a mutable class. Useful for a third-party class you cannot annotate |

- ⚠️ `@ConfigurationProperties` alone does **nothing**. With none of the four ways, Spring never creates the bean. Injecting it fails at startup with `No qualifying bean of type 'AccountsContactDto'`.
- 💡 `@SpringBootApplication` does **not** include `@ConfigurationPropertiesScan`. Spring Boot 2.2.0 had it, but 2.2.1 removed it. Add the scan yourself if you want it.
- 💡 Spring Boot's auto-configuration already turns on property binding. So `@EnableConfigurationProperties` with no class names adds nothing. Only the form with class names registers beans.

🎯 **Interview Tip:** "`@ConfigurationProperties` only describes the binding. The class still has to become a bean — through `@EnableConfigurationProperties`, `@ConfigurationPropertiesScan`, `@Component` or a `@Bean` method. For a record, use one of the first two."

---

</details>
<br/>

---

</details>

---

5. **📦 Should a `@ConfigurationProperties` class be a record or a mutable class? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Both work. They behave differently:

| | Mutable class (our code) | Record |
|---|---|---|
| **Binding** | Setters | Constructor |
| **Can change after start** | ✅ Yes | ❌️ No — fields are `final` |
| **Re-bound on refresh** | ✅ Yes | ❌️ No — keeps the old values |
| **Thread-safe** | Only if no one calls setters | ✅ Yes, it is immutable |
| **Registration** | `@Component` **or** `@EnableConfigurationProperties` | `@EnableConfigurationProperties` (or `@ConfigurationPropertiesScan`) |

```java
@ConfigurationProperties(prefix = "accounts")
public record AccountsContactDto(
        String message,
        Map<String, String> contactDetails,
        List<String> onCallSupport) {
}
```

⚠️ **Caution:** do not put `@Component` on a record. Spring binds a record through its constructor, not as a normal bean.

💡 **Key Insight:** our code uses a mutable class **because** of runtime refresh. A refresh re-binds the existing bean through its setters. A record has no setters.

---

</details>

---

<a id="profiles-externalizing"></a>

## 2. Profiles & Externalizing Config

1. **🗂️ What is a Spring Boot profile, and how do profile-specific files work? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **profile** is a named set of config for one environment (dev, QA, prod). It controls two things:

- 📄 **Which properties load.**
- 🫘 **Which beans Spring creates.**

Name the files `application-{profile}.yml`:

| File | Profile | `build.version` |
|---|---|---|
| `application.yml` | `default` | `"3.0"` |
| `application-qa.yml` | `qa` | `"2.0"` |
| `application-prod.yml` | `prod` | `"1.0"` |

How Spring Boot loads them:

1. It **always** loads `application.yml` (the default profile).
2. If `qa` is active, it **also** loads `application-qa.yml`.
3. A value in the profile file **overrides** the same key in `application.yml`. Keys missing in the profile file come from `application.yml`.

- 💡 Use a **hyphen** (`application-qa.yml`), not an underscore.
- 💡 Spring Boot loads `application-{profile}.yml` by itself. No `spring.config.import` line is needed.
- 💡 `spring.config.activate.on-profile: qa` is needed only for **several profiles in one file** (YAML documents split by `---`).
- 🔢 You can activate several profiles: a YAML list, or commas in a `.properties` file (`qa,prod`).

<details>
<summary><strong>🤔 Doubt: I set `spring.profiles.active: qa` but the profile is not active, and there is no error. Why?</strong></summary>

Check the **YAML indentation** first. One extra space can move `profiles` under the wrong parent. Spring then ignores the key **without any error**, and only the default profile runs.

---

</details>
<br/>

---

</details>

---

2. **🚀 How do you run the same JAR in QA and prod without a rebuild? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Do **not** set the profile inside `application.yml`. Then a switch to `prod` needs a file change and a **new Docker image**. That breaks the "one immutable artifact" rule. Set it **from outside, at startup**:

| Way | Syntax | Where it goes |
|---|---|---|
| **Command-line argument** | `--spring.profiles.active=prod` | **After** the JAR name |
| **JVM system property** | `-Dspring.profiles.active=prod` | **Before** `-jar` |
| **Environment variable** | `SPRING_PROFILES_ACTIVE=prod` | Set in the OS, Compose or Kubernetes |

```bash
java -jar target/accounts-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod --build.version=5.9
java -Dspring.profiles.active=prod -Dbuild.version=9.9 -jar target/accounts-0.0.1-SNAPSHOT.jar
SPRING_PROFILES_ACTIVE=qa BUILD_VERSION=8.7 java -jar target/accounts-0.0.1-SNAPSHOT.jar
```

**When to use which:**

| Situation | Good choice |
|---|---|
| 🐳 Docker, Kubernetes, cloud platforms | **Environment variables** — our `docker-compose/qa.env` sets `SPRING_PROFILE=qa`, and Compose passes it as `SPRING_PROFILES_ACTIVE` |
| 🔧 A one-off override, or a container `command` / `args` | **Command-line arguments** |
| 🏢 Traditional servers with fixed JVM options | **JVM system properties** |
| 🔐 Secrets | **Never in the code.** Use a config or secret management system |

🎯 **Interview Tip:** "One build. I set `SPRING_PROFILES_ACTIVE` at startup. Spring Boot then loads `application-{profile}.yml` on top of `application.yml`."

---

</details>

---

3. **🔤 How does a property name map to an environment variable name? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Spring Boot's **relaxed binding** rules:

1. Write the key in **uppercase**.
2. Replace each **dot** (`.`) with an **underscore** (`_`).
3. Remove dashes (`-`).

| Property | Environment variable |
|---|---|
| `build.version` | `BUILD_VERSION` |
| `server.port` | `SERVER_PORT` |
| `spring.profiles.active` | `SPRING_PROFILES_ACTIVE` |
| `spring.config.import` | `SPRING_CONFIG_IMPORT` |
| `spring.rabbitmq.host` | `SPRING_RABBITMQ_HOST` |

💡 **Why it matters:** environment variables work on every platform and language. This is how Docker Compose and Kubernetes pass config to a container.

---

</details>

---

4. **🫘 How do you create a bean only for one profile? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Use `@Profile`:

```java
@Configuration
@Profile("prod")
public class ProdConfig {

    @Bean
    public DataSource dataSource() {
        return new HikariDataSource(); // production connection pool
    }
}
```

Spring creates this `dataSource` bean **only** when the `prod` profile is active. In other profiles, the class is skipped.

---

</details>

---

5. **⚠️ What are the limits of plain Spring Boot config (profiles plus startup values)? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

They work for small projects. At scale, there are six problems:

| # | Problem | What goes wrong |
|---|---|---|
| 1 | **Manual setup, human errors** | Someone sets values in pipelines or start commands. With many instances, values drift apart. |
| 2 | **No central management** | No versioning, no audit trail, no access control. Profile files sit in the code, so anyone with the code or image can read them. |
| 3 | **Secrets are visible** | Anyone with access to the server can read its environment variables, including passwords. |
| 4 | **Does not scale** | 3 services × 3 instances = 9 instances to configure. Hundreds of services is not possible by hand. |
| 5 | **No encryption** | Arguments, environment variables and profile files hold secrets in **plain text**. |
| 6 | **Restart needed** | A changed value needs a **restart**. In production that can mean downtime. |

🎯 **Interview Tip:** Use this list to explain **why** you need Spring Cloud Config Server. It fixes all six.

---

</details>

---

<a id="config-server"></a>

## 3. Spring Cloud Config Server

1. **☁️ What is Spring Cloud Config, and why use a config server? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Spring Cloud Config** gives **centralized configuration** for distributed systems. It has two parts:

| Part | What it does |
|---|---|
| **Central configuration repository** | Holds the properties of all services and all environments. It can be Git, a file system folder or a database. |
| **Config Server** | A Spring Boot app. It reads the repository and serves the properties over HTTP. |

Each microservice is a **config client**. At startup it asks for `/{application}/{profile}` and gets its properties.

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

✅ **Benefits:**

- 🏛️ **Central management** — all config in one place.
- 🔁 **Same values everywhere** — every instance of a service gets the same properties for an environment.
- 📈 **Scale** — one server serves hundreds of services.
- 🔐 **Security** — secrets can be encrypted and access can be restricted.

🎯 **Interview Tip:** "Two parts: a repository that holds the properties, and a Config Server that serves them. Each microservice is a config client that asks for `/{application}/{profile}` at startup."

---

</details>

---

2. **🏗️ How do you set up a Config Server? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Step 1 — Dependencies.** Do not mix them up:

| Initializr name | Maven artifact | Used in |
|---|---|---|
| **Config Server** | `spring-cloud-config-server` | The Config Server project |
| **Config Client** | `spring-cloud-starter-config` | Each microservice |

**Step 2 — Enable it** with `@EnableConfigServer` on the main class. Without it, the app is a plain Spring Boot app.

```java
@EnableConfigServer
@SpringBootApplication
public class ConfigServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
```

**Step 3 — Set the port and name:** `server.port: 8071`, `spring.application.name: configserver`. Without a port, it starts on 8080 and clashes with accounts.

**Step 4 — Add the Spring Cloud BOM** (`spring-cloud-dependencies`, version `2026.0.0`). The BOM (bill of materials) picks matching versions for all Spring Cloud dependencies.

⚠️ **Caution:** Spring Boot and Spring Cloud are separate projects with separate versions. The Spring Cloud release train must match the Boot version. **Spring Cloud 2026.0.x works with Spring Boot 4.2.x.** We use 4.2.0. The older 2025.0.x works only with Spring Boot 3.5.x. Spring Initializr picks the match for you. For an existing project, check the compatibility table on the Spring Cloud project page.

---

</details>

---

3. **🔌 How does a microservice connect to the Config Server? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Add `spring-cloud-starter-config` and point the service at the server in `application.yml`:

```yaml
spring:
  application:
    name: accounts
  profiles:
    active: prod
  config:
    import: "optional:configserver:http://localhost:8071/"
```

| Part | Meaning |
|---|---|
| `spring.application.name` | The name the client sends. The server looks for `accounts.yml` and `accounts-<profile>.yml`. |
| `spring.profiles.active` | The profile the client sends. |
| `configserver:` | A **fixed keyword**: this import is a Config Server, not a file. Always `configserver`, whatever your server app is named. |
| `optional:` | If the server is down, the service still starts with local values. Without it, startup **fails**. |

- 🧹 Remove the moved keys from the service (`build.version`, `accounts.*`) and delete its `application-qa.yml` / `application-prod.yml`. Only local setup stays: port, datasource, JPA.
- 🔢 Start order: the Config Server **first**, then the services.

<details>
<summary><strong>🤔 Doubt: When should I remove `optional:`?</strong></summary>

When the service **cannot work** without these properties. Then it fails fast at startup, instead of running with missing values.

Our Docker Compose files do this. `SPRING_CONFIG_IMPORT` is `configserver:http://configserver:8071/`, with **no** `optional:`. So in Docker, a service with no config does not start.

---

</details>
<br/>

---

</details>

---

4. **📁 How does the Config Server find the right file, and which value wins? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**File names** follow `<application>.yml` and `<application>-<profile>.yml`:

| File | Profile it serves |
|---|---|
| `accounts.yml` | `default` — and the base for every profile |
| `accounts-qa.yml` | `qa` |
| `accounts-prod.yml` | `prod` |

- ⚠️ The prefix must match the client's `spring.application.name`. If not, the client gets no properties.
- ⚠️ Use a **hyphen**: `accounts-prod.yml`. ❌️ `accounts_prod.yml` does not work.

**The URL** is `/{application}/{profile}`, for example `http://localhost:8071/cards/qa`. The response has **two** property sources, in this order:

1. `cards-qa.yml` — `build.version: "2.0"`
2. `cards.yml` — `build.version: "3.0"`

✅ **The first one wins.** The client gets `2.0`. Any key missing in `cards-qa.yml` comes from `cards.yml`.

🎯 **Interview Tip:** "Name and profile in, property sources out. The profile file wins on any key that both files have."

---

</details>

---

5. **🗄️ What backends can the Config Server use, and which is best? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Backend | Server profile | Where the files are | Change a value |
|---|---|---|---|
| **Classpath** | `native` | Inside the server JAR (`classpath:/config`) | ❌️ Rebuild and restart the server |
| **File system** | `native` | A folder on the server (`file:///…`, three slashes) | Edit the file. Restart the server and clients to reload |
| **Git** ✅ | `git` | A Git repository | Commit. The server reads Git on each request |

✅ **Git is the recommended backend:**

- 🔒 **Security** — you control who can read the repo.
- 📜 **Versioning and audit** — every change is a commit. You see who changed what, and you can roll back.
- 📈 **Scale** — many services read one repo.

Our server's Git settings:

```yaml
spring:
  profiles:
    active: git
  cloud:
    config:
      server:
        git:
          uri: https://github.com/vikas9dev/peoplebank-config.git
          default-label: main
          timeout: 5
          clone-on-start: true
          force-pull: true
```

| Property | Meaning |
|---|---|
| `default-label` | The branch to read (`main`) |
| `timeout` | Wait at most 5 seconds for Git, then fail fast |
| `clone-on-start` | Clone at startup, so a wrong URL shows up at once, not on the first client request |
| `force-pull` | Throw away local changes in the clone and always pull the latest |

📝 **Note:** other backends exist: Vault, AWS Secrets Manager, JDBC, AWS Parameter Store, S3, Redis, MongoDB. A **private** repo needs a username plus a token, or SSH keys. A real config repo is always private.

---

</details>

---

6. **🔐 How do you keep secrets safe in the config repo? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Files in Git are plain text. The Config Server can **encrypt** values with a symmetric key:

1. 🔑 Set `encrypt.key` on the Config Server (a long, random value). Restart it.
2. 🔒 `POST http://localhost:8071/encrypt` with the plain value as the raw text body. The response is the cipher text.
3. 📝 Store it with the `{cipher}` prefix, in double quotes:

```yaml
accounts:
  contactDetails:
    email: "{cipher}c13c6758fd5a7c1230d9a7b26f1f8a74b9c5e..."
```

4. ✅ Check with `POST /decrypt`. Send the cipher text **without** `{cipher}`.

- 💡 The server **decrypts before it serves**. The services need no change: they get the plain value.
- ⚠️ Without the `{cipher}` prefix, the server sends the cipher text as a normal string.
- ⚠️ Keep the double quotes: in YAML, `{` starts a map.

🎯 **Interview Tip:** "The secret is safe at rest in Git. But the key must come from an environment variable (`ENCRYPT_KEY`) or a secret store, never from a file in Git."

---

</details>

---

7. **🛡️ How do you secure a Config Server in production? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Rule | Why |
|---|---|
| ❌️ Do not expose `/encrypt` and `/decrypt` publicly | Anyone could decrypt your secrets with `/decrypt`. |
| 🧱 Run it behind a firewall, in the private network | Only your services need to reach it. |
| 🔑 Pass `encrypt.key` as an environment variable or CLI argument | The key must never sit in Git. |
| 👮 Add **Spring Security** | Clients must authenticate before they read config. |

⚠️ **Caution:** the server decrypts before it serves. So `GET /accounts/prod` returns **plain** secrets to anyone who can call it. This is why the server must be private and secured.

📝 **Note:** our repo's `configserver/application.yml` has a demo `encrypt.key` in a **public** repo. Treat it as known to everyone.

---

</details>

---

<a id="runtime-refresh"></a>

## 4. Refreshing Config at Runtime

1. **🔄 Why refresh config without a restart? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A running service reads its properties **only at startup**. A change in Git does not reach it.

🛠️ **Example:** a **feature flag** controls some business logic. You change it in Git and want every instance to use it **now**.

A restart for every change is a bad idea:

- 🐢 It is **manual** and slow.
- 📉 It hurts **availability** — instances stop taking traffic while they restart.
- 📈 It does **not scale** — hundreds of services with many instances each.

---

</details>

---

2. **⚖️ What are the three ways to refresh config at runtime? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Each way builds on the one before:

| | Manual refresh | Spring Cloud Bus | Config Monitor + webhook |
|---|---|---|---|
| **Endpoint** | `POST /actuator/refresh` | `POST /actuator/busrefresh` | `POST /monitor` (on the config server) |
| **Who calls it** | You, on **every** instance | You, on **any one** instance | **GitHub**, after a push |
| **Calls needed** | One per instance (100 services × 5 = 500) | One | Zero |
| **Extra dependency** | `spring-boot-starter-actuator` | + `spring-cloud-starter-bus-amqp` | + `spring-cloud-config-monitor` (config server only) |
| **Extra infrastructure** | None | Message broker (RabbitMQ or Kafka) | Broker + a public URL for the config server |

🎯 **Interview Tip:** Say it as a ladder. **Refresh** reloads one instance. **Bus** spreads one refresh to all instances through a broker. **Monitor** lets a Git push start the bus refresh, so nobody calls anything.

---

</details>

---

3. **🖐️ How does `/actuator/refresh` work? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Setup:**

1. Add `spring-boot-starter-actuator`.
2. Expose the endpoint. It is **not** exposed over HTTP by default:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: refresh   # our services use "*"
```

**Flow:**

1. 📝 Change a value in the config repo and commit.
2. 🔍 `GET http://localhost:8071/accounts/prod` already shows the new value — the server reads Git on each request. The service still shows the old one.
3. 🔄 `curl -X POST http://localhost:8080/actuator/refresh`.
4. ✅ The response is a JSON list of the changed keys, for example `accounts.message`. `/api/contact-info` now shows the new value, with no restart.

- ⚠️ The endpoint accepts **only `POST`**. A browser sends `GET` and gets **405 Method Not Allowed**.
- 💡 The list also has `config.client.version`. The server changes it on every new commit, so you can ignore it.
- ❌️ **The problem:** you must call it on **every** instance. A script must know every instance, and that list changes all the time.

---

</details>

---

4. **🔁 Which beans pick up new values after a refresh? What does `@RefreshScope` do? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Bean type | After a refresh |
|---|---|
| `@ConfigurationProperties` class with setters | ✅ Re-bound by itself. No extra annotation |
| `@ConfigurationProperties` **record** | ❌️ Keeps old values — no setters, bound once through the constructor |
| Field with `@Value` | ❌️ Keeps the old value, **unless** the bean has `@RefreshScope` |
| `Environment.getProperty(...)` | ✅ Returns the new value on the next call |

**`@RefreshScope`** puts a bean in the **refresh scope**. On a refresh, Spring throws away the cached instance. The next call to the bean creates a new one, so `@Value` fields get the new values.

```java
@RestController
@RefreshScope
public class FeatureController {

    @Value("${feature.enabled:false}")
    private boolean featureEnabled;
}
```

🎯 **Interview Tip:** "`@ConfigurationProperties` beans re-bind by themselves. `@Value` fields need `@RefreshScope`. That is one more reason to prefer `@ConfigurationProperties`."

<details>
<summary><strong>🤔 Doubt: `/actuator/refresh` returned `["build.version", ...]`, but `/api/build-info` still shows the old version. Why?</strong></summary>

The refresh **did** work. The list shows the keys that changed in the `Environment`. The problem is how the controller reads the value.

An older version of our controllers read it with `@Value`, and had no `@RefreshScope`:

```java
@Value("${build.version:unknown}")
private String buildVersion;
```

- Spring sets this field **once**, when it creates the controller.
- A refresh updates the `Environment` and re-binds `@ConfigurationProperties` beans. It does **not** touch a field in a normal singleton.
- So `/api/build-info` kept the old value until a restart. `/api/contact-info` changed, because the contact DTO is a `@ConfigurationProperties` class with setters.

**Two fixes:**

| Fix | How it works |
|---|---|
| Add `@RefreshScope` to the controller | On a refresh, Spring drops the bean. The next call builds a new one, which reads the new value. |
| Read from `Environment` on each call | `environment.getProperty("build.version", "unknown")` always returns the current value. No scope proxy needed. |

Our three controllers now use the `Environment` fix:

```java
@GetMapping("/build-info")
public ResponseEntity<String> getBuildVersion() {
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(environment.getProperty("build.version", "unknown"));
}
```

> ⚠️ After you change the code, restart the service once. Then change the value in Git, call `POST /actuator/refresh`, and `/api/build-info` shows the new value.

---

</details>
<br/>

---

</details>

---

5. **🚌 How does Spring Cloud Bus refresh all instances with one call? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**How it works:**

1. Spring Cloud Bus connects every service to one **message broker** (RabbitMQ or Kafka).
2. You call `POST /actuator/busrefresh` on **any one** instance.
3. That instance publishes a refresh event to the broker.
4. The broker delivers it to **every** connected instance. Each one refreshes itself.

```mermaid
flowchart LR
    U["Developer"] -->|"1. POST /actuator/busrefresh<br/>on any one service"| A["accounts<br/>8080"]
    A -->|"2. Publish refresh event"| B["RabbitMQ<br/>5672"]
    B -->|"3. Deliver event"| A
    B -->|"3. Deliver event"| L["loans<br/>8090"]
    B -->|"3. Deliver event"| K["cards<br/>9000"]
    L -.->|"4. Fetch new config"| C["Config server<br/>8071"]

    classDef user fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef broker fill:#059669,stroke:#059669,color:#fff
    classDef cfg fill:#D97706,stroke:#D97706,color:#fff
    class U user
    class A,L,K svc
    class B broker
    class C cfg
```

**Setup:**

| Step | What |
|---|---|
| 🐇 Broker | `rabbitmq:4.4-management` — port `5672` (AMQP), `15672` (management UI, `guest` / `guest`) |
| 📦 Dependency | `spring-cloud-starter-bus-amqp` in **every** service **and** the config server |
| 🔓 Exposure | `busrefresh` (our services already have `"*"`) |
| 🔌 Connection | `spring.rabbitmq.host/port/username/password` — the defaults are `localhost`, `5672`, `guest`, `guest` |

- ✅ The call returns **HTTP 204** (No Content).
- ⚠️ The endpoint ID is **`busrefresh`** (no hyphen). Older versions used `bus-refresh`.
- 💡 In the RabbitMQ UI, each service has its own queue named `springCloudBus.anonymous.*`.
- ❌️ **Limit:** someone must still call `busrefresh` after each change.

---

</details>

---

6. **🪝 How do you refresh config automatically after a Git push? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Use **Spring Cloud Config Monitor** plus a **GitHub webhook**, on top of the bus setup:

1. Add `spring-cloud-config-monitor` to the **config server only**. It adds `POST /monitor`.
2. In the **config repo** on GitHub: **Settings → Webhooks → Add webhook**. Payload URL = the config server's `/monitor`. Content type `application/json`. **Just the push event.**
3. On each push, GitHub calls `/monitor`. The config server publishes a bus refresh event. Every service refreshes.

- 💡 `/monitor` is **not** an Actuator endpoint. The URL has no `/actuator` part.
- 💡 A browser `GET` on `/monitor` gives **405** — a good sign. It accepts only `POST`.
- ⚠️ GitHub cannot reach `localhost`. For a local test, use a tunnel tool (Hookdeck, ngrok) that gives a public URL.
- 🔒 In production, protect `/monitor` with a **webhook secret** or a network rule. Anyone who can call it can refresh every service. Newer Spring Cloud Config versions check the secret and reply **403** without it.

📝 **Note:** our repo uses Spring Cloud 2026.0.0 (`spring-cloud-config-monitor` 5.1.0). That version checks the webhook signature and returns **403** without it. For local testing, our config server sets `spring.cloud.config.server.monitor.validation-filter-enabled: false`, like the course. In production, keep the filter on and set `spring.cloud.config.server.monitor.github.webhook-secret`.

---

</details>

---

<a id="config-docker"></a>

## 5. Config Server in Docker Compose

1. **🔗 A service reaches the config server at `localhost:8071` on a laptop. Why does this fail in Docker, and how do you fix it? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Inside a container, `localhost` means **that same container**. The config server runs in another container. On the Compose network, each service is reachable by its **service name**: `http://configserver:8071/`.

We do **not** change `application.yml`. We override it with **environment variables** in Compose. They have a higher priority, so they win:

| Environment variable | Value | Why |
|---|---|---|
| `SPRING_CONFIG_IMPORT` | `configserver:http://configserver:8071/` | Service name, not `localhost` |
| `SPRING_PROFILES_ACTIVE` | `default` / `qa` / `prod` | `application.yml` says `prod`, so without this every container runs `prod` |
| `SPRING_APPLICATION_NAME` | `accounts` / `loans` / `cards` | Must match the config file names |
| `SPRING_RABBITMQ_HOST` | `rabbit` | The bus must reach RabbitMQ by its service name. The config server needs it too |

- 💡 No `optional:` in Compose: a service with no config **fails to start**. That is what we want.
- 💡 No override for the RabbitMQ port and login (defaults match), the Git URI (same inside Docker) or the in-memory H2.

---

</details>

---

2. **❤️ What is the difference between a liveness probe and a readiness probe? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | **Liveness** | **Readiness** |
|---|---|---|
| **Question** | Is the app **alive**? | Is the app **ready to take traffic**? |
| **On failure (Kubernetes)** | 🔄 **Restarts** the container | 🚫 **Stops sending traffic** to it, no restart |
| **Typical cause** | App is stuck or broken inside | App is still starting: loading config, connecting to a database, warming caches |
| **Spring Boot state** | `LivenessState`: `CORRECT` / `BROKEN` | `ReadinessState`: `ACCEPTING_TRAFFIC` / `REFUSING_TRAFFIC` |
| **Actuator endpoint** | `/actuator/health/liveness` | `/actuator/health/readiness` |

🧠 **In Simple Words:** a boxer who warms up in the corner is **alive** but not **ready**. In the middle of the ring with gloves on, he is alive **and** ready.

Kubernetes sends requests to a container only when **both** probes are positive. It keeps calling them, also when it scales up.

🎯 **Interview Tip:** "Liveness decides **restart**. Readiness decides **traffic**."

---

</details>

---

3. **🩺 How do you turn on the probes in Spring Boot? Why can `/actuator/health` be `DOWN` while the probes are `UP`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Our config server's `application.yml`:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: "*"
  health:
    readiness-state:
      enabled: true
    liveness-state:
      enabled: true
  endpoint:
    health:
      probes:
        enabled: true
```

- ⚙️ `health.*-state` turns on the health indicators behind the probes.
- 🌐 `endpoint.health.probes.enabled` exposes the two HTTP paths.
- 💡 On Kubernetes, Spring Boot turns the probes on by itself. In Docker Compose or on a laptop, you need the `probes.enabled` key.
- ⚠️ `management.endpoints` (plural) and `management.endpoint` (singular) are different keys.

**With RabbitMQ stopped:**

| Endpoint | Status |
|---|---|
| `/actuator/health` | `DOWN` |
| `/actuator/health/liveness` | `UP` |
| `/actuator/health/readiness` | `UP` |

The overall status includes **every** health indicator, also RabbitMQ. The probes do not. Without RabbitMQ, the server still serves config. Only the bus refresh fails. So it is fair to call it alive and ready.

💡 **Key Insight:** this is why our Compose health check asks `/actuator/health/readiness`, not `/actuator/health`. Choose the endpoint that matches what the clients need.

---

</details>

---

4. **🧪 How does the config server's Compose health check work? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A Compose `healthcheck` runs a command **inside the container** again and again. Exit code `0` = healthy. Anything else = unhealthy.

```yaml
healthcheck:
    test: ["CMD", "bash", "-c", 'exec 3<>/dev/tcp/localhost/8071 && printf "GET /actuator/health/readiness HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && grep -q UP <&3']
    interval: 10s
    timeout: 5s
    retries: 10
    start_period: 10s
```

| Part | What it does |
|---|---|
| `exec 3<>/dev/tcp/localhost/8071` | Bash opens a TCP connection to port 8071 as file descriptor `3` |
| `printf "GET … HTTP/1.0 …" >&3` | Sends a raw HTTP GET for the readiness endpoint |
| `grep -q UP <&3` | Reads the reply. Exit `0` if it contains `UP` |
| `interval` / `timeout` | Check every 10 s. A check over 5 s fails |
| `retries` | 10 failures in a row → `unhealthy` |
| `start_period` | Failures in the first 10 s do not count |

- 💡 `HTTP/1.0` makes the server close the connection after the reply, so `grep` finishes.
- 💡 `/dev/tcp` is a **bash** feature, not a real file. It does not work in `sh`.
- 🐇 RabbitMQ uses its own tool: `rabbitmq-diagnostics check_port_connectivity`.

<details>
<summary><strong>🤔 Doubt: Why not the usual `curl --fail … | grep UP` check? 🛠️</strong></summary>

Jib builds our images on `eclipse-temurin:25-jre`. That image has **no `curl` and no `wget`**. A curl check fails every time, the config server never becomes healthy, and nothing else starts. Bash alone can send the HTTP request.

Leaving tools like `curl` out of an image is normal. Fewer tools give an attacker less to use.

---

</details>
<br/>

---

</details>

---

5. **🚦 How do you make services wait for the config server in Docker Compose? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Compose starts containers in parallel. It does **not** follow the order in the file. Use `depends_on` with a `condition`:

| Condition | Waits until the dependency is … | Fits |
|---|---|---|
| `service_started` (the short form) | **started** — the app may still be booting | ⚠️ Rarely enough |
| `service_completed_successfully` | **finished** with exit code `0` | One-time jobs, such as a database migration |
| `service_healthy` ✅ | **healthy** — its health check passed | Long-running services with a health check. **Our choice** |

```yaml
accounts:
    depends_on:
        configserver:
            condition: service_healthy

configserver:
    depends_on:
        rabbit:
            condition: service_healthy
```

🔗 **The chain:** `rabbit` → `configserver` → `accounts`, `loans`, `cards` (in parallel). `accounts` does not list `rabbit`. The config server becomes healthy only after RabbitMQ does, so waiting for the config server is enough.

⚠️ If a dependency never becomes healthy, Compose does not start the services that wait for it. Check `docker compose ps` and `docker compose logs configserver`.

🎯 **Interview Tip:** "`depends_on` alone controls start **order**, not **readiness**. Add a health check and `condition: service_healthy`. In Kubernetes, readiness probes and init containers do this job."

---

</details>

---

6. **♻️ How do you avoid repeating settings across services and environments in Compose? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**One folder, one env file per environment:** `docker-compose/` has one `compose.yml`, one `common-config.yml`, and three env files: `.env` (default), `qa.env` and `prod.env`. They differ in **one line**: `SPRING_PROFILE`. Start QA with `docker compose --env-file qa.env up -d`.

**`extends` for shared settings.** `common-config.yml` holds three **template** services. Compose never runs them:

| Template | Adds | Used by |
|---|---|---|
| `network-deploy-service` | network `peoplebank` | `rabbit` |
| `microservice-base-config` | + 700m memory limit, `SPRING_RABBITMQ_HOST`, `_USERNAME`, `_PASSWORD` | `configserver` |
| `microservice-configserver-config` | + `SPRING_PROFILES_ACTIVE`, `SPRING_CONFIG_IMPORT` | `accounts`, `loans`, `cards` |

```yaml
accounts:
    image: "vikas9dev/accounts:${IMAGE_TAG:-s6}"
    environment:
        SPRING_APPLICATION_NAME: "accounts"
    extends:
        file: common-config.yml
        service: microservice-configserver-config
```

- 🔀 Compose **merges** the `environment` maps. `accounts` gets six variables: five from the templates and its own.
- 💡 The config server uses the middle layer. It **is** the config server, so it does not import config from one.
- ✅ `docker compose config` prints the merged file and catches mistakes before `up`.
- 🔁 **Rebuild the image** (`mvn compile jib:dockerBuild`, or `./build-scripts/build-images.sh` for all four) after any change to `application.yml`. An old image has old settings.

**Env files for the values that change.** Compose reads `.env` by itself from the folder you run in. `--env-file qa.env` **replaces** it:

| Variable | Used for |
|---|---|
| `IMAGE_TAG` | `vikas9dev/accounts:${IMAGE_TAG:-s6}` |
| `SPRING_PROFILE` | `SPRING_PROFILES_ACTIVE: ${SPRING_PROFILE:-default}` |
| `RABBITMQ_DEFAULT_USER`, `RABBITMQ_DEFAULT_PASS` | The broker's user **and** the services' `SPRING_RABBITMQ_USERNAME` / `_PASSWORD`, so both sides always match |

- `${VAR:-default}` uses a default if the variable is missing. `${VAR:?message}` **stops** with the message. Use `:?` for credentials.
- ⚠️ A committed `.env` holds demo values only (`guest` / `guest`). Real secrets come from CI/CD or a secrets store.

📝 **Note:** another common layout is **one folder per environment**, each with its own `compose.yml`. It has more room for per-environment changes, but three copies to keep in sync.

---

</details>

---
