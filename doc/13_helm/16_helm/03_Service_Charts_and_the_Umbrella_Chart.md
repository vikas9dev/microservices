# Service Charts and the Umbrella Chart

> [!NOTE]
> 📖 **CONCEPT + CODE WALK** — the middle and top layers of the PeopleBank Helm charts.  
> ⬅️ Previous: [The Big Picture and the Library Chart](02_The_Big_Picture_and_the_Library_Chart.md)  
> ➡️ Next: [Install, Upgrade, History and Rollback](04_Install_Upgrade_History_and_Rollback.md)

> 💡 **Everything in this note is in the repo.** The service charts are in `helm/peoplebank-services/<service>/`. The umbrella chart is in `helm/peoplebank-platform/`. The repo does **not** commit the built dependencies (`charts/*.tgz`, `Chart.lock`). You build them yourself (section 12).

## Contents

1. [Where We Are](#1--where-we-are)
2. [A Service Chart — the Folder](#2--a-service-chart--the-folder)
3. [Chart.yaml and the Local Dependency](#3--chartyaml-and-the-local-dependency)
4. [Build the Dependency](#4--build-the-dependency)
5. [Two One-Line Templates](#5--two-one-line-templates)
6. [values.yaml — Where a Service Is Different](#6--valuesyaml--where-a-service-is-different)
7. [Seven Charts Side by Side](#7--seven-charts-side-by-side)
8. [The Umbrella Chart — Two Jobs](#8--the-umbrella-chart--two-jobs)
9. [Platform values.yaml — global and the Rest](#9--platform-valuesyaml--global-and-the-rest)
10. [Environment Overlays — QA and Prod](#10--environment-overlays--qa-and-prod)
11. [Platform Templates and Install Order](#11--platform-templates-and-install-order)
12. [Build the Platform Chart](#12--build-the-platform-chart)
13. [Course vs Repo](#13--course-vs-repo)
14. [Key Takeaways](#14--key-takeaways)

---

## 1. 🧭 Where We Are

The PeopleBank charts have three layers. The last note covered the bottom layer. This note covers the other two.

| Layer | Chart(s) | Job |
|---|---|---|
| Blueprint (bottom) | `peoplebank-common` (library) | Named templates: `peoplebank.deployment`, `peoplebank.service`, `peoplebank.configmap` and the label helpers |
| Service (middle) | 7 charts in `peoplebank-services/` | One small chart per microservice. Only values change |
| Platform (top) | `peoplebank-platform` (umbrella) | Pulls in all 7 service charts. Creates the namespace, Secret, ConfigMap and the infrastructure |

```mermaid
flowchart TD
    P["peoplebank-platform<br/>(umbrella, the one you install)"]
    S["7 service charts<br/>configserver, eurekaserver, accounts,<br/>loans, cards, message, gatewayserver"]
    I["Platform templates<br/>namespace, Secret, ConfigMap,<br/>Redis, Grafana LGTM, Kafka, Keycloak"]
    C["peoplebank-common<br/>(library: named templates)"]
    P -->|depends on| S
    P -->|owns| I
    S -->|include| C
    I -->|include label + ConfigMap helpers| C
    classDef violet fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef cyan fill:#0891B2,stroke:#0891B2,color:#fff
    classDef green fill:#059669,stroke:#059669,color:#fff
    classDef amber fill:#D97706,stroke:#D97706,color:#fff
    class P violet
    class S cyan
    class I amber
    class C green
```

---

## 2. 📁 A Service Chart — the Folder

`peoplebank-services/` has seven sub-folders. **Each one is a full Helm chart of its own.** So each folder has the normal chart files again.

Here is the `accounts` chart:

```text
helm/peoplebank-services/accounts/
├── .helmignore
├── Chart.yaml
├── values.yaml
├── charts/                  # empty in Git; filled by `helm dependency build`
└── templates/
    ├── deployment.yaml      # one line
    └── service.yaml         # one line
```

`.helmignore` lists files Helm skips when it packs the chart. It works like `.gitignore`.

---

## 3. 📄 Chart.yaml and the Local Dependency

```yaml
apiVersion: v2
name: accounts
description: "Accounts microservice"
type: application
version: 0.1.0
appVersion: "s14"

dependencies:
  - name: peoplebank-common
    version: 0.1.0
    repository: "file://../../peoplebank-common"
```

| Field | Meaning |
|---|---|
| `type: application` | This chart deploys something real (the accounts container). The library chart was `type: library` |
| `version` | The chart's own version |
| `appVersion` | The version of the app inside. Here it is the image tag `s14` |
| `dependencies` | A list. Each item starts with `-`. A chart can have any number of dependencies |
| `dependencies[].name` | Must be the **exact** `name` from the library's `Chart.yaml` (`peoplebank-common`) |
| `dependencies[].version` | Must match the library's `version` (`0.1.0`) |
| `dependencies[].repository` | Where Helm finds the chart |

Usually `repository` points to a chart repository on the internet (for example an OCI (Open Container Initiative) registry). Here it starts with `file://`. That tells Helm: **do not download anything; take the chart from a folder on this machine.**

The path is relative to the chart folder. `file://../../peoplebank-common` goes up two levels: `accounts/` → `peoplebank-services/` → `helm/`, then into `peoplebank-common/`. Keep the same folder layout, or the path breaks.

---

## 4. 🔨 Build the Dependency

A fresh clone has an empty `charts/` folder. `Chart.yaml` only **declares** the dependency. You must **build** it:

```bash
cd helm/peoplebank-services/accounts
helm dependency build .
```

> ⚠️ **Do this for all 7 service charts, not only accounts:** accounts, loans, cards, configserver, eurekaserver, gatewayserver and message. Each one depends on `peoplebank-common` and has its own empty `charts/` folder. To build them all in one go, with the platform chart last, run this from the repo root (Git Bash on Windows):
>
> ```bash
> cd helm
> for d in peoplebank-services/*/ peoplebank-platform; do
>   (cd "$d" && helm dependency build .)
> done
> ```
>
> On Windows **Command Prompt**, run this from the repo root instead:
>
> ```bat
> cd helm
> for /d %d in (peoplebank-services\*) do helm dependency build "%d"
> helm dependency build peoplebank-platform
> ```
>
> In a `.bat` file, write `%%d` instead of `%d`.
>
> [§12 Build the Platform Chart](#12--build-the-platform-chart) explains why the platform chart must come last.

After the build, two things appear:

| Output | What it is |
|---|---|
| `charts/peoplebank-common-0.1.0.tgz` | The library chart, packed. The name is chart name + version |
| `Chart.lock` | Records the exact dependency version that the build picked |

`Chart.lock` is like `package-lock.json` in JavaScript. With the same lock file, everyone on the team gets the same version.

To check the state of the dependencies:

```bash
helm dependency list .
```

In the lecture, the output lists `peoplebank-common` with its version, its `file://` repository and the status `ok`.

### When to build again

| You changed... | Run `helm dependency build .` in... |
|---|---|
| `peoplebank-common` | Every service chart, then the platform chart |
| A service chart (for example its image tag) | The platform chart |
| Nothing (fresh clone) | Every service chart, then the platform chart |

> ⚠️ **If the build fails,** the lecture deletes `Chart.lock` and builds again from scratch. In this repo `Chart.lock` is not in Git. When there is no lock file, `helm dependency build` behaves like `helm dependency update`.

**Course vs repo:** the course commits `charts/*.tgz` and `Chart.lock`. This repo ignores them in `helm/.gitignore`. They are build output, and each developer builds them after a clone.

---

## 5. 🧩 Two One-Line Templates

accounts needs two Kubernetes objects: a Deployment and a Service. Each template file is **one line**.

```yaml
# templates/deployment.yaml
{{ include "peoplebank.deployment" . }}
```

```yaml
# templates/service.yaml
{{ include "peoplebank.service" . }}
```

### What `include` does

`include` calls a named template from the library chart and pastes its output here. So Helm reads `peoplebank.deployment` in `peoplebank-common/templates/_deployment.tpl`, fills it in, and puts the result into this file.

### What the dot does

The `.` at the end is the **current context**. It is everything Helm knows while it renders the accounts chart:

| Inside `.` | Example |
|---|---|
| `.Values` | accounts' `values.yaml`, plus `global` from the platform |
| `.Release` | The release name, for example `peoplebank` |
| `.Chart` | accounts' `Chart.yaml` data |

The named template reads `.Values.appLabel`, `.Values.global.namespace`, `.Release.Name` and more. It can only read them because you passed the dot.

> ⚠️ **Do not drop the dot.** Without it, the named template gets no context and cannot render.

---

## 6. ⚙️ values.yaml — Where a Service Is Different

The templates are the same for every service. **Only `values.yaml` changes.** Here is the accounts file (comments shortened):

```yaml
deploymentName: accounts-deployment
serviceName: accounts
appLabel: accounts
springApplicationName: accounts

replicaCount: 1

image:
  repository: vikas9dev/accounts
  tag: s14
  pullPolicy: Always

containerPort: 8080

service:
  port: 8080
  targetPort: 8080

# Which shared ConfigMap values this service gets as environment variables.
profileEnabled: true
configImportEnabled: true
eurekaEnabled: true
jwkEnabled: false
redisEnabled: false
kafkaEnabled: true
otelEnabled: true

resources:
  requests:
    cpu: 250m
    memory: 384Mi
  limits:
    cpu: 500m
    memory: 700Mi

# accounts gets more start-up time (up to 300 s), the same as kubernetes/09_accounts.yml.
startupProbe:
  failureThreshold: 60
  periodSeconds: 5
```

Each value has one place in `_deployment.tpl`. For example, `appLabel` becomes the container name, the `app:` label and the selector. `image.repository` and `image.tag` become `image: "{{ .Values.image.repository }}:{{ .Values.image.tag }}"`. Values can nest to any depth. `serviceName` becomes the host name other pods call (`accounts:8080`).

### `toYaml` for whole blocks

The template does not read `resources` field by field. It copies the whole block:

```yaml
          resources:
            {{- toYaml .Values.resources | nindent 12 }}
```

`toYaml` turns the map into YAML text. `nindent 12` adds a new line and 12 spaces, so the block sits at the right depth.

### The flags

| Flag | Environment variables it adds |
|---|---|
| `profileEnabled` | `SPRING_PROFILES_ACTIVE` |
| `configImportEnabled` | `SPRING_CONFIG_IMPORT` |
| `eurekaEnabled` | `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` |
| `jwkEnabled` | `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI` |
| `redisEnabled` | Redis host, port, connect timeout and timeout |
| `kafkaEnabled` | `SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS` |
| `otelEnabled` | The three OTLP (OpenTelemetry Protocol) export URLs: traces, logs, metrics |

`jwkEnabled` is `true` only for the gateway. It is the only service that checks tokens.

### Where `global` comes from

The labels helper reads `.Release.Name` and `.Values.global.partOf`. The Deployment reads `.Values.global.namespace` and `.Values.global.configMapName`. A service chart **does not set `global`**. The platform chart (the top layer) sets it and Helm passes it down.

So a service chart installed on its own has no `global`. In this repo the library then stops with a clear error:

```text
accounts: .Values.global is not set. This is a dependency chart: install it through
peoplebank-platform (...), not on its own. See helm/README.md.
```

To move accounts to a new image, change `image.tag` (for example to `s15`). Then build the platform's dependencies again and upgrade. The next note shows `helm upgrade`.

---

## 7. 📊 Seven Charts Side by Side

All seven charts have the same shape. The table shows what differs.

| Chart | Port | Service type | profile | configImport | eureka | jwk | redis | kafka | otel |
|---|---|---|---|---|---|---|---|---|---|
| configserver | 8071 | LoadBalancer | ❌️ | ❌️ | ❌️ | ❌️ | ❌️ | ❌️ | ✅ |
| eurekaserver | 8070 | LoadBalancer | ✅ | ✅ | ❌️ | ❌️ | ❌️ | ❌️ | ✅ |
| accounts | 8080 | ClusterIP (default) | ✅ | ✅ | ✅ | ❌️ | ❌️ | ✅ | ✅ |
| loans | 8090 | ClusterIP (default) | ✅ | ✅ | ✅ | ❌️ | ❌️ | ❌️ | ✅ |
| cards | 9000 | ClusterIP (default) | ✅ | ✅ | ✅ | ❌️ | ❌️ | ❌️ | ✅ |
| gatewayserver | 8072 | LoadBalancer | ✅ | ✅ | ✅ | ✅ | ✅ | ❌️ | ✅ |
| message | 9010 (probes only) | **No Service** | ❌️ | ❌️ | ❌️ | ❌️ | ❌️ | ✅ | ✅ |

Other per-chart differences:

| Chart | Difference |
|---|---|
| configserver | No `springApplicationName`. Its name comes from its own `application.yml` |
| accounts | `startupProbe.failureThreshold: 60` (300 s). The others use 30 (150 s) |
| message | Only `templates/deployment.yaml`. No `service.yaml` |

### Why message has no Service

No service calls message over HTTP. It only reads and writes Kafka messages. Nobody needs a stable address for it, so it needs no Service object.

### Service type

`_service.tpl` uses `{{ .Values.service.type | default "ClusterIP" }}`. A chart without `service.type` gets `ClusterIP`.

Three charts set `type: LoadBalancer`:

- **gatewayserver** — the edge server. All outside calls come through it.
- **configserver, eurekaserver** — the same as part 12, so you can open them on `localhost`.

**Course vs repo:** in the course, only the gateway sets `LoadBalancer`. The repo also makes configserver and eurekaserver LoadBalancer, to match part 12's `kubernetes/` files.

---

## 8. ☂️ The Umbrella Chart — Two Jobs

An **umbrella chart** brings other charts together under one roof. `peoplebank-platform` has two jobs:

1. **Pull in all seven service charts** as dependencies.
2. **Create what the services need**, with its own templates: the namespace, the Secret, the shared ConfigMap, and four infrastructure parts (Redis, Grafana LGTM, Kafka, Keycloak).

It is the **only chart you install**. One `helm install` of it installs the whole PeopleBank stack.

### Chart.yaml

```yaml
apiVersion: v2
name: peoplebank-platform
description: Umbrella chart that installs the whole PeopleBank stack (infrastructure and all microservices) in one release
type: application
version: 0.1.0
appVersion: "s14"

# Paths are relative to this folder. Run `helm dependency build` in each service chart
# first, then here (see ../README.md).
dependencies:
  - name: peoplebank-common
    version: 0.1.0
    repository: "file://../peoplebank-common"

  - name: configserver
    version: 0.1.0
    repository: "file://../peoplebank-services/configserver"

  # ... the same three lines for eurekaserver, accounts, loans, cards,
  # gatewayserver and message
```

The paths use `..` **once**. From `peoplebank-platform/`, one level up is `helm/`. Both `peoplebank-common/` and `peoplebank-services/` are there.

### Why list `peoplebank-common` again?

Every service chart already depends on it. But the platform chart has **its own templates** that use the library:

| Platform template | Library helper it uses |
|---|---|
| Namespace, Secret | `peoplebank.commonLabels` |
| Redis, Grafana LGTM, Kafka, Keycloak | `peoplebank.labels`, `peoplebank.podLabels` |
| ConfigMap | `peoplebank.configmap` |

So the platform uses the library directly, and it lists it as a direct dependency. It does not rely on the copy inside a service chart.

---

## 9. 🌍 Platform values.yaml — global and the Rest

The file has two kinds of values.

### Part 1: `global` — passed down to every chart

Helm passes the `global` map to **every dependency chart**. This is the only place these values live. No service chart repeats them.

```yaml
global:
  namespace: peoplebank
  partOf: peoplebank
  configMapName: peoplebank-configmap
  springProfilesActive: default
  springConfigImport: "configserver:http://configserver:8071/"
  eurekaServiceUrl: "http://eurekaserver:8070/eureka/"
  jwkSetUri: "http://keycloak:7080/realms/master/protocol/openid-connect/certs"
  kafkaBroker: "kafka:9092"
  redisHost: "redis"
  redisPort: "6379"
  redisConnectTimeout: "2s"
  redisTimeout: "1s"
  otlpTracesEndpoint: "http://grafana-lgtm:4318/v1/traces"
  otlpLogsEndpoint: "http://grafana-lgtm:4318/v1/logs"
  otlpMetricsEndpoint: "http://grafana-lgtm:4318/v1/metrics"
```

| Key | Used for |
|---|---|
| `namespace` | `metadata.namespace` of every object |
| `partOf` | The `app.kubernetes.io/part-of` label |
| `configMapName` | Name of the shared ConfigMap. Services read their keys from it |
| `springProfilesActive` | Which Spring profile the services use (`default`, `qa`, `prod`) |
| The rest | Addresses of config server, Eureka, Keycloak, Kafka, Redis and Grafana LGTM |

### Part 2: values for this chart's own objects

Everything outside `global` is for the platform's own templates: `namespace`, `secrets`, `redis`, `grafanaLgtm`, `kafka` and `keycloak`. A template reads them directly, for example `.Values.namespace.create`.

| Value | Effect |
|---|---|
| `namespace.create: true` | The chart creates the namespace. Set it to `false` if the namespace already exists and someone else manages it |
| `secrets.*` | Keycloak admin login. Dev-only defaults. Override them with `--set` for anything real |
| `<infra>.image` | Image of each infrastructure part |
| `keycloak.service.type` | `LoadBalancer`, so you can open the Keycloak UI |

**Course vs repo:** in this lecture, `springProfilesActive` in the base `values.yaml` is `prod`. The install lecture (note 04) changes it to `default`, which is the value in the course's final code and in this repo. Only the overlays set `qa` or `prod`.

---

## 10. 🎛️ Environment Overlays — QA and Prod

You do not copy the chart for each environment. You add a small **overlay** file with only the changes.

`values/values-qa.yaml`:

```yaml
global:
  namespace: peoplebank-qa
  springProfilesActive: qa
```

`values/values-prod.yaml`:

```yaml
global:
  namespace: peoplebank-prod
  springProfilesActive: prod

accounts:
  replicaCount: 2

loans:
  replicaCount: 2

cards:
  replicaCount: 2

gatewayserver:
  replicaCount: 2
```

### How Helm merges the values

| Source | Priority |
|---|---|
| Service chart's own `values.yaml` | Lowest |
| Platform `values.yaml` (under the service name, for example `accounts:`) | Higher |
| A file passed with `-f` | Higher again |
| `--set` on the command line | Highest |

A key under a **dependency's name** (`accounts:`) goes into that chart's values. So `accounts.replicaCount: 2` in the prod file overrides `replicaCount: 1` in `peoplebank-services/accounts/values.yaml`. Every value you do not set keeps its default.

To use an overlay, pass it with `-f`:

```bash
cd helm/peoplebank-platform
helm install peoplebank-qa . -f values/values-qa.yaml
```

Each environment is its own release in its own namespace. The next note covers install in detail.

> ⚠️ **Prod runs 2 pods for four services.** That needs a lot of RAM (Random Access Memory). Do not run it on a laptop.

**Course vs repo:** the course overlays install with `--create-namespace`. This repo does not use it: the chart creates the namespace itself (`namespace.create: true`).

---

## 11. 🏗️ Platform Templates and Install Order

The folder `helm/peoplebank-platform/templates/` has seven files, `00` to `06`. Their names do **not** start with `_`. So they are real templates: Helm renders each one into manifests.

| File | What it creates |
|---|---|
| `00-namespace.yaml` | The namespace, inside `{{- if .Values.namespace.create }}`. Name from `global.namespace`. Gets the common labels |
| `01-secrets.yaml` | Secret `peoplebank-secrets` with the Keycloak admin login from `.Values.secrets` |
| `02-configmap.yaml` | One line: `{{ include "peoplebank.configmap" . }}` |
| `03-redis.yaml` | Redis Deployment + ClusterIP Service |
| `04-grafana-lgtm.yaml` | Grafana LGTM Deployment + Service (3000, 4317, 4318) |
| `05-kafka.yaml` | Kafka Deployment + ClusterIP Service |
| `06-keycloak.yaml` | Keycloak Deployment + Service. Type from `keycloak.service.type` |

### Why the infrastructure does not use `peoplebank.deployment`

The library templates were built for the Spring Boot services. Each infrastructure part has its own needs:

| Part | Something only it needs |
|---|---|
| Redis | No HTTP endpoint. Probes use `tcpSocket` on port 6379, not `httpGet` |
| Grafana LGTM | Three ports: 3000, 4317, 4318 |
| Kafka | `enableServiceLinks: false` (the image turns every `KAFKA_*` variable into a broker setting) |
| Keycloak | `args: ["start-dev"]` and the admin login from the Secret |

One shared template for all of them would need many `if` blocks. So the library keeps only the microservice template. The infrastructure templates live in the platform chart. They look almost the same as the part 12 files in `kubernetes/`.

### Do the file numbers set the order? No.

Many people think `00`, `01`, `02`... decide the install order. **They do not.** Before Helm sends anything to Kubernetes, it **sorts all objects by kind**, in a fixed order. Roughly:

1. Namespace
2. Secret, ConfigMap
3. Service
4. Deployment

The numbers only make the folder easier to read.

### Helm does not wait for apps to be ready

Helm creates all Deployments at almost the same time. It does not wait for config server before it starts accounts.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant H as helm install
    participant K as Kubernetes
    participant CS as configserver pod
    participant A as accounts pod
    rect rgba(37,99,235,0.25)
        H->>K: Create all objects (sorted by kind)
        K->>CS: Start
        K->>A: Start (same moment)
    end
    rect rgba(220,38,38,0.25)
        A->>CS: Fetch config
        CS--xA: Not ready yet
        A->>A: Fails, Kubernetes restarts it
    end
    rect rgba(5,150,105,0.25)
        CS->>CS: Becomes ready
        A->>CS: Fetch config (after restart)
        CS-->>A: Config
        A->>A: Ready
    end
```

In the lecture, most pods show three or four restarts before all are running. **That is normal.** Startup probes and Kubernetes self-healing handle it.

---

## 12. 🔨 Build the Platform Chart

The platform chart depends on eight charts. They must be packed into its `charts/` folder before you can install it.

**Order matters.** The platform packs a copy of each service chart. So build the service charts first, then the platform.

The lecture runs the command in each folder by hand. The README has a loop that does all of it:

```bash
cd helm
for d in peoplebank-services/*/ peoplebank-platform; do
  (cd "$d" && helm dependency build .)
done
```

The shell expands `peoplebank-services/*/` first, so the platform comes last.

After the build, `peoplebank-platform/charts/` holds eight packed charts: `peoplebank-common-0.1.0.tgz` and one `<service>-0.1.0.tgz` for each of the seven services.

> ⚠️ **No build, no install.** Without these files, Helm cannot install the chart.

---

## 13. ⚖️ Course vs Repo

| Topic | Course | This repo |
|---|---|---|
| Chart names | Course-brand names | `peoplebank-common`, `peoplebank-services/*`, `peoplebank-platform` |
| Release / namespace | Course names | Release `peoplebank`, namespace `peoplebank` |
| `charts/*.tgz`, `Chart.lock` | Committed | Not in Git (`helm/.gitignore`). Run `helm dependency build`: service charts first, then the platform |
| Install command | Overlays use `--create-namespace` | `helm install peoplebank .` from `helm/peoplebank-platform`. The chart creates the namespace. Do not add `-n peoplebank --create-namespace` (see `helm/README.md`) |
| Base Spring profile | Reads as `prod` in the lecture | `default`. Overlays set `qa` or `prod` |
| Prod overlay | Shows accounts `replicaCount` | 2 replicas for accounts, loans, cards, gatewayserver |
| Service types | Only the gateway is LoadBalancer | gateway, configserver and eurekaserver are LoadBalancer (as in part 12) |
| Extra service values | — | `image.pullPolicy` (`Always`), `springApplicationName`, `containerPort` (named port `http`), `startupProbe` timing |
| message | Deployment only | Deployment only, plus port 9010 for probes and the OTLP variables |
| eurekaserver | — | Gets the Spring profile and config import (`profileEnabled`, `configImportEnabled`) |
| accounts start-up | — | `failureThreshold: 60` in its own `values.yaml` |
| Gateway Redis | Host and port | Host, port, connect timeout and timeout |
| Kafka | — | `enableServiceLinks: false` |
| Missing `global` | Not covered | The library stops with a clear `fail` message |
| Images | — | `vikas9dev/<svc>:s14`, `redis:8`, `grafana/otel-lgtm:0.43.0`, `quay.io/keycloak/keycloak:26.7.3`, `apache/kafka:4.3.1` |
| Check status | Shown working in the lectures | Checked statically: a small renderer compared the output with `kubernetes/` (same 24 objects; Helm adds only its own labels). Not yet run with real `helm lint`, `helm template` or on a cluster |

---

## 14. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Service chart | A full chart per service: `Chart.yaml`, `values.yaml`, two one-line templates |
| Local dependency | `repository: "file://../../peoplebank-common"`. Name and version must match the library exactly |
| `helm dependency build .` | Packs dependencies into `charts/` and writes `Chart.lock` |
| `helm dependency list .` | Shows each dependency and its status |
| `include ... .` | Pastes a named template. The dot passes `.Values`, `.Release`, `.Chart` |
| `values.yaml` | The only file that differs between services. Flags pick the environment variables |
| `toYaml \| nindent` | Copies a whole block (like `resources`) at the right indent |
| message | No Service. Nothing calls it over HTTP |
| Umbrella chart | Depends on all service charts. Creates namespace, Secret, ConfigMap and infrastructure. The only chart you install |
| `global` | Set once in the platform. Helm passes it to every dependency |
| Overlays | `-f values/values-qa.yaml` beats `values.yaml`. Keys under a service name override that chart's values |
| Install order | Helm sorts by kind, not by file name. It does not wait for pods to be ready |
| Restarts | A few restarts at install are normal. Probes and self-healing fix it |
| Build order | Service charts first, then the platform |

> 🎯 **Interview Tip:** "We use three layers of Helm charts. A library chart holds the Deployment, Service and ConfigMap templates. Each microservice has a tiny chart: two one-line templates that `include` the library, and a `values.yaml` with its port, image and feature flags. An umbrella chart depends on all service charts and owns the namespace, Secret, ConfigMap and infrastructure. Shared settings sit under `global`, so they live in one place. Each environment is a small overlay file passed with `-f`, not a copy of the chart. Helm sorts objects by kind but does not wait for readiness, so startup probes and restarts handle the start-up order."
