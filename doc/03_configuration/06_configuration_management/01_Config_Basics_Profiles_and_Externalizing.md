# Config Basics, Profiles and Externalizing

> [!NOTE]
> 📖 **CONCEPT + PROCESS** — why config must live outside the code, and the plain Spring Boot ways to do it.
> Next: [02_Spring_Cloud_Config_Server.md](02_Spring_Cloud_Config_Server.md)

> 📝 Revision questions for this chapter: [05_Config_Management_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/05_Config_Management_QnA.md)

## Contents

1. [The Configuration Challenge in Microservices](#1--the-configuration-challenge-in-microservices)
2. [Configuration Sources and Priority in Spring Boot](#2--configuration-sources-and-priority-in-spring-boot)
3. [Reading Properties: @Value, Environment, @ConfigurationProperties](#3--reading-properties-value-environment-configurationproperties)
4. [Spring Boot Profiles](#4--spring-boot-profiles)
5. [Externalizing Config at Startup](#5--externalizing-config-at-startup)
6. [Limitations of Plain Spring Boot Config](#6--limitations-of-plain-spring-boot-config)
7. [Key Takeaways](#7--key-takeaways)

---

## 1. 🧩 The Configuration Challenge in Microservices

A key rule of microservices is: **keep configuration separate from business logic**. In a monolith, config often sits inside the code. Microservices need a different approach.

### Three questions to answer

| Question | Why it matters |
|---|---|
| **How do we separate config from business logic?** | If config is inside the code, we need a separate Docker image for each environment. That is wasteful. One image must work in every environment. |
| **How do we inject config at runtime?** | Some values, like credentials, must not be hardcoded. We must inject them when the service starts. |
| **How do we manage config centrally?** | With **hundreds of services**, tracking each one's config by hand does not work. We need a central config store with version control. |

### Traditional vs microservices approach

| | Traditional (monolith) | Microservices |
|---|---|---|
| Where config lives | Bundled with the source code | **Externalized** — outside the code |
| Changing a value | Rebuild and redeploy | Inject a new value at startup |
| Artifact per environment | Often different builds | **One immutable artifact** (Docker image) for all |
| Consistency across environments | Not guaranteed | Guaranteed — same build everywhere |

### The recommended flow

The **12-Factor App** methodology says: values that change between deployments (credentials, URLs) are **stored separately** and **injected at runtime**.

```mermaid
flowchart LR
    SRC["Source code<br/>(GitHub)"]
    IMG["One build<br/>(Docker image)"]
    DEV["Dev"]
    QA["QA"]
    PROD["Prod"]
    CFG["Config injected<br/>at runtime"]
    SRC --> IMG
    IMG --> DEV
    IMG --> QA
    IMG --> PROD
    CFG -.-> DEV
    CFG -.-> QA
    CFG -.-> PROD
    classDef code fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef env fill:#059669,stroke:#059669,color:#fff
    classDef cfg fill:#D97706,stroke:#D97706,color:#fff
    class SRC,IMG code
    class DEV,QA,PROD env
    class CFG cfg
```

### Three solutions, from simple to advanced

1. **Basic** — `application.yml` plus Spring Boot profiles.
2. **External** — pass values at startup (command-line args, JVM properties, environment variables).
3. **Spring Cloud Config Server** — one central server that holds the config of every service (next file).

We apply all three to the **accounts**, **loans** and **cards** microservices.

### Before we start: build every service with Jib

In part 02, each service used a different way to build its Docker image:

| Service | Part 02 | From part 03 on |
|---|---|---|
| accounts | `Dockerfile` | **Jib** |
| loans | Buildpacks (`mvn spring-boot:build-image`) | **Jib** |
| cards | **Jib** | **Jib** |

From now on, we use **Google Jib** in the remaining two services too. Why Jib:

- **One tool** for every service. The build command is the same everywhere.
- **No `Dockerfile`** to write and maintain.
- **Fast builds.** Jib puts dependencies and our classes in separate layers. A code change rebuilds only the small layer.

Steps:

1. **accounts** — delete `accounts/Dockerfile` and `accounts/compose.yml` from part 02. Jib replaces the Dockerfile, and the new Compose files live in `docker-compose/<profile>/` (see [04_Config_Server_with_Docker_Compose.md](04_Config_Server_with_Docker_Compose.md)).
2. **loans** — keep `spring-boot-maven-plugin`, because it builds the JAR. Only its `<image>` block is now unused, because only `mvn spring-boot:build-image` (Buildpacks) reads it. Remove it from `loans/pom.xml`, so that nobody builds an old `s4` image by mistake:

    ```xml
    <!-- remove this block -->
    <image>
        <name>vikas9dev/${project.artifactId}:s4</name>
    </image>
    ```

3. **accounts and loans** — add the Jib plugin to `<build><plugins>` in `pom.xml`, after `spring-boot-maven-plugin`. It is the same plugin cards already has:

    ```xml
    <plugin>
        <groupId>com.google.cloud.tools</groupId>
        <artifactId>jib-maven-plugin</artifactId>
        <version>3.5.2</version>
        <configuration>
            <to>
                <image>vikas9dev/${project.artifactId}:s6</image>
            </to>
        </configuration>
    </plugin>
    ```

4. **cards** — change the image tag from `s4` to `s6`. All images of this part use the tag `s6`.
5. **Build** — start Docker, then run in each service folder:

    ```bash
    mvn compile jib:dockerBuild
    docker images | grep vikas9dev
    ```

    You see `vikas9dev/accounts:s6`, `vikas9dev/loans:s6` and `vikas9dev/cards:s6`.

> 💡 `mvn compile jib:dockerBuild` writes the image into the local Docker daemon. `mvn compile jib:build` pushes it straight to Docker Hub, with no local Docker needed.

> ⚠️ Use your own Docker Hub username in the image name, as in part 02.

The config server gets the same plugin later. [04_Config_Server_with_Docker_Compose.md](04_Config_Server_with_Docker_Compose.md) §3 builds all four images in one go with `./build-scripts/build-images.sh`.

---

## 2. ⚙️ Configuration Sources and Priority in Spring Boot

### Where Spring Boot reads properties from

1. **Property and YAML files** — `application.properties` or `application.yml`
2. **Environment variables** — set at the OS level
3. **Command-line arguments** — passed when you start the app
4. **Java system properties** — `-Dproperty=value` in the JVM options
5. **Servlet config and init parameters** — for web applications

By default, Spring Boot looks for `application.properties` or `application.yml` on the **classpath**. Higher-priority sources can override these values at runtime.

### Priority order

If the **same property** is set in several places, the higher-priority source wins.

| Priority | Source | Example |
|---|---|---|
| **1** (highest) | Command-line arguments | `--build.version=5.9` |
| **2** | Java system properties | `-Dbuild.version=9.9` |
| **3** | OS environment variables | `BUILD_VERSION=8.7` |
| **4** (lowest) | `application.properties` / `application.yml` on the classpath | `build.version: "3.0"` |

> 💡 This is a short version of Spring Boot's full list. The full list also has test properties, `SPRING_APPLICATION_JSON`, JNDI and more. The order above is the part you need for this course.

> 🎯 **Interview Tip:** "Command line beats JVM `-D`, which beats environment variables, which beat `application.yml`." Say it in this order.

---

## 3. 📥 Reading Properties: @Value, Environment, @ConfigurationProperties

There are three common ways to read a property in your code.

### 3.1 `@Value` — one property at a time

Our `AccountsController` reads `build.version` like this:

```java
// Comes from the config server. The default keeps the service starting without it.
@Value("${build.version:unknown}")
private String buildVersion;

@GetMapping("/build-info")
public ResponseEntity<String> getBuildVersion() {
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(buildVersion);
}
```

- The text after `:` is the **default value**. If `build.version` is missing, the field gets `unknown`. Without a default, a missing property stops the app from starting.
- Test it: `GET http://localhost:8080/api/build-info`.
- **Limitation:** you hardcode each property name. It does not scale to many properties.
- **Limitation:** the field is set once, at startup. It does not change on a runtime refresh. [03_Refreshing_Configuration_at_Runtime.md](03_Refreshing_Configuration_at_Runtime.md) Step 2b changes it to read the `Environment`.

> ⚠️ Import `@Value` from `org.springframework.beans.factory.annotation`, not from Lombok.

> 💡 Why `@RequiredArgsConstructor` and not `@AllArgsConstructor`? `@AllArgsConstructor` puts **every** field in the constructor, including the `String buildVersion` field. Spring then looks for a `String` bean, finds none, and the app fails to start. `@RequiredArgsConstructor` uses only the `final` fields. The `@Value` field is not `final`, so Spring fills it after the object is created.

### 3.2 `Environment` — look up any property by name

`Environment` is the Spring interface `org.springframework.core.env.Environment`.

> ⚠️ Import it from `org.springframework.core.env`. Your IDE may also offer a Hibernate class with the same name. That one is wrong.

Our controller gets it by **constructor injection**. Lombok's `@RequiredArgsConstructor` builds the constructor for all `final` fields:

```java
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@EnableConfigurationProperties(AccountsContactDto.class)
public class AccountsController {

    private final AccountService accountService;
    private final Environment environment;
    private final AccountsContactDto contactDto;

    @GetMapping("/java-version")
    public ResponseEntity<String> getJavaVersion() {
        return ResponseEntity
            .status(HttpStatus.OK)
            .body(environment.getProperty("JAVA_HOME"));
    }
}
```

- `GET http://localhost:8080/api/java-version` returns the `JAVA_HOME` environment variable of the machine.
- Any property works the same way, for example `environment.getProperty("spring.datasource.url")`.
- Good for values that come from **environment variables**.
- **Limitation:** you still fetch each property by hand.

### 3.3 `@ConfigurationProperties` — bind a group of properties to a class

Use this when you have **many related properties**. It is the recommended way.

**Step 1 — put the properties under one prefix** in `application.yml`:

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

**Step 2 — create a record that matches the structure** (`accounts/.../dto/AccountsContactDto.java`):

```java
@ConfigurationProperties(prefix = "accounts")
public record AccountsContactDto(
        String message,
        Map<String, String> contactDetails,
        List<String> onCallSupport) {
}
```

- `prefix = "accounts"` maps every key under `accounts:` to a record component with the same name.
- A YAML map becomes a `Map`. A YAML list becomes a `List`.
- loans and cards have the same record, named `ContactDto`, with `prefix = "loans"` and `prefix = "cards"`.
- Names and types must match the YAML keys. A wrong name is not an error. The value just stays `null`.

> ⚠️ Do not add the prefix again inside the record. With `prefix = "accounts"`, a component named `accounts` binds the key `accounts.accounts`, which does not exist. Name each component after the key **under** the prefix: `message`, `contactDetails`, `onCallSupport`.

> 💡 A record is bound once, through its constructor. So `/actuator/refresh` cannot update it later. [03_Refreshing_Configuration_at_Runtime.md](03_Refreshing_Configuration_at_Runtime.md) changes it to a class with setters. That class is the final code in this repo.

**Step 3 — register the record and inject it.** Our controller has `@EnableConfigurationProperties(AccountsContactDto.class)` and a `final AccountsContactDto contactDto` field (see 3.2):

```java
@GetMapping("/contact-info")
public ResponseEntity<AccountsContactDto> getContactInfo() {
    return ResponseEntity
        .status(HttpStatus.OK)
        .body(contactDto);
}
```

Test it: `GET http://localhost:8080/api/contact-info` (loans: port `8090`, cards: port `9000`, same path).

### Two ways to register the class

| Option | How | Note |
|---|---|---|
| **`@EnableConfigurationProperties(X.class)`** | On a `@Configuration` class, the main class or (like our code) the controller | Our code uses this. The DTO has no `@Component`. |
| **`@Component` on the DTO** | Add `@Component` next to `@ConfigurationProperties` | Only for a mutable class with setters, not for a record. Component scanning finds it. |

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

### Record or class?

The same DTO can also be a mutable class with setters. This is the final code in this repo, after the refresh change in note 03:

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

| | Record | Mutable class |
|---|---|---|
| Binding | Constructor | Setters |
| Can change after start | No — fields are `final` | Yes |
| Re-bound by `/actuator/refresh` | ❌️ No | ✅ Yes |
| Can be extended | No — a record is implicitly `final` | Yes |
| Thread-safe | Yes, it is immutable | Only if no one calls setters |
| Registration | `@EnableConfigurationProperties` (or `@ConfigurationPropertiesScan`) | `@Component` **or** `@EnableConfigurationProperties` |

> ⚠️ A record needs `@EnableConfigurationProperties`. Do not put `@Component` on it — Spring binds a record through its constructor, not as a normal bean.

> 💡 The course video names the record `AccountsContactInfoDto` and puts `@EnableConfigurationProperties` on the main class. Our code puts it on the controller.

### Which one to use?

| Need | Use |
|---|---|
| One or two properties | `@Value` |
| Look up a property by name at runtime, often an env variable | `Environment` |
| A group of related properties | `@ConfigurationProperties` |

---

## 4. 🗂️ Spring Boot Profiles

Dev, QA and production need **different values** — for example database credentials and API URLs. A plain `application.yml` has the same values everywhere.

A **profile** is a named set of config for one environment. Profiles let you:

- keep **different values** for each environment,
- switch environments **without changing code**,
- **activate** the profile you need at runtime,
- create **beans** only when a profile is active.

So a profile controls two things: **which properties load** and **which beans Spring creates**.

The **default profile** is always on. Everything in `application.yml` belongs to it. It loads even when you activate another profile.

### 4.1 Profile-specific files

Name the files `application-{profile}.yml`:

| Environment | File |
|---|---|
| Default (local) | `application.yml` |
| QA | `application-qa.yml` |
| Production | `application-prod.yml` |

> 💡 Use a **hyphen** (`application-qa.yml`), not an underscore. Spring Boot and Spring Cloud Config Server both look for the hyphen form.

Example values for `build.version` and `accounts.message`:

| File | `build.version` | `accounts.message` |
|---|---|---|
| `application.yml` | `"3.0"` | `"Accounts Microservice - Local"` |
| `application-qa.yml` | `"2.0"` | `"Accounts Microservice - QA"` |
| `application-prod.yml` | `"1.0"` | `"Accounts Microservice - Production"` |

`application-qa.yml` holds only the values that differ:

```yaml
build:
  version: "2.0"

accounts:
  message: "Accounts Microservice - QA"
  contactDetails:
    name: "Accounts Microservice - Developer"
    email: "0V7ZD@example.com"
  onCallSupport:
    - (555) 555-5555
    - (555) 555-5556
```

How Spring Boot loads them:

1. It always loads `application.yml`.
2. If profile `qa` is active, it also loads `application-qa.yml`.
3. A value in the profile file **overrides** the same key in `application.yml`.

> 💡 Spring Boot loads `application-{profile}.yml` by itself. You do **not** need a `spring.config.import` line for it.

> 💡 `spring.config.activate.on-profile: qa` is only needed when you put **several profiles in one file** (YAML documents split by `---`). Separate `application-qa.yml` files do not need it.

> 💡 In the final code of this part, the profile files live in the config server, not in the service. See `configserver/src/main/resources/config/accounts-qa.yml` and `accounts-prod.yml`.

### 4.2 Activate a profile inside `application.yml`

```yaml
spring:
  profiles:
    active: qa
```

Now `GET http://localhost:8080/api/build-info` returns `2.0`.

- The value is the text **after the hyphen** in the file name. `application-qa.yml` → `qa`.
- No active profile means only the default profile is used. `build-info` then returns `3.0`.
- You can activate **several profiles**. In YAML, write a list. In a `.properties` file, use commas (`qa,prod`).

```yaml
spring:
  profiles:
    active:
      - "qa"
      - "prod"
```

> ⚠️ **YAML indentation matters.** One extra space can move `profiles` under the wrong parent. Spring then ignores it **without any error**, and the profile is not active. Check the spaces first when a profile "does not work".

> 💡 Our real `application.yml` in accounts, loans and cards sets `active: prod`. The compose files override it with the `SPRING_PROFILES_ACTIVE` environment variable (see 5.4).

### 4.3 Create beans only for one profile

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

Spring creates this `dataSource` bean **only** when the `prod` profile is active.

### 4.4 The problem with this approach

`spring.profiles.active` sits **inside** `application.yml`. To switch to `prod`, you change the file and **rebuild the Docker image**. The image is no longer the same in every environment. That breaks the "one immutable artifact" rule.

So we need a way to set the profile and other values **from outside, at startup**.

---

## 5. 🚀 Externalizing Config at Startup

Spring Boot can take values from outside the JAR, **without a rebuild**. This follows the **15-Factor** rule of immutable artifacts.

> mvn clean package: Compile, test and build the JAR in target/ folder.

### 5.1 Command-line arguments (highest priority)

Put `--key=value` **after** the JAR name:

```bash
java -jar target/accounts-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod --build.version=5.9
```

- Overrides the same value in `application.yml`.
- Separate several pairs with spaces.
- `GET http://localhost:8080/api/build-info` now returns `5.9`.

### 5.2 JVM system properties (`-D`)

Put `-Dkey=value` **before** `-jar`:

```bash
java -Dspring.profiles.active=prod -Dbuild.version=9.9 -jar target/accounts-0.0.1-SNAPSHOT.jar
```

- Lower priority than command-line arguments.
- Higher priority than environment variables and `application.yml`.
- If you pass `--build.version=5.9` **and** `-Dbuild.version=9.9`, the result is `5.9`.

### 5.3 Environment variables

Every language and platform supports environment variables. They do not depend on Java or Spring Boot.

Linux, macOS or Git Bash on Windows:

```bash
export SPRING_PROFILES_ACTIVE=qa
export BUILD_VERSION=8.7
java -jar target/accounts-0.0.1-SNAPSHOT.jar
```

Or set them for one command only:

```bash
SPRING_PROFILES_ACTIVE=qa BUILD_VERSION=8.7 java -jar target/accounts-0.0.1-SNAPSHOT.jar
```

Windows PowerShell:

```powershell
$env:SPRING_PROFILES_ACTIVE="prod"; java -jar target/accounts-0.0.1-SNAPSHOT.jar
```

Windows Command Prompt:

```cmd
set SPRING_PROFILES_ACTIVE=prod
java -jar target/accounts-0.0.1-SNAPSHOT.jar
```

**Name conversion rules** (Spring Boot "relaxed binding"):

1. Write the key in **uppercase**.
2. Replace each **dot** (`.`) with an **underscore** (`_`).
3. Remove dashes (`-`).

| Property | Environment variable |
|---|---|
| `build.version` | `BUILD_VERSION` |
| `server.port` | `SERVER_PORT` |
| `spring.profiles.active` | `SPRING_PROFILES_ACTIVE` |

> 💡 Plain Java can also read a variable with `System.getenv("SPRING_PROFILES_ACTIVE")`.

### 5.4 When to use which

| Situation | Good choice |
|---|---|
| Docker, Kubernetes, cloud platforms | **Environment variables** — the platform sets them for each container (Compose `environment:`, Kubernetes ConfigMaps). Our `docker-compose/qa.env` sets `SPRING_PROFILE=qa`, and Compose passes it as `SPRING_PROFILES_ACTIVE`. |
| A one-off override, or a container `command` / `args` | **Command-line arguments** |
| Traditional on-premise servers with fixed JVM options | **JVM system properties** |
| Secrets (passwords, keys) | **Never in the code.** Use a config or secret management system |

### 5.5 Set the values in IntelliJ

You do not need to build a JAR to test this. In IntelliJ, right-click `AccountsApplication` → **Modify Run Configuration** → **Modify options**. Turn on the field you need:

| Field | What to type | Same as |
|---|---|---|
| **Program arguments** | `--spring.profiles.active=prod --build.version=1.1` | Command-line arguments |
| **VM options** | `-Dspring.profiles.active=prod -Dbuild.version=1.3` | JVM system properties |
| **Environment variables** | `SPRING_PROFILES_ACTIVE=prod;BUILD_VERSION=1.8` | OS environment variables. Separate them with `;` |
| **Active profiles** | `prod` | An IntelliJ shortcut. Type only the profile name, not the key |

### 5.6 See the priority order in action

Activate `prod` (its file has `build.version: "1.0"`). Then set `build.version` in all three places and remove them one by one:

| Command line | `-D` | Env variable | `GET /api/build-info` returns |
|---|---|---|---|
| `1.3` | `1.1` | `1.8` | `1.3` — command line wins |
| — | `1.1` | `1.8` | `1.1` — `-D` beats env |
| — | — | `1.8` | `1.8` |
| — | — | — | `1.0` — from the `prod` profile file |

> 🎯 **Interview Tip:** Asked "how do you run the same JAR in QA and prod?" Answer: "One build. I set `SPRING_PROFILES_ACTIVE` (or `--spring.profiles.active`) at startup. Spring Boot then loads `application-{profile}.yml` on top of `application.yml`."

---

## 6. ⚠️ Limitations of Plain Spring Boot Config

Profiles plus startup values work for small projects. At scale they have six problems.

| # | Problem | What goes wrong |
|---|---|---|
| a | **Manual setup, human errors** | Someone must set the values in CI/CD pipelines or start commands. With many services and instances, people make mistakes and the values drift apart. |
| b | **No central management** | Hundreds of services can mean thousands of properties. There is no versioning, no audit trail and no access control. Profile files sit in the source code, so anyone with the code or the Docker image can read them. |
| c | **Secrets are visible** | Anyone with access to the production server, such as a system admin, can read its environment variables. That includes database passwords. |
| d | **Does not scale** | 3 services × 3 instances = 9 instances to configure. With hundreds of services, configuring each instance by hand is not possible. |
| e | **No encryption** | Command-line args, environment variables and profile files all hold secrets in **plain text**. |
| f | **Restart needed** | A changed value needs a service **restart** to take effect. In production that can mean downtime. Services should read new values without a restart. |

**Conclusion:** for many services with frequent changes, plain Spring Boot is not enough. **Spring Cloud Config Server** solves these problems. It is the topic of the next file.

---

## 7. 🎯 Key Takeaways

- Keep config **outside** the code. Build **one immutable image** and use it in every environment.
- Priority: **command-line args > JVM `-D` > environment variables > `application.yml`**.
- `@Value("${build.version:unknown}")` reads one property. The part after `:` is the default.
- `Environment.getProperty(...)` looks up any property by name. Import it from `org.springframework.core.env`.
- `@ConfigurationProperties(prefix = "accounts")` binds a group of properties to a class. Register it with `@EnableConfigurationProperties` (our code) or `@Component` (mutable class only).
- A record DTO is immutable and thread-safe. It needs `@EnableConfigurationProperties`, not `@Component`.
- Our endpoints: `GET /api/build-info`, `/api/java-version`, `/api/contact-info` on ports 8080 (accounts), 8090 (loans), 9000 (cards).
- Profiles: `application-{profile}.yml` loads on top of `application.yml` when the profile is active. Use a hyphen in the file name.
- `@Profile("prod")` creates a bean only when `prod` is active.
- Setting `spring.profiles.active` inside `application.yml` forces a rebuild. Set it from outside instead.
- Environment variable names: uppercase, dots become underscores (`build.version` → `BUILD_VERSION`).
- Plain Spring Boot config has six limits: manual work, no central store, visible secrets, poor scale, no encryption, restart needed. Spring Cloud Config Server fixes them.
