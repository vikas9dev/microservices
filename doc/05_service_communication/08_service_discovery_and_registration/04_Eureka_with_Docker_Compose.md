# Eureka with Docker Compose

> [!NOTE]  
> 🛠️ **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [HTTP Service Clients and Self-Preservation](03_HTTP_Service_Clients_and_Self_Preservation.md)  
> ➡️ Next: [API Gateway and Spring Cloud Gateway](../../06_api_gateway_and_routing/09_api_gateway_and_routing/01_API_Gateway_and_Spring_Cloud_Gateway.md)

> 📝 Revision questions for this chapter: [07_Service_Discovery_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/07_Service_Discovery_QnA.md)

## Contents

1. [Goal of This Note](#1--goal-of-this-note)
2. [Build the Five Images with Tag s8](#2--build-the-five-images-with-tag-s8)
3. [The Environment Files](#3--the-environment-files)
4. [Shared Templates in common-config.yml](#4--shared-templates-in-common-configyml)
5. [The eurekaserver Service](#5--the-eurekaserver-service)
6. [accounts, loans and cards Depend on Eureka](#6--accounts-loans-and-cards-depend-on-eureka)
7. [Start the Stack](#7--start-the-stack)
8. [Check the Eureka Dashboard and Call the APIs](#8--check-the-eureka-dashboard-and-call-the-apis)
9. [Exercise: Two loans Instances and Client-Side Load Balancing](#9--exercise-two-loans-instances-and-client-side-load-balancing)
10. [Why Not docker compose up --scale](#10--why-not-docker-compose-up---scale)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 🎯 Goal of This Note

In the earlier notes we tested Eureka, service registration and the HTTP service clients on our own machine. Every service ran from the IDE.

Now we run the **same setup inside Docker Compose**. The steps are:

1. Build a Docker image for all five apps, with the tag `s8`.
2. Add the `eurekaserver` service to the Compose file.
3. Tell accounts, loans and cards where Eureka lives inside the Docker network.
4. Start everything and test it.
5. Optional: start a second loans instance and watch client-side load balancing.

> 💡 **Back to H2, like the course.** Part 04 used MySQL ([MySQL notes](../../04_mysql_database/07_mysql_database/01_MySQL_Containers_and_Code_Changes.md)). From part 05 the repo goes back to H2 in memory, to keep RAM low as more containers are added. So the Compose file has five services and no database containers or volumes. Each service has its **own** H2 database, and the data is lost on every restart.

---

## 2. 🏗️ Build the Five Images with Tag s8

### Step 1 — Check the Jib plugin in every pom.xml

All five apps build with the Jib plugin. The **eurekaserver** is new in this part, so it also needs the plugin. In this repo all five `pom.xml` files already have it:

```xml
<plugin>
    <groupId>com.google.cloud.tools</groupId>
    <artifactId>jib-maven-plugin</artifactId>
    <version>3.5.2</version>
    <configuration>
        <to>
            <image>vikas9dev/${project.artifactId}:s8</image>
        </to>
    </configuration>
</plugin>
```

| Part of `<image>` | Value | Comes from |
|---|---|---|
| Docker Hub user | `vikas9dev` | Written in the pom |
| Image name | `configserver`, `eurekaserver`, `accounts`, `loans`, `cards` | `${project.artifactId}` |
| Tag | `s8` | Written in the pom. The older parts used `s6` and `s7` |

> ⚠️ Change the tag in **all five** poms. If you miss one, that service keeps building an old tag. Compose then starts an old image without the Eureka changes.

### Step 2 — Add eurekaserver to the build script

`build-scripts/build-images.sh` (and `build-images.cmd` for Windows) builds a fixed list of folders. The course adds `eurekaserver` to this list in this part. In this repo the list is already complete:

```bash
DEFAULT_SERVICES=(configserver eurekaserver accounts loans cards)
```

For each folder, the script runs:

```bash
mvn clean compile jib:dockerBuild
```

`jib:dockerBuild` builds the image and loads it straight into your local Docker daemon. It needs no `Dockerfile`.

### Step 3 — Run the script

Docker must be running. Run the script from the repo root:

```bash
./build-scripts/build-images.sh --parallel
```

| Option | Meaning |
|---|---|
| (none) | Build all five, one after another |
| `--parallel` or `-p` | Build all five at the same time. Logs go to `build-scripts/.build-logs/<service>.log` |
| `--push` | After the build, `docker push` each image to Docker Hub. Run `docker login` first |
| `accounts cards` | Build only the services you name |

> ⚠️ If Docker is not running, every build fails. Start Docker Desktop (or the Docker service) and run the script again.

Check the result. You should see five images with the tag `s8`:

```bash
docker images | grep s8
```

### pom tag vs `IMAGE_TAG`

The tag lives in **two** places:

| Place | Used by | Value |
|---|---|---|
| `<image>` in each `pom.xml` | The build (Jib) | `s8` |
| `IMAGE_TAG` in `.env` / `qa.env` / `prod.env` | Compose, in `image: "vikas9dev/accounts:${IMAGE_TAG:-s8}"` | `s8` |

The two values **must match**. The build writes `vikas9dev/accounts:s8`. Compose looks for `vikas9dev/accounts:${IMAGE_TAG}`. If `IMAGE_TAG` is different, Compose does not find your local image. It tries to pull it from Docker Hub, or it starts an old image.

---

## 3. 📄 The Environment Files

The `docker-compose/` folder has one Compose file and three env files:

| File | `COMPOSE_PROJECT_NAME` | `IMAGE_TAG` | `SPRING_PROFILE` |
|---|---|---|---|
| `.env` (loaded by default) | `default` | `s8` | `default` |
| `qa.env` | `qa` | `s8` | `qa` |
| `prod.env` | `prod` | `s8` | `prod` |

For this part, `IMAGE_TAG` changes to `s8`. The `DB_PASSWORD` variable from part 04 is gone, because there is no MySQL any more. RabbitMQ is already gone (it left in part 04), so there are no RabbitMQ variables to remove. The course removes them in this lecture.

> 💡 The values are local, dev-only values. The files hold no secrets.

---

## 4. 🧩 Shared Templates in common-config.yml

`common-config.yml` holds "template" services. A real service reuses one with `extends`. This avoids copying the same lines into every service.

```yaml
services:
  network-deploy-service:
    networks:
      - peoplebank

  microservice-base-config:
    extends:
      service: network-deploy-service
    deploy:
      resources:
        limits:
          memory: 700m

  microservice-configserver-config:
    extends:
      service: microservice-base-config
    environment:
      SPRING_PROFILES_ACTIVE: ${SPRING_PROFILE:-default}
      SPRING_CONFIG_IMPORT: configserver:http://configserver:8071/

  microservice-eureka-config:
    extends:
      service: microservice-configserver-config
    environment:
      EUREKA_CLIENT_SERVICEURL_DEFAULTZONE: http://eurekaserver:8070/eureka/
```

### The chain of templates

| Template | Extends | Adds |
|---|---|---|
| `network-deploy-service` | — | The `peoplebank` network |
| `microservice-base-config` | `network-deploy-service` | A 700 MB memory limit |
| `microservice-configserver-config` | `microservice-base-config` | Profile and config server URL |
| `microservice-eureka-config` | `microservice-configserver-config` | **New:** the Eureka URL |

### Why `microservice-eureka-config` is needed

In `application.yml`, accounts, loans and cards point to Eureka on `localhost`:

```yaml
eureka:
  client:
    serviceUrl:
      defaultZone: http://localhost:8070/eureka/
```

Inside a container, `localhost` means **the container itself**. Eureka is not there. Inside the Compose network, a container reaches another container by its **service name**. So the right URL is `http://eurekaserver:8070/eureka/`.

Spring Boot maps the environment variable `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` to the property `eureka.client.serviceUrl.defaultZone`. The variable wins over the value in `application.yml`.

All three services need this variable. So we put it in one template, and the three services extend it.

> ⚠️ `microservice-eureka-config` extends `microservice-configserver-config`, not `microservice-base-config`. The services still need the config server URL and the profile. If the chain skips that level, they lose those variables.

---

## 5. 🧭 The eurekaserver Service

The course copies the `configserver` block and edits it. The result in this repo's `docker-compose/compose.yml`:

```yaml
    eurekaserver:
        image: "vikas9dev/eurekaserver:${IMAGE_TAG:-s8}"
        container_name: eurekaserver-ms
        ports:
            - "8070:8070"
        healthcheck:
            # The Java 25 base image (eclipse-temurin) has no curl or wget, so bash sends the HTTP request itself.
            test: ["CMD", "bash", "-c", 'exec 3<>/dev/tcp/localhost/8070 && printf "GET /actuator/health/readiness HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && grep -q UP <&3']
            interval: 10s
            timeout: 5s
            retries: 10
            start_period: 10s
        depends_on:
            configserver:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "eurekaserver"
        extends:
            file: common-config.yml
            service: microservice-configserver-config
```

| Line | Why |
|---|---|
| `image` | The image from [section 2](#2--build-the-five-images-with-tag-s8). The tag comes from `IMAGE_TAG` |
| `container_name: eurekaserver-ms` | Same naming style as `configserver-ms` and `accounts-ms` |
| `ports: "8070:8070"` | So you can open the dashboard from your browser |
| `healthcheck` | Reports "healthy" only when `/actuator/health/readiness` returns `UP`. Port **8070**, not 8071 |
| `depends_on: configserver` | Eureka gets its own config (port 8070, standalone settings) from the config server |
| `extends: microservice-configserver-config` | Gives Eureka the config server URL. The base template alone does not have it |

### The healthcheck without curl

The course uses `curl` in the healthcheck. The Java 25 base image has no `curl` and no `wget`. So the repo uses plain bash:

1. `exec 3<>/dev/tcp/localhost/8070` opens a TCP connection on file descriptor 3. This is a bash feature.
2. `printf "GET /actuator/health/readiness ..." >&3` sends a small HTTP request.
3. `grep -q UP <&3` reads the reply. It exits with 0 only if the reply contains `UP`.

The readiness endpoint exists because `eurekaserver/src/main/resources/application.yml` turns on the probes:

```yaml
management:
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

### Why `depends_on` on the config server

The course first forgets `depends_on` here. Then Eureka starts before the config server is ready, and Eureka fails at startup.

The reason: `SPRING_CONFIG_IMPORT` is `configserver:http://configserver:8071/`, with **no** `optional:` prefix. So the config server is required. If it does not answer yet, Spring Boot stops.

> 💡 Eureka extends `microservice-configserver-config`, so it also gets `SPRING_PROFILES_ACTIVE`. Eureka has no profile-specific files, so the extra variable does no harm.

---

## 6. 🔗 accounts, loans and cards Depend on Eureka

Two changes for each of the three services:

1. `extends` now points to `microservice-eureka-config`.
2. `depends_on` adds `eurekaserver` with `condition: service_healthy`.

The `accounts` service in `compose.yml`:

```yaml
    accounts:
        image: "vikas9dev/accounts:${IMAGE_TAG:-s8}"
        container_name: accounts-ms
        ports:
            - "8080:8080"
        depends_on:
            configserver:
                condition: service_healthy
            eurekaserver:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "accounts"
        extends:
            file: common-config.yml
            service: microservice-eureka-config
```

`loans` and `cards` look the same. Only the name and the port (8090 / 9000) change. There is no database setting in Compose: each service uses the H2 settings from its own `application.yml`.

### Start order

`depends_on` with `service_healthy` makes Compose wait. A container starts only after the containers it depends on report "healthy".

```mermaid
flowchart LR
    CS["configserver<br/>8071"]
    ES["eurekaserver<br/>8070"]
    A["accounts<br/>8080"]
    L["loans<br/>8090"]
    C["cards<br/>9000"]
    CS --> ES
    ES --> A
    ES --> L
    ES --> C

    classDef infra fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    class CS,ES infra
    class A,L,C svc
```

An arrow means "must be healthy before". Each service waits for the config server and Eureka. It does not wait for a database, because H2 runs inside the service itself.

> 💡 You can check the merged result of all `extends` and env files without starting anything:
>
> ```bash
> cd docker-compose
> docker compose config
> ```
>
> Look for `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE: http://eurekaserver:8070/eureka/` under accounts, loans and cards.

---

## 7. 🚀 Start the Stack

From the `docker-compose/` folder:

```bash
# default profile, values from .env
docker compose up -d

# prod profile (the course uses this one)
docker compose --env-file prod.env up -d

# qa profile
docker compose --env-file qa.env up -d
```

What you see in `docker ps` or Docker Desktop, in this order:

1. `configserver-ms` starts.
2. When the config server is healthy, `eurekaserver-ms` starts.
3. When Eureka is healthy, `accounts-ms`, `loans-ms` and `cards-ms` start.

The full start can take a few minutes on a laptop.

To stop and remove the containers, use the **same** env file:

```bash
docker compose --env-file prod.env down
```

> ⚠️ Each env file sets its own `COMPOSE_PROJECT_NAME` (`default`, `qa`, `prod`). Compose finds the containers by project name. If you start with `prod.env` and run a plain `docker compose down`, Compose looks in the `default` project and does not stop your containers. Also, the `container_name` values are fixed. So you cannot run two profiles at the same time.

> ⚠️ The services use H2 in memory, with no volumes. So `docker compose down` (or any restart of a service) deletes its data. Create the test data again after each start.

---

## 8. 🔍 Check the Eureka Dashboard and Call the APIs

### Step 1 — The dashboard

Open `http://localhost:8070`. Under "Instances currently registered with Eureka" you see:

| Application | Instances |
|---|---|
| `ACCOUNTS` | 1 |
| `CARDS` | 1 |
| `LOANS` | 1 |

The details look different from the local run. Before, you saw your machine's IP. Now you see Docker details: the container ID (the container's host name), the app name and the port.

### Step 2 — The status links do not open

Each instance on the dashboard has a link to its `/actuator/info` page. That link uses the container's IP address. This IP is valid only **inside** the Docker network. Your browser is outside it, so the link does not open.

Use `localhost` and the **host** port instead, because Compose publishes every service port:

```text
http://localhost:8080/actuator/info
```

### Step 3 — The raw registry

`http://localhost:8070/eureka/apps` shows every registered instance in XML, with its IP, port and status.

### Step 4 — Call the APIs end to end

Use the Postman collection `Microservices.postman_collection.json`. Use the same mobile number for all requests:

| Request | Expected |
|---|---|
| `POST http://localhost:8080/api/create` with a JSON body (`name`, `email`, `mobileNumber`) | `201` |
| `POST http://localhost:9000/api/create?mobileNumber=<number>` | `201` |
| `POST http://localhost:8090/api/create?mobileNumber=<number>` | `201` |
| `GET http://localhost:8080/api/fetchCustomerDetails?mobileNumber=<number>` | `200` with customer, account, loan and card |

> 💡 To look inside one service's database, open its H2 console, for example `http://localhost:8080/h2-console` for accounts. Use the JDBC URL `jdbc:h2:mem:testdb`, user `sa` and an empty password.

The last call is the real test. accounts asks Eureka for the address of `loans` and `cards`. Then its HTTP service clients call them inside the Docker network. Eureka, the load balancer and the clients all work together.

> 💡 The clients are `LoansClient` and `CardsClient` in `accounts/.../service/client/`. Their base URLs `lb://loans` and `lb://cards` are in accounts' `application.yml`. `lb://` makes Spring Cloud LoadBalancer pick an instance from the Eureka registry.

> ⚠️ Right after startup, the call can fail with **No instances available for loans**. accounts refreshes its copy of the Eureka registry every 30 seconds. Wait a little and call again.

---

## 9. 🔁 Exercise: Two loans Instances and Client-Side Load Balancing

> ⚠️ **This exercise is not in the repo.** The course adds a second loans service (`loans1`) for this demo and then removes it again. The repo's `compose.yml` has **one** instance of each service. Add the block below only for the test, and delete it afterwards.

With one instance there is nothing to balance. To **see** client-side load balancing, we need two instances of loans.

### Step 1 — Add a `loans1` service

Copy the `loans` block in `compose.yml` and change three things:

| Field | `loans` | `loans1` | Why |
|---|---|---|---|
| Service name | `loans` | `loans1` | Two services cannot have the same name |
| `container_name` | `loans-ms` | `loans-ms1` | Two containers cannot have the same name |
| Host port | `8090` | `8091` | One host port can belong to one container only |
| Container port | `8090` | `8090` | **No change.** Each container has its own network stack |

```yaml
    # NOT in the repo: add only for the load-balancing exercise, then remove.
    loans1:
        image: "vikas9dev/loans:${IMAGE_TAG:-s8}"
        container_name: loans-ms1
        ports:
            - "8091:8090"
        depends_on:
            configserver:
                condition: service_healthy
            eurekaserver:
                condition: service_healthy
        environment:
            SPRING_APPLICATION_NAME: "loans"
        extends:
            file: common-config.yml
            service: microservice-eureka-config
```

> ⚠️ Keep `SPRING_APPLICATION_NAME: "loans"`. Eureka groups instances by application name. If you change it to `loans1`, Eureka sees a **new** application. The client asks for `loans` (`lb://loans`), so it never calls the second instance.

You do not need any other Eureka setting. Each container has its own host name and IP. So Eureka registers two different instances under `LOANS`.

> ⚠️ Every extra container uses RAM. The repo's stack already has limits of 5 × 700 MB. `loans1` adds 700 MB more. Start time also goes up.

### Step 2 — Start and check Eureka

```bash
docker compose --env-file prod.env up -d
```

In `docker ps` you now see `loans-ms` on host port 8090 and `loans-ms1` on host port 8091.

Refresh `http://localhost:8070`. `LOANS` now shows **2** instances. `ACCOUNTS` and `CARDS` still show 1. `http://localhost:8070/eureka/apps` lists both loans instances.

### Step 3 — See the balancing

```mermaid
flowchart LR
    U["Postman"] --> A["accounts<br/>HTTP client + LoadBalancer"]
    A -.->|"1. ask for loans"| E["eurekaserver<br/>8070"]
    A -->|"call 1, 3, 5 ..."| L0["loans-ms<br/>host 8090"]
    A -->|"call 2, 4, 6 ..."| L1["loans-ms1<br/>host 8091"]
    L0 --> H0[("H2 in loans-ms<br/>has the loan")]
    L1 --> H1[("H2 in loans-ms1<br/>empty")]

    classDef client fill:#DC2626,stroke:#DC2626,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef infra fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef db fill:#059669,stroke:#059669,color:#fff
    class U client
    class A,L0,L1 svc
    class E infra
    class H0,H1 db
```

1. Create the account, the card and the loan, as in [section 8](#8--check-the-eureka-dashboard-and-call-the-apis). Create the loan on port 8090.
2. Call `GET http://localhost:8080/api/fetchCustomerDetails?mobileNumber=<number>` several times.
3. Watch the logs of both loans containers:

    ```bash
    docker logs -f loans-ms
    docker logs -f loans-ms1
    ```

    loans has `show-sql: true`. So each instance prints a `select` line when it serves a request. The lines show up in **both** logs, one call here and the next call there.

The result of the call changes each time:

| Call goes to | Its H2 database | Result of `fetchCustomerDetails` |
|---|---|---|
| `loans-ms` (8090) | Has the loan you created on port 8090 | `200` with customer, account, loan and card |
| `loans-ms1` (8091) | Its **own** empty H2 database | Error: loans answers `404` ("loan not found"). The client throws `HttpClientErrorException.NotFound`, so accounts returns `500` |

Spring Cloud LoadBalancer gets the list of loans instances from Eureka. Its default rule is **round robin**: it takes the instances in turn. This happens **inside accounts**, on the client side. No separate load balancer sits between accounts and loans.

### Why the result changes between calls

Each loans instance has its **own** H2 database in memory. The loan you created on port 8090 exists only in `loans-ms`. `loans-ms1` has never seen it. So the result switches between success and an error, one call after the other. This is how you **see** the load balancing.

This is not the real-world case. In production, all instances of a service share one database (for example MySQL, as in part 04). Then every instance can answer every request, and the call always returns `200`.

### Step 4 — Clean up

```bash
docker compose --env-file prod.env down
```

Then delete the `loans1` block from `compose.yml`.

> 💡 Server-side discovery and load balancing come later, with Kubernetes. There, the platform does the balancing, not the client.

---

## 10. ⚖️ Why Not docker compose up --scale

Compose can start several copies of one service:

```bash
docker compose up -d --scale loans=2
```

With the repo's `compose.yml`, this **does not work** for two reasons:

| Problem | Why |
|---|---|
| `container_name: loans-ms` | A fixed container name can belong to one container only. Compose cannot create a second `loans-ms` |
| `ports: "8090:8090"` | A fixed host port can belong to one container only. The second copy cannot bind 8090 |

To use `--scale`, you would have to remove `container_name` from `loans` and use a host port range such as `"8090-8091:8090"`. Compose then names the containers itself (for example `prod-loans-1`, `prod-loans-2`).

The separate `loans1` service from [section 9](#9--exercise-two-loans-instances-and-client-side-load-balancing) is easier for a demo. It also keeps the repo's naming style.

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Images | All five apps build with Jib as `vikas9dev/<service>:s8`. `./build-scripts/build-images.sh` builds them |
| Two tags | The pom `<image>` tag and `IMAGE_TAG` in the env files must both be `s8` |
| eurekaserver service | Port 8070, bash `/dev/tcp` readiness healthcheck, extends `microservice-configserver-config` |
| Eureka needs config server | `depends_on: configserver: service_healthy`. Without it, Eureka starts too early and fails |
| `microservice-eureka-config` | Adds `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE: http://eurekaserver:8070/eureka/`. `localhost` does not work inside a container |
| Start order | configserver → eurekaserver → accounts, loans, cards (H2 in memory, no DB containers) |
| Profiles | `docker compose --env-file prod.env up -d`. Use the same env file for `down` |
| Dashboard links | They use container IPs. From the browser, use `localhost` + host port |
| Second instance | Same `SPRING_APPLICATION_NAME`, new service name, new `container_name`, new host port. Not kept in the repo |
| Load balancing | Spring Cloud LoadBalancer in accounts, round robin over the instances from Eureka |
| `--scale` | Fails while `container_name` and the host port are fixed |

> 🎯 **Interview Tip:** "In Docker Compose, each client gets the Eureka URL as an environment variable with the service name, not localhost. Compose starts the config server, then Eureka, then the services, using health checks. With two instances of one service, the calling service balances the requests itself, because it reads the instance list from Eureka."
