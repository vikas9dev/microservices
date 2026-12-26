# Docker Hub and Docker Compose

> 📝 Revision questions for this chapter: [03_Docker_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/03_Docker_QnA.md)

> [!NOTE]
> 🛠️ **PROCESS** — step-by-step, hands-on.

## Contents

1. [Why Push Images to a Container Registry](#1--why-push-images-to-a-container-registry)
2. [Push Images to Docker Hub](#2--push-images-to-docker-hub)
3. [Public vs Private Repositories](#3--public-vs-private-repositories)
4. [Pull an Image from Docker Hub](#4--pull-an-image-from-docker-hub)
5. [Why Docker Compose](#5--why-docker-compose)
6. [Write the compose.yml File](#6--write-the-composeyml-file)
7. [Networking in Docker Compose](#7--networking-in-docker-compose)
8. [Run and Stop All Services](#8--run-and-stop-all-services)
9. [Key Takeaways](#9--key-takeaways)

---

## 1. 📦 Why Push Images to a Container Registry

We now have Docker images for **accounts**, **loans** and **cards**. But they exist only on our local machine. That is not useful for long. The images must reach other environments: **dev**, **QA** and **production**.

We push source code to GitHub so other developers and CI/CD systems can use it. In the same way, we push images to a **container registry**. A registry is a central place to **store** and **share** container images.

| Registry | Provider |
|---|---|
| **Docker Hub** | Docker (used in this course — simple and free) |
| **Amazon ECR** (Elastic Container Registry) | AWS |
| **Artifact Registry** | Google Cloud |
| **Azure Container Registry** (ACR) | Microsoft Azure |
| **GitHub Container Registry** (GHCR) | GitHub |
| Private registry | Hosted inside your own organization |

```mermaid
flowchart LR
    DEV["Local machine<br/>docker build"] -->|docker image push| REG["Container registry<br/>Docker Hub"]
    CI["CI/CD pipeline"] -->|push| REG
    REG -->|docker pull| D["Dev"]
    REG -->|docker pull| Q["QA"]
    REG -->|docker pull| P["Production"]

    classDef src fill:#0891B2,stroke:#0891B2,color:#fff
    classDef reg fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef env fill:#059669,stroke:#059669,color:#fff
    class DEV,CI src
    class REG reg
    class D,Q,P env
```

The flow is always the same: **build → push to registry → deploy from registry**. Nobody copies images by hand from one machine to another.

> 🎯 **Remember:** `docker push` moves an image **from** your machine **to** a registry. `docker pull` brings an image **from** a registry **to** your machine.

---

## 2. 📤 Push Images to Docker Hub

### The push command

```bash
docker image push docker.io/vikas9dev/accounts:s4
```

| Part | Meaning |
|---|---|
| `docker image push` | The push command. Write `image` (singular), not `images`. `docker push` is a short form of the same command. |
| `docker.io` | The registry. It is **optional** — when no registry is given, Docker uses Docker Hub. |
| `vikas9dev` | Your Docker Hub **username** (the namespace). |
| `accounts` | The **repository** (image) name. |
| `s4` | The **tag**. A tag marks one version or variant of an image. |

> 💡 We named our images `vikas9dev/<service>:s4` when we built them. So the push command needs no extra step. If your local image has another name, first give it the right name with `docker image tag`:
>
> ```bash
> docker image tag accounts:latest vikas9dev/accounts:s4
> ```

### Log in first

How does Docker know you are allowed to push to this account?

- If you are **signed in to Docker Desktop**, Docker saves your credentials in the configured credential store (the OS keychain). The CLI uses them, so you do not type them on every push.
- If you are **not** signed in, the push fails with an authentication error. Run `docker login` first.

```bash
docker login
```

> ⚠️ Use **your own** username in the image name. You cannot push into someone else's account. For example, if your username is `john123`, the name is `docker.io/john123/accounts:s4`. Use the same name when you build the image.

### Push all three services

```bash
docker image push docker.io/vikas9dev/accounts:s4
docker image push docker.io/vikas9dev/loans:s4
docker image push docker.io/vikas9dev/cards:s4
```

### Check the images on Docker Hub

1. Open **hub.docker.com** and log in with the **same** username you used in the push command.
2. Open **My Hub**. You see every repository under your namespace.
3. Click a repository (for example `accounts`) and open the **Tags** tab. The `s4` tag appears with its push time and size.
4. The page also shows the ready-made `docker pull` and `docker push` commands for this repository.

---

## 3. 🔒 Public vs Private Repositories

| Visibility | Who can pull |
|---|---|
| **Public** (default) | Anyone, with no login |
| **Private** | Only authenticated users that you allow |

To make a repository private:

1. On Docker Hub, open the repository.
2. Open the **Settings** tab.
3. Under **Visibility settings**, click **Make private**.

> ⚠️ On the **free** Docker plan you get only **one** private repository (true when the course was recorded — check Docker's current plans). In this course all repositories stay public.

---

## 4. 📥 Pull an Image from Docker Hub

Another developer, a server or a CI/CD pipeline gets your image with `docker pull`. To test it:

1. Delete the local `cards` image (in Docker Desktop, or with `docker image rm`).

   ```bash
   docker image rm vikas9dev/cards:s4
   ```

2. Pull it back from Docker Hub. `docker.io/` is optional here too.

   ```bash
   docker pull vikas9dev/cards:s4
   ```

3. Check that the image is back.

   ```bash
   docker images
   ```

> 🎯 **Interview Tip:** In a real project, the **CI/CD pipeline** builds the image and pushes it to the registry. Dev, QA and production then pull the **same tagged image**. This is why one image behaves the same in every environment.

---

## 5. 🧩 Why Docker Compose

To run our three services today, we need **three** separate `docker run` commands. That is fine for three services. Now imagine **30 or 100** microservices. Each `docker run` also needs port mappings, memory limits, environment variables, networks and restart policies. Typing all of that by hand does not scale.

**Docker Compose** solves this. It lets us **define and run many containers from one YAML file**.

| Without Compose | With Compose |
|---|---|
| One long `docker run` per service | All services described in one file |
| Settings live in your shell history | Settings live in Git, next to the code |
| Start and stop each container by hand | `docker compose up -d` / `docker compose down` for all of them |
| Think in single containers | Think of the whole application as a set of **services** |

Compose can also show service status, show logs, and rebuild services.

### Check that Compose is installed

**Docker Desktop includes Docker Compose** (with the Docker Engine and Docker CLI). Check the version:

```bash
docker compose version
```

> 💡 This is Compose **v2**, a plugin of the Docker CLI: `docker compose` (with a space). The old stand-alone tool was `docker-compose` (with a hyphen). Use the v2 form.

---

## 6. 📝 Write the compose.yml File

We keep the file inside the **accounts** project, so it lives in GitHub with the rest of the code.

### File name

Compose v2 looks for these four names in the current folder, in this order:

| Order | Name | Notes |
|---|---|---|
| 1 | `compose.yaml` | The name the current Compose specification prefers |
| 2 | `compose.yml` | Same file, other spelling. **Used in this repo** |
| 3 | `docker-compose.yaml` | Older name |
| 4 | `docker-compose.yml` | Older name, used in the course videos |

- **`.yml` and `.yaml` work the same.** They are two spellings of the same file type.
- **Keep only one of these files in a folder.** If there are two, Compose uses the first one in the list and prints a warning.
- **Any other name needs `-f`.** You must pass it on every command, for example `docker compose -f accounts-compose.yml up -d`.

### The real file — `accounts/compose.yml`

```yaml
services:
    accounts:
        image: vikas9dev/accounts:s4
        container_name: accounts-ms
        restart: unless-stopped
        ports:
            - "8080:8080"
        deploy:
            resources:
                limits:
                    memory: 700M
        networks:
            - peoplebank

    loans:
        image: vikas9dev/loans:s4
        container_name: loans-ms
        restart: unless-stopped
        ports:
            - "8090:8090"
        deploy:
            resources:
                limits:
                    memory: 700M
        networks:
            - peoplebank

    cards:
        image: vikas9dev/cards:s4
        container_name: cards-ms
        restart: unless-stopped
        ports:
            - "9000:9000"
        deploy:
            resources:
                limits:
                    memory: 700M
        networks:
            - peoplebank

networks:
    peoplebank:
        driver: bridge
```

### What each key means

| Key | Level | What it does |
|---|---|---|
| `services` | top | The list of services (containers) to run. Each child key is a **service name**. |
| `accounts` / `loans` / `cards` | under `services` | The service name. It is also the **host name** other services use on the network. |
| `image` | service | The image to create the container from, e.g. `vikas9dev/accounts:s4`. |
| `container_name` | service | A fixed, easy name: `accounts-ms`, `loans-ms`, `cards-ms`. Without it, Compose names the container `<project>-<service>-1`, e.g. `accounts-accounts-1`. |
| `restart: unless-stopped` | service | Restarts the container if it stops by itself (for example, after a crash or a Docker restart). It does not restart a container you stopped on purpose. |
| `ports` | service | A list of `"HOST:CONTAINER"` mappings. `"8080:8080"` sends traffic from host port 8080 to container port 8080. |
| `deploy.resources.limits.memory` | service | The most memory the container may use: `700M` = 700 MB. This protects a laptop that runs many Java containers. |
| `networks` (in a service) | service | The networks this container joins. A container can join many networks. |
| `networks` (top level) | top | Defines the networks. Here: one network named `peoplebank`. |
| `driver: bridge` | network | Uses the **bridge** driver — a private virtual network on one Docker host. |

> 💡 **YAML rules:** indentation matters. A wrong space changes the structure. For example, an extra space before `networks` gives the error *"key 'networks' is not expected here"*. A hyphen (`-`) marks one item in a list. To add a second port mapping, add a second `- "x:y"` line.

> ⚠️ A fixed `container_name` stops you from running two copies of a service (for example with `--scale`). Container names must be unique.

### Optional key shown in the course (not in our file)

The course file adds one more key. Our repo does not use it, but you should know it.

| Key | Example | What it does |
|---|---|---|
| `name` (top level) | `name: peoplebank-microservices` | The **project (stack) name** shown in Docker Desktop. Without it, Compose uses the folder name (`accounts`). |

---

## 7. 🌐 Networking in Docker Compose

Even with no `networks` key, Compose creates a **default network** for the project and connects every service to it. So why define `peoplebank` ourselves?

- **Clear:** anyone reading the file sees which services can talk to each other.
- **Control:** you choose who joins. If `cards` did not list `peoplebank`, it could not reach `accounts` or `loans` on that network.

All three services join `peoplebank`, so they can talk to each other. Docker gives each service a **DNS name equal to its service name**. `accounts` can call `http://loans:8090` — no need to find a container IP address.

```mermaid
flowchart TB
    F["compose.yml"] -->|docker compose up -d| N
    subgraph N["peoplebank network (bridge)"]
        A["accounts<br/>vikas9dev/accounts:s4<br/>8080 · 700M"]
        L["loans<br/>vikas9dev/loans:s4<br/>8090 · 700M"]
        C["cards<br/>vikas9dev/cards:s4<br/>9000 · 700M"]
    end
    A <-->|"http://loans:8090"| L
    L <-->|"http://cards:9000"| C

    classDef file fill:#D97706,stroke:#D97706,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class F file
    class A,L,C svc
```

> 💡 Compose puts the project name in front of the network name. With the folder `accounts`, Docker creates the network `accounts_peoplebank`. You can see it with `docker network ls`.

> ⚠️ In this section the services do **not** call each other yet. We show service-to-service calls over this network in a later section.

---

## 8. 🚀 Run and Stop All Services

Open a terminal in the folder that has the Compose file (`accounts/`). From another folder, pass the file with `-f`:

```bash
docker compose -f accounts/compose.yml up -d
```

### Start everything

```bash
docker compose up
```

Without options, Compose **attaches** to the containers and prints their logs in your terminal. This helps when you debug. Press `Ctrl+C` to stop all of them.

In normal use, run in **detached mode** (`-d`). The containers run in the background, and you get your terminal back:

```bash
docker compose up -d
```

Check that the three containers run:

```bash
docker compose ps
docker ps
```

`docker compose ps` lists only this project's containers. `docker ps` lists every running container. Then test the APIs: create an account on port **8080**, a loan on **8090** and a card on **9000**.

### The four lifecycle commands

```bash
docker compose up -d
docker compose stop
docker compose start
docker compose down
```

| Command | Creates containers? | Removes containers? | Use it when |
|---|---|---|---|
| `docker compose up -d` | ✅ Yes, if they do not exist (and recreates them if the config or image changed) | ❌️ No | You want the services **created and running** |
| `docker compose stop` | ❌️ No | ❌️ No — keeps them | You want a short pause |
| `docker compose start` | ❌️ No — only starts **existing** stopped containers | ❌️ No | You stopped them before and want them back |
| `docker compose down` | ❌️ No | ✅ Yes — removes containers **and** the Compose network | You are done and want to free resources |

> 🎯 **Remember:**  
> **up** = "make sure my services are created and running."  
> **start** = "the containers already exist — just start them."  
> **stop** = stop, but keep the containers.  
> **down** = stop and remove everything Compose created.

### What happens in the edge cases

- After `down`, `docker compose start` **fails**. There are no containers left to start. Use `up -d` instead.
- After `down`, `docker compose stop` does nothing. There is nothing running to stop.
- After `down`, `up -d` creates fresh containers again.

> ⚠️ **Change the project name, and `down` misses the old containers.** If you add or change the top-level `name` while containers run, `docker compose down` looks for the **new** project. It does not find the old containers, so they stay. Fix: remove the `name` change, run `down`, then add the change back. (Or run `docker compose -p <old-name> down`.)

### See the logs

```bash
docker compose logs -f
```

This follows the logs of all services together. Add a service name to see only one: `docker compose logs -f loans`.

> 💡 In this course we mostly use `up -d` to start and `down` to finish. `down` leaves no stopped containers behind.

---

## 9. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Registry | A central store for images: Docker Hub, ECR, Artifact Registry, ACR, GHCR |
| Image name | `[registry/]username/repository:tag` — `docker.io/` is optional for Docker Hub |
| Push / pull | `docker image push vikas9dev/accounts:s4` / `docker pull vikas9dev/cards:s4` |
| Auth | Docker Desktop sign-in, or `docker login` |
| Visibility | Public by default; free plan = one private repository |
| Compose | Many containers from one YAML file, one command |
| Network | Services on one network reach each other by **service name** |
| Memory | `deploy.resources.limits.memory: 700M` caps each container |
| Lifecycle | `up -d` create + run · `stop` pause · `start` resume · `down` remove all |

> 🎯 **Interview Tip:** Explain Compose as "infrastructure as code for a local stack". All services, ports, limits and networks are in one versioned file. One command brings the whole application up the same way on every machine.
