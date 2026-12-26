# Docker Image with a Dockerfile — Accounts Microservice

> 📝 Revision questions for this chapter: [03_Docker_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/03_Docker_QnA.md)

> [!NOTE]  
> 🛠️ **PROCESS** — step-by-step, hands-on. Theory is in [02_Containers_and_Docker_Basics.md](02_Containers_and_Docker_Basics.md).

## Contents

1. [Three Ways to Build a Docker Image](#1--three-ways-to-build-a-docker-image)
2. [Package Accounts as an Executable JAR](#2--package-accounts-as-an-executable-jar)
3. [Write the Dockerfile](#3--write-the-dockerfile)
4. [Build the Docker Image](#4--build-the-docker-image)
5. [Run Accounts as a Container](#5--run-accounts-as-a-container)
6. [Port Mapping](#6--port-mapping)
7. [Container Commands Used in This Flow](#7--container-commands-used-in-this-flow)
8. [Challenges with the Dockerfile Approach](#8--challenges-with-the-dockerfile-approach)
9. [Key Takeaways](#9--key-takeaways)

---

## 1. 🧭 Three Ways to Build a Docker Image

So far we ran our Spring Boot microservices as normal applications. Now we package each one as a **container image**. Why?

- The same image runs the same way on a laptop, a test server, a VM or a container platform.
- A small (lean) image is faster to build, move and deploy.

There is more than one way to build an image for a Spring Boot app. This chapter uses three common ones. Each approach is mapped to one of our three microservices:

| # | Approach | Microservice | Needs a Dockerfile? | Main idea |
|---|---|---|---|---|
| 1 | **Dockerfile** | accounts | ✅ Yes | You write every instruction yourself. Most traditional and explicit. |
| 2 | **Cloud Native Buildpacks** | loans | ❌️ No | One Maven command. Buildpacks apply ready-made best practices. Started by Heroku and Pivotal, now part of the CNCF. |
| 3 | **Google Jib** | cards | ❌️ No | An open-source tool from Google, built for **Java** apps. Runs as a Maven plugin. |

> 💡 The mapping of three approaches to three microservices is a coincidence. We already had three services, so each one shows a different approach. Buildpacks and Jib are covered in [04_Buildpacks_and_Jib.md](04_Buildpacks_and_Jib.md).

**Why learn the Dockerfile first?** Later tools hide most of the work. A Dockerfile shows you what really goes inside an image. Think of a Dockerfile as a **recipe**. It tells Docker:

- which base image to start from,
- which application file to copy,
- which configuration is needed,
- and, most important, **how the application starts**.

The full journey for accounts in this file:

```mermaid
flowchart LR
    S["Spring Boot<br/>source code"] -->|"mvn clean package"| J["Executable JAR"]
    J -->|"Dockerfile +<br/>docker build"| I["Docker image<br/>vikas9dev/accounts:s4"]
    I -->|"docker run"| C["Running<br/>container"]

    classDef src fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef jar fill:#D97706,stroke:#D97706,color:#fff
    classDef img fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef run fill:#059669,stroke:#059669,color:#fff
    class S src
    class J jar
    class I img
    class C run
```

---

## 2. 📦 Package Accounts as an Executable JAR

Before we write any Dockerfile, we answer one question: **what goes inside the image?** The answer is the executable JAR of the accounts microservice.

### Step 1: Set the packaging type

In `accounts/pom.xml`, the `<packaging>` tag comes right after `<version>`:

```xml
<groupId>com.knowprogram</groupId>
<artifactId>accounts</artifactId>
<version>0.0.1-SNAPSHOT</version>
<packaging>jar</packaging>
<name>accounts</name>
<description>Microservice for Accounts</description>
```

- `jar` tells Maven that the output of the build is a JAR file.
- Spring Boot uses `jar` by default, so the build works even without this tag.
- A Java web app can also be packaged as a **WAR**. For Docker we use an executable JAR.

### Step 2: Build the JAR

Open a terminal in the `accounts` folder (where `pom.xml` is). First check that Maven is installed:

```bash
mvn -version
```

Then build the project:

```bash
mvn clean package
```

| Part | What it does |
|---|---|
| `clean` | Deletes the old build output (the `target/` folder). |
| `package` | Compiles the code, runs the unit tests, then packages the app as a JAR. |

> 💡 No Maven on your machine? A Spring Boot project from start.spring.io includes the **Maven wrapper**. Run `./mvnw clean package` instead. The `w` stands for wrapper. (The `accounts` folder in this repo does not include the wrapper files, so use `mvn` here.)

After a successful build, the JAR is in the `target/` folder:

```text
target/accounts-0.0.1-SNAPSHOT.jar
```

The name comes from the Maven coordinates: `<artifactId>` (`accounts`) + `-` + `<version>` (`0.0.1-SNAPSHOT`). If you change either value, the JAR name changes too.

**What is inside this JAR?**

| Inside the JAR | Not inside the JAR |
|---|---|
| Our accounts classes | The **Java runtime** (JRE / JDK) |
| Spring Boot libraries and other dependencies | |
| The embedded Tomcat server | |

### Step 3: Start the app in two ways

**With Maven** (uses the Spring Boot Maven plugin):

```bash
mvn spring-boot:run
```

**With plain Java** (needs a JDK on your machine):

```bash
java -jar target/accounts-0.0.1-SNAPSHOT.jar
```

Both start the accounts microservice on port **8080** (set as `server.port: 8080` in `application.yml`). Test it with Postman: `POST http://localhost:8080/api/create`, then `GET http://localhost:8080/api/fetch`. Stop the app with `Ctrl + C`.

> 🎯 **Remember:** inside a Docker image we do **not** want to install Maven just to run the app. We want the container to run the already-packaged JAR directly. So the `java -jar` command becomes the most important instruction in our Dockerfile.

---

## 3. 📝 Write the Dockerfile

Before you start:

- Stop the running accounts app (`Ctrl + C`).
- Make sure Docker is running. With Docker Desktop, open the dashboard from the tray icon to confirm.

### Create the file

In the `accounts` folder, create a file named exactly **`Dockerfile`**:

- No extension. Not `Dockerfile.txt`, not `Dockerfile.xml`.
- `docker build` looks for a file with this name by default. You can point to another file name with `docker build -f <file>`, but the default name is the common choice.

### The accounts Dockerfile

This is the real `accounts/Dockerfile` in this repo:

```dockerfile
# Start with a base image containing Java runtime
FROM eclipse-temurin:25-jre

# Add the application's jar to the image
COPY target/accounts-0.0.1-SNAPSHOT.jar accounts-0.0.1-SNAPSHOT.jar

# Execute the application
ENTRYPOINT [ "java", "-jar", "/accounts-0.0.1-SNAPSHOT.jar" ]
```

### What each instruction does

| Instruction | Value in our file | What it does | Why we need it |
|---|---|---|---|
| `FROM` | `eclipse-temurin:25-jre` | Sets the **base image**. Our image starts on top of an image that already has the Java 25 runtime. | Our app is a Java app. We do not install Java by hand; we reuse an image that has it. The Java version must be the same as, or newer than, `<java.version>` in `pom.xml` (25). |
| `COPY` | `target/accounts-0.0.1-SNAPSHOT.jar accounts-0.0.1-SNAPSHOT.jar` | Copies a file **from the build context** (our `accounts` folder) **into the image file system**. First part = source on our machine. Second part = destination in the image (the root `/`). | Puts our application code inside the image. |
| `ENTRYPOINT` | `[ "java", "-jar", "/accounts-0.0.1-SNAPSHOT.jar" ]` | Sets the command that runs **when a container starts** from this image. | Starts the Spring Boot app. The path is `/accounts-…jar` because `COPY` placed the JAR at the image root, not in `target/`. |

So the image now has the two things the app needs: a **Java runtime** (from `FROM`) and the **application code** (from `COPY`).

> 💡 The `ENTRYPOINT [ "...", "..." ]` form with a JSON array is called the **exec form**. Docker runs the command directly, without a shell.

### Optional: `LABEL` for metadata

You can add metadata to the image with `LABEL`. It installs nothing and does not change how the app runs:

```dockerfile
LABEL "org.opencontainers.image.authors"="vikas9dev"
```

> ⚠️ Old Dockerfiles often use `MAINTAINER`. It is **deprecated**. Use `LABEL` instead. Our repo Dockerfile does not set a label.

### Choice of base image

| Base image | Contains | When to use |
|---|---|---|
| `eclipse-temurin:25-jre` (our repo) | Only the Java 25 **runtime** (JRE) | ✅ The app is already compiled, so we do not need the compiler inside the image. Smaller and safer. |
| `eclipse-temurin:25-jdk` | Full JDK 25 (compiler + runtime) | Only if something inside the container must compile code. |
| `openjdk:17-jdk-slim` (old) | Full JDK 17 | ❌️ Deprecated image, and Java 17 cannot run a JAR compiled for Java 25. |

> ⚠️ The `openjdk` image on Docker Hub is **deprecated**. Official vendor images such as **Eclipse Temurin** or **Amazon Corretto** are the common replacements. When you pick an image on hub.docker.com, prefer an **official image** with many downloads, and pick an exact **tag** (for example `25-jre`). A tag selects one version of an image.

> 🎯 **Remember:** a Dockerfile does **not** create a container. It holds the instructions Docker uses to build an **image**. We create containers from that image later.

---

## 4. 🏗️ Build the Docker Image

### Step 1: Check that Docker is running

```bash
docker version
```

The output has two sections:

| Section | Meaning |
|---|---|
| **Client** | The Docker CLI that you type commands into. |
| **Server** | The Docker Engine (daemon) the CLI talks to. It manages images and containers. |

If the server section is missing or shows an error, Docker is not running. Commands that need the engine will fail. Start Docker first.

### Step 2: Build the image

Run this from the `accounts` folder, where the `Dockerfile` is:

```bash
docker build -t vikas9dev/accounts:s4 .
```

| Part | Meaning |
|---|---|
| `docker build` | Build an image from the instructions in a Dockerfile. |
| `-t` | Give the image a name and a **tag**. |
| `vikas9dev` | The Docker Hub **username**. Use your own. |
| `accounts` | The image name. |
| `s4` | The tag. Here it means "section 4". A tag does not have to be a software version; it is just a label to tell images apart. |
| `.` | The **build context**: the current folder. `COPY` looks for `target/accounts-0.0.1-SNAPSHOT.jar` inside this folder. |

> ⚠️ Docker builds the image even without your username in the name. But you **cannot easily push** it to Docker Hub later. So always put your Docker Hub username in the image name.

### What Docker does during the build

1. **`FROM`** — checks if the base image is already on your machine. If not, it pulls it from the registry (Docker Hub by default).
2. **`COPY`** — adds the JAR to the image.
3. **`ENTRYPOINT`** — records the start command in the image settings.
4. Docker creates the image `docker.io/vikas9dev/accounts:s4`.

The `docker.io/` prefix appears because we gave no registry. Docker assumes **Docker Hub**. For another registry (GitHub, AWS and others), the full name is:

```text
<registry-url>/<username>/<image-name>:<tag>
```

### Step 3: List the images

```bash
docker images
```

Example output:

```text
REPOSITORY           TAG       IMAGE ID       CREATED         SIZE
vikas9dev/accounts   s4        18cdd03adfc0   7 minutes ago   760MB
```

The size on your machine can be different. It depends on the base image, the app and the CPU architecture.

### Step 4: Inspect the image

```bash
docker image inspect vikas9dev/accounts:s4
```

You can pass the image name or the image ID. A short prefix of the ID is enough (for example `docker image inspect 18cd`). The output is long. The useful parts are:

| Field | What you see |
|---|---|
| `Entrypoint` | `java -jar /accounts-0.0.1-SNAPSHOT.jar` — comes straight from our Dockerfile. |
| `Env` | Variables such as `JAVA_HOME`, **inherited from the base image**. We never installed Java ourselves. |
| `Labels` | Any metadata set with `LABEL`. |
| `Os` / `Architecture` | `linux` — this is a Linux container image. |
| `RootFS.Layers` | The list of image **layers**. |

> 💡 A Linux container uses Linux kernel features — **namespaces** for isolation and **cgroups** for resource limits. On Mac or Windows, Docker Desktop provides the Linux environment for you.

### Images are built from layers

An image is not one big file. It is a stack of **layers**:

- The base image brings its own layers (OS + Java).
- Each Dockerfile instruction, like `COPY`, adds a layer on top.

**Why this helps:** if the loans or cards image uses the **same base image**, Docker does not download it again. It reuses the base layers it already has. This saves disk space and speeds up builds.

You can see the same details in **Docker Desktop → Images**. Click the image to see its layers, environment variables and tag.

> 🎯 **Remember:** an image is a **blueprint** (a template). It does nothing on its own. A container is a running instance of it.

---

## 5. 🚀 Run Accounts as a Container

Think of it like Java: one **class** can create many **objects**. In the same way, one **image** can create many **containers**.

| Term | Meaning |
|---|---|
| Image | A reusable, read-only template. |
| Container | A running instance created from that image. |

### Step 1: Run in the foreground

```bash
docker run -p 8080:8080 vikas9dev/accounts:s4
```

| Part | Meaning |
|---|---|
| `docker run` | Create a **new** container from the image and start it. |
| `-p 8080:8080` | Publish a port: `-p <host-port>:<container-port>`. Explained in [Port Mapping](#6--port-mapping). |
| `vikas9dev/accounts:s4` | The image to use. |

You see the Spring Boot logs in the terminal. Test with Postman: `POST http://localhost:8080/api/create`. A successful response means the app now runs **inside a Docker container**.

We went from **source code → JAR → image → container**.

### Step 2: Run in detached mode

In the foreground, the terminal is busy with the container logs. Press `Ctrl + C` to stop it, then run it in the background with `-d`:

```bash
docker run -d -p 8080:8080 vikas9dev/accounts:s4
```

Docker prints the container ID and gives your terminal back:

```text
60be723defd82f96c95ad58ab743f71a91813acc80f58da2208758856b475e87
```

Detached mode does **not** stop the logs. You are just not attached to them. Read them with `docker logs`:

```bash
docker logs 60be72
docker logs -f 60be72
```

- A few first characters of the container ID are enough.
- `-f` **follows** the logs live. Press `Ctrl + C` to stop following. This does **not** stop the container.

### Step 3: List running and stopped containers

```bash
docker ps
```

```text
CONTAINER ID   IMAGE                   COMMAND                  CREATED          STATUS          PORTS                    NAMES
60be723defd8   vikas9dev/accounts:s4   "java -jar /accounts…"   24 seconds ago   Up 23 seconds   0.0.0.0:8080->8080/tcp   kind_knuth
```

The columns show: container ID, image, start command, creation time, status, **port mapping** and a **random name** that Docker generates.

Now stop the container and list again:

```bash
docker stop 60be72
docker ps
docker ps -a
```

| Command | Shows |
|---|---|
| `docker ps` | Only **running** containers. Empty after the stop. |
| `docker ps -a` | **All** containers, running and stopped. The stopped container is still here — it was not deleted. |

### Step 4: Start the same container again

```bash
docker start 60be72
```

> 🎯 **Interview Tip:** `docker run` always creates a **new** container from an image. `docker start` restarts an **existing**, stopped container.

### Step 5: Run two instances with names

Remove the old container first (stop it, then `docker rm`, or use **Delete** in Docker Desktop). Then start two containers from the same image, each with a clear name:

```bash
docker run -d --name accounts-8080 -p 8080:8080 vikas9dev/accounts:s4
docker run -d --name accounts-8081 -p 8081:8080 vikas9dev/accounts:s4
```

- `--name` gives a meaningful name instead of a random one.
- Only the **host port** changes (`8080` → `8081`). The **container port** stays `8080`, because Spring Boot always starts on 8080.

`docker ps` now shows two containers: `0.0.0.0:8080->8080/tcp` and `0.0.0.0:8081->8080/tcp`. Both `http://localhost:8080/api/create` and `http://localhost:8081/api/create` return a success response. Each request reaches a **separate container** running the same image.

**Why can both containers use port 8080?** Each container has its own **network namespace**. So the container port 8080 can be used by 2 containers, or by 100. What cannot repeat on one host is the **host port**.

This is the basic idea of **horizontal scaling**: run many instances from one image. In production, a **load balancer** or a **container orchestrator** spreads the traffic across them.

**Portability:** the image holds the app and the Java runtime. Another person does not need Maven or Java to run it. They only need a container runtime such as Docker, plus any external services and configuration the app needs. **Build once, run the same image everywhere.**

### Docker Desktop view

The same containers appear in **Docker Desktop → Containers**:

- Click a container to see its **logs**.
- **Inspect** shows the start command (`java -jar …`), status and image.
- **Files** shows the container file system. The accounts JAR is at the root `/`, as `COPY` placed it.

---

## 6. 🔌 Port Mapping

**Port mapping**, **port forwarding** and **port publishing** all mean the same thing. The syntax is always:

```bash
docker run -p <host-port>:<container-port> <image>
```

| Side | Who decides it | Example |
|---|---|---|
| **Container port** (after the colon) | **We** do, as developers. It is the port the app listens on (`server.port: 8080` in `application.yml`). Docker does not choose it. | `8080` |
| **Host port** (before the colon) | You pick any free port on your machine. Traffic that arrives here is forwarded to the container port. | `8081` |

How a request to `localhost:8081` reaches the app:

```mermaid
flowchart LR
    U["Browser / Postman<br/>localhost:8081"] --> H["Host port 8081<br/>(your machine)"]
    H -->|"-p 8081:8080"| C["Container port 8080<br/>(container network)"]
    C --> A["accounts app<br/>server.port 8080"]

    classDef user fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef host fill:#D97706,stroke:#D97706,color:#fff
    classDef cont fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef app fill:#059669,stroke:#059669,color:#fff
    class U user
    class H host
    class C cont
    class A app
```

A container runs in its own isolated network. Without a published host port, traffic from your machine **cannot reach** the container port.

### `-p` examples

| Command | Host port | Container port | Result |
|---|---|---|---|
| `docker run -p 8080:8080 vikas9dev/accounts:s4` | 8080 | 8080 | App at `localhost:8080` |
| `docker run -p 8081:8080 vikas9dev/accounts:s4` | 8081 | 8080 | App at `localhost:8081` |
| `docker run -p 9090:8080 vikas9dev/accounts:s4` | 9090 | 8080 | App at `localhost:9090` |
| Two containers, both `-p 8080:8080` | 8080 | 8080 | ❌️ The second fails: host port 8080 is already in use |
| `docker run -p 8080:9000 vikas9dev/accounts:s4` | 8080 | 9000 | ❌️ No response: the app listens on 8080, not 9000 |
| `docker run vikas9dev/accounts:s4` (no `-p`) | — | 8080 | ❌️ Not reachable from your machine |

---

## 7. 🧰 Container Commands Used in This Flow

These are the commands used above. For the full list (images, cleanup, Compose and more), see [06_Docker_Commands_Cheat_Sheet.md](06_Docker_Commands_Cheat_Sheet.md).

| Command | What it does |
|---|---|
| `docker run -p 8080:8080 vikas9dev/accounts:s4` | Create and start a new container (foreground). |
| `docker run -d -p 8080:8080 vikas9dev/accounts:s4` | Same, in **detached** (background) mode. Prints the container ID. |
| `docker run -d --name accounts-8081 -p 8081:8080 vikas9dev/accounts:s4` | Start a container with a chosen name. |
| `docker ps` | List running containers. |
| `docker ps -a` | List all containers, including stopped ones. |
| `docker stop <container-id>` | Stop a running container. It is not deleted. |
| `docker start <container-id>` | Start an existing, stopped container again. |
| `docker logs <container-id>` | Show the container logs. Add `-f` to follow them live. |
| `docker rm <container-id>` | Delete a **stopped** container. |
| `docker exec -it <container-id> sh` | Open a shell **inside** a running container (for example, run `ls -al` to see the JAR at `/`). Type `exit` to leave. |

> 💡 A short prefix of the container ID works in every command (`docker stop 60be72`). You can also use the container name (`docker stop accounts-8081`).

---

## 8. ⚠️ Challenges with the Dockerfile Approach

The Dockerfile approach works, but it has some problems, mainly for **developers**:

| Challenge | Details |
|---|---|
| **You must learn Docker well** | Our Dockerfile has only 3 instructions. A real, optimized one needs **multi-stage builds**, **image layers**, **caching**, build optimization and **security**. That is a learning curve. Many developers ask: why should an app developer be a Docker expert, when a DevOps or platform team may own this? |
| **You must follow image best practices** | Keep images **small**. Use **layer caching** so the next builds are faster. **Scan images** often for known vulnerabilities. A Dockerfile that "works" is not enough. |
| **It does not scale to many services** | Today we have 3 services. A company may have 50 or 100. Each needs its own Dockerfile, kept **consistent**, **optimized** and **up to date** as Java versions, base images and best practices change. |

**The alternative:** **Buildpacks** and **Google Jib** build container images with much less Docker-specific setup. You do not write low-level Docker instructions. The tools handle most of the image creation. We use Buildpacks for **loans** and Jib for **cards** in [04_Buildpacks_and_Jib.md](04_Buildpacks_and_Jib.md).

---

## 9. 🎯 Key Takeaways

- There are three common ways to build a Spring Boot image: **Dockerfile** (accounts), **Buildpacks** (loans) and **Jib** (cards).
- The flow is **source → JAR (`mvn clean package`) → image (`docker build`) → container (`docker run`)**.
- A Spring Boot executable JAR has the app, its dependencies and embedded Tomcat, but **not the Java runtime**. The base image provides Java.
- Our Dockerfile has three instructions: `FROM` (base image with Java), `COPY` (JAR into the image) and `ENTRYPOINT` (`java -jar` at container start).
- `docker build -t vikas9dev/accounts:s4 .` — the username lets you push to Docker Hub; the `.` is the build context.
- Images are made of **layers**. Images that share a base image reuse its layers.
- `-p <host>:<container>` — the container port is the app's port; the host port must be free on your machine.
- `docker run` creates a **new** container; `docker start` restarts an **existing** one.
- Many containers can use the same container port, because each has its own network namespace. This is how one image scales horizontally.
- Dockerfiles need Docker skills, best practices and upkeep for every service. Buildpacks and Jib remove most of this work.
