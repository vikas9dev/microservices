# Helm Changes and Demo

> [!NOTE]
> 📖 **CODE WALK + DEMO** — the Helm chart changes for the discovery server, then a test of discovery and load balancing in the cluster.  
> ⬅️ Previous: [Server-Side Discovery with Spring Cloud Kubernetes](01_Server_Side_Discovery_with_Spring_Cloud_Kubernetes.md)  
> ➡️ Next: Part 15 Deploying to Cloud Kubernetes (coming soon)

> 💡 **Everything in this note is in the repo.** The new chart is `helm/peoplebank-services/discoveryserver/`. The library changes are in `helm/peoplebank-common/templates/`. The platform changes are in `helm/peoplebank-platform/`. The old `eurekaserver` chart is gone.

## Contents

1. [Where We Are](#1--where-we-are)
2. [What Changed — One Table](#2--what-changed--one-table)
3. [Library Chart Changes](#3--library-chart-changes)
4. [Service Chart Changes](#4--service-chart-changes)
5. [The New discoveryserver Chart](#5--the-new-discoveryserver-chart)
6. [RBAC — Why the Discovery Server Needs a ServiceAccount](#6--rbac--why-the-discovery-server-needs-a-serviceaccount)
7. [Platform Chart Changes](#7--platform-chart-changes)
8. [Build and Install](#8--build-and-install)
9. [Demo — Pods and Restarts](#9--demo--pods-and-restarts)
10. [Demo — Load Balancing Across Two accounts Pods](#10--demo--load-balancing-across-two-accounts-pods)
11. [Why the Same Pod Answers Again and Again](#11--why-the-same-pod-answers-again-and-again)
12. [Pros and Cons of Server-Side Discovery](#12--pros-and-cons-of-server-side-discovery)
13. [Course vs Repo](#13--course-vs-repo)
14. [Key Takeaways](#14--key-takeaways)

---

## 1. 🧭 Where We Are

The last note changed the Java code. accounts, loans, cards and the gateway now use the Spring Cloud Kubernetes discovery client instead of the Eureka client. The new images have the tag `s17`.

Now the Helm charts must follow. The lecture takes the Kubernetes manifest from the Spring Cloud Kubernetes docs as a model. It then puts the same objects into the PeopleBank charts.

| Before (part 13) | After (part 14) |
|---|---|
| `eurekaserver` chart (image `vikas9dev/eurekaserver`) | `discoveryserver` chart (image `springcloud/spring-cloud-kubernetes-discoveryserver:3.1.0`) |
| Services register with Eureka | Nothing registers. The discovery server reads the Kubernetes API (Application Programming Interface) |
| `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` | `SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL` |
| Flag `eurekaEnabled` | Flag `discoveryEnabled` |
| accounts: 1 pod | accounts: 2 pods (to show load balancing) |
| Image tags `s14` | Image tags `s17` |

> ⚠️ **From part 14 on, Helm is the only way to run the stack.** The discovery server needs a Kubernetes cluster. So `docker-compose/` and `kubernetes/` are removed, with `eurekaserver/`. They stay on the part 03–13 branches.

---

## 2. 📋 What Changed — One Table

| Chart | File | Change |
|---|---|---|
| `peoplebank-common` | `Chart.yaml` | `appVersion: "s17"` |
| `peoplebank-common` | `_configmap.tpl` | New key `SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL`, in place of the Eureka key |
| `peoplebank-common` | `_deployment.tpl` | Optional `serviceAccountName`. Flag `discoveryEnabled` in place of `eurekaEnabled` |
| accounts, loans, cards, gatewayserver | `Chart.yaml`, `values.yaml` | `s17`. `discoveryEnabled: true` |
| configserver, message | `Chart.yaml`, `values.yaml` | `s17`. `discoveryEnabled: false` |
| accounts | `values.yaml` | `replicaCount: 2` |
| `eurekaserver` | whole chart | Deleted |
| `discoveryserver` | whole chart | New: Deployment, Service and `rbac.yaml` (ServiceAccount, Role, RoleBinding) |
| `peoplebank-platform` | `Chart.yaml` | `s17`. Dependency `discoveryserver` in place of `eurekaserver` |
| `peoplebank-platform` | `values.yaml` | `global.discoveryServerUrl` in place of `global.eurekaServiceUrl` |

```mermaid
flowchart TD
    P["peoplebank-platform<br/>global.discoveryServerUrl"]
    D["discoveryserver chart<br/>(new)"]
    S["accounts, loans, cards,<br/>gatewayserver<br/>discoveryEnabled: true"]
    O["configserver, message<br/>discoveryEnabled: false"]
    C["peoplebank-common<br/>ConfigMap key +<br/>serviceAccountName"]
    P -->|depends on| D
    P -->|depends on| S
    P -->|depends on| O
    D -->|include| C
    S -->|include| C
    classDef violet fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef cyan fill:#0891B2,stroke:#0891B2,color:#fff
    classDef green fill:#059669,stroke:#059669,color:#fff
    classDef amber fill:#D97706,stroke:#D97706,color:#fff
    classDef blue fill:#2563EB,stroke:#2563EB,color:#fff
    class P violet
    class D amber
    class S cyan
    class O blue
    class C green
```

---

## 3. 🧱 Library Chart Changes

### The ConfigMap key

`_configmap.tpl` swaps one line. The Eureka URL goes out. The discovery server URL comes in:

```yaml
data:
  SPRING_PROFILES_ACTIVE: {{ .Values.global.springProfilesActive | quote }}
  SPRING_CONFIG_IMPORT: {{ .Values.global.springConfigImport | quote }}
  SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL: {{ .Values.global.discoveryServerUrl | quote }}
  # ... the other keys do not change
```

Spring Boot maps the environment variable to a property. `SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL` becomes `spring.cloud.kubernetes.discovery.discovery-server-url`. The discovery client reads it to find the discovery server.

### The environment variable

In `_deployment.tpl`, the Eureka block becomes a discovery block. A service gets the variable only when its flag is `true`:

```yaml
            {{- if .Values.discoveryEnabled }}
            - name: SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL
            {{- end }}
```

### The optional ServiceAccount

A new block sits under the pod `spec:`, just above `containers:`:

```yaml
    spec:
      {{- /* Only the discovery server sets one: its ServiceAccount may read the Kubernetes API. */}}
      {{- with .Values.serviceAccountName }}
      serviceAccountName: {{ . }}
      {{- end }}
      containers:
```

`with` works like an `if`:

| `serviceAccountName` in values | Result |
|---|---|
| Set (discoveryserver only) | The line `serviceAccountName: spring-cloud-kubernetes-discoveryserver` is rendered. Inside the block, `.` is the value |
| Not set (all other charts) | The block is skipped. The pod uses the namespace's `default` ServiceAccount |

So one shared template serves both cases. No other chart needs to change for it.

---

## 4. 🔧 Service Chart Changes

Each service chart gets the same small change. Here is accounts, the only one with an extra change:

```yaml
# Two pods (part 14, like the course) to show that the Kubernetes Service spreads the calls.
# Each pod has its own in-memory H2 database, so data created on one pod is not on the other.
replicaCount: 2

image:
  repository: vikas9dev/accounts
  tag: s17
  pullPolicy: Always

# Which shared ConfigMap values this service gets as environment variables.
profileEnabled: true
configImportEnabled: true
discoveryEnabled: true
jwkEnabled: false
redisEnabled: false
kafkaEnabled: true
otelEnabled: true
```

| Chart | `appVersion` / `image.tag` | `discoveryEnabled` | Why |
|---|---|---|---|
| accounts | `s17` | `true` | Calls loans and cards with `lb://` (asks the discovery server for pods) |
| loans | `s17` | `true` | Uses the discovery client |
| cards | `s17` | `true` | Uses the discovery client |
| gatewayserver | `s17` | `true` | Uses the discovery client (`spring.cloud.kubernetes.discovery.enabled: true`) |
| configserver | `s17` | `false` | Needs no discovery |
| message | `s17` | `false` | Talks only to Kafka |

> ⚠️ **H2 is in memory, one database per pod.** With two accounts pods, a customer created on pod A does not exist on pod B. The demo uses this on purpose: the response tells you which pod answered.

---

## 5. 🆕 The New discoveryserver Chart

```text
helm/peoplebank-services/discoveryserver/
├── .helmignore
├── Chart.yaml
├── values.yaml
└── templates/
    ├── deployment.yaml      # {{ include "peoplebank.deployment" . }}
    ├── service.yaml         # {{ include "peoplebank.service" . }}
    └── rbac.yaml            # new: ServiceAccount, Role, RoleBinding
```

### Chart.yaml

```yaml
apiVersion: v2
name: discoveryserver
description: "Spring Cloud Kubernetes discovery server: a service registry that reads the Kubernetes API"
type: application
version: 0.1.0
# The upstream image tag (image.tag in values.yaml), not one of our sNN tags.
appVersion: "3.1.0"

dependencies:
  - name: peoplebank-common
    version: 0.1.0
    repository: "file://../../peoplebank-common"
```

`appVersion` is `3.1.0`, not `s17`. This chart runs a ready-made image from the Spring Cloud Kubernetes team. The version must match that image tag.

### values.yaml (comments shortened)

```yaml
deploymentName: spring-cloud-kubernetes-discoveryserver-deployment
serviceName: spring-cloud-kubernetes-discoveryserver
appLabel: spring-cloud-kubernetes-discoveryserver
serviceAccountName: spring-cloud-kubernetes-discoveryserver

replicaCount: 1

image:
  repository: springcloud/spring-cloud-kubernetes-discoveryserver
  tag: 3.1.0
  # A fixed release tag that never changes, so the local copy is enough.
  pullPolicy: IfNotPresent

containerPort: 8761

service:
  port: 80
  targetPort: 8761

# Upstream image: none of the PeopleBank environment variables apply to it.
profileEnabled: false
configImportEnabled: false
discoveryEnabled: false
jwkEnabled: false
redisEnabled: false
kafkaEnabled: false
otelEnabled: false
```

| Value | Why |
|---|---|
| No `springApplicationName` | It is not one of our apps. The image has its own name |
| `serviceAccountName` | Turns on the `with` block in `_deployment.tpl` |
| `pullPolicy: IfNotPresent` | `3.1.0` never changes. Our `s17` images use `Always`, because the tag is rebuilt |
| `service.port: 80` → `targetPort: 8761` | Other pods call port 80. The container listens on 8761 |
| No `service.type` | `ClusterIP`. Only pods inside the cluster can reach it |
| All flags `false` | It needs no config server, no Kafka, no OTLP (OpenTelemetry Protocol) |
| `containerPort: 8761` | Also turns on the three probes on `/actuator/health/...` at 8761 |

**No Java project.** There is no `discoveryserver/` folder and no Jib build in this repo. The image comes from Docker Hub.

---

## 6. 🔐 RBAC — Why the Discovery Server Needs a ServiceAccount

RBAC (Role-Based Access Control) decides who may do what in the Kubernetes API.

By default, a pod runs as the `default` ServiceAccount of its namespace. That account may not read Pods or Services. The discovery server **must** read them. Without extra rights, the API answers `403 Forbidden`.

`templates/rbac.yaml` creates three objects:

```yaml
apiVersion: v1
kind: ServiceAccount
metadata:
  name: {{ .Values.serviceAccountName }}
  namespace: {{ .Values.global.namespace }}
---
apiVersion: rbac.authorization.k8s.io/v1
kind: Role
metadata:
  name: namespace-reader
  namespace: {{ .Values.global.namespace }}
rules:
  - apiGroups: ["", "extensions", "apps"]
    resources: ["pods", "services", "endpoints"]
    verbs: ["get", "list", "watch"]
---
apiVersion: rbac.authorization.k8s.io/v1
kind: RoleBinding
metadata:
  name: {{ .Values.serviceAccountName }}:view
  namespace: {{ .Values.global.namespace }}
roleRef:
  kind: Role
  apiGroup: rbac.authorization.k8s.io
  name: namespace-reader
subjects:
  - kind: ServiceAccount
    name: {{ .Values.serviceAccountName }}
    namespace: {{ .Values.global.namespace }}
```

(The real file also has the labels and the same "`global` is not set" `fail` check as the library templates.)

| Object | Job |
|---|---|
| ServiceAccount `spring-cloud-kubernetes-discoveryserver` | An identity for the discovery server pod |
| Role `namespace-reader` | The rights: **read only** (`get`, `list`, `watch`) on `pods`, `services`, `endpoints`, in this namespace |
| RoleBinding `spring-cloud-kubernetes-discoveryserver:view` | Gives the Role to the ServiceAccount |

```mermaid
flowchart LR
    Pod["discovery server pod<br/>serviceAccountName"]
    SA["ServiceAccount"]
    RB["RoleBinding<br/>...:view"]
    R["Role namespace-reader<br/>get, list, watch"]
    API["Kubernetes API<br/>pods, services, endpoints"]
    Pod -->|runs as| SA
    RB -->|subject| SA
    RB -->|roleRef| R
    R -->|allows read of| API
    classDef violet fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef cyan fill:#0891B2,stroke:#0891B2,color:#fff
    classDef green fill:#059669,stroke:#059669,color:#fff
    classDef amber fill:#D97706,stroke:#D97706,color:#fff
    class Pod cyan
    class SA violet
    class RB amber
    class R green
    class API violet
```

Points to note:

- A **Role** works in one namespace. A **ClusterRole** works in the whole cluster. Read-only rights in one namespace are enough here.
- `watch` lets the server get a stream of changes. It does not need to ask again and again.
- `""` is the core API group (pods, services, endpoints live there). `extensions` and `apps` come from the upstream manifest.
- Only the discovery server gets these rights. accounts and the others keep the `default` ServiceAccount. They ask the discovery server over HTTP, not the Kubernetes API.

To check the rights after install, you can ask Kubernetes directly:

```bash
kubectl auth can-i list pods -n peoplebank \
  --as=system:serviceaccount:peoplebank:spring-cloud-kubernetes-discoveryserver
```

The answer should be `yes`. For `delete pods` it should be `no`.

---

## 7. ☂️ Platform Chart Changes

### Chart.yaml

The dependency list swaps one entry:

```yaml
  - name: discoveryserver
    version: 0.1.0
    repository: "file://../peoplebank-services/discoveryserver"
```

`appVersion` is now `"s17"`.

### values.yaml

`global.eurekaServiceUrl` is replaced by:

```yaml
global:
  # Host = the discoveryserver chart's serviceName, port = its Service port (80).
  discoveryServerUrl: "http://spring-cloud-kubernetes-discoveryserver:80"
```

The URL is built from two values of the discoveryserver chart:

| Part of the URL | Comes from |
|---|---|
| `spring-cloud-kubernetes-discoveryserver` | `serviceName` (the Service name is its DNS (Domain Name System) name inside the namespace) |
| `80` | `service.port` |

If you rename the Service or change its port, change this URL too.

### The overlays

`values/values-qa.yaml` and `values/values-prod.yaml` set only the namespace, the Spring profile and (prod) the replica counts. They never held the Eureka URL. So they need no change: they inherit `global.discoveryServerUrl` from the base `values.yaml`.

### What one install creates now

| Before (part 13) | After (part 14) |
|---|---|
| eurekaserver: Deployment + Service (2) | discoveryserver: Deployment + Service + ServiceAccount + Role + RoleBinding (5) |
| 24 objects in total | **27 objects** in total |

---

## 8. 🔨 Build and Install

### Build the dependencies again

The platform chart packs a copy of each service chart. Every service chart changed, and one is new. So rebuild all of them, service charts first:

```bash
cd helm
for d in peoplebank-services/*/ peoplebank-platform; do
  (cd "$d" && helm dependency build .)
done
```

After the build, `peoplebank-platform/charts/` has `discoveryserver-0.1.0.tgz` and no `eurekaserver-0.1.0.tgz`. If an old `eurekaserver` package is still there, delete it.

### Remove the old stack

The part 13 release uses the same names and host ports. Remove it first:

```bash
helm uninstall peoplebank
```

### Install

```bash
cd helm/peoplebank-platform
helm template peoplebank . --show-only charts/discoveryserver/templates/rbac.yaml
helm install peoplebank .
kubectl get pods -n peoplebank -w
```

| Command | What it does |
|---|---|
| `helm template ... --show-only ...` | Renders only the RBAC file on your machine. No cluster needed. Good for a quick check |
| `helm install peoplebank .` | Installs the whole stack. Release `peoplebank`, chart in the current folder (`.`) |
| `kubectl get pods -n peoplebank -w` | Watches the pods start. The lecture uses k9s for the same view |

The lecture starts from an empty cluster. It runs the same `helm install` with the release name and `.` from the platform folder.

---

## 9. ⏳ Demo — Pods and Restarts

In the lecture, all pods run after about **five minutes**. accounts shows **two** pods.

| Pod | Restarts in the lecture |
|---|---|
| accounts | 6 |
| cards | 5 |
| gatewayserver | 5 |
| loans | 5 |

The reason is the same as in part 13. These services need the config server. Until it is up, their start fails. Kubernetes restarts the pod again and again, until it starts. The time depends on your laptop.

If one pod still does not start after about 10 minutes, delete it. The lecture uses `Ctrl + D` in k9s. With `kubectl`:

```bash
kubectl delete pod <pod-name> -n peoplebank
```

The Deployment sees one pod missing and creates a new one. This is Kubernetes **self-healing**.

### Set up Keycloak again

Keycloak has no volume, so a new install starts empty. (Kubernetes has persistent volumes for this, but the course leaves them to the DevOps team.) Create the client and roles again, like in note 04 of part 13:

1. Admin console at `http://localhost:7080` (admin / admin).
2. **Realm roles** → create `ACCOUNTS`, `LOANS` and `CARDS`.
3. **Clients** → create `peoplebank-callcenter-cc`. Turn on **Client authentication**. Keep only **Service accounts roles**. Save.
4. **Service accounts roles** → **Assign role** → pick the three realm roles.
5. Copy the client secret. In Postman, paste it into the `cc-client-secret` variable (it replaces `<client-secret>` from the last install).

> 💡 **Faster: run the setup script.** From the repo root (Git Bash on Windows):
>
> ```bash
> ./helm/keycloak-setup.sh
> ```
>
> It does steps 2–4 for you, plus the authorization code client `peoplebank-callcenter-ac` and the user `priya` from part 09. It skips anything that already exists, and prints the new `cc-client-secret` and `ac-client-secret` for Postman. It replaces `docker-compose/keycloak-setup.sh`, which part 14 removed with the rest of `docker-compose/`.

---

## 10. ⚖️ Demo — Load Balancing Across Two accounts Pods

All calls go through the gateway at `http://localhost:8072`, with the mobile number `1234567890`.

| Step | Request | Token? | Result in the lecture |
|---|---|---|---|
| 1 | Accounts create | Yes, new client-credentials token | Created. It landed on **one** of the two accounts pods |
| 2 | Cards create | Yes | Created |
| 3 | Loans create | Yes | Created |
| 4 | `GET /peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=1234567890` | No. GET calls are open | `404 NOT_FOUND` |
| 5 | The same GET again | No | `404` again |
| 6 | The same GET from a browser | No | `404` again |
| 7 | Wait a few minutes, send the GET again | No | **Success.** The customer details come back |

### Why 404?

The create went to pod A. Pod A's H2 database has the customer. The GET went to pod B. Pod B's database is empty, so accounts answers `404`. A later GET reached pod A and worked.

That result shows both things the lecture wanted to prove:

- **Discovery works.** The gateway reached accounts by its Service name, with no Eureka.
- **Load balancing works.** Requests reach **both** pods.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant PM as Postman
    participant GW as gatewayserver
    participant SVC as Service accounts:8080
    participant A as accounts pod A
    participant B as accounts pod B
    rect rgba(5,150,105,0.25)
        PM->>GW: POST /peoplebank/accounts/api/create
        GW->>SVC: http://accounts:8080/api/create
        SVC->>A: picks pod A
        A-->>PM: 201 (customer saved in pod A's H2)
    end
    rect rgba(220,38,38,0.25)
        PM->>GW: GET .../fetchCustomerDetails
        GW->>SVC: http://accounts:8080/...
        SVC->>B: picks pod B
        B-->>PM: 404 (pod B's H2 is empty)
    end
    Note over PM,B: a few minutes later
    rect rgba(5,150,105,0.25)
        PM->>GW: GET .../fetchCustomerDetails
        GW->>SVC: http://accounts:8080/...
        SVC->>A: picks pod A
        A-->>PM: 200 with customer details
    end
```

### Which part is server-side?

Be exact here. Only the **gateway → accounts** hop in this demo is server-side.

| Hop | URI | Who picks the pod |
|---|---|---|
| gateway → accounts, loans, cards | `http://accounts:8080`, `http://loans:8090`, `http://cards:9000` | The Kubernetes Service (server-side) |
| accounts → loans, cards (inside `fetchCustomerDetails`) | `lb://loans`, `lb://cards` | Spring Cloud LoadBalancer **inside accounts**. It gets the pod list from the discovery server (client-side) |

So step 7 also uses client-side load balancing, for the loans and cards data. loans and cards run one pod each, so the choice is easy there.

---

## 11. 🔁 Why the Same Pod Answers Again and Again

The lecture says Kubernetes keeps a "sticky session": the same client and IP go to the same pod. That needs a closer look.

| Fact | Detail |
|---|---|
| Our accounts Service sets no `sessionAffinity` | So it is `None`, the Kubernetes default. There is no sticky session by client IP |
| accounts never sees Postman or the browser | Every request comes from the **gateway pod**. So "a different client" (the browser) changes nothing |

The most likely reason is **connection reuse**:

1. kube-proxy picks a pod when a **new TCP (Transmission Control Protocol) connection** opens, not for each HTTP request.
2. The gateway's HTTP client keeps connections open and reuses them.
3. So many requests in a row travel on the same connection, to the same pod.
4. After the connection sits idle for a while, it closes. The next request opens a new one, and kube-proxy may pick the other pod.

This matches the lecture: repeated `404`s, then success after a wait of a few minutes.

> ⚠️ **Server-side load balancing is per connection, not per request.** With long-lived connections, the load on the pods can be uneven. This is one reason teams with heavy traffic between services use a service mesh or client-side load balancing.

---

## 12. ✅ Pros and Cons of Server-Side Discovery

| Pros | Cons |
|---|---|
| No Eureka server to build, run and keep up to date | **No control over load balancing.** Kubernetes picks the pod |
| Services do not register at start-up | No retry on another instance, no custom rule (zone, weight) in the gateway |
| No heartbeats from every instance | Works only inside Kubernetes |
| The discovery server tracks running pods from the Kubernetes API | The discovery server needs RBAC rights |

The lecture's advice:

- Want less to run and maintain? Use **Kubernetes server-side discovery**.
- Need control over load balancing? Use **client-side load balancing** with Spring Cloud LoadBalancer and Eureka. See [Service Discovery Concepts](../../05_service_communication/08_service_discovery_and_registration/01_Service_Discovery_Concepts.md) and [Eureka Server and Clients](../../05_service_communication/08_service_discovery_and_registration/02_Eureka_Server_and_Clients.md).

---

## 13. ⚖️ Course vs Repo

| Topic | Course | This repo |
|---|---|---|
| Chart names | Course-brand names | `peoplebank-common`, `peoplebank-services/*`, `peoplebank-platform`. Release and namespace `peoplebank` |
| Overlay files (`values/`) | "Very similar changes" | No change needed. They never held the Eureka URL, so they inherit `global.discoveryServerUrl` |
| discoveryserver image pull | Not covered | `pullPolicy: IfNotPresent` (fixed upstream tag). Our `s17` images use `Always` |
| discoveryserver Service | Port 80 → 8761 | The same. `ClusterIP`. The old eurekaserver was `LoadBalancer` on 8070; there is no dashboard URL now |
| RBAC template | `rbac` template with ServiceAccount, Role, RoleBinding | The same objects, plus labels and the `global` check |
| Stuck pod | `Ctrl + D` in k9s | `kubectl delete pod <pod-name> -n peoplebank` also works |
| Keycloak client | The course's own client name | `peoplebank-callcenter-cc`; roles `ACCOUNTS`, `LOANS`, `CARDS`; Postman variable `cc-client-secret` |
| Same pod again and again | Explained as a sticky session by client and IP | No `sessionAffinity` is set. The likely cause is reuse of the gateway's connections (section 11) |
| `docker-compose/`, `kubernetes/`, `eurekaserver/` | Removed | Removed. They stay on the part 03–13 branches |
| Postman "Eureka Server" folder | — | Kept, marked for parts 05–13 only |
| External config repo | — | Still has an unused `eureka:` block for the gateway. It does no harm |
| Check status | Shown working in the lectures | `mvn clean verify` passes for all 6 services. Helm checked statically only (27 objects). Not yet run with real Helm or on a cluster |

---

## 14. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| discoveryserver chart | Ready-made image `springcloud/spring-cloud-kubernetes-discoveryserver:3.1.0`. Service port 80 → container 8761, `ClusterIP` |
| RBAC | ServiceAccount + Role `namespace-reader` (`get`, `list`, `watch` on pods, services, endpoints) + RoleBinding. Without it: `403 Forbidden` |
| `with .Values.serviceAccountName` | Renders `serviceAccountName` only for the discovery server. Other pods keep `default` |
| ConfigMap key | `SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL` = `http://spring-cloud-kubernetes-discoveryserver:80` |
| Flag | `discoveryEnabled` replaces `eurekaEnabled`. `true` for accounts, loans, cards, gateway |
| Platform | Dependency `discoveryserver` replaces `eurekaserver`. 27 objects per install |
| accounts | 2 replicas. Each has its own H2, so a `404` shows which pod answered |
| Demo | Create, then GET gives `404` (other pod), later `200`. Discovery and load balancing both work |
| Server-side vs client-side | gateway → `http://accounts:8080` is server-side. accounts → `lb://loans` is still client-side |
| Same pod repeats | Kubernetes balances per TCP connection. Reused connections stick to one pod |
| Trade-off | Less to run, but no control over load balancing |

> 🎯 **Interview Tip:** "On Kubernetes we replaced Eureka with the Spring Cloud Kubernetes discovery server. It has no registry of its own: it reads pods, services and endpoints from the Kubernetes API, so it runs under its own ServiceAccount with a read-only Role. Services no longer register or send heartbeats. The gateway routes to the Kubernetes Service name, like `http://accounts:8080`, and the Service spreads calls over the pods. That is server-side load balancing. Note that kube-proxy picks a pod per TCP connection, so reused connections can stick to one pod. The cost is control: if we need retries or custom load-balancing rules, client-side load balancing with Spring Cloud LoadBalancer is the better fit."
