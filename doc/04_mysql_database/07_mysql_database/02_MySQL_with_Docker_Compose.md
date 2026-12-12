# MySQL with Docker Compose

> [!NOTE]
> 🛠️ **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [MySQL Containers and Code Changes](01_MySQL_Containers_and_Code_Changes.md)  
> ➡️ Next: [Service Discovery Concepts](../../05_service_communication/08_service_discovery_and_registration/01_Service_Discovery_Concepts.md)

## Contents

1. [Goal: the Whole Stack in One Network](#1--goal-the-whole-stack-in-one-network)
2. [Build the Four Images with Tag s7](#2--build-the-four-images-with-tag-s7)
3. [Remove RabbitMQ from Compose](#3--remove-rabbitmq-from-compose)
4. [A Template for the Database Containers](#4--a-template-for-the-database-containers)
5. [The Three Database Services](#5--the-three-database-services)
6. [Connect Each Service to Its Database](#6--connect-each-service-to-its-database)
7. [Run and Test the Stack](#7--run-and-test-the-stack)
8. [Questions Worth Asking](#8--questions-worth-asking)
9. [Experiment: a Database on the Wrong Network](#9--experiment-a-database-on-the-wrong-network)
10. [What Comes Next: Back to H2](#10--what-comes-next-back-to-h2)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 🎯 Goal: the Whole Stack in One Network

In the [previous note](01_MySQL_Containers_and_Code_Changes.md), the services ran from the IDE and only the databases ran in Docker. Now Docker Compose runs **everything** on one network, `peoplebank`: three databases, the config server and three microservices.

```mermaid
flowchart LR
    subgraph NET["peoplebank network"]
        CS["configserver<br/>8071"]
        A["accounts<br/>8080"] --> ADB[("accountsdb<br/>3306")]
        L["loans<br/>8090"] --> LDB[("loansdb<br/>3306")]
        C["cards<br/>9000"] --> CDB[("cardsdb<br/>3306")]
    end
    H["Your machine<br/>host ports 3306 / 3307 / 3308"] -.->|client only| ADB

    classDef config fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef db fill:#059669,stroke:#059669,color:#fff
    classDef host fill:#D97706,stroke:#D97706,color:#fff
    class CS config
    class A,L,C svc
    class ADB,LDB,CDB db
    class H host
```

Inside the network, every database listens on **3306**. The host ports 3306, 3307 and 3308 are only for a client on your machine. The dotted line shows this for accountsdb. loansdb and cardsdb work the same way on 3307 and 3308.

> ⚠️ Stop the services in your IDE and delete the containers from the previous note (`docker rm -f accountsdb loansdb cardsdb`). They hold the host ports and the container names.

---

## 2. 🔨 Build the Four Images with Tag s7

In each `pom.xml` (configserver, accounts, loans, cards), change the Jib image tag from `s6` to `s7`:

```xml
<to>
    <image>vikas9dev/${project.artifactId}:s7</image>
</to>
```

Then build the images with the build script, from the repo root. It reads the `s7` tag from each `pom.xml`:

```bash
./build-scripts/build-images.sh -p      # all 4 in parallel; drop -p to build one at a time
docker images | grep s7
```

On Windows, use `build-scripts\build-images.cmd -p`. The flags are explained in [04_Config_Server_with_Docker_Compose.md](../../03_configuration/06_configuration_management/04_Config_Server_with_Docker_Compose.md) §3.

Without the script, this loop does the same simple build:

```bash
for svc in configserver accounts loans cards; do
    (cd "$svc" && mvn compile jib:dockerBuild) || echo "FAILED: $svc"
done
```

> 💡 The course video uses the same `s7` tag and builds with the same `build-scripts` (`-p` for a parallel build).

> 💡 The build needs no MySQL. The tests use H2 (see [Tests Still Run Without MySQL](01_MySQL_Containers_and_Code_Changes.md#7--tests-still-run-without-mysql)).

---

## 3. 🧹 Remove RabbitMQ from Compose

The services no longer use Spring Cloud Bus. So in `docker-compose/`:

| File | Change |
|---|---|
| `common-config.yml` | Remove `SPRING_RABBITMQ_HOST`, `SPRING_RABBITMQ_USERNAME` and `SPRING_RABBITMQ_PASSWORD` (and their `environment:` key) from `microservice-base-config` |
| `compose.yml` | Remove the whole `rabbit` service |
| `compose.yml` | Remove `depends_on: rabbit` under `configserver` |
| `.env`, `qa.env`, `prod.env` | Set `IMAGE_TAG=s7`. Remove `RABBITMQ_DEFAULT_USER` and `RABBITMQ_DEFAULT_PASS`. Add `DB_PASSWORD` and `COMPOSE_PROJECT_NAME` (see below) |

The env files now look like this (`qa.env` and `prod.env` use `qa` and `prod`):

```properties
# Loaded automatically by `docker compose` when you run it from this folder (default profile).
# Safe to commit: local/dev-only values, never real secrets.
COMPOSE_PROJECT_NAME=default
IMAGE_TAG=s7
SPRING_PROFILE=default
DB_PASSWORD=root
```

The config server now has no `depends_on`. It is the first service to start, together with the databases.

---

## 4. 🧩 A Template for the Database Containers

The three databases share most settings. We put them once in a new template in `common-config.yml`:

```yaml
  microservice-db-config:
    extends:
      service: network-deploy-service
    image: mysql:8.4
    restart: unless-stopped
    deploy:
      resources:
        limits:
          memory: 350m
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
      interval: 10s
      timeout: 5s
      retries: 10
      start_period: 10s
    environment:
      MYSQL_ROOT_PASSWORD: ${DB_PASSWORD:-root}
```

| Setting | Meaning |
|---|---|
| `extends: network-deploy-service` | Puts the databases on the `peoplebank` network. [Section 9](#9--experiment-a-database-on-the-wrong-network) shows what happens without it |
| `image: mysql:8.4` | Same image as the `docker run` commands |
| `restart: unless-stopped` | Docker restarts the container if it stops, unless you stopped it yourself |
| `memory: 350m` | Upper memory limit for each database container |
| `mysqladmin ping -h localhost` | The health check. It runs inside the container, so `localhost` is MySQL itself. It passes when the server answers |
| `MYSQL_ROOT_PASSWORD: ${DB_PASSWORD:-root}` | Read the `DB_PASSWORD` environment variable. If it is not set, use `root` |

> 💡 The MySQL image has `mysqladmin` built in. So this health check needs no bash trick, unlike the config server's check in [Config Server with Docker Compose](../../03_configuration/06_configuration_management/04_Config_Server_with_Docker_Compose.md#6--health-checks-in-compose).

### Where `DB_PASSWORD` comes from

Each env file sets `DB_PASSWORD=root`. If a file does not set it, `${DB_PASSWORD:-root}` still gives `root`. To try another password without changing a file, set it in the shell. A shell variable wins over the env file:

```bash
DB_PASSWORD=MyS3cret docker compose up -d
```

> ⚠️ MySQL reads `MYSQL_ROOT_PASSWORD` only on the **first** start, when the volume is empty. If you change `DB_PASSWORD` later, the old password stays in the volume. Then the services cannot log in. Remove the volume (`docker compose down -v`) to start fresh.

---

## 5. 🗄️ The Three Database Services

In `compose.yml`, add one service per database, above `configserver`:

```yaml
    accountsdb:
        container_name: accountsdb
        ports:
            - "3306:3306"
        environment:
            MYSQL_DATABASE: accountsdb
        volumes:
            - accountsdb-data:/var/lib/mysql
        extends:
            file: common-config.yml
            service: microservice-db-config

    loansdb:
        container_name: loansdb
        ports:
            - "3307:3306"
        environment:
            MYSQL_DATABASE: loansdb
        volumes:
            - loansdb-data:/var/lib/mysql
        extends:
            file: common-config.yml
            service: microservice-db-config

    cardsdb:
        container_name: cardsdb
        ports:
            - "3308:3306"
        environment:
            MYSQL_DATABASE: cardsdb
        volumes:
            - cardsdb-data:/var/lib/mysql
        extends:
            file: common-config.yml
            service: microservice-db-config
```

A named volume must also be declared at the end of `compose.yml`:

```yaml
volumes:
    accountsdb-data:
    loansdb-data:
    cardsdb-data:
```

Each service gives only what is different: container name, host port, schema name and volume. Compose merges the `environment` maps. So each database container gets both `MYSQL_ROOT_PASSWORD` (from the template) and `MYSQL_DATABASE` (its own).

> 💡 The course video uses bind mounts here, for example a `Desktop/accounts-data` folder, the same folders as its `docker run` commands. We use **named volumes**. Docker manages them, and the path does not depend on your OS.

> 💡 Compose adds the **project name** to the volume name. By default, the project name is the folder name, `docker-compose`. Then all three environments would share the same volumes, and QA data would mix with prod data. So each env file sets `COMPOSE_PROJECT_NAME` (`default`, `qa`, `prod`). Now `.env` creates `default_accountsdb-data`, and `qa.env` creates `qa_accountsdb-data`. Each environment has its own data. These are also not the `accountsdb-data` volumes from the `docker run` demo, so data you created there does not appear here. Check with `docker volume ls`.

---

## 6. 🔗 Connect Each Service to Its Database

### Step 1 — Wait for the database

Each microservice now waits for **two** services: its database and the config server.

```yaml
    accounts:
        image: "vikas9dev/accounts:${IMAGE_TAG:-s7}"
        container_name: accounts-ms
        ports:
            - "8080:8080"
        depends_on:
            accountsdb:
                condition: service_healthy
            configserver:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "accounts"
            # Inside the network: the service name and the container port 3306, not the host port.
            SPRING_DATASOURCE_URL: "jdbc:mysql://accountsdb:3306/accountsdb"
        extends:
            file: common-config.yml
            service: microservice-configserver-config
```

`condition: service_healthy` means: do not start `accounts` until `accountsdb` passes its `mysqladmin ping` check. Without it, `accounts` could start first and fail to connect.

### Step 2 — Override the datasource URL

`application.yml` says `jdbc:mysql://localhost:3306/accountsdb`. Inside the `accounts-ms` container, `localhost` is the container itself, and no MySQL runs there. So we override the URL with an environment variable. On a Compose network, the **service name** is the host name.

| Service | `SPRING_DATASOURCE_URL` |
|---|---|
| accounts | `jdbc:mysql://accountsdb:3306/accountsdb` |
| loans | `jdbc:mysql://loansdb:3306/loansdb` |
| cards | `jdbc:mysql://cardsdb:3306/cardsdb` |

Each service also gets its own `depends_on` entry: `loansdb` for loans, `cardsdb` for cards.

### Why 3306 for loans, not 3307?

This is a tricky question. `loansdb` maps `3307:3306`. So which port goes in the URL?

| Port | Who uses it |
|---|---|
| **3307** (host port) | Anyone **outside** Docker: your client, a service started from the IDE |
| **3306** (container port) | Anyone **on the same Docker network**: the `loans` container |

The `loans` container talks to `loansdb` directly over the `peoplebank` network. It does not go through your machine, so the host port mapping does not apply. MySQL listens on 3306 inside its container. A URL with 3307 fails to connect.

> 🎯 **Interview Tip:** "Container to container on one network: use the service name and the **container** port. From the host: use `localhost` and the **host** port."

### Step 3 — User name and password

The user and password are the same for all three databases. So they go once into the `microservice-configserver-config` template in `common-config.yml`:

```yaml
  microservice-configserver-config:
    extends:
      service: microservice-base-config
    environment:
      SPRING_PROFILES_ACTIVE: ${SPRING_PROFILE:-default}
      SPRING_CONFIG_IMPORT: configserver:http://configserver:8071/
      SPRING_DATASOURCE_USERNAME: root
      SPRING_DATASOURCE_PASSWORD: ${DB_PASSWORD:-root}
```

The `${DB_PASSWORD:-root}` here and in the database template read the **same** variable. So the services and the databases always agree on the password.

> 💡 While the password is `root`, these two variables are optional. `application.yml` already has `root` / `root`. We set them anyway, so a different `DB_PASSWORD` works with no code change.

---

## 7. 🚀 Run and Test the Stack

### Step 1 — Start

```bash
cd docker-compose
docker compose up -d
docker compose ps
```

The start order:

1. `accountsdb`, `loansdb`, `cardsdb` and `configserver` start together.
2. Each becomes healthy.
3. `accounts`, `loans` and `cards` start, each after its database and the config server are healthy.

For QA or prod, add the env file to every command: `docker compose --env-file qa.env up -d`, `docker compose --env-file qa.env down`. Run one environment at a time. They use the same host ports and container names.

### Step 2 — Create and check data

| Request | Expected |
|---|---|
| `POST http://localhost:8080/api/create` with a JSON body (`name`, `email`, `mobileNumber`) | `201` |
| `POST http://localhost:8090/api/create?mobileNumber=<number>` | `201` |
| `POST http://localhost:9000/api/create?mobileNumber=<number>` | `201` |

Check the rows in MySQL:

```bash
docker exec accountsdb mysql -uroot -proot accountsdb -e "select * from customer"
docker exec loansdb mysql -uroot -proot loansdb -e "select * from loans"
docker exec cardsdb mysql -uroot -proot cardsdb -e "select * from cards"
```

### Step 3 — `down` keeps the data, `down -v` deletes it

```bash
docker compose down
docker compose up -d
```

Now call `GET /api/fetch?mobileNumber=<number>` on 8080, 8090 and 9000. The data is still there. `down` removes the containers and the network, but **not** named volumes.

| Command | Containers | Network | Named volumes (data) |
|---|---|---|---|
| `docker compose down` | Removed | Removed | **Kept** |
| `docker compose down -v` | Removed | Removed | **Deleted** |

> ⚠️ Use `down -v` only when you want empty databases.

---

## 8. ❓ Questions Worth Asking

### Do the database services need `ports`?

No. The microservices use the container port on the Docker network. The host ports are only for a client on your machine, such as SQLectron or `mysql` from the host. Without `ports`, everything still works, but you cannot connect a client from outside. (`docker exec ... mysql` still works, because it runs inside the container.)

### I use a real database (on a server or in the cloud). What changes?

Very little:

1. Delete the three database services, the `microservice-db-config` template, the `volumes:` block and the `depends_on` entries for the databases.
2. Set `SPRING_DATASOURCE_URL` to the real host, port and schema.
3. Set `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` to the real values.

The code does not change. Only the URL and the credentials do.

---

## 9. 🧪 Experiment: a Database on the Wrong Network

This experiment shows Docker network isolation. Try it, then undo it. **Do not commit it.**

### Step 1 — Take the databases off the network

In `common-config.yml`, remove the `extends` from the database template:

```yaml
  microservice-db-config:
    # extends:
    #   service: network-deploy-service
    image: mysql:8.4
```

### Step 2 — Restart the stack

```bash
docker compose down
docker compose up -d
```

The databases and the config server start and become healthy. The microservices start too, because their dependencies are healthy. But they cannot reach their database, so they stop again after a few seconds.

### Step 3 — See the failure

```bash
docker compose ps -a
docker compose logs accounts
```

`ps -a` shows `accounts-ms`, `loans-ms` and `cards-ms` as `Exited`. The log shows `Failed to obtain JDBC Connection` and `Communications link failure`. A call like `GET http://localhost:8090/api/fetch?mobileNumber=<number>` gets no answer.

> 💡 In the course video the microservice containers keep running and only the API calls fail. In our setup, Spring Boot cannot create the datasource, so the app stops at startup. We checked this with Compose v5 and `mysql:8.4`.

### Step 4 — Find the reason

```bash
docker network ls
docker inspect accountsdb --format '{{.HostConfig.NetworkMode}}'
```

| Network | Who is on it |
|---|---|
| `default_peoplebank` | configserver, accounts, loans, cards |
| `default_default` | accountsdb, loansdb, cardsdb |

A service with no `networks` setting joins the project's **default** network. Compose names it `<project>_default`. The microservices are on `default_peoplebank`. Two containers on different networks cannot reach each other. So `accountsdb` is not even a known host name for `accounts`.

> 💡 This is Docker isolation by default. Containers talk to each other only when you put them on the same network.

### Step 5 — Undo it

```bash
docker compose down
```

Put the `extends` back in `common-config.yml`. Run `docker compose up -d` again, and the fetch calls return `200`.

> 💡 Our network is named `peoplebank`. Our file is `compose.yml`, one of the default names Docker Compose looks for. The older name `docker-compose.yml` also works.

---

## 10. 🔙 What Comes Next: Back to H2

With MySQL, the stack has **seven** containers: three databases, the config server and three services. The coming parts add more: Eureka, a gateway, Grafana and others. On an 8 GB or 16 GB laptop, 10 to 12 containers make the system slow and hard to debug.

So the course goes **back to H2** from section 08, to save RAM. This repo does the same from [part 05](../../05_service_communication/08_service_discovery_and_registration/01_Service_Discovery_Concepts.md). If your machine has enough RAM, you can keep MySQL. The changes in these two notes show how.

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Images | Jib tag `s7` for all four services. The build needs no MySQL |
| RabbitMQ | Removed from `common-config.yml` and `compose.yml`. The config server has no `depends_on` now |
| DB template | `microservice-db-config`: `mysql:8.4`, `restart: unless-stopped`, 350m, `mysqladmin ping`, `MYSQL_ROOT_PASSWORD: ${DB_PASSWORD:-root}` |
| DB services | `accountsdb` / `loansdb` / `cardsdb`: host ports 3306 / 3307 / 3308 → 3306, `MYSQL_DATABASE`, named volume |
| Start order | Each microservice: `depends_on` its database + configserver, both `service_healthy` |
| URL in Compose | `jdbc:mysql://<service name>:3306/<schema>`. Container port, never the host port |
| Credentials | `SPRING_DATASOURCE_USERNAME` / `PASSWORD` in the template. Same `DB_PASSWORD` as the databases |
| `ports` on DBs | Optional. Only a client on your machine needs them |
| Real database | Remove the DB services, set the URL and credentials |
| Networks | A service without `networks` lands on `<project>_default` and cannot reach `peoplebank` |
| `down` vs `down -v` | `down` keeps named volumes. `down -v` deletes the data |
| Next | The course and this repo return to H2 from section 08 (part 05) to save RAM |

> 🎯 **Interview Tip:** "In Compose, services find each other by service name on a shared network, and they use the container port. Host port mappings are only for traffic from outside Docker. A named volume keeps the database data across `docker compose down`."
