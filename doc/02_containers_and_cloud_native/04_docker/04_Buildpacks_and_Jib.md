# Docker Images with Buildpacks and Jib — Loans & Cards

> 📝 Revision questions for this chapter: [03_Docker_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/03_Docker_QnA.md)

> [!NOTE]  
> 🛠️ **PROCESS** — step-by-step, hands-on. The Dockerfile approach is in [03_Docker_Image_with_Dockerfile.md](03_Docker_Image_with_Dockerfile.md).

## Contents

1. [What Are Cloud Native Buildpacks?](#1--what-are-cloud-native-buildpacks)
2. [Build the Loans Image with Buildpacks](#2--build-the-loans-image-with-buildpacks)
3. [What Is Google Jib?](#3--what-is-google-jib)
4. [Build the Cards Image with Jib](#4--build-the-cards-image-with-jib)
5. [Build and Push Without Docker (jib:build)](#5--build-and-push-without-docker-jibbuild)
6. [Dockerfile vs Buildpacks vs Jib](#6--dockerfile-vs-buildpacks-vs-jib)
7. [Which Approach Should I Pick?](#7--which-approach-should-i-pick)
8. [Key Takeaways](#8--key-takeaways)

---

## 1. 🧱 What Are Cloud Native Buildpacks?

We built the **accounts** image with a Dockerfile. Now we look at the second approach: **Cloud Native Buildpacks**.

Buildpacks take your **source code** and turn it into a **container image**. You do **not** write a Dockerfile. One Maven command does the whole job. The image runs on any cloud or any **OCI**-compatible container runtime (OCI = Open Container Initiative).

### A short history

| Year / who | What happened |
|---|---|
| **Heroku, 2011** | Created the first Buildpacks. |
| **Pivotal + Heroku** | Started the **Cloud Native Buildpacks** project together. |
| **Goal** | Put container best practices into one standard, so each developer does not write them again in every Dockerfile. |

### Specification vs implementation

- **Cloud Native Buildpacks** is the **ecosystem and specification**.
- **Paketo Buildpacks** is one **implementation** of it. Spring Boot uses Paketo by default.
- Paketo supports **Java, Go, Node.js, Python, Ruby, PHP** and more.

### What Buildpacks do for you

Without Buildpacks, every developer must be an expert in image layers, caching and security. Buildpacks handle these for you:

- ✅ **Layering** — dependencies and app code go into separate layers.
- ✅ **Caching** — unchanged layers are reused on the next build.
- ✅ **Reproducibility** — the same input gives the same image.
- ✅ **Security practices** — built into the builder.

> 💡 You spend less time on Dockerfiles and more time on the application. That is the main value of Buildpacks.

---

## 2. 🏦 Build the Loans Image with Buildpacks

```mermaid
flowchart LR
    A["loans source code<br/>+ pom.xml"] --> B["mvn spring-boot:build-image"]
    B --> C["Paketo builder<br/>(downloaded once)"]
    C --> D["vikas9dev/loans:s4<br/>in local Docker"]
    D --> E["docker run<br/>-p 8090:8090"]

    classDef src fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef cmd fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef tool fill:#D97706,stroke:#D97706,color:#fff
    classDef out fill:#059669,stroke:#059669,color:#fff
    class A src
    class B,E cmd
    class C tool
    class D out
```

### Step 1 — Check the packaging

The app must be packaged as a **JAR**. JAR is Maven's default packaging, so you do not need a `<packaging>jar</packaging>` line in `pom.xml`.

### Step 2 — Configure `spring-boot-maven-plugin`

A Spring Initializr project already has this plugin. Its **`build-image`** goal builds an OCI image with Cloud Native Buildpacks. You only add the **image name** inside `<configuration>`.

> ⭐ **The only lines you add:**
>
> ```xml
> <image>
>     <name>vikas9dev/${project.artifactId}:s4</name>
> </image>
> ```

This is the real plugin block from `loans/pom.xml`:

```xml
<plugin>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-maven-plugin</artifactId>
    <configuration>
        <image>
            <name>vikas9dev/${project.artifactId}:s4</name>
        </image>
        <excludes>
            <exclude>
                <groupId>org.projectlombok</groupId>
                <artifactId>lombok</artifactId>
            </exclude>
        </excludes>
    </configuration>
</plugin>
```

| Part of the name | Value | Meaning |
|---|---|---|
| `vikas9dev` | Docker Hub username | Use your own username here. |
| `${project.artifactId}` | `loans` | Maven reads it from the `pom.xml`. The same block works in any service. |
| `s4` | tag | Same tag as the accounts image. |

> 💡 `<excludes>` keeps Lombok out of the final JAR. It is not part of the image setup. Spring Initializr adds it when you pick Lombok.

### Step 3 — Run one Maven command

```bash
cd loans
mvn spring-boot:build-image
```

- `spring-boot` is the plugin. `build-image` is its goal.
- With the Maven wrapper, run `./mvnw spring-boot:build-image` instead.
- You do **not** need a Dockerfile, and you do **not** need to run `mvn clean package` first. This one command does everything.

> ⚠️ **Docker must be running.** The plugin uses the local Docker daemon to build the image.  
> The **first run is slow**. It downloads the builder image, the Paketo Buildpacks and runtime parts. One run took about **58 seconds**; your time depends on your network.  
> On a **corporate laptop**, a firewall or antivirus can block these downloads. If you cannot turn them off, use a personal laptop.

### Step 4 — Check the image

```bash
docker images
```

You see `vikas9dev/loans` with tag `s4`. You also see the **Paketo** builder images. They are downloaded **only once**, so later builds are much faster.

| Image | Built with | Size seen in this example |
|---|---|---|
| `accounts:s4` | Dockerfile | about **452 MB** |
| `loans:s4` | Buildpacks | about **389 MB** |

> ⚠️ Do **not** conclude that Buildpacks always make a smaller image. The size depends on the base image, the dependencies, the layers, the runtime settings and how the Dockerfile is written.

### Step 5 — Run the container

```bash
docker run -d -p 8090:8090 vikas9dev/loans:s4
```

- The **container port** (right side) must be **8090**, because `server.port` is 8090 in the loans `application.yml`.
- The **host port** (left side) can be any free port, like 8090 or 8091. Keeping it the same is simpler.

Test it: send the **CreateLoan** request from Postman with the same mobile number used for accounts. A success response means the Buildpacks image works.

> 🎯 **Remember:** Buildpacks in 3 steps — add `<image><name>` to the plugin → `mvn spring-boot:build-image` → `docker run`.

---

## 3. ☕ What Is Google Jib?

**Jib** is an open-source tool from **Google**. It builds container images **only for Java** applications. Like Buildpacks, it does **not** need a Dockerfile.

| Feature | What it means |
|---|---|
| **Layered images** | Dependencies and your classes go into **separate layers**. |
| **Incremental builds** | When you change only your code, Jib rebuilds only that layer. Unchanged layers are reused. |
| **Reproducible images** | The same input gives the same image. |
| **Daemonless builds** | `jib:build` builds and pushes an image **without a Docker daemon**. |

Jib works with **Maven** and **Gradle**. The setup and the commands are in the Jib GitHub repository: [GoogleContainerTools/jib](https://github.com/GoogleContainerTools/jib) ([Maven plugin](https://github.com/GoogleContainerTools/jib/tree/master/jib-maven-plugin), [Gradle plugin](https://github.com/GoogleContainerTools/jib/tree/master/jib-gradle-plugin)).

> 💡 Jib is Java-only. Buildpacks support many languages. All our microservices are Java / Spring Boot, so Jib is a good fit here.

---

## 4. 💳 Build the Cards Image with Jib

### Step 1 — Add `jib-maven-plugin`

Add the plugin under `<build><plugins>` in `cards/pom.xml`.

> ⚠️ **Keep the existing `spring-boot-maven-plugin`.** Spring Boot needs it for other build features. Add Jib next to it, do not replace it.

This is the real block from `cards/pom.xml`:

```xml
<plugin>
    <groupId>com.google.cloud.tools</groupId>
    <artifactId>jib-maven-plugin</artifactId>
    <version>3.5.2</version>
    <configuration>
        <to>
            <image>vikas9dev/${project.artifactId}:s4</image>
        </to>
    </configuration>
</plugin>
```

- `<to><image>` is the target image name.
- `${project.artifactId}` becomes `cards` at build time.
- `<version>3.5.2</version>` — use **Jib 3.5.x**. It picks a Java 25 base image (`eclipse-temurin`) by itself, so you do not need a `<from>` block.

> ⚠️ **Do not use Jib 3.4.x with Java 25.** It picks base images only up to Java 21, and its bytecode library (ASM) cannot read Java 25 class files. The build fails with *"Unsupported class file major version 69"*.

### Step 2 — Build the image into local Docker

```bash
cd cards
mvn compile jib:dockerBuild
```

- Write `dockerBuild` with a **capital B**.
- This goal **needs a running Docker daemon**. It puts the image into your local Docker.
- The build is **fast** — much faster than the first Buildpacks run.

### Step 3 — Check the image

```bash
docker images
```

You see `vikas9dev/cards:s4`, about **424 MB** in this example. That is close to the Dockerfile image (452 MB). In this example Buildpacks made the smallest image (389 MB).

> ⚠️ Image size alone is not a good way to compare the three approaches.

### Step 4 — Run the container

```bash
docker run -d -p 9000:9000 vikas9dev/cards:s4
docker ps
```

The cards service runs on port **9000** (from its `application.yml`). Send the **CreateCard** request from Postman with the same mobile number. A success response means the Jib image works.

---

## 5. 🚀 Build and Push Without Docker (jib:build)

Jib has two build goals:

| Goal | Needs Docker daemon? | Where the image goes |
|---|---|---|
| `mvn compile jib:dockerBuild` | ✅ Yes | Your **local** Docker (`docker images` shows it) |
| `mvn compile jib:build` | ❌️ No | Straight to a **remote registry** (Docker Hub, Google Container Registry, Amazon ECR, Azure Container Registry, JFrog …) |

```bash
# Docker Desktop is stopped. `docker version` fails to connect to the Docker API.
mvn compile jib:build
```

- The image is built on the fly and **pushed** to the registry.
- It is **never stored locally**. After `jib:build`, `docker images` does **not** show the cards image.
- For a private registry, you must give **credentials**. The Jib GitHub page has examples for each registry and for the login methods.
- To get the image back locally, run `mvn compile jib:dockerBuild` again (with Docker running).

### Why this matters in CI/CD

A CI/CD pipeline takes the source code, builds the app, builds the image and pushes it to a registry. With a Dockerfile or Buildpacks, the pipeline machine needs **Docker installed and running**. With `jib:build` it does not. This makes pipeline automation simpler.

> 🎯 **Interview Tip:** "Jib can build and push an image without a Docker daemon (`jib:build`). That is useful in CI/CD, where running Docker inside the build agent is extra work."

---

## 6. 📊 Dockerfile vs Buildpacks vs Jib

There is **no single best approach**. Each one has strengths and limits. Pick by your project needs and your environment.

| | Dockerfile | Buildpacks | Jib |
|---|---|---|---|
| **Who it is for** | Teams with Docker skills and custom needs | Teams that want a standard, automatic image for many languages | Java teams |
| **Write a Dockerfile?** | ✅ Yes | ❌️ No | ❌️ No |
| **Docker needed to build?** | ✅ Yes | ✅ Yes | `dockerBuild`: yes · `build`: **no** |
| **Languages** | Any | Many (Java, Go, Node.js, Python, Ruby, PHP …) | **Java only** |
| **Image size in this example** | about 452 MB (accounts) | about 389 MB (loans) | about 424 MB (cards) — the size depends mostly on the base image, not on the tool |
| **Build speed** | Fast, but you run `mvn clean package` first | Slow first run (downloads the builder; about 58 s here), faster later | Fast; incremental builds reuse layers |
| **Control** | **Full** — OS packages, environment variables, extra files, startup | Less | Less |
| **Best practices built in** | ❌️ You apply them yourself (base image, layers, caching, security, size) | ✅ Layering, caching, reproducibility, security | ✅ Layering, incremental builds, reproducibility |
| **Maintenance** | One Dockerfile per microservice | Plugin config only | Plugin config only |

### Dockerfile: full control, full responsibility

- Use it when you need custom steps: install an OS package, set a special environment variable, copy extra files, or change the startup.
- But **you** must handle the base image, layers, caching, security and size.
- With many microservices, you also maintain many Dockerfiles.
- A **good** Dockerfile is a multi-stage build with a JRE base image, layered JARs and a non-root user. Our accounts Dockerfile is the simple kind: it copies the whole JAR as one layer. Many Dockerfiles copied from tutorials look like this.

### Buildpacks: the broadest feature list

The Cloud Native Buildpacks **Features** page compares tools. Buildpacks list: advanced caching, auto-detection, bill-of-materials, modularity, multi-language, multi-process, rebasing, reproducibility and reusability.

**Rebasing** matters most at scale. When the OS layer gets a security patch, Buildpacks can swap that layer in 100 images without rebuilding the apps. This is why platform teams (Cloud Foundry, Heroku, Google Cloud) use Buildpacks.

**Multi-language** is the other big one. Example: 10 microservices — 6 in Java, 2 in Python, 2 in Node.js. Buildpacks build all of them the same way. With Jib, you need another tool for the 4 non-Java services. So **polyglot** organizations often prefer Buildpacks.

> ⚠️ That table shows Jib without modularity, multi-language, multi-process, rebasing and reusability. It only checks the features the Buildpacks project chose. It does **not** mean Jib is bad. Do not pick a tool by counting ticks in a table — look at your real needs.

### Jib: the best fit for Java

- `jib:build` needs **no Docker daemon**. The CI machine does not need Docker-in-Docker or a privileged runner. This makes the pipeline simpler and safer.
- Rebuilds are fast. Jib puts dependencies, resources and classes in separate layers, so a code change rebuilds only the small classes layer.
- A few lines of Maven config, and the same input always gives the same image.
- But it is **Java only**, and running OS commands during the build is hard.

### None of them is "set and forget"

All three broke at some point in this course, each for a different reason:

| Tool | What broke | Why |
|---|---|---|
| Dockerfile | `openjdk:17-jdk-slim` is deprecated and cannot run Java 25 | You own the base image, so you must update it |
| Buildpacks | *"client version 1.24 is too old"* with Spring Boot 3.5.0 on Docker 29 | It depends on the Docker client inside Spring Boot and on a large builder image |
| Jib 3.4.x | Cannot read Java 25 class files | The tool must support your Java version |

So the real question is: **which kind of problem do you want to own?** With a Dockerfile you own the image. With Buildpacks and Jib you own the tool version.

---

## 7. 🧭 Which Approach Should I Pick?

```mermaid
flowchart TD
    A{"Need custom image steps?<br/>(OS packages, startup)"} -->|Yes| B["Dockerfile"]
    A -->|No| C{"All services<br/>in Java?"}
    C -->|No, polyglot| D["Buildpacks"]
    C -->|Yes| E{"Slow network, firewall<br/>or low RAM / disk?"}
    E -->|Yes| F["Jib"]
    E -->|No| G["Jib or Buildpacks<br/>(try both)"]

    classDef q fill:#0891B2,stroke:#0891B2,color:#fff
    classDef df fill:#DC2626,stroke:#DC2626,color:#fff
    classDef bp fill:#D97706,stroke:#D97706,color:#fff
    classDef jib fill:#059669,stroke:#059669,color:#fff
    classDef any fill:#7C3AED,stroke:#7C3AED,color:#fff
    class A,C,E q
    class B df
    class D bp
    class F jib
    class G any
```

### The choice for this course: Jib

| Reason | Why |
|---|---|
| 1. **Build speed** | The first Buildpacks build took minutes to download the builder. Jib built the cards image much faster. |
| 2. **Local resources** | Buildpacks need large builder downloads and more RAM and disk. Corporate firewalls can block those downloads. Jib works in those places too. |
| 3. **Nature of the app** (the most important) | All our services are Java / Spring Boot. We do not need multi-language support. |

> 💡 Try all three approaches yourself. If Buildpacks and Jib both work for you, pick the one you find easier. For real projects, avoid hand-written Dockerfiles unless you need their control.

### In real projects

| Your situation | First choice | Why |
|---|---|---|
| All services in Java, built in CI | **Jib** | No Docker daemon in CI, fast layered rebuilds, reproducible images |
| You need OS packages, agents or a custom startup | **Multi-stage Dockerfile** | Full control. Use a JRE base image, layered JARs and a non-root user |
| Many languages, or a platform team runs the builds | **Buildpacks** | One way to build every language, and rebasing for OS patches |
| The company already has a standard | **Follow the standard** | Being the same as other teams matters more than the tool |

---

## 8. 🎯 Key Takeaways

- **Buildpacks** turn source code into an image with one command: `mvn spring-boot:build-image`. Spring Boot uses **Paketo** by default.
- **Jib** is a Java-only Google tool: `mvn compile jib:dockerBuild` builds into local Docker.
- **`jib:build`** builds and pushes to a registry **without a Docker daemon** — useful in CI/CD.
- Both remove the Dockerfile and apply layering, caching and reproducibility for you.
- **Dockerfile** = most control, most responsibility.
- **Polyglot** services → Buildpacks. **Java-only** services → Jib is a strong choice.
- Image size alone does not decide the winner. The base image decides most of the size.
- No tool is "set and forget": a Dockerfile needs base image updates, and Buildpacks and Jib need plugin updates.

> 🎯 **Remember:** Dockerfile = control. Buildpacks = many languages, standard best practices. Jib = Java, fast, works without Docker.
