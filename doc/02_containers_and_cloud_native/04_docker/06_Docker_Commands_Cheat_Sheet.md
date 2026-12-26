# Docker Commands Cheat Sheet

> 📝 Revision questions for this chapter: [03_Docker_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/03_Docker_QnA.md)

> [!TIP]
> 📋 **REFERENCE** — commands to revise and look up. The hands-on flow is in files 03–05.

## Contents

1. [How to Use This Sheet](#1--how-to-use-this-sheet)
2. [Image Commands](#2--image-commands)
3. [Container Commands](#3--container-commands)
4. [Debugging and Logs](#4--debugging-and-logs)
5. [Run Commands Inside a Container](#5--run-commands-inside-a-container)
6. [Cleanup Commands](#6--cleanup-commands)
7. [Registry Commands](#7--registry-commands)
8. [Docker Compose Commands](#8--docker-compose-commands)
9. [Docker Desktop Logs and Extensions](#9--docker-desktop-logs-and-extensions)
10. [Key Takeaways](#10--key-takeaways)

---

## 1. 📖 How to Use This Sheet

Do not try to learn these commands by heart. Use this page as a **quick reference**. The commands you use often will become natural with practice.

The ones you will use most:

```bash
docker images
docker build -t vikas9dev/accounts:s4 .
docker run -d -p 8080:8080 vikas9dev/accounts:s4
docker ps
docker logs -f <container>
docker compose up -d
docker compose down
```

> 💡 **Short IDs work.** You do not need the full image or container ID. The first few characters are enough if they match only one object, e.g. `docker container stop 3f2a`. A container **name** works too.

> 💡 **Two forms, same command.** Docker has a newer grouped form (`docker container ...`, `docker image ...`) and an older short form. Both work:
>
> | Short form | Grouped form |
> |---|---|
> | `docker ps` | `docker container ls` |
> | `docker rm` | `docker container rm` |
> | `docker logs` | `docker container logs` |
> | `docker images` | `docker image ls` |
> | `docker rmi` | `docker image rm` |
> | `docker push` / `docker pull` | `docker image push` / `docker image pull` |

---

## 2. 🏗️ Image Commands

| Command | What it does |
|---|---|
| `docker images` | Lists the images on your machine |
| `docker image inspect <image-id>` | Shows full details (JSON) of one image: layers, env, entrypoint, ports |
| `docker build -t vikas9dev/accounts:s4 .` | Builds an image from the `Dockerfile` in this folder. `-t` sets the name and tag. `.` is the **build context** (the current folder). |
| `docker image tag accounts:latest vikas9dev/accounts:s4` | Gives an existing image a new name or tag (for example, before a push) |
| `docker history vikas9dev/accounts:s4` | Shows the layers of an image and the size of each one — useful to see what makes it large |
| `docker image rm <image-id>` | Removes an image |
| `docker image rm <id1> <id2>` | Removes several images (IDs or names, separated by spaces) |
| `docker rmi <image-id>` | Short alias of `docker image rm` |

> 💡 Our other build methods do not use `docker build`. **loans** uses Buildpacks (`mvn spring-boot:build-image`). **cards** uses Jib (`mvn compile jib:dockerBuild`).

---

## 3. 📦 Container Commands

| Command | What it does |
|---|---|
| `docker run -p 8080:8080 vikas9dev/accounts:s4` | **Creates and starts** a new container. `-p HOST:CONTAINER` maps a port. |
| `docker run -d -p 8080:8080 --name accounts-ms vikas9dev/accounts:s4` | Same, but in the background (`-d`, detached) with a fixed name |
| `docker ps` | Lists **running** containers |
| `docker ps -a` | Lists **all** containers — running and stopped |
| `docker container start <container-id>` | Starts an **existing** stopped container. It does not create a new one. Accepts several IDs. |
| `docker container stop <container-id>` | Stops a container **gracefully** |
| `docker container kill <container-id>` | Stops the container's main process **at once** |
| `docker container restart <container-id>` | Stops the container, then starts it again |
| `docker container pause <container-id>` | **Freezes** all processes in the container. The container still exists, but it does not handle requests. |
| `docker container unpause <container-id>` | Resumes a paused container |

### stop vs kill vs pause

| Command | What happens | When to use |
|---|---|---|
| `stop` | Docker sends `SIGTERM`. The app gets time to close DB connections, flush files and free resources. After the grace period (10 s by default, change it with `-t`), Docker sends `SIGKILL`. | ✅ Normal shutdown |
| `kill` | Docker sends `SIGKILL` at once. No cleanup. | The container hangs and `stop` does not work |
| `pause` | Processes are frozen in memory. Nothing is shut down. | A short freeze; `unpause` resumes it |

> 🎯 **Interview Tip:** Spring Boot handles `SIGTERM` with a graceful shutdown. So `docker stop` lets in-flight requests finish. `docker kill` cuts them off.

---

## 4. 🔍 Debugging and Logs

| Command | What it does |
|---|---|
| `docker container inspect <container-id>` | Shows full metadata: config, env, network, IP address, mounts |
| `docker container logs <container-id>` | Prints the logs the container has written so far |
| `docker container logs -f <container-id>` | **Follows** the logs live (`-f` = follow). Press `Ctrl+C` to stop watching. |
| `docker container logs --tail 100 <container-id>` | Shows only the last 100 lines |
| `docker container stats` | Shows live CPU, memory, network and disk I/O for every running container |

> 💡 The log commands matter on a **remote Linux server**. There is no Docker Desktop there, only the CLI.

---

## 5. 🖥️ Run Commands Inside a Container

| Command | What it does |
|---|---|
| `docker exec -it <container-id> sh` | Opens a shell inside a **running** container |
| `docker exec <container-id> env` | Runs one command (here: print the env variables) and returns |

| Flag | Meaning |
|---|---|
| `exec` | Run a command in a container that is **already running** |
| `-i` | Keep standard input (stdin) open |
| `-t` | Give the command a terminal (TTY) |

> ⚠️ Not every image has a shell. Very small images (for example, distroless images) have no `sh` or `bash`. Then `docker exec -it ... sh` fails. Run another command that the image has, or use `docker logs` and `docker inspect` instead.

---

## 6. 🗑️ Cleanup Commands

| Command | What it removes |
|---|---|
| `docker rm <container-id>` | One stopped container (accepts several IDs) |
| `docker rm -f <container-id>` | A container, even if it is running (stops it first) |
| `docker container prune` | **All stopped** containers (asks you to confirm) |
| `docker image prune` | **Dangling** images — images with no name or tag |
| `docker image prune -a` | **All** images that no container uses |
| `docker system prune` | Stopped containers, unused networks, dangling images and unused build cache |
| `docker system prune --volumes` | All of the above, **plus** unused volumes |

> ⚠️ The `prune` commands delete many objects at once. Read the confirmation prompt. `docker system prune` does **not** delete volumes unless you add `--volumes`. (Volumes come in a later section.)

---

## 7. 🌍 Registry Commands

| Command | What it does |
|---|---|
| `docker login` | Logs in to Docker Hub. Add a registry host for others, e.g. `docker login ghcr.io`. |
| `docker login -u vikas9dev` | Logs in with this username (asks for the password or access token) |
| `docker logout` | Removes the saved login for the registry |
| `docker image push vikas9dev/accounts:s4` | Uploads a local image to the registry |
| `docker image pull vikas9dev/cards:s4` | Downloads an image from the registry |

> 💡 `docker.io/` is optional in the image name. Without a registry host, Docker uses Docker Hub. With Docker Desktop, the login is saved in the OS **keychain** (the credential store). The CLI uses it, so you rarely type `docker login`.

---

## 8. ⚙️ Docker Compose Commands

Run these in the folder that has `compose.yml` (for us, `accounts/`).

| Command | What it does |
|---|---|
| `docker compose version` | Shows the Compose version (checks that it is installed) |
| `docker compose up` | Creates and starts all services, and prints their logs in the terminal |
| `docker compose up -d` | Same, but in the background (detached) |
| `docker compose ps` | Lists this project's containers |
| `docker compose logs -f` | Follows the logs of all services (add a service name for one) |
| `docker compose stop` | Stops the containers but **keeps** them |
| `docker compose start` | Starts **existing** stopped containers. Fails if they were removed. |
| `docker compose down` | Stops and **removes** the containers and the Compose network |
| `docker compose -f path/to/compose.yml up -d` | Uses a Compose file in another folder or with another name |

> 🎯 **Remember:** `up` creates if needed, then starts. `start` only starts what already exists. `stop` keeps the containers. `down` removes them.

---

## 9. 🧰 Docker Desktop Logs and Extensions

With one or two containers, opening each container's logs is fine. With many containers, switching between them is slow. Docker Desktop has two helpers.

### Built-in Logs page

Open **Logs** in the Docker Desktop menu. It shows the logs of all containers (and builds) in one place.

| Option | What it does |
|---|---|
| Settings → **Show build logs** | Turn off to see only container (application) logs |
| Settings → **Wrap lines** / **Show timestamps** | Changes how log lines look |
| Container filter | Shows only one container, e.g. only `cards`. Each line has the container name as a prefix. |
| Search box | Filters lines by a pattern (regex), e.g. `Hibernate` |

### Extensions and Logs Explorer

**Extensions** add tools to Docker Desktop — for debugging, testing, security, networking and more. Find them in the **Extensions** marketplace.

**Logs Explorer** is an extension **published by Docker**. Steps:

1. Docker Desktop → **Extensions** → search **"Logs Explorer"** → **Install**.
2. Start the services: `docker compose up -d`.
3. Open **Logs Explorer** from the left menu.

| Filter | What it does |
|---|---|
| Container status | Shows logs of **running** or **stopped** containers |
| Container name | Shows only one service, e.g. `loans` |
| Log type | All, **stdout** only, or **stderr** only |
| Search box | Finds a given log message |

> ⚠️ **Do not install extensions blindly.** Extensions can run with high privileges. They can access the Docker engine and files on your machine. Docker reviews marketplace extensions, but that is **not** a full security audit. Check the publisher, and install only from sources you trust.

> 💡 Start with the built-in **Logs** page. Install Logs Explorer only if the built-in page is not enough. The extension has not been updated for a while, because Docker is moving its features into the built-in page.

---

## 10. 🎯 Key Takeaways

- **Learn the CLI, not only Docker Desktop.** Remote Linux servers, cloud VMs and CI/CD runners have no Docker Desktop.
- `run` **creates** a new container. `start` only starts an **existing** one.
- `stop` is graceful (`SIGTERM`, then `SIGKILL` after 10 s). `kill` is immediate. `pause` only freezes.
- `docker logs -f` and `docker exec -it ... sh` are your first debugging tools.
- `prune` commands clean up in bulk. `docker system prune` keeps volumes unless you add `--volumes`.
- The image name format is `[registry/]username/repository:tag`, e.g. `vikas9dev/accounts:s4`.
- Docker fixes the "it works on my machine" problem. The same image runs the same way on your laptop, in QA and in production.
- Many Java containers on a laptop with 8–16 GB RAM fill memory fast. This is why the Compose file limits each service to `700M`.
