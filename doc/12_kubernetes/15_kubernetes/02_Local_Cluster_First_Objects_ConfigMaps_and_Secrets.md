# Local Cluster, First Objects, ConfigMaps and Secrets

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Why Kubernetes and Its Architecture](01_Why_Kubernetes_and_Its_Architecture.md)  
> ➡️ Next: [Deploying Infrastructure and Microservices](03_Deploying_Infrastructure_and_Microservices.md)

> 💡 **The repo has all this code.** The three files of this note are `kubernetes/00_namespace.yml`, `kubernetes/01_configmaps.yml` and `kubernetes/02_secrets.yml`. `kubernetes/README.md` lists every manifest. No service code changed in this part. The images stay `vikas9dev/<service>:s14`.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Step 1 — Create a Local Cluster in Docker Desktop](#2--step-1--create-a-local-cluster-in-docker-desktop)
3. [Step 2 — Check kubectl](#3--step-2--check-kubectl)
4. [What Is a Namespace](#4--what-is-a-namespace)
5. [Commands vs Manifest Files](#5--commands-vs-manifest-files)
6. [Step 3 — The Namespace Manifest](#6--step-3--the-namespace-manifest)
7. [Step 4 — Apply and Check the Namespace](#7--step-4--apply-and-check-the-namespace)
8. [ConfigMap vs Secret](#8--configmap-vs-secret)
9. [Step 5 — The ConfigMap Manifest](#9--step-5--the-configmap-manifest)
10. [Step 6 — The Secret Manifest](#10--step-6--the-secret-manifest)
11. [Step 7 — Apply and Check Both](#11--step-7--apply-and-check-both)
12. [Base64 Is Not Encryption](#12--base64-is-not-encryption)
13. [Course vs Repo](#13--course-vs-repo)
14. [Key Takeaways](#14--key-takeaways)

---

## 1. 🧭 Where We Are

The previous note explained **why** we need Kubernetes (K8s) and how a cluster works inside. This note is the first hands-on part.

| Lecture | What we do |
|---|---|
| 04 | Create a local Kubernetes cluster with Docker Desktop and check `kubectl` |
| 05 | Create the first object: the `peoplebank` namespace |
| 06 | Store the shared settings in a ConfigMap and the Keycloak login in a Secret |

We do **not** deploy any microservice yet. A service needs two things before it can start:

1. A place to live: the **namespace**.
2. Its settings: the **ConfigMap** and the **Secret**.

> 🎯 Every object in this part is written as a YAML (YAML Ain't Markup Language) file, called a **manifest**. We send it to the cluster with `kubectl apply`.

---

## 2. 🖥️ Step 1 — Create a Local Cluster in Docker Desktop

### Why local first?

The course later shows a cluster in the cloud. But learning takes time. A cloud cluster costs money for every hour it runs. So we learn all the concepts on a local cluster first.

### Create the cluster

Docker Desktop can create a Kubernetes cluster for you. Its official documentation page has the full setup steps. Use that page if you have problems.

1. Open the Docker Desktop dashboard.
2. Open the **Kubernetes** view.
3. Select **Create cluster**.
4. Choose a cluster type, then select **Create**.
5. A popup appears. Click **Install**. Wait a few minutes.

Docker Desktop offers two cluster types:

| Type | Nodes | Notes |
|---|---|---|
| kubeadm | One node only | The older option |
| kind | One or more nodes | Newer, faster to set up, lets you pick the Kubernetes version |

The lecture uses **kind** with **two nodes** and the default Kubernetes version. Two nodes give the same shape as the architecture from note 1: one control plane (master) node and one worker node.

> ⚠️ If your laptop has little RAM (Random Access Memory), choose **one** node. The lecture uses a laptop with 16 GB of RAM for two nodes. If kind gives you problems, switch to kubeadm.

### What the dashboard shows

After the setup, the Kubernetes view in the lecture shows:

| Item | Value |
|---|---|
| Cluster type | kind |
| Nodes | 2: `desktop-control-plane` (master) and `desktop-worker` (worker) |
| Deployments, pods | None yet |
| Services | One, named `kubernetes`. Kubernetes creates it for itself |
| Status bar (bottom) | "Kubernetes running" |

> 💡 **How can one laptop have two nodes?** Docker Desktop runs each Kubernetes node as a Docker container. This is fine for local tests. A real cluster uses real servers.

You can **stop** the cluster from the Kubernetes view. **Edit cluster** lets you change the number of nodes or the Kubernetes version.

---

## 3. ⌨️ Step 2 — Check kubectl

There are two ways to talk to a cluster: an admin UI (User Interface) and the `kubectl` CLI (Command Line Interface). Every command we give the cluster from a terminal starts with `kubectl`.

| OS | Is `kubectl` installed by Docker Desktop? |
|---|---|
| macOS, Windows | Yes. It is installed when Docker Desktop creates the cluster |
| Linux | No. Install it yourself from the Kubernetes install guide |

<details>
<summary>🐧 Commands to install <code>kubectl</code> on Linux (no sudo)</summary>

First, find the cluster's Kubernetes version. Docker Desktop shows it in the **Kubernetes** view, for example `v1.36.4`. Install the `kubectl` release with the **same minor version** (`1.36`). `kubectl` is supported only within one minor version of the cluster, so the newest `kubectl` can be too new.

```bash
K8S_MINOR=1.36                                   # the cluster's minor version
V=$(curl -fsSL https://dl.k8s.io/release/stable-${K8S_MINOR}.txt)   # latest patch, e.g. v1.36.8
cd /tmp
curl -fsSLO "https://dl.k8s.io/release/${V}/bin/linux/amd64/kubectl"
curl -fsSLO "https://dl.k8s.io/release/${V}/bin/linux/amd64/kubectl.sha256"
echo "$(cat kubectl.sha256)  kubectl" | sha256sum --check   # must print: kubectl: OK
mkdir -p ~/.local/bin
install -m 0755 kubectl ~/.local/bin/kubectl
rm kubectl kubectl.sha256
kubectl version --client
```

| Line | Why |
|---|---|
| `stable-1.36.txt` | Gives the latest patch release of 1.36. `stable.txt` gives the newest release of all, which may be too new for the cluster |
| `sha256sum --check` | Checks that the download is complete and not changed. Stop if it does not print `kubectl: OK` |
| `~/.local/bin` | A folder in your home, so no `sudo` is needed. Ubuntu adds it to `PATH` when it exists. If `kubectl` is still not found, open a new terminal |

- On an ARM (Advanced RISC Machine) laptop, change `amd64` to `arm64` in both URLs.
- With `sudo`, you can install it for all users instead: `sudo install -m 0755 kubectl /usr/local/bin/kubectl`.
- When Docker Desktop later moves the cluster to a new minor version, install the matching `kubectl` again.

</details>

Run these commands to check the setup:

```bash
kubectl version
kubectl config get-contexts
kubectl config get-clusters
kubectl config use-context docker-desktop
kubectl get nodes
```

| Command | What it shows |
|---|---|
| `kubectl version` | The client version and the server version. If both show, `kubectl` works |
| `kubectl config get-contexts` | All contexts. A **context** tells `kubectl` which cluster to talk to. The current one has a `*` |
| `kubectl config get-clusters` | All clusters that `kubectl` knows. `docker-desktop` must be in the list |
| `kubectl config use-context docker-desktop` | Makes the Docker Desktop cluster the current one |
| `kubectl get nodes` | The nodes. The lecture shows two: the control plane and the worker |

> 💡 **Why many contexts?** A real company often has one cluster for dev, one for QA (Quality Assurance) and one for production. Each connection is one context. Always check the current context before you run `apply` or `delete`.

If a command fails, follow the troubleshooting steps in the Docker Desktop documentation. Then restart the terminal and try again.

---

## 4. 📁 What Is a Namespace

Think about the files on your computer. If all of them sit in one place with no folders, you cannot find anything. To delete one project, you must find each file one by one. So we use folders.

A **namespace** is a folder inside the cluster. It groups related Kubernetes objects.

All our objects belong to one application, PeopleBank. So we keep them in one namespace: `peoplebank`.

### What if we do not create one?

Kubernetes already has a namespace called `default`. If you do not name a namespace, the object goes into `default`. This is fine for small tests. But many teams often share one cluster. If all of them use `default`, everything gets mixed.

### Three benefits

| Benefit | What it means |
|---|---|
| Organization | All objects of one app or one environment stay together. They are easy to see and manage |
| No name conflicts | Two namespaces can each have an object called `accounts`. Like two folders with a file of the same name |
| Easy cleanup and control | Delete one namespace to remove one app. Teams can also set access rules for one namespace only |

### The namespaces that already exist

```bash
kubectl get namespaces
```

Before we create anything, the cluster already has some namespaces:

| Namespace | Used for |
|---|---|
| `default` | Objects created without a namespace |
| `kube-system` and other `kube-*` ones | Kubernetes' own parts, such as the API (Application Programming Interface) server, the scheduler and the controller manager |

Kubernetes itself keeps its own parts apart from our apps. This is a good example of namespaces at work. You can split namespaces by **environment** (dev, QA, prod) or by **application**. Both are normal.

---

## 5. 📜 Commands vs Manifest Files

There are two ways to create a namespace.

**Way 1 — a direct command:**

```bash
kubectl create namespace peoplebank
```

This works. The namespace is created at once. The problem is the record. After you run it, the only record is your terminal history. Now think about a team that must:

- set up the same thing on a teammate's machine,
- rebuild the cluster from zero, or
- repeat the setup in testing and then in production.

Nobody can remember every command, in the right order, with the right values.

**Way 2 — a manifest file.** A manifest is a YAML file that describes what we want in the cluster. In short, it is our **desired state**, written in a file.

| Why manifests | Meaning |
|---|---|
| Reusable | Apply the same file to any cluster: local today, cloud tomorrow. Same result |
| Stored in Git | Every change is tracked. The team can review a change before it reaches the cluster |
| Documentation | To see what runs in the cluster, read the files |
| Consistent | Everyone uses the same files. No "it works on my cluster, not on yours" |

From now on, we create everything with manifest files.

> 💡 The course installs the **Kubernetes** plugin in IntelliJ. It helps when you edit manifest files.

---

## 6. 📝 Step 3 — The Namespace Manifest

All manifests live in the `kubernetes/` folder at the repo root. The number at the start of each file name gives the order. `00` is the first file to apply.

`kubernetes/00_namespace.yml`:

```yaml
# One namespace for the whole PeopleBank app. Every other object in this folder lives in it,
# so `kubectl delete namespace peoplebank` removes everything in one step.
apiVersion: v1
kind: Namespace
metadata:
  name: peoplebank
  labels:
    app.kubernetes.io/part-of: peoplebank
```

| Line | Meaning |
|---|---|
| `apiVersion: v1` | Which version of the Kubernetes API describes this object. Core objects (Namespace, ConfigMap, Secret) use plain `v1` with no group name. Other objects use other values |
| `kind: Namespace` | What kind of object we want |
| `metadata` | Data about the object: its name and tags |
| `name: peoplebank` | The name. Every other manifest says it belongs to this namespace |
| `labels` | Tags on the object |

> ⚠️ A namespace name may use only **lowercase letters, numbers and hyphens**. No capital letters, no spaces.

### Labels

A **label** is a key-value pair that you attach to an object. It helps you find and group objects later. Think of a sticky note on a folder: "this belongs to PeopleBank".

The key `app.kubernetes.io/part-of` looks long. It is a **recommended label** from the Kubernetes community:

- The part before the `/` is a prefix.
- The part after the `/` is the label name.
- `part-of` means "this object is part of the PeopleBank app".

You could use any key, such as `project`. But recommended labels are a good habit. Other people and tools understand them.

### Declarative, not step by step

The file has no steps. It does not say "first do this, then that". It only says **what** we want: a namespace called `peoplebank` with this label. This is the **declarative** approach. Kubernetes decides **how** to make it happen.

This links back to note 1. The controller manager keeps the **actual state** equal to the **desired state**. The manifest is our desired state.

---

## 7. 🚀 Step 4 — Apply and Check the Namespace

From the repo root:

```bash
kubectl apply -f kubernetes/00_namespace.yml
```

| Part | Meaning |
|---|---|
| `kubectl` | The CLI that talks to the cluster |
| `apply` | Take this manifest and apply it to the cluster |
| `-f` | File. The manifest file name comes next |

What happens behind the scenes:

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant U as You
    participant K as kubectl
    participant A as API server
    participant E as etcd
    participant C as Controller manager
    rect rgba(37,99,235,0.25)
        U->>K: kubectl apply -f 00_namespace.yml
        K->>A: send the manifest
        A->>A: validate it
        A->>E: store the desired state
        A-->>K: namespace/peoplebank created
    end
    C->>A: watch desired vs actual state
```

etcd is the key-value store where the cluster keeps all its data (see note 1).

### Check it

The lecture shows these results:

| Command | Result in the lecture |
|---|---|
| `kubectl apply -f kubernetes/00_namespace.yml` | `namespace/<name> created` |
| `kubectl get namespaces` | The new namespace is in the list, with status `Active` |
| `kubectl describe namespace peoplebank` | Name, status `Active`, and lines about resource quota and limit range |
| `kubectl get namespaces -l app.kubernetes.io/part-of=peoplebank` | Only our namespace. `-l` filters by label |

> 💡 **Resource quota and limit range** can cap how much CPU (Central Processing Unit) and memory a namespace uses. We do not need them now.

> ⚠️ **Labels are not inherited.** The label on the namespace is **not** copied to the objects inside it. So each manifest in this folder sets `app.kubernetes.io/part-of: peoplebank` on its own.

In Docker Desktop, the new namespace now appears in the namespace drop-down of the Kubernetes view. It is empty for now.

### Apply twice: no error

Run the same `apply` again. The lecture shows:

```text
namespace/<name> unchanged
```

Kubernetes compares the desired state with the actual state. They already match, so it does nothing. If you change the file, it updates only what changed.

| Command | Namespace already exists |
|---|---|
| `kubectl apply -f ...` | `unchanged`. Safe to run again and again |
| `kubectl create namespace peoplebank` | Error: it already exists |

This is one more reason to use manifests with `apply`.

### Delete with care

```bash
kubectl delete namespace peoplebank
```

A namespace is a folder. Deleting it deletes **everything** inside it. One command can remove a whole application. Do not run this now. In real projects, be very careful with it.

---

## 8. 🔐 ConfigMap vs Secret

Before a microservice starts, it must know some addresses. Where is the Eureka server? Where are Kafka and Redis? And Keycloak needs its admin username and password.

In Docker Compose, we passed these values in the `environment` section. Why not hard-code them in the app? Because we build **one image** and run it in dev, test and prod. Only the configuration changes between environments. If the configuration were inside the image, we would need a new image for every environment and every changed value.

So configuration lives **outside** the image. Kubernetes has two objects for it:

| | ConfigMap | Secret |
|---|---|---|
| Stores | Non-sensitive values: URLs, ports, profile names | Sensitive values: usernames, passwords, API keys |
| Analogy | The notice board in the office lobby: meeting rooms, Wi-Fi name | The Wi-Fi password, the server-room key: given only to people who need it |
| Shown by `describe` | Yes, in plain text | No. Only the size in bytes |
| Our object | `peoplebank-configmap` | `peoplebank-secrets` |

In both cases we store the values in Kubernetes **once**. Later, each Deployment tells its container to read values from these objects.

```mermaid
flowchart LR
    CM["ConfigMap<br/>peoplebank-configmap"] --> D["Deployment<br/>env: valueFrom"]
    S["Secret<br/>peoplebank-secrets"] --> D
    D --> P["Pod<br/>environment variables"]
    P --> APP["Spring Boot<br/>or Keycloak"]

    classDef cm fill:#0891B2,stroke:#0891B2,color:#fff
    classDef sec fill:#DC2626,stroke:#DC2626,color:#fff
    classDef dep fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef pod fill:#059669,stroke:#059669,color:#fff
    class CM cm
    class S sec
    class D dep
    class P,APP pod
```

Before we apply anything, the lecture shows that the namespace has only one ConfigMap, which Kubernetes created itself. It has no Secrets of ours.

---

## 9. ⚙️ Step 5 — The ConfigMap Manifest

`kubernetes/01_configmaps.yml`:

```yaml
# Shared, non-secret settings. They are the same values that docker-compose/compose.yml and
# common-config.yml give each container, with the Docker host names changed to Kubernetes
# Service names (a Service name is a DNS name inside the namespace).
apiVersion: v1
kind: ConfigMap
metadata:
  name: peoplebank-configmap
  namespace: peoplebank
  labels:
    app.kubernetes.io/part-of: peoplebank
data:
  # Same as SPRING_PROFILE in docker-compose/.env. Change it to "qa" or "prod" to match qa.env or prod.env.
  SPRING_PROFILES_ACTIVE: "default"
  SPRING_CONFIG_IMPORT: "configserver:http://configserver:8071/"
  EUREKA_CLIENT_SERVICEURL_DEFAULTZONE: "http://eurekaserver:8070/eureka/"
  # The keycloak Service listens on 7080 (and sends it to the pod's 8080), so inside the
  # cluster the gateway uses keycloak:7080. In Docker Compose it was keycloak:8080.
  SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI: "http://keycloak:7080/realms/master/protocol/openid-connect/certs"
  # One listener only: pods reach the broker at kafka:9092 (Compose used kafka:29092 for containers).
  KAFKA_BROKER: "kafka:9092"
  REDIS_HOST: "redis"
  REDIS_PORT: "6379"
  REDIS_CONNECT_TIMEOUT: "2s"
  REDIS_TIMEOUT: "1s"
  OTLP_TRACES_ENDPOINT: "http://grafana-lgtm:4318/v1/traces"
  OTLP_LOGS_ENDPOINT: "http://grafana-lgtm:4318/v1/logs"
  OTLP_METRICS_ENDPOINT: "http://grafana-lgtm:4318/v1/metrics"
```

### The header

| Line | Meaning |
|---|---|
| `apiVersion: v1`, `kind: ConfigMap` | A ConfigMap is a core object, so `v1` |
| `name: peoplebank-configmap` | Deployments use this name to read the values |
| `namespace: peoplebank` | **New.** Create the object inside `peoplebank`. Without this line it goes to `default` |
| `labels` | The same `part-of` label. Labels are not copied from the namespace, so we add it here |

> ⚠️ The namespace must exist **first**. If `peoplebank` does not exist, Kubernetes rejects this manifest. This is why `00_namespace.yml` comes first.

### The data

Under `data`, each line is one key-value pair.

| Key | Value | Used by |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `default` | All Spring Boot services. The active profile |
| `SPRING_CONFIG_IMPORT` | `configserver:http://configserver:8071/` | Clients of the config server. Where to load their config from |
| `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` | `http://eurekaserver:8070/eureka/` | Eureka clients. Where to register |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI` | `http://keycloak:7080/realms/master/...` | The gateway (resource server). Where to download Keycloak's public keys to check access tokens |
| `KAFKA_BROKER` | `kafka:9092` | accounts and message |
| `REDIS_HOST`, `REDIS_PORT` | `redis`, `6379` | The gateway's rate limiter |
| `REDIS_CONNECT_TIMEOUT`, `REDIS_TIMEOUT` | `2s`, `1s` | The gateway (same as in Compose) |
| `OTLP_TRACES_ENDPOINT`, `OTLP_LOGS_ENDPOINT`, `OTLP_METRICS_ENDPOINT` | `http://grafana-lgtm:4318/v1/...` | All services. Where to send traces, logs and metrics over OTLP (OpenTelemetry Protocol) |

These are the same host names and ports as in Docker Compose, with two changes. The Keycloak port is now `7080`, and Kafka has only one listener, `kafka:9092`.

### Relaxed binding

`SPRING_PROFILES_ACTIVE` is the same environment variable as in Docker Compose. Spring Boot reads it with **relaxed binding**: it turns `_` into `.` and ignores case. So it becomes `spring.profiles.active`.

> 💡 In this repo, the **environment variable name** comes from the Deployment, not from the ConfigMap key. For example, the gateway sets `SPRING_DATA_REDIS_HOST` from the key `REDIS_HOST`. Note 3 shows this `configMapKeyRef` wiring.

### Names, not IP addresses

`configserver`, `eurekaserver`, `keycloak`, `kafka`, `redis`, `grafana-lgtm` are **names**, not IP (Internet Protocol) addresses.

| Where | Who turns the name into an address |
|---|---|
| Docker Compose | Docker, because the names are Compose service names |
| Kubernetes | Kubernetes DNS (Domain Name System), because each name is a **Service** name inside the namespace |

So these names **must match** the Service names that note 3 creates.

### Every value is a string

Look at `REDIS_PORT: "6379"`. Why the quotes? Every value under `data` must be a **string**. Without quotes, YAML reads `6379` as a number. Kubernetes then rejects the manifest. The same goes for `true` and `false`. This file quotes every value. That is a good habit: you never have to think about it.

---

## 10. 🗝️ Step 6 — The Secret Manifest

`kubernetes/02_secrets.yml`:

```yaml
# Keycloak admin login. These are the same DEV-ONLY defaults that docker-compose/compose.yml
# uses (admin / admin). They are not real secrets. A Secret is only base64-encoded, not
# encrypted: for a real cluster, inject the values from a secrets manager instead.
apiVersion: v1
kind: Secret
metadata:
  name: peoplebank-secrets
  namespace: peoplebank
  labels:
    app.kubernetes.io/part-of: peoplebank
type: Opaque
stringData:
  KC_BOOTSTRAP_ADMIN_USERNAME: "admin"
  KC_BOOTSTRAP_ADMIN_PASSWORD: "admin"
```

The header is the same as before: `v1`, a name, the namespace and the label. Two parts are new.

### `type: Opaque`

Kubernetes has different Secret types for different uses. For example, there is one type for Docker registry logins and one for TLS (Transport Layer Security) certificates.

`Opaque` is the general type: "my own data, as key-value pairs". You use it for most usernames and passwords.

### `stringData` vs `data`

| Field | You write | Kubernetes does |
|---|---|---|
| `data` | Values already in Base64 | Stores them as they are |
| `stringData` | Plain text values | Converts them to Base64 for you |

Kubernetes stores Secret values in Base64. With `data`, you must convert each value yourself. `stringData` only makes this easier.

### The two keys

`KC_BOOTSTRAP_ADMIN_USERNAME` and `KC_BOOTSTRAP_ADMIN_PASSWORD` are the environment variables Keycloak reads to create its first admin user when it starts. Both are `admin`. These are the same dev-only defaults as in Docker Compose. They are not real secrets.

Note 3 wires them into the Keycloak Deployment with `secretKeyRef`.

---

## 11. ✅ Step 7 — Apply and Check Both

You can pass several files in one command. Give one `-f` for each file:

```bash
kubectl apply -f kubernetes/01_configmaps.yml -f kubernetes/02_secrets.yml
```

The lecture output says both the ConfigMap and the Secret were `created`.

> 💡 The order of these two does not matter. They do not depend on each other. Only the namespace must exist first.

### Check the ConfigMap

```bash
kubectl get configmaps -n peoplebank
kubectl describe configmap peoplebank-configmap -n peoplebank
```

`-n` tells `kubectl` which namespace to look in. The lecture shows:

| Result | Meaning |
|---|---|
| Our ConfigMap is in the list | It was created |
| A second ConfigMap, `kube-root-ca.crt` | Kubernetes creates it in **every** namespace. It holds a certificate that apps use to talk to the cluster safely. Leave it alone |
| `describe` shows every key and value in plain text | Expected. This data is not sensitive |

### Check the Secret

```bash
kubectl get secrets -n peoplebank
kubectl describe secret peoplebank-secrets -n peoplebank
```

The lecture shows:

| Command | Result |
|---|---|
| `get secrets` | Our Secret, type `Opaque` |
| `describe secret` | The key names, but no values. Only a size, such as `5 bytes` |

So if someone looks at your screen, the values stay hidden.

### Both in the dashboard

In the Docker Desktop Kubernetes view, the `peoplebank` namespace now shows the ConfigMap and the Secret. But you cannot open them there to see the values. A separate tool can show all objects visually. The course covers it later (k9s, note 4).

---

## 12. ⚠️ Base64 Is Not Encryption

Many people think: "Secrets are stored in Base64, so my passwords are encrypted." This is **wrong**.

| | Encryption | Encoding (Base64) |
|---|---|---|
| Needs a key to read it? | Yes | No |
| Who can read it? | Only someone with the key | Anyone, in one second |

The lecture shows this with one command:

```bash
kubectl get secret peoplebank-secrets -n peoplebank -o yaml
```

`-o yaml` prints the whole object as YAML. In the lecture, the output shows the values `admin` and `admin` in plain text.

Where do the plain values come from? Look at the `annotations` part of the output. It has a long annotation, `kubectl.kubernetes.io/last-applied-configuration`. Each time we run `kubectl apply`, `kubectl` saves a copy of our manifest there. It uses the copy to compare changes on the next `apply`. Our manifest used `stringData`, so the copy holds the plain values.

| Part of the `-o yaml` output | What it holds |
|---|---|
| `data` | The stored values in Base64. `admin` is `YWRtaW4=` (5 bytes) |
| `last-applied-configuration` annotation | A copy of our manifest, with the `stringData` values in plain text |

> 💡 `describe` never shows this annotation. You see it only with `-o yaml`. Every object created with `apply` has it.

> 💡 The lecture notes that on Windows you may see only the Base64 value. Any Base64 decoder turns it back into plain text. You can also decode it in the terminal:
>
> ```bash
> kubectl get secret peoplebank-secrets -n peoplebank -o jsonpath='{.data.KC_BOOTSTRAP_ADMIN_PASSWORD}' | base64 --decode
> ```

### So why use a Secret at all?

Kubernetes treats a Secret differently from a ConfigMap:

- Secrets are kept apart from other config.
- `describe` does not show their values.
- Teams can limit **who** may read Secrets.

But this alone is not enough for real production passwords.

| Do | Do not |
|---|---|
| Use a secrets tool. The lecture names HashiCorp Vault, Sealed Secrets and External Secrets Operator | Keep real passwords in plain text in a manifest |
| Control who can read Secrets | Commit real passwords to Git |

Our `admin` / `admin` values are fine for learning and local tests only. The course does not cover these tools. For a microservice developer, they are advanced DevOps topics.

### Changing a value later

Say you change `SPRING_PROFILES_ACTIVE` and run `kubectl apply` again. Kubernetes updates the ConfigMap. But the **running** services do **not** see the change.

Values loaded as environment variables are read **once**, when the container starts. So after you change a ConfigMap or a Secret, restart the services that use it. Note 4 shows how restarts and rollouts work.

---

## 13. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Names | The course bank name for the namespace, ConfigMap, Secret and label | `peoplebank`, `peoplebank-configmap`, `peoplebank-secrets`, `app.kubernetes.io/part-of: peoplebank` |
| `SPRING_PROFILES_ACTIVE` | `prod` | `default`, the same as `SPRING_PROFILE` in `docker-compose/.env` |
| JWK (JSON Web Key) set URI | Points to Keycloak (the captions do not say the port) | `http://keycloak:7080/...`: the **Service** port. Compose used `keycloak:8080` |
| Redis timeouts | Not in the ConfigMap | `REDIS_CONNECT_TIMEOUT: "2s"` and `REDIS_TIMEOUT: "1s"`, the same values as in Compose |
| Kafka address | `kafka:9092` | `kafka:9092`. One listener only. Compose used `kafka:29092` for containers |
| Secret comment | Demo credentials; names HashiCorp Vault, Sealed Secrets, External Secrets Operator | Dev-only defaults; says to inject values from a secrets manager |
| Manifest docs | A `kubernetes-docs` folder with one `.md` file per manifest | `kubernetes/README.md` and these notes |
| Folder | `section_15/kubernetes/` | `kubernetes/` at the repo root |
| Cluster run | Shown in the lectures on Docker Desktop with kind, 2 nodes | Checked statically only (YAML parses, keys match). Not yet run on a cluster |
| Versions | Not part of these lectures | Spring Boot 4.2.0, Spring Cloud 2026.0.0, Java 25. Images stay `vikas9dev/<service>:s14` |

---

## 14. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Local cluster | Docker Desktop → Kubernetes → Create cluster. kind can make many nodes; each node is a Docker container |
| kubectl | `kubectl config get-contexts` and `use-context docker-desktop`. On Linux, install `kubectl` yourself |
| Namespace | A folder in the cluster. Our app lives in `peoplebank`. Without one, objects go to `default` |
| System namespaces | `kube-system` and other `kube-*` ones hold Kubernetes' own parts |
| Manifest | A YAML file with the desired state. Reusable, in Git, readable, consistent |
| Header | `apiVersion`, `kind`, `metadata` (name, namespace, labels). Core objects use `v1` |
| Labels | Key-value tags. Find objects with `-l`. Not inherited from the namespace |
| `apply` vs `create` | `apply` is safe to repeat (`unchanged`). `create` fails if the object exists |
| Delete | `kubectl delete namespace peoplebank` removes everything inside it |
| ConfigMap | Non-sensitive config. Every value under `data` is a quoted string |
| Host names | `configserver`, `kafka`, `redis` ... must match Service names |
| Secret | `type: Opaque`, `stringData` for plain text. `describe` shows only sizes |
| Base64 | Encoding, not encryption. `-o yaml` shows the values |
| Changes | Env values are read once at start. Restart the pods after a change |

> 🎯 **Interview Tip:** "We keep one image for every environment and put the config outside it. In Kubernetes, non-sensitive values like service URLs go into a ConfigMap. The admin login goes into a Secret. All objects live in one namespace, so one command can clean up the app. I always tell people that a Secret is only Base64-encoded, not encrypted. Anyone who can read it can decode it. So we limit who can read Secrets, and for real passwords we use a tool like HashiCorp Vault or External Secrets Operator. Also, env values are read once at container start, so after a ConfigMap change we restart the Deployment."
