# Deploying Infrastructure and Microservices

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Local Cluster, First Objects, ConfigMaps and Secrets](02_Local_Cluster_First_Objects_ConfigMaps_and_Secrets.md)  
> ➡️ Next: [k9s, Self-Healing and Rollouts](04_k9s_Self_Healing_and_Rollouts.md)

> 💡 **The repo has all this code.** The manifests are `kubernetes/03_redis.yml` to `kubernetes/13_gateway.yml`. No service code changed in this part. The images stay `vikas9dev/<service>:s14`. These manifests were checked by reading them (YAML parses, every key, label, port and probe matches), but this repo has **not** run them on a cluster yet. The demo results below are what the lecture shows.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Deployment — Run Redis](#2--deployment--run-redis)
3. [Resources and Probes](#3--resources-and-probes)
4. [Service — A Stable Name for Redis](#4--service--a-stable-name-for-redis)
5. [Demo — Apply Redis and Look Around](#5--demo--apply-redis-and-look-around)
6. [Grafana LGTM — Named Ports and the Startup Probe](#6--grafana-lgtm--named-ports-and-the-startup-probe)
7. [Kafka — Recreate Strategy and env](#7--kafka--recreate-strategy-and-env)
8. [Keycloak — Secrets as Environment Variables](#8--keycloak--secrets-as-environment-variables)
9. [Demo — Apply the Three and Watch](#9--demo--apply-the-three-and-watch)
10. [The Spring Boot Services](#10--the-spring-boot-services)
11. [message and the Gateway](#11--message-and-the-gateway)
12. [Demo — Deploy in Order and Test](#12--demo--deploy-in-order-and-test)
13. [Course vs Repo](#13--course-vs-repo)
14. [Key Takeaways](#14--key-takeaways)

---

## 1. 🧭 Where We Are

Note 2 created three objects in the `peoplebank` namespace: the namespace itself, `peoplebank-configmap` and `peoplebank-secrets`. None of them **runs** anything. They only store data.

This note runs the whole PeopleBank stack on Kubernetes (K8s):

| Step | Files | What runs |
|---|---|---|
| 1 | `03_redis.yml` | Redis, for the gateway's rate limiter |
| 2 | `04_grafana-lgtm.yml`, `05_kafka.yml`, `06_keycloak.yml` | Observability, event broker, authorization server |
| 3 | `07_configserver.yml`, `08_eurekaserver.yml` | Config server and Eureka |
| 4 | `09_accounts.yml` … `12_message.yml` | accounts, loans, cards, message |
| 5 | `13_gateway.yml` | The gateway, the only way in |

Redis comes first because it is simple. It is one ready-made image with no config to load and no other component to wait for. Everything you learn with Redis applies to every later file.

> 💡 The lecture says it clearly: in real companies a microservice developer usually does **not** write these files. A DevOps (Development and Operations) team does. You still need to **read** them. Then you can ask good questions when your service breaks on the cluster. Do not memorize the YAML (YAML Ain't Markup Language). Learn what each part is for.

---

## 2. 📦 Deployment — Run Redis

### Why not a plain pod?

Containers run inside **pods**. You can create a pod directly, but real projects almost never do. A pod on its own has nobody looking after it:

- If it crashes, nobody restarts it.
- If its node fails, the pod is gone.
- It gets no rollout, no rollback, no self-healing and no scaling.

So we use a higher-level object: the **Deployment**. You tell it "I want N copies of a pod with this image". It keeps that true all the time. This is the **desired state** idea from note 1: the Deployment holds the desired state, and the controller manager makes the actual state match it.

### The Deployment manifest

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: redis-deployment
  namespace: peoplebank
  labels:
    app: redis
    app.kubernetes.io/name: redis
    app.kubernetes.io/part-of: peoplebank
spec:
  replicas: 1
  selector:
    matchLabels:
      app: redis
  template:
    metadata:
      labels:
        app: redis
        app.kubernetes.io/name: redis
        app.kubernetes.io/part-of: peoplebank
    spec:
      containers:
        - name: redis
          image: redis:8
          ports:
            - name: redis
              containerPort: 6379
```

| Field | Meaning |
|---|---|
| `apiVersion: apps/v1` | Deployment is in the `apps` API (Application Programming Interface) group. Namespace, ConfigMap and Secret are in the core group, so they use plain `v1`. Format: `group/version`. |
| `metadata.labels` | `app: redis` (short label), `app.kubernetes.io/name` (recommended label), `app.kubernetes.io/part-of: peoplebank` (finds all our objects) |
| `spec` | The **specification**: the desired state. Namespace, ConfigMap and Secret had no `spec` because they only store data. |
| `replicas: 1` | Keep one copy of the pod running. Change it to `3` for three copies. |
| `selector.matchLabels` | Which pods this Deployment owns: the ones with `app: redis` |
| `template` | The blueprint for every pod it creates. It has its own `metadata` and `spec`, because a pod is an object too. |
| `containers` | A list (the `-` marks an item), because a pod can hold more than one container, for example a sidecar |
| `containerPort: 6379` | Mostly documentation. It does not open or block any port. Still good practice. |

### Labels connect everything

The selector is the Deployment's "class list". In a crowded hall, a teacher uses the list to find their own students. The pods get the label from the template.

> ⚠️ **Golden rule:** the labels in `selector.matchLabels` must match the labels in `template.metadata.labels`. If they do not match, Kubernetes rejects the manifest.

```mermaid
flowchart LR
    D["Deployment<br/>redis-deployment"]:::violet --> RS["ReplicaSet<br/>(created for you)"]:::cyan
    RS --> P["Pod<br/>label app: redis"]:::green
    S["Service redis<br/>selector app: redis"]:::amber -.->|"finds by label"| P
    classDef violet fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef cyan fill:#0891B2,stroke:#0891B2,color:#fff
    classDef green fill:#059669,stroke:#059669,color:#fff
    classDef amber fill:#D97706,stroke:#D97706,color:#fff
```

---

## 3. ⚖️ Resources and Probes

The same Redis container continues with two more blocks:

```yaml
          resources:
            requests:
              cpu: 100m
              memory: 64Mi
            limits:
              cpu: 250m
              memory: 256Mi
          readinessProbe:
            tcpSocket:
              port: 6379
            periodSeconds: 10
          livenessProbe:
            tcpSocket:
              port: 6379
            initialDelaySeconds: 10
            periodSeconds: 15
```

### Resources: requests and limits

| Part | Meaning | Who uses it |
|---|---|---|
| `requests` | The **minimum** the container needs | The **scheduler**, to pick a node with enough free capacity |
| `limits` | The **maximum** the container may use | The node, while the container runs |

Units:

- **CPU (Central Processing Unit):** `m` = millicores. One core = `1000m`. So `100m` is one tenth of a core, `250m` is one quarter, and `"1"` is one full core.
- **Memory:** `Mi` = mebibyte, close to a megabyte. `64Mi` ≈ 64 MB.

What happens over the limit:

| Over the limit on | Result |
|---|---|
| CPU | Kubernetes **slows** the container down |
| Memory (continuously) | Kubernetes **kills** the container and restarts it |

Hotel analogy: the request is the room you are sure to get. The limit is the most space you may take. You cannot spread into the next room.

### Probes: regular health checks

The **kubelet** (the agent on every worker node) runs the probes. Redis has no HTTP (HyperText Transfer Protocol) endpoint, so these probes use `tcpSocket`: they only check that port 6379 accepts a connection.

| Probe | Question | If it fails |
|---|---|---|
| `readinessProbe` | Is the container ready to take traffic? | No restart. The pod is taken **out of service** until it passes again. |
| `livenessProbe` | Is the container still alive? | Kubernetes **restarts** the container |

- `periodSeconds` = how often the check runs (10 s and 15 s here).
- `initialDelaySeconds: 10` = wait 10 s after start before the first liveness check.

Restaurant analogy: readiness asks the kitchen "can we take orders?" If not, customers wait. Liveness asks "is the chef still standing?" If not, you bring a new chef.

---

## 4. 🔌 Service — A Stable Name for Redis

### The `---` separator

In YAML, three dashes separate one document from the next. So `03_redis.yml` holds **two** manifests: the Deployment above the dashes, the Service below. They live in one file because they always go together: the Deployment runs Redis, the Service makes it reachable.

> 💡 You could put every manifest in one file with `---` between them. The course keeps one file per component because it is easier to maintain.

### Why a Service?

Every pod gets its own IP (Internet Protocol) address. But pods do not live forever. When Kubernetes replaces a pod, or moves it to another node, the new pod gets a **new** IP. The gateway needs to reach Redis. It cannot follow a changing IP.

A **Service** gives a group of pods one **stable name** and one **stable IP**. Pods come and go, the Service stays. Think of a customer care number: the agents behind it change every day, but you always dial the same number. If a Service has many pods behind it, it also **spreads the traffic** across them. This is the server-side load balancing that note 1 mentioned.

```yaml
apiVersion: v1
kind: Service
metadata:
  name: redis
  namespace: peoplebank
  labels:
    app: redis
    app.kubernetes.io/name: redis
    app.kubernetes.io/part-of: peoplebank
spec:
  selector:
    app: redis
  type: ClusterIP
  ports:
    - name: redis
      protocol: TCP
      port: 6379
      targetPort: 6379
```

| Field | Meaning |
|---|---|
| `kind: Service`, `apiVersion: v1` | A core object |
| `metadata.name: redis` | **Becomes the DNS (Domain Name System) name** inside the cluster. The ConfigMap has `REDIS_HOST: "redis"` for this reason. The same is true for `configserver`, `eurekaserver`, `kafka`, `keycloak` and `grafana-lgtm`. |
| `selector: app: redis` | Send traffic to pods with this label: the pods of our Deployment |
| `type: ClusterIP` | Reachable **only from inside** the cluster. Right for Redis: only the gateway uses it. |
| `protocol: TCP` | Redis talks over TCP (Transmission Control Protocol) |
| `port: 6379` | The port the **Service** listens on. Clients connect here. Similar to the host port in Docker Compose. |
| `targetPort: 6379` | The **container** port the Service forwards to. Must equal the `containerPort`. |

> 💡 `port` and `targetPort` are often the same, but they do not have to be. Keycloak (section 8) is the example where they differ.

---

## 5. 🧪 Demo — Apply Redis and Look Around

Run from the repo root:

```bash
kubectl apply -f kubernetes/03_redis.yml
```

The output has two lines: `deployment.apps/redis-deployment created` and `service/redis created`. One file, two objects, thanks to `---`.

| Command | What the lecture shows |
|---|---|
| `kubectl get deployments -n peoplebank` | `READY 1/1` (one pod ready of one asked), `UP-TO-DATE` (pods on the latest template), `AVAILABLE` (pods ready for traffic). `0/1` for a few seconds is normal while the image downloads. |
| `kubectl get replicasets -n peoplebank` | A ReplicaSet you never created. The Deployment made it. |
| `kubectl get pods -n peoplebank` | Pod name like `redis-deployment-<rs-hash>-<pod-id>`. `STATUS Running`, `READY 1/1` (readiness passed), `RESTARTS 0` (goes up if liveness fails). |
| `kubectl get pods -n peoplebank -o wide` | Extra columns: `NODE` (picked by the scheduler, from the resource requests) and `IP` (the pod IP, which changes when the pod is replaced) |
| `kubectl describe pod <pod-name> -n peoplebank` | The **Events** section at the bottom: Scheduled → Pulled → Created → Started. Look here first when a pod has a problem. |
| `kubectl logs <pod-name> -n peoplebank` | Redis start-up logs, ending with "Ready to accept connections" |
| `kubectl get services -n peoplebank` | Service `redis`, type `ClusterIP`, a stable cluster IP, port `6379/TCP` |
| `kubectl describe service redis -n peoplebank` | The **Endpoints** field shows the pod IP and port 6379. The Service found the pod by its label. |

The ownership chain:

- The **Deployment** manages the ReplicaSet. It handles rollouts of new versions.
- The **ReplicaSet** manages the pods. Its only job is to keep the right number running.
- You rarely touch ReplicaSets yourself.

Talk to Redis inside the cluster. `deploy/redis-deployment` lets kubectl pick a pod, so you do not type the long pod name. Everything after `--` runs inside the container:

```bash
kubectl exec -it deploy/redis-deployment -n peoplebank -- redis-cli ping
```

Redis answers `PONG`.

Find all our objects with one label:

```bash
kubectl get all -n peoplebank -l app.kubernetes.io/part-of=peoplebank
```

Right now this lists only the Redis Deployment, ReplicaSet, pod and Service. The lecture also shows the same objects in Docker Desktop's Kubernetes view (select the namespace first).

> 💡 Redis is ClusterIP, so you cannot reach it from your machine. For a quick look, the file's comment gives a port-forward: `kubectl port-forward -n peoplebank svc/redis 6379:6379`.

---

## 6. 📊 Grafana LGTM — Named Ports and the Startup Probe

Grafana LGTM is our all-in-one observability image: an OpenTelemetry Collector, Loki (logs), Tempo (traces), Prometheus (metrics) and Grafana (dashboards). The file follows the Redis pattern. Only the new parts are shown.

```yaml
          image: grafana/otel-lgtm:0.43.0
          ports:
            - name: ui
              containerPort: 3000
            - name: otlp-grpc
              containerPort: 4317
            - name: otlp-http
              containerPort: 4318
          resources:
            requests:
              cpu: 250m
              memory: 512Mi
            limits:
              cpu: "1"
              memory: 1536Mi
          startupProbe:
            httpGet:
              path: /api/health
              port: 3000
            failureThreshold: 30
            periodSeconds: 5
```

### New thing 1: named ports

Three ports, each with a name. `4318` is where the services send OTLP (OpenTelemetry Protocol) data over HTTP. The ConfigMap's `OTLP_*_ENDPOINT` values point to `http://grafana-lgtm:4318/...`.

Why name a port?

1. With many ports, the name says what each one is for.
2. Other fields can use the **name** instead of the number. Keycloak does this in its probes.

### New thing 2: `httpGet` probes

Redis only checked that a port was open. Here the kubelet calls `GET /api/health` on port 3000, Grafana's health API. A success response passes. An error or no answer fails. An open port only says "the app is listening". A health endpoint says "the app works".

### New thing 3: the startup probe

Grafana LGTM starts several tools in one container, so start-up is slow. With only a liveness probe, this loop can happen:

1. The app is still starting and does not answer.
2. Liveness fails, Kubernetes restarts the container.
3. It starts again, is still slow, and is restarted again. It never finishes.

`initialDelaySeconds` helps only if you know the start time. It may be 20 s on one laptop and 90 s on another. The **startup probe** fixes this:

- While it runs, the readiness and liveness probes are **paused**.
- `periodSeconds: 5` × `failureThreshold: 30` = up to **150 seconds** to start.
- If the app is up at 20 s, the probe passes at 20 s. Then readiness and liveness take over.

It is like a probation period for a new employee.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant K as kubelet
    participant C as Container
    rect rgba(220,38,38,0.25)
        loop every 5 s, up to 30 tries
            K->>C: startupProbe GET /api/health
            C-->>K: no answer (still starting)
        end
    end
    rect rgba(5,150,105,0.25)
        K->>C: startupProbe GET /api/health
        C-->>K: 200 OK
        Note over K,C: startup probe done
    end
    rect rgba(37,99,235,0.25)
        K->>C: readinessProbe every 10 s
        K->>C: livenessProbe every 15 s
    end
```

### The Service is a LoadBalancer

The `grafana-lgtm` Service has `type: LoadBalancer` and the same three named ports (3000, 4317, 4318), each with `port` = `targetPort`.

We want to open the Grafana UI (User Interface) in a browser, which is **outside** the cluster. ClusterIP cannot do that. A **LoadBalancer** Service can:

- In a cloud like AWS (Amazon Web Services) or Google Cloud, it creates a real cloud load balancer with its own public address.
- On the local Docker Desktop cluster, Docker Desktop handles it, and you reach it from your laptop.

A LoadBalancer exposes **every** port in the Service, so the OTLP ports are open too. The repo comment notes one benefit: a service started from your IDE (Integrated Development Environment) can still send data to `localhost:4318`.

> ⚠️ There is no volume here. Docker Compose had `grafana-lgtm-data`. On Kubernetes all logs, traces and metrics are lost when the pod restarts.

---

## 7. 📨 Kafka — Recreate Strategy and env

`05_kafka.yml` runs one Kafka broker in KRaft mode (no ZooKeeper). Three new things.

### New thing 1: `strategy: Recreate`

```yaml
spec:
  replicas: 1
  strategy:
    type: Recreate
```

The strategy says how the Deployment replaces pods during an update, for example a new image version.

| Strategy | How it works | Fits |
|---|---|---|
| `RollingUpdate` (default) | Start the new pod first, then remove the old one. Both run for a short time. Zero downtime. | Our microservices |
| `Recreate` | Stop the old pod completely, **then** start the new one. Short downtime. | A single Kafka node |

Why not rolling for Kafka? The lecture says two pods with the same fixed node ID would conflict. The repo comment adds the effect: for a short time, two separate one-broker "clusters" would sit behind the same `kafka` Service.

### New thing 2: `env` and `enableServiceLinks`

```yaml
    spec:
      enableServiceLinks: false
      containers:
        - name: kafka
          image: apache/kafka:4.3.1
          ports:
            - name: broker
              containerPort: 9092
          env:
            - name: KAFKA_NODE_ID
              value: "1"
            - name: KAFKA_PROCESS_ROLES
              value: "broker,controller"
            - name: KAFKA_LISTENERS
              value: "PLAINTEXT://:9092,CONTROLLER://:9093"
            - name: KAFKA_ADVERTISED_LISTENERS
              value: "PLAINTEXT://kafka:9092"
            # ... the rest are the single-node settings from Docker Compose
```

- `env` passes environment variables straight to the container, like `environment` in Docker Compose. Each item has a `name` and a `value`. Every value is in double quotes.
- These settings live here, not in the ConfigMap. Only Kafka needs them. The ConfigMap holds settings that **many** services share.
- **`enableServiceLinks: false`** is a repo addition. Kubernetes normally injects variables like `KAFKA_PORT=tcp://10.x.x.x:9092` for each Service. The Kafka image reads every `KAFKA_*` variable as a broker setting. So the repo turns these extra variables off.
- Two listeners, not the three of Docker Compose. There is no host listener, because Kafka stays inside the cluster.

### New thing 3: the advertised address must match

`KAFKA_ADVERTISED_LISTENERS` is the address Kafka gives back to clients. Clients connect once, then use this address. Three places must agree on the name `kafka` and port `9092`:

| Place | Value |
|---|---|
| Kafka Service name and port | `kafka`, `9092` |
| `KAFKA_ADVERTISED_LISTENERS` | `PLAINTEXT://kafka:9092` |
| ConfigMap `KAFKA_BROKER` | `"kafka:9092"` |

The rest is familiar: resources (`500m`/`512Mi` request, `"1"`/`1Gi` limit) and three `tcpSocket` probes on 9092, **including** a startup probe, because Kafka is slow to start. The Service is **ClusterIP**: only accounts and message use Kafka. No volume, so topics and messages are lost when the pod restarts. That is fine for learning.

---

## 8. 🔐 Keycloak — Secrets as Environment Variables

### `args`

```yaml
          image: quay.io/keycloak/keycloak:26.7.3
          args: ["start-dev"]
```

`args` passes arguments to the container at start, like `command` in Docker Compose. `start-dev` is development mode: almost no setup. But it keeps its data **inside the container**. When the pod restarts, every client, role and user you created is gone.

> ⚠️ **Re-create the Keycloak setup after each restart.** Run this from the repo root (Git Bash on Windows):
>
> ```bash
> KEYCLOAK_NAMESPACE=peoplebank ./docker-compose/keycloak-setup.sh
> ```
>
> It runs Keycloak's admin CLI inside the pod with `kubectl exec`. It creates the roles `ACCOUNTS`, `CARDS` and `LOANS`, the clients `peoplebank-callcenter-cc` and `peoplebank-callcenter-ac`, and the user `priya` (part 09). It skips anything that already exists. Keycloak makes **new client secrets** each time, so copy the printed values into the Postman variables `cc-client-secret` and `ac-client-secret`.

### `valueFrom` + `secretKeyRef`

```yaml
          env:
            - name: KC_BOOTSTRAP_ADMIN_USERNAME
              valueFrom:
                secretKeyRef:
                  name: peoplebank-secrets
                  key: KC_BOOTSTRAP_ADMIN_USERNAME
            - name: KC_BOOTSTRAP_ADMIN_PASSWORD
              valueFrom:
                secretKeyRef:
                  name: peoplebank-secrets
                  key: KC_BOOTSTRAP_ADMIN_PASSWORD
            - name: KC_HEALTH_ENABLED
              value: "true"
```

How Kubernetes fills the value:

1. Find the Secret named `peoplebank-secrets` (created in note 2).
2. Look up the `key` inside it.
3. Put that value into the environment variable `name`.

The password **never appears** in the Deployment. The Deployment only says where to find it. `KC_HEALTH_ENABLED` is a normal value. It turns on Keycloak's health endpoints for the probes.

### Probes by port name

```yaml
          ports:
            - name: http
              containerPort: 8080
            - name: management
              containerPort: 9000
          readinessProbe:
            httpGet:
              path: /health/ready
              port: management
            periodSeconds: 10
```

The probes say `port: management`, not `9000`. The paths are `/health/started` (startup), `/health/ready` (readiness) and `/health/live` (liveness). If the number changes, you change it in one place. Keycloak has one health path per probe, so it matches the three probe types well.

### Service: `port` 7080, `targetPort` 8080

```yaml
spec:
  selector:
    app: keycloak
  type: LoadBalancer
  ports:
    - name: http
      protocol: TCP
      port: 7080
      targetPort: 8080
```

- Keycloak listens on **8080** in the container, so `targetPort` must be 8080.
- The Service listens on **7080**, the port this course always used for Keycloak.
- `LoadBalancer`, because you open the admin console in a browser to create clients and roles.

Inside the cluster, the gateway calls `keycloak:7080`, the Service port. So the ConfigMap has:

```yaml
  SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI: "http://keycloak:7080/realms/master/protocol/openid-connect/certs"
```

> ⚠️ In Docker Compose this was `keycloak:8080`, because containers talked to the container port directly. On Kubernetes, pods talk to the **Service**, so it is `7080`. The services do not need to know Keycloak's internal port.

---

## 9. 🧪 Demo — Apply the Three and Watch

`kubectl apply` takes many files in one command:

```bash
kubectl apply -f kubernetes/04_grafana-lgtm.yml -f kubernetes/05_kafka.yml -f kubernetes/06_keycloak.yml
```

Six objects are created: three Deployments and three Services. They start slowly, so **watch** the pods:

```bash
kubectl get pods -n peoplebank -w
```

`-w` keeps the output open and prints a new line each time a pod's status changes. You may see `0/1` for a while: that is the startup probe giving them time. They turn `1/1` one by one. Press `Ctrl+C` to stop watching.

| Problem | Meaning | Fix |
|---|---|---|
| Pod stays `Pending` | The scheduler cannot find a node with enough CPU or memory for the **requests** | Docker Desktop → Settings → Resources: give it more memory and CPU |
| Anything else | — | `kubectl describe pod <pod-name> -n peoplebank`, read **Events** |

`kubectl get services -n peoplebank` shows Redis and Kafka as `ClusterIP`, and Grafana and Keycloak as `LoadBalancer` with a value in `EXTERNAL-IP`. In the lecture:

- `http://localhost:3000` opens Grafana from outside the cluster.
- `http://localhost:7080` opens the Keycloak admin console. Login `admin` / `admin` works. These are the values from the Secret.

If `localhost` does not work on your machine, use port forwarding. It works while the command runs:

```bash
kubectl port-forward service/keycloak 7080:7080 -n peoplebank
```

**Proof that the Secret stays hidden:** run `kubectl describe pod <keycloak-pod-name> -n peoplebank` and look at `Environment`. The two admin variables show only a reference, like `<set to the key 'KC_BOOTSTRAP_ADMIN_PASSWORD' in secret 'peoplebank-secrets'>`. `KC_HEALTH_ENABLED` shows `true`, because it is a normal value.

---

## 10. 🍃 The Spring Boot Services

Config server, Eureka, accounts, loans and cards all follow one pattern. Two new things.

### New thing 1: `configMapKeyRef`

```yaml
          env:
            - name: MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT
              valueFrom:
                configMapKeyRef:
                  name: peoplebank-configmap
                  key: OTLP_TRACES_ENDPOINT
```

It works like `secretKeyRef`, but reads from a ConfigMap. Note that the **key name** (`OTLP_TRACES_ENDPOINT`) and the **variable name** are different:

- The ConfigMap key is only a label for the value.
- Each Deployment picks the variable name for its own container.
- The variable name must be exactly what Spring Boot expects. Spring Boot maps it to `management.opentelemetry.tracing.export.otlp.endpoint`.

### New thing 2: Actuator probe endpoints

The config server's probes (port 8071) look like this:

| Probe | Path | Timing |
|---|---|---|
| `startupProbe` | `/actuator/health/readiness` | every 5 s, `failureThreshold: 30` |
| `readinessProbe` | `/actuator/health/readiness` | every 10 s |
| `livenessProbe` | `/actuator/health/liveness` | every 15 s |

Spring Boot Actuator has two health groups made for Kubernetes: `/actuator/health/readiness` and `/actuator/health/liveness`. When Spring Boot sees it runs on Kubernetes, it turns them on by itself. Most services in this repo also set `management.endpoint.health.probes.enabled`. The gateway does not, and relies on the automatic switch.

The **startup** probe uses the **readiness** endpoint. So Kubernetes waits until the app is truly ready before the regular probes begin.

### The services side by side

| File | Image | Port | Env from ConfigMap (besides 3 OTLP) | Startup budget | Service |
|---|---|---|---|---|---|
| `07_configserver.yml` | `vikas9dev/configserver:s14` | 8071 | — | 30 × 5 s | LoadBalancer |
| `08_eurekaserver.yml` | `vikas9dev/eurekaserver:s14` | 8070 | profile, config import | 30 × 5 s | LoadBalancer |
| `09_accounts.yml` | `vikas9dev/accounts:s14` | 8080 | profile, config import, Eureka, `KAFKA_BROKER` | **60** × 5 s | ClusterIP |
| `10_loans.yml` | `vikas9dev/loans:s14` | 8090 | profile, config import, Eureka | 30 × 5 s | ClusterIP |
| `11_cards.yml` | `vikas9dev/cards:s14` | 9000 | profile, config import, Eureka | 30 × 5 s | ClusterIP |

All five use requests `250m`/`384Mi` and limits `500m`/`700Mi`. The 700Mi memory limit is the same as in Docker Compose. Each one also sets `SPRING_APPLICATION_NAME` as a plain value, except the config server.

Notes:

- **accounts** gets `SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS` from the `KAFKA_BROKER` key. It publishes an event when an account is created. loans and cards publish nothing, so they have no Kafka variable.
- **accounts** has `failureThreshold: 60`: up to 5 minutes to start. It connects to more components at start-up.
- **Service names match the ConfigMap.** `configserver:8071` is in `SPRING_CONFIG_IMPORT`. `eurekaserver:8070` is in `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE`.
- **Eureka stays for now.** Kubernetes can replace it with its own service discovery. A later part shows that. For now everything works as in Docker Compose.
- **`imagePullPolicy: Always`** (repo addition): the `s14` tag is rebuilt under the same name, so the cluster checks Docker Hub for a newer image on every start. Images built only on your machine (no `--push`) need `IfNotPresent` instead.

> 💡 **accounts, loans and cards are ClusterIP in this repo.** The course makes them LoadBalancer "so we can test many scenarios", and says that in production only the edge server should be a LoadBalancer. This repo does it the production way. Since part 09, Docker Compose also publishes no host port for them. Clients go through the gateway. To test one directly: `kubectl port-forward -n peoplebank svc/accounts 8080:8080`.

---

## 11. 📭 message and the Gateway

### message: a Deployment with no Service

`12_message.yml` has only a Deployment. There is no `---` and no Service. Why?

- A Service gives other apps a stable address to **reach** your pods.
- Nobody calls message over HTTP. It reads events from Kafka, logs the email and SMS, and publishes the account number back.
- So nothing needs to reach it.

> 🎯 **Lesson:** not every Deployment needs a Service. Create one only when something must reach the pods, from inside or outside the cluster.

Its env has `SPRING_APPLICATION_NAME`, `SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS` (from `KAFKA_BROKER`) and the three OTLP endpoints. No config server and no Eureka, the same as in Docker Compose.

> 💡 **Course vs repo:** the course's message file has **no probes**, and the lecture says real projects should add them (with the Actuator dependency). This repo already has Actuator on port 9010. So the file declares `containerPort: 9010` and the same three Actuator probes as the other services.

### The gateway

`13_gateway.yml` (port 8072) has the most variables, because it talks to the most components:

| Variable | ConfigMap key | Why |
|---|---|---|
| `SPRING_PROFILES_ACTIVE`, `SPRING_CONFIG_IMPORT`, `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` | same names | Config and discovery |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI` | same name | Gets Keycloak's public keys to check JWT (JSON Web Token) access tokens |
| `SPRING_DATA_REDIS_HOST`, `SPRING_DATA_REDIS_PORT` | `REDIS_HOST`, `REDIS_PORT` | Redis for the rate limiter |
| `SPRING_DATA_REDIS_CONNECT-TIMEOUT`, `SPRING_DATA_REDIS_TIMEOUT` | `REDIS_CONNECT_TIMEOUT`, `REDIS_TIMEOUT` | Fail fast if Redis is slow |
| 3 × OTLP | `OTLP_*_ENDPOINT` | Observability |

Its Service is a **LoadBalancer** on 8072. It is the edge server: the only way in from outside. Postman keeps using `http://localhost:8072`.

```mermaid
flowchart LR
    PM["Postman<br/>localhost:8072"]:::blue --> GW["gatewayserver<br/>LoadBalancer"]:::violet
    GW --> R["redis<br/>ClusterIP"]:::red
    GW --> KC["keycloak:7080<br/>LoadBalancer"]:::amber
    GW --> A["accounts / loans / cards<br/>ClusterIP"]:::green
    A --> K["kafka:9092<br/>ClusterIP"]:::cyan
    K --> M["message<br/>no Service"]:::green
    classDef blue fill:#2563EB,stroke:#2563EB,color:#fff
    classDef violet fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef red fill:#DC2626,stroke:#DC2626,color:#fff
    classDef amber fill:#D97706,stroke:#D97706,color:#fff
    classDef green fill:#059669,stroke:#059669,color:#fff
    classDef cyan fill:#0891B2,stroke:#0891B2,color:#fff
```

> 💡 **That is a lot of YAML.** accounts, loans and cards are almost the same file. Only name, image and port change. It is mostly a one-time setup, but copying YAML does not scale to hundreds of services and many environments. Teams use **Helm**, the package manager for Kubernetes: one template, and you fill in the values that change. Helm only **generates** these same manifests. If you do not understand the raw manifests, you cannot fix things when Helm output breaks. Note 5 and part 13 continue this.

---

## 12. 🚀 Demo — Deploy in Order and Test

### Why order matters

Docker Compose had `depends_on`. **Kubernetes has no `depends_on`.** If accounts starts before the config server is ready:

1. accounts cannot load its config, so it fails to start.
2. Kubernetes restarts it. It fails again.
3. Each time, Kubernetes waits longer before the next restart. The pod shows **`CrashLoopBackOff`**.
4. When the config server is up, accounts finally starts on its own.

It works in the end, but it is slow and messy. So deploy in order:

```mermaid
flowchart LR
    I["Redis, LGTM,<br/>Kafka, Keycloak"]:::cyan --> C["configserver"]:::violet
    C --> E["eurekaserver"]:::violet
    E --> S["accounts, loans,<br/>cards, message"]:::green
    S --> G["gatewayserver"]:::amber
    classDef cyan fill:#0891B2,stroke:#0891B2,color:#fff
    classDef violet fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef green fill:#059669,stroke:#059669,color:#fff
    classDef amber fill:#D97706,stroke:#D97706,color:#fff
```

### The commands

```bash
kubectl apply -f kubernetes/07_configserver.yml
kubectl rollout status deployment/configserver-deployment -n peoplebank

kubectl apply -f kubernetes/08_eurekaserver.yml
kubectl rollout status deployment/eurekaserver-deployment -n peoplebank

kubectl apply -f kubernetes/09_accounts.yml -f kubernetes/10_loans.yml -f kubernetes/11_cards.yml -f kubernetes/12_message.yml
kubectl get pods -n peoplebank -w

kubectl apply -f kubernetes/13_gateway.yml
kubectl rollout status deployment/gatewayserver-deployment -n peoplebank
```

- `kubectl rollout status` **waits** until the pod runs and its readiness probe passes. Then it prints `deployment "configserver-deployment" successfully rolled out`.
- The four services do not depend on each other, so they are applied together and watched with `-w`.
- To follow the logs while a pod starts: `kubectl logs -f deploy/configserver-deployment -n peoplebank`. `-f` means follow. `Ctrl+C` stops it.

> 💡 The repo README also allows `kubectl apply -f kubernetes/`. kubectl applies the files in name order, so the number prefixes set the order. But it does not wait between files, so expect some `CrashLoopBackOff` until the dependencies are up.

> ⚠️ The lecture's laptop (16 GB RAM) became very slow with all these pods. This is expected. If you see `0/1` for a few minutes, wait.

Check everything with the label:

```bash
kubectl get all -n peoplebank -l app.kubernetes.io/part-of=peoplebank
```

All Deployments, ReplicaSets, pods and Services in one view. The namespace was empty at the start of note 2.

### Test the scenarios (as the lecture shows)

| Check | Result in the lecture |
|---|---|
| Eureka dashboard, `http://localhost:8070` | All microservices registered |
| Config server, `http://localhost:8071/accounts/prod` | The `prod` properties. This repo runs the `default` profile, so use `/accounts/default`. |
| Keycloak setup | New container, so it is empty. Create the client-credentials client again (`peoplebank-callcenter-cc`: client authentication on, only **Service accounts roles** on). Copy the new client secret from **Credentials** into the Postman collection variable `cc-client-secret`. Create realm roles `ACCOUNTS`, `CARDS`, `LOANS` and assign them to the client. See part 09, notes 3 and 4. |
| Create account (POST with token) | `201` |
| Create card, same mobile number (e.g. `1234567890`) | `201` |
| Create loan, same mobile number | `201` |
| Fetch customer details (GET, no token) | Accounts, cards and loans data in one response |
| Grafana → Drilldown → Logs (accounts) | "Updating communication status" for the account number: the Kafka round trip works |
| Grafana metrics and traces | Metrics arrive. A gateway log line links to the full trace. |

> ⚠️ If cards or loans come back `null`, try again. A slow laptop can trigger the circuit breaker timeout.

> ⚠️ **No data survives a pod restart.** Keycloak, Grafana and Kafka have no volume. After a Keycloak pod restart, create the client and roles again. Note 4 shows self-healing, which restarts pods. Keep this in mind.

---

## 13. ⚖️ Course vs Repo

| Topic | Course | Repo |
|---|---|---|
| Names | Course bank namespace, ConfigMap, Secret and label | `peoplebank`, `peoplebank-configmap`, `peoplebank-secrets`, `app.kubernetes.io/part-of: peoplebank` |
| Infra images | Versions of that time | `redis:8`, `grafana/otel-lgtm:0.43.0`, `apache/kafka:4.3.1`, `quay.io/keycloak/keycloak:26.7.3` |
| Profile | `SPRING_PROFILES_ACTIVE: prod` | `"default"` |
| accounts, loans, cards Service | LoadBalancer | ClusterIP. Use the gateway, or `kubectl port-forward` |
| message | No probes | `containerPort: 9010` and three Actuator probes. Still no Service. |
| Kafka pod | Service links on (default) | `enableServiceLinks: false`, so no `KAFKA_PORT` / `KAFKA_SERVICE_HOST` variables reach the broker |
| JWK set URI | `keycloak:7080` in the ConfigMap | Same: `http://keycloak:7080/...` (Compose used `keycloak:8080`) |
| Image pull | Default policy | `imagePullPolicy: Always` for the `vikas9dev/*:s14` images |
| Volumes | None | None. A pod restart loses Keycloak clients, Kafka topics and Grafana data. |
| Run status | Demo shown on Docker Desktop | Checked statically only, not run on a cluster yet |
| Versions | — | Spring Boot 4.2.0, Spring Cloud 2026.0.0, Java 25 |

---

## 14. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Deployment | `apps/v1`. Holds the desired state: replicas + pod template. Creates a ReplicaSet, which keeps the pods running. |
| Labels | `selector.matchLabels` must match `template.metadata.labels`. Services find pods by labels too. |
| Resources | `requests` for scheduling, `limits` as the cap. Over CPU → slowed. Over memory → killed and restarted. |
| Readiness | Fails → no traffic, no restart |
| Liveness | Fails → container restarted |
| Startup | Pauses the other two until the app is up. `periodSeconds × failureThreshold` = start budget. |
| Service | Stable name and IP over changing pods. `metadata.name` = DNS name. `port` → `targetPort` (= `containerPort`). |
| ClusterIP vs LoadBalancer | Inside only (Redis, Kafka, accounts, loans, cards) vs reachable from outside (gateway, Keycloak, Grafana, Eureka, config server) |
| Config into pods | `value`, `valueFrom.configMapKeyRef`, `valueFrom.secretKeyRef`. `describe pod` never shows Secret values. |
| Kafka | `Recreate` strategy. Advertised listener = Service name `kafka:9092`. `enableServiceLinks: false`. |
| Keycloak | Service `7080` → container `8080`. Pods use `keycloak:7080`. |
| Spring Boot | `/actuator/health/readiness` and `/liveness`, turned on automatically on Kubernetes |
| No Service | message: nothing calls it |
| Order | No `depends_on`. Deploy infra → config server → Eureka → services → gateway, with `kubectl rollout status` |

> 🎯 **Interview Tip:** "We run each microservice as a Deployment, not a bare pod, so Kubernetes restarts and rolls it out for us. Each Deployment sets resource requests for the scheduler and limits as a cap. Spring Boot exposes readiness and liveness health groups, which we wire to the probes. A startup probe protects slow starters from liveness restarts. A Service gives each set of pods a stable DNS name. Internal services are ClusterIP, and only the gateway is exposed. Shared settings come from a ConfigMap and passwords from a Secret through `valueFrom`. Kubernetes has no `depends_on`, so we roll out in order, or let the pods retry through `CrashLoopBackOff`."
