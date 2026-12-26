# AGENTS.md

Instructions for AI coding agents (and humans) working in this repo. Tool-specific files such as `CLAUDE.md` point here, so this is the single source of truth.

## 1. What this repo is

Code and study notes for a Spring Boot microservices course. It is a **public** GitHub repo.

The course's own code is at <https://github.com/eazybytes/microservices>. Check it when you need the exact code, versions or properties the course uses. Use it as a reference only: write the code in this repo's style (`com.knowprogram` package, our ports and image names) and do not copy it as it is.

| Path | What it holds |
|---|---|
| `accounts/`, `loans/`, `cards/` | Three Spring Boot microservices (one Maven project each) |
| `configserver/` | Spring Cloud Config Server (from part 03 on) |
| `eurekaserver/` | Eureka service registry (parts 05–13; replaced in part 14 by the Spring Cloud Kubernetes discovery server, a ready-made image in `helm/`) |
| `message/` | Message service: reads account events from the broker (RabbitMQ in part 10, Kafka from part 11 on) and sends email/SMS (from part 10 on) |
| `docker-compose/` | One `compose.yml` + `common-config.yml`; env files pick the profile: `.env` (default), `qa.env`, `prod.env` (parts 03–13; removed in part 14) |
| `kubernetes/` | Kubernetes manifests `00_namespace.yml` … `13_gateway.yml` for the whole stack, and a README (parts 12–13; removed in part 14) |
| `helm/` | Helm charts: library chart `peoplebank-common`, one chart per service in `peoplebank-services/`, and the umbrella chart `peoplebank-platform` that you install (from part 13 on; from part 14 on the only way to run the stack) |
| `build-scripts/` | `build-images.sh` / `.cmd`: build (and push) all Jib images in one command (from part 03 on; from part 16 on they install `peoplebank-bom` first) |
| `peoplebank-bom/` | Shared Maven parent (BOM) for every service: Spring Boot, Spring Cloud, Java, library and Jib versions, and the image tag. Its `common/` module is the shared library `com.knowprogram:common` with `ErrorResponseDto` (from part 16 on) |
| `doc/` | Course notes, one folder per course part (`01_foundations/`, `02_containers_and_cloud_native/`, …) |
| `doc/17_Q&A/` | **Only on `main`.** Interview Q&A, one file per course section. Follow [`doc/17_Q&A/CLAUDE.md`](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/CLAUDE.md) |
| `.github/workflows/` | CI — currently the forward-merge workflow (see §3) |
| `captions/` | Local lecture transcripts. **Gitignored — never commit them** |

## 2. GitHub rules (enforced by rulesets)

These rules are enforced on GitHub. Pushes or merges that break them are rejected.

| Branch | Direct push | Force-push | Delete | Merge methods |
|---|---|---|---|---|
| `main` (the final part, after the last `NN_*` branch) | ❌️ PR only | ❌️ | ❌️ | merge, squash, rebase (use **Create a merge commit**) |
| Part branches `NN_*` (`01_introduction`, `02_containers_and_cloud_native`, …) | ❌️ PR only | ❌️ | ❌️ | **Create a merge commit only** |
| Any other branch (feature, `forward/…`) | ✅ | ✅ | ✅ auto-deleted after its PR merges | — |

What this means for you:

1. **Never push directly to `main` or an `NN_*` branch.** Create a branch, push it, and open a pull request.
2. **Base your branch on the part branch you change**, and open the PR into that same branch.
3. **Merge PRs into `NN_*` branches with "Create a merge commit".** It is the only method GitHub allows there. Never try to squash or rebase them — that breaks the forward-merge history (§3).
4. **Do not delete branches by hand after a merge.** GitHub deletes the head branch automatically. It does not do this for PRs the forward-merge workflow merges itself (merges made with `GITHUB_TOKEN`), so the workflow deletes those `forward/…` branches. `main` and `NN_*` branches can never be deleted.
5. **Commit or push only when the user asks you to.**

### Branch names

| Prefix | Use for | Example |
|---|---|---|
| `docs/` | Notes, Q&A, README | `docs/docker-and-cloud-native` |
| `feat/` | New code features | `feat/accounts-update-api` |
| `fix/` | Bug fixes | `fix/cards-audit-name` |
| `build/` | Maven, Java, Docker image changes | `build/java-25` |
| `ci/` | GitHub Actions | `ci/checkout-v5` |
| `forward/` | **Reserved** for the forward-merge workflow — never create these by hand | — |

### Commit messages

Use [Conventional Commits](https://www.conventionalcommits.org/): `type: short summary` (types: `feat`, `fix`, `docs`, `build`, `ci`, `refactor`, `test`, `chore`), then a blank line and a body that says **why**.

## 3. Part branches and the forward-merge workflow

The course is incremental. Each part branch builds on the previous one:

```
01_introduction ──► 02_containers_and_cloud_native ──► 03_configuration ──► 04_mysql_database ──► … ──► 15_deploying_to_cloud_kubernetes ──► main
```

**`main` is the final part.** It holds everything from the last `NN_*` branch plus part 16 (Gateway API, service mesh, BOM and shared library). There is no `16_*` branch: part 16 work goes into `main` by PR.

**Every change to part NN must also reach every later part.** The workflow `.github/workflows/forward-merge.yml` does this:

1. A PR merges into `NN_*`.
2. The workflow opens a PR from `forward/NN_…-to-MM_…` into the next part branch `MM_*`. After the last `NN_*` branch, the next branch is `main` (`forward/15_…-to-main`).
3. **No conflict:** the workflow merges that PR itself, with a merge commit, and goes on to the next part (`MM` → the one after). One run carries a change through every later part.
4. **Conflict:** the workflow leaves the PR open, comments on it, and stops. The run **fails** (red ❌️ in the Actions tab, with a "Forward merge conflict" error), so GitHub emails you. A person resolves it and merges it by hand. That merge runs the workflow again for the remaining parts.

Rules for forward PRs:

- **Fix conflicts on the `forward/…` branch**, never on the source part branch. The source branch must not get code from later parts.
- ⚠️ **"No conflict" does not mean "works".** A clean merge can still break a later part. For example, a Java upgrade in part 01 also needs a Java 25 Docker base image in part 02. After a change like that, check the later parts and fix them with a normal PR into each part branch.
- New `NN_*` branches are picked up automatically by their number prefix. The chain always ends at `main`.
- A change made only on `main` stays on `main`. Nothing flows backward into the part branches.

## 4. Building and running

- **Java 25**, Spring Boot 4.2.0, Maven. There is no Maven wrapper (`mvnw`) yet — use a local `mvn`. Setup guides: [`doc/00_prerequisites/`](doc/00_prerequisites/).
- Make sure `JAVA_HOME` points to a JDK 25 before building.
- Base package: `com.knowprogram`. Ports: accounts **8080**, loans **8090**, cards **9000**, configserver **8071** (from part 03 on). Part 04 adds one MySQL database per service: accountsdb **3306**, loansdb **3307**, cardsdb **3308** on the host (all 3306 inside the Docker network). Part 05 adds eurekaserver **8070** (removed in part 14) and goes back to H2 (no database containers). Part 06 adds gatewayserver **8072**. Part 10 adds message **9010** and RabbitMQ **5672** (management UI **15672**). Part 11 replaces RabbitMQ with Kafka **9092**. Part 14 adds the discovery server **80** (container port 8761, inside the cluster only).

- **Build order from part 16 on:** install the BOM first, then build any service. The services find the parent POM by `relativePath`, but the `common` jar must be in your local Maven repository (`~/.m2`). Run it again after you change `peoplebank-bom/`. `build-scripts/` does this for you.

```bash
cd peoplebank-bom && mvn clean install && cd ..   # parent POM + common library, once
cd accounts
mvn clean package        # build the JAR
mvn spring-boot:run      # run locally
mvn test                 # tests
```

- Docker images (from part 02 on): accounts uses a `Dockerfile`, loans uses Buildpacks (`mvn spring-boot:build-image`), cards uses Jib (`mvn compile jib:dockerBuild`). Image names: `vikas9dev/<service>:s4`. From part 03 on, all four services build with Jib as `vikas9dev/<service>:s6`, and `docker-compose/compose.yml` runs them (`docker compose --env-file qa.env up -d` for QA) with RabbitMQ. Part 04 drops RabbitMQ, Spring Cloud Bus and Config Monitor, moves the three services from H2 to MySQL (`mysql:8.4` containers with named volumes) and tags the images `s7`. Part 05 adds `eurekaserver` (Eureka) and HTTP service clients (`@ImportHttpServices`) in accounts, goes back to in-memory H2 like the course (to save RAM), and tags the images `s8`. Part 06 adds `gatewayserver` (Spring Cloud Gateway, port **8072**, routes `/peoplebank/<service>/**`) with a `peoplebank-correlation-id` header that accounts, loans and cards log and pass on, and tags the images `s9`. Part 07 adds Resilience4j: a circuit breaker, retry and Redis rate limiter on the gateway routes, a circuit breaker with fallbacks on the accounts HTTP service clients, `@Retry` and `@RateLimiter` in accounts, `@Bulkhead` in cards, a `redis` container, and image tag `s10`. Part 08 adds observability with OpenTelemetry: every service sends logs, traces and metrics over OTLP to one `grafana/otel-lgtm` container (Grafana on port **3000**), the gateway's `peoplebank-correlation-id` filters are replaced by the trace id (`X-Trace-Id` response header), accounts, loans and cards count business operations with Micrometer counters, `grafana/dashboards/` holds an importable dashboard, and the images are tagged `s11`. Part 09 adds security with OAuth2: a `keycloak` container (admin console on **7080**) issues JWT access tokens, the gateway is an OAuth2 resource server (`SecurityConfig`: GET calls are open, POST/PUT/DELETE need the role `ACCOUNTS`, `CARDS` or `LOANS` from the token), accounts, loans and cards no longer publish host ports in Docker Compose (only the gateway does), and the images are tagged `s12`. Part 10 adds event-driven messaging with Spring Cloud Stream and RabbitMQ: a `rabbitmq` container, a new `message` service whose `email|sms` functions (Spring Cloud Function) read the `send-communication` events that accounts publishes with `StreamBridge` after it creates an account, and send the account number back on `communication-sent`, where an accounts consumer sets the new `communicationSw` column. The images are tagged `s13`. Part 11 swaps RabbitMQ for Apache Kafka: accounts and message use `spring-cloud-stream-binder-kafka` and `spring-boot-starter-kafka` instead of the RabbitMQ binder, the functions and bindings stay the same, Docker Compose runs one `apache/kafka` broker in KRaft mode (containers use `kafka:29092`, the host uses `localhost:9092`), and the images are tagged `s14`. Part 12 adds `kubernetes/`: manifests that run the same `s14` images with the same settings as Docker Compose in the `peoplebank` namespace (LoadBalancer Services only for the gateway, Keycloak, Grafana, Eureka and the config server). Part 13 adds `helm/`: a library chart with the shared Deployment, Service and ConfigMap templates, one small chart per service, and the umbrella chart `peoplebank-platform` that installs the same stack as `kubernetes/` with `helm install peoplebank .` (QA and prod as `values/values-qa.yaml` and `values-prod.yaml` overlays). Packaged dependencies are not committed: run `helm dependency build` first (see `helm/README.md`). Part 14 replaces Eureka with server-side service discovery on Kubernetes: accounts, loans, cards and the gateway use `spring-cloud-starter-kubernetes-discoveryclient` and `@EnableDiscoveryClient` instead of the Eureka client, `eurekaserver/` is deleted, and the new `discoveryserver` Helm chart runs the ready-made `springcloud/spring-cloud-kubernetes-discoveryserver` image with a ServiceAccount and a read-only Role. The gateway routes now go to the Kubernetes Services (`http://accounts:8080`, …), which spread the calls over the pods (accounts runs 2). accounts keeps `lb://loans` and `lb://cards`. `docker-compose/` and `kubernetes/` are removed because they need Eureka: **from part 14 on, Helm is the only way to run the stack**. The images are tagged `s17`. `./build-scripts/build-images.sh` builds all the services (`-p` parallel, `--push` push). Part 15 is notes only (deploying the same Helm charts to a cloud Kubernetes cluster); the code does not change. Part 16 adds `peoplebank-bom/`, a shared BOM and parent POM like the course's section 20: every service has it as its Maven parent, so the Spring Boot (4.2.0), Spring Cloud, Java, OpenTelemetry instrumentation, springdoc and Jib versions and the image tag live in one file. Its `common` module holds the shared `ErrorResponseDto` (`com.knowprogram.common.dto`), which accounts, loans and cards now import instead of keeping their own copy. The images are tagged `s20`.
- H2 in part 05: data lives in memory and is lost on every restart. The H2 console is at `/h2-console` (`jdbc:h2:mem:testdb`, user `sa`).
- MySQL in part 04: `mvn test` still needs no database. H2 stays at `test` scope, and `@AutoConfigureTestDatabase` swaps it in. To run a service from the IDE, start its MySQL container first (or the whole stack: `cd docker-compose && docker compose up -d`, parts 03–13; from part 14 on use Helm, see `helm/README.md`).
- Code style: `.editorconfig` (4 spaces, 120 columns, one call per line in long builder chains). Keep method bodies multi-line.
- Check your change: the service builds, `mvn test` passes, and the endpoint you touched works (Postman collection: `Microservices.postman_collection.json`).

## 5. Writing notes in `doc/`

- **Public repo:** no images from the course, its PDFs or slides, and no other copyrighted images. Draw diagrams in Mermaid, or use openly licensed images (for example Wikimedia Commons) saved in the note's `img/` folder with a source and licence line.
- **Plain English:** many readers are non-native speakers. Short sentences, common words, no idioms. Technical terms, commands and numbers stay exact.
- Use the repo's real values in examples (package names, ports, image names), not the course's.
- Name files `NN_Title.md` inside each part's chapter folder. Link notes to their Q&A file and back.
- **The Q&A folder `doc/17_Q&A/` lives only on `main`.** Add or change Q&A files with a PR into `main`, never into an `NN_*` branch. In the notes, link to a Q&A file by its full GitHub URL on `main` (`https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/<file>.md`), so that the link works from every branch.
- Mermaid: `classDef` with fill = stroke and `color:#fff`, saturated colours, `<br/>` for line breaks in labels.
- Write ❌ as ❌️ (with U+FE0F) so it renders on every platform.
