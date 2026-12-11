# MySQL Containers and Code Changes

> [!NOTE]
> 🛠️ **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Config Server with Docker Compose](../../03_configuration/06_configuration_management/04_Config_Server_with_Docker_Compose.md)  
> ➡️ Next: [MySQL with Docker Compose](02_MySQL_with_Docker_Compose.md)

## Contents

1. [Why Leave H2](#1--why-leave-h2)
2. [Remove Spring Cloud Bus, Config Monitor and RabbitMQ](#2--remove-spring-cloud-bus-config-monitor-and-rabbitmq)
3. [One Database per Service](#3--one-database-per-service)
4. [Run Three MySQL Containers](#4--run-three-mysql-containers)
5. [Connect with a Database Client](#5--connect-with-a-database-client)
6. [Code Changes: H2 to MySQL](#6--code-changes-h2-to-mysql)
7. [Tests Still Run Without MySQL](#7--tests-still-run-without-mysql)
8. [Run and Test](#8--run-and-test)
9. [Volumes: the Data Survives the Container](#9--volumes-the-data-survives-the-container)
10. [Key Takeaways](#10--key-takeaways)

---

## 1. 🗄️ Why Leave H2

Until now, accounts, loans and cards used **H2**. H2 is an in-memory database that runs **inside** the application.

| | H2 (in memory) | MySQL |
|---|---|---|
| Where it runs | Inside the JVM of the service | A separate server (here, a container) |
| Data after a restart | **Lost** | **Kept** |
| Good for | Learning, quick demos, tests | Real projects and production |

This part adds no new microservice pattern. It only moves the three services from H2 to MySQL. It is a short break before the next big topic.

---

## 2. 🧹 Remove Spring Cloud Bus, Config Monitor and RabbitMQ

Before the MySQL work, we remove the automatic config refresh from [Refreshing Configuration at Runtime](../../03_configuration/06_configuration_management/03_Refreshing_Configuration_at_Runtime.md).

**Why:** RabbitMQ was only there for Spring Cloud Bus. Every container uses RAM. In the coming parts we run more and more containers, and an 8 GB laptop gets slow. We already know how the bus works, so we do not need to carry RabbitMQ into every part.

### Step 1 — Config server

In `configserver/pom.xml`, delete these two dependencies:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-bus-amqp</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-config-monitor</artifactId>
</dependency>
```

In `configserver/src/main/resources/application.yml`, delete the `spring.rabbitmq` block:

```yaml
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
```

**Keep** the `management` block. It exposes the actuator endpoints and turns on the liveness and readiness probes. The Compose health check still needs the readiness probe.

### Step 2 — accounts, loans and cards

In each `pom.xml`, delete `spring-cloud-starter-bus-amqp`. In each `application.yml`, delete the same `spring.rabbitmq` block.

**Keep** `management.endpoints.web.exposure.include: "*"`. The **manual** refresh still works: call `POST /actuator/refresh` on each instance.

| Refresh way | After this change |
|---|---|
| `POST /actuator/refresh` (manual, per instance) | ✅ Works |
| `POST /actuator/busrefresh` (Spring Cloud Bus) | ❌️ Gone |
| `POST /monitor` + GitHub webhook (Config Monitor) | ❌️ Gone |

> 💡 Build all four services once after this step (`mvn clean package`). It catches a missed dependency or a broken YAML file early.

---

## 3. 🧩 One Database per Service

Each microservice gets **its own** database. No service reads another service's tables. If a service needs another service's data, it calls that service's REST API.

```mermaid
flowchart LR
    A["accounts<br/>8080"] --> ADB[("accountsdb<br/>host port 3306")]
    L["loans<br/>8090"] --> LDB[("loansdb<br/>host port 3307")]
    C["cards<br/>9000"] --> CDB[("cardsdb<br/>host port 3308")]

    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef db fill:#059669,stroke:#059669,color:#fff
    class A,L,C svc
    class ADB,LDB,CDB db
```

In this note the services run on your machine (from the IDE or `mvn spring-boot:run`). The databases run in Docker. So each service reaches its database on `localhost` and the **host port**.

> 💡 In a monolith project you would install MySQL on your machine, create the database and start the server. With Docker you install nothing. You start a container in a few seconds, and delete it when you are done. In real projects, the infra team usually gives you MySQL on a dev or QA server.

---

## 4. 🐳 Run Three MySQL Containers

> ⚠️ Docker must be running before you run these commands.

### Step 1 — accountsdb

```bash
docker run -d -p 3306:3306 --name accountsdb \
    -e MYSQL_ROOT_PASSWORD=root \
    -e MYSQL_DATABASE=accountsdb \
    -v accountsdb-data:/var/lib/mysql \
    mysql:8.4
```

| Part | Meaning |
|---|---|
| `-d` | Detached mode. The container runs in the background |
| `-p 3306:3306` | `host port:container port`. MySQL listens on 3306 inside the container. We open it on port 3306 of our machine |
| `--name accountsdb` | Container name. It tells us which service the database belongs to |
| `-e MYSQL_ROOT_PASSWORD=root` | Password of the `root` user. The user name stays `root` |
| `-e MYSQL_DATABASE=accountsdb` | A new MySQL server has no schema. This variable creates the `accountsdb` schema when the container starts for the first time |
| `-v accountsdb-data:/var/lib/mysql` | A **volume**. `/var/lib/mysql` is where MySQL stores its data inside the container. The data goes to the volume, so it survives when the container is deleted. See [section 9](#9--volumes-the-data-survives-the-container) |
| `mysql:8.4` | The image. 8.4 is the MySQL LTS (long-term support) line |

> 💡 The course video uses the image `mysql` (no tag, so `latest`). We pin `mysql:8.4`, so the version does not change under us.

### Step 2 — loansdb and cardsdb

The same command, with four values changed: host port, container name, database name and volume.

```bash
docker run -d -p 3307:3306 --name loansdb \
    -e MYSQL_ROOT_PASSWORD=root \
    -e MYSQL_DATABASE=loansdb \
    -v loansdb-data:/var/lib/mysql \
    mysql:8.4

docker run -d -p 3308:3306 --name cardsdb \
    -e MYSQL_ROOT_PASSWORD=root \
    -e MYSQL_DATABASE=cardsdb \
    -v cardsdb-data:/var/lib/mysql \
    mysql:8.4
```

> ⚠️ Change the `--name` too. Two containers cannot have the same name. If you copy the accounts command and forget it, Docker stops with a "name is already in use" error.

### Host port vs container port

| Container | Host port (your machine) | Container port (inside) |
|---|---|---|
| accountsdb | 3306 | 3306 |
| loansdb | **3307** | 3306 |
| cardsdb | **3308** | 3306 |

All three MySQL servers listen on **3306 inside** their container. Docker does not complain, because each container has its own network stack. The clash happens only **on your machine**: one host port can belong to one container only. So only the **first** number changes. Any free host port works. We use 3306, 3307 and 3308.

> ⚠️ If MySQL is already installed on your machine, it holds port 3306. Stop it, or use other host ports and change the URLs in [section 6](#6--code-changes-h2-to-mysql) to match.

Check that all three run:

```bash
docker ps
```

---

## 5. 🔌 Connect with a Database Client

A client lets you see the schemas, tables and rows. The course uses **SQLectron**, a small free client. Any MySQL client works (DBeaver, MySQL Workbench, the database tool in your IDE).

| Field | accountsdb | loansdb | cardsdb |
|---|---|---|---|
| Type | MySQL | MySQL | MySQL |
| Host | `localhost` | `localhost` | `localhost` |
| Port | `3306` | `3307` | `3308` |
| User / password | `root` / `root` | `root` / `root` | `root` / `root` |
| Database | `accountsdb` | `loansdb` | `cardsdb` |

The client runs on your machine, so it uses the **host** port.

You can also skip the client. The `mysql` command-line tool is inside the container:

```bash
docker exec accountsdb mysql -uroot -proot accountsdb -e "show tables"
```

Right now each schema is empty. The services create the tables at startup.

---

## 6. ✏️ Code Changes: H2 to MySQL

Do the same steps in **accounts**, **loans** and **cards**. The config server has no database, so it does not change.

### Step 1 — pom.xml

Add the MySQL JDBC driver. Move H2 to `test` scope:

```xml
<dependency>
    <groupId>com.mysql</groupId>
    <artifactId>mysql-connector-j</artifactId>
    <scope>runtime</scope>
</dependency>
<!-- H2 only for the tests, so `mvn package` works without a running MySQL -->
<dependency>
    <groupId>com.h2database</groupId>
    <artifactId>h2</artifactId>
    <scope>test</scope>
</dependency>
```

> 💡 The course video **deletes** H2 (and an H2 console dependency, which our poms never had). We keep H2 for the tests. [Section 7](#7--tests-still-run-without-mysql) explains why.

### Step 2 — application.yml

Before (H2):

```yaml
  datasource:
    driver-class-name: org.h2.Driver
    url: jdbc:h2:mem:testdb
    username: sa
    password: ''
  h2:
    console:
      enabled: true
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: true
```

After (MySQL), in `accounts/src/main/resources/application.yml`:

```yaml
  datasource:
    # Local MySQL container on host port 3306. Compose overrides this with SPRING_DATASOURCE_URL.
    url: jdbc:mysql://localhost:3306/accountsdb
    username: root
    password: root
  sql:
    init:
      # Run schema.sql on every start, also for a non-embedded database like MySQL.
      mode: always
  jpa:
    show-sql: true
```

What changed:

| Change | Why |
|---|---|
| `url` → `jdbc:mysql://localhost:3306/accountsdb` | `localhost` + host port 3306 reaches the container. `accountsdb` is the schema from `MYSQL_DATABASE` |
| `driver-class-name` removed | Spring Boot finds the driver from the `jdbc:mysql:` URL |
| `username` / `password` → `root` / `root` | The values from `docker run` |
| `h2.console` removed | No H2 at runtime any more |
| `jpa.hibernate.ddl-auto` removed | `schema.sql` creates the tables, not Hibernate |
| `show-sql: true` kept | We still want to see the SQL in the console |
| `sql.init.mode: always` added | See Step 3 |

The URL for each service:

| Service | `spring.datasource.url` |
|---|---|
| accounts | `jdbc:mysql://localhost:3306/accountsdb` |
| loans | `jdbc:mysql://localhost:3307/loansdb` |
| cards | `jdbc:mysql://localhost:3308/cardsdb` |

> ⚠️ Check the port and the schema name in each service. A wrong value means the service cannot connect and does not start.

> 💡 A real project does not keep the database user and password in `application.yml`. It injects them from the config server or from environment variables. For local learning, plain values are fine. The [next note](02_MySQL_with_Docker_Compose.md) moves them into environment variables.

### Step 3 — `spring.sql.init.mode`

The table definitions live in `src/main/resources/schema.sql`. Spring Boot can run this script at startup. The property `spring.sql.init.mode` decides when:

| Value | Runs `schema.sql`? | Fits |
|---|---|---|
| `embedded` (default) | Only for an embedded database (H2, HSQLDB, Derby) | Why it "just worked" with H2 |
| `always` | Always, for any database | **Our choice.** A new MySQL container gets its tables by itself |
| `never` | Never | The database is set up before the app starts (a DBA, Flyway, Liquibase) |

With the default `embedded`, Spring Boot does **not** run the script against MySQL. Then the tables do not exist, and the first insert fails.

### Why `IF NOT EXISTS` matters

With `always`, the script runs on **every** start. The first start creates the tables. On the next start, the tables are already there. Our scripts use `IF NOT EXISTS`, so MySQL skips them:

```sql
CREATE TABLE IF NOT EXISTS customer (
  customer_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  email VARCHAR(100) NOT NULL UNIQUE,
  mobile_number VARCHAR(20) NOT NULL UNIQUE,
  created_at TIMESTAMP NOT NULL,
  created_by VARCHAR(50) NOT NULL,
  updated_at TIMESTAMP DEFAULT NULL,
  updated_by VARCHAR(50) DEFAULT NULL
);
```

> ⚠️ Without `IF NOT EXISTS`, the second start fails with a "table already exists" error. Put it on **every** `CREATE TABLE` in every `schema.sql`.

---

## 7. 🧪 Tests Still Run Without MySQL

Each service has one context-load test (`AccountsApplicationTests`, `LoansApplicationTests`, `CardsApplicationTests`). It starts the whole Spring context. With the new `application.yml`, the context would try to connect to MySQL. Then `mvn package` fails when no MySQL container runs. This also breaks the Jib image build on a machine without the databases.

**This repo differs from the course here.** We keep H2 at `test` scope and add one annotation:

```java
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

// Replace the MySQL datasource with an in-memory H2 database, so the test needs no running MySQL.
@AutoConfigureTestDatabase
@SpringBootTest
class AccountsApplicationTests {
```

`@AutoConfigureTestDatabase` replaces the configured `DataSource` with an embedded one. H2 is the only embedded database on the test classpath, so the test uses H2. The app itself still uses MySQL, because H2 is not in the runtime classpath.

> 💡 Spring Boot 4 moved this annotation. The old import `org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase` (Spring Boot 3) no longer compiles. The new one is `org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase`, from the `spring-boot-jdbc-test` module. `spring-boot-starter-data-jpa-test` already brings it in.

| Command | Needs MySQL? |
|---|---|
| `mvn test`, `mvn clean package` | No |
| `mvn spring-boot:run`, run from the IDE | **Yes**, start the container first |

All four services build and pass their tests on JDK 25 with this setup.

---

## 8. 🚀 Run and Test

### Step 1 — Start in this order

1. The three MySQL containers (from [section 4](#4--run-three-mysql-containers)).
2. The **config server**. The services import their config from it.
3. accounts, loans and cards, in any order.

### Step 2 — Check the tables

The services ran `schema.sql` at startup. Check it:

```bash
docker exec accountsdb mysql -uroot -proot accountsdb -e "show tables"
docker exec loansdb mysql -uroot -proot loansdb -e "show tables"
docker exec cardsdb mysql -uroot -proot cardsdb -e "show tables"
```

| Database | Tables |
|---|---|
| accountsdb | `accounts`, `customer` |
| loansdb | `loans` |
| cardsdb | `cards` |

### Step 3 — Create data

Use the same mobile number for all three (Postman collection: `Microservices.postman_collection.json`):

| Request | Expected |
|---|---|
| `POST http://localhost:8080/api/create` with a JSON body (`name`, `email`, `mobileNumber`) | `201` |
| `POST http://localhost:8090/api/create?mobileNumber=<number>` | `201` |
| `POST http://localhost:9000/api/create?mobileNumber=<number>` | `201` |

### Step 4 — See the rows in MySQL

```bash
docker exec accountsdb mysql -uroot -proot accountsdb -e "select * from customer; select * from accounts"
docker exec loansdb mysql -uroot -proot loansdb -e "select * from loans"
docker exec cardsdb mysql -uroot -proot cardsdb -e "select * from cards"
```

Each table now has your row. The services write to MySQL.

---

## 9. 💾 Volumes: the Data Survives the Container

A container keeps its files in its own writable layer. When you delete the container, that layer is deleted too. Without a volume, **all MySQL data is lost**.

A **volume** keeps the data outside the container. MySQL writes to `/var/lib/mysql`. With `-v`, those files go to the volume. A new container that mounts the same volume sees the old data.

### Two kinds of volume

| | Named volume (this note) | Bind mount (course video) |
|---|---|---|
| Flag | `-v accountsdb-data:/var/lib/mysql` | `-v <folder on your machine>/accounts-data:/var/lib/mysql` |
| Where the data lives | A place Docker manages | A folder you choose, for example on your Desktop |
| You can open the files | Not easily | Yes, in your file manager |
| List / delete | `docker volume ls` / `docker volume rm` | Delete the folder |
| Works the same on every OS | Yes | Path format differs on Windows, macOS and Linux |

Both keep the data. We use named volumes. They need no folder path, and the Compose files in the next note use them too.

### Demo — delete the containers, keep the data

1. Stop accounts, loans and cards. Leave the config server running.
2. Delete the three database containers. The volumes stay:

    ```bash
    docker rm -f accountsdb loansdb cardsdb
    docker volume ls
    ```

3. Run the three `docker run` commands from [section 4](#4--run-three-mysql-containers) again. Use the **same** `-v` values.
4. Start accounts, loans and cards.
5. Fetch the data you created before. Do not create it again:

| Request | Expected |
|---|---|
| `GET http://localhost:8080/api/fetch?mobileNumber=<number>` | `200` with the account |
| `GET http://localhost:8090/api/fetch?mobileNumber=<number>` | `200` with the loan |
| `GET http://localhost:9000/api/fetch?mobileNumber=<number>` | `200` with the card |

The containers are new, but the data is the same. With H2, every restart of the service wiped the data.

> ⚠️ `docker volume rm accountsdb-data` deletes the data for real. Do it only when you want an empty database.

### Clean up before the next note

The next note starts the databases with Docker Compose, on the same host ports. Stop the services and remove these containers first:

```bash
docker rm -f accountsdb loansdb cardsdb
```

---

## 10. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Why MySQL | H2 lives in the JVM and loses data on restart. MySQL is a real, separate database |
| RabbitMQ removed | Bus and Config Monitor go, to save RAM. Manual `POST /actuator/refresh` still works |
| Database per service | accountsdb, loansdb, cardsdb. No service touches another service's tables |
| `docker run` | `-p host:container`, `--name`, `MYSQL_ROOT_PASSWORD`, `MYSQL_DATABASE`, `-v <volume>:/var/lib/mysql`, `mysql:8.4` |
| Ports | All listen on 3306 inside. Host ports 3306 / 3307 / 3308 must be different |
| Driver | `com.mysql:mysql-connector-j`, `runtime` scope |
| URL | `jdbc:mysql://localhost:<host port>/<schema>` when the service runs on your machine |
| `spring.sql.init.mode` | `embedded` (default) / `always` / `never`. `always` runs `schema.sql` against MySQL |
| `IF NOT EXISTS` | Needed because `always` runs the script on every start |
| Tests | H2 at `test` scope + `@AutoConfigureTestDatabase`, so `mvn package` needs no MySQL |
| Volumes | Data lives outside the container and survives `docker rm`. Named volume here, bind mount in the course |

> 🎯 **Interview Tip:** "Each microservice owns its own database. Other services get its data only through its API. In local development I run each database as a container with a volume. I install nothing, and the data survives restarts."
