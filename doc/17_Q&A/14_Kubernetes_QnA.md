# Kubernetes — Q&A

**Kubernetes — Q&A** | Interview questions on container orchestration, the Kubernetes architecture, Pods, Deployments, ConfigMaps and Secrets, resources and probes, self-healing, rolling updates and rollbacks, Service types, and why hand-written manifests lead to Helm.

- [1. Why Kubernetes & Its Architecture](#k8s-architecture)
- [2. First Objects: Pod, Deployment, ConfigMap, Secret](#k8s-objects)
- [3. Deploying the Infrastructure & the Microservices](#k8s-deploying)
- [4. Self-Healing, Scaling & Rollouts](#k8s-rollouts)
- [5. Service Types & Manual Manifests](#k8s-services)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Why Kubernetes & Its Architecture](#k8s-architecture) | 5 |
| 2 | [First Objects: Pod, Deployment, ConfigMap, Secret](#k8s-objects) | 4 |
| 3 | [Deploying the Infrastructure & the Microservices](#k8s-deploying) | 5 |
| 4 | [Self-Healing, Scaling & Rollouts](#k8s-rollouts) | 4 |
| 5 | [Service Types & Manual Manifests](#k8s-services) | 4 |
| | **Total** | **22** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [Why Kubernetes and its architecture](../12_kubernetes/15_kubernetes/01_Why_Kubernetes_and_Its_Architecture.md) · [Local cluster, first objects, ConfigMaps and Secrets](../12_kubernetes/15_kubernetes/02_Local_Cluster_First_Objects_ConfigMaps_and_Secrets.md) · [Deploying infrastructure and microservices](../12_kubernetes/15_kubernetes/03_Deploying_Infrastructure_and_Microservices.md) · [k9s, self-healing and rollouts](../12_kubernetes/15_kubernetes/04_k9s_Self_Healing_and_Rollouts.md) · [Service types and manual manifest problems](../12_kubernetes/15_kubernetes/05_Service_Types_and_Manual_Manifest_Problems.md)

---

<a id="k8s-architecture"></a>

## 1. Why Kubernetes & Its Architecture

1. **🎼 What is container orchestration, and why is Docker Compose not enough for production? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Container orchestration** means one system controls many containers on many servers. You say what you want. The system makes it happen and keeps it that way.

Docker packages one service. It does not manage 100 of them. Three jobs are too big to do by hand: **rollouts and rollbacks**, **self-healing**, and **autoscaling**. Docker Compose cannot do them:

| Need | Docker Compose | Kubernetes |
|---|---|---|
| Where containers run | All on **one** server | Spread over **many** servers (nodes) |
| Rollout with zero downtime | ❌️ No | ✅ Yes |
| Rollback | ❌️ No | ✅ Yes |
| Self-healing | Only `restart` rules on the same server | ✅ Health checks. It also moves work off a failed node. |
| Autoscaling | ❌️ No | ✅ Yes |
| Start order | `depends_on` | ❌️ None. Services must retry. |

**Kubernetes** (K8s) is an open-source system for this work. It automates the deployment, scaling and management of containers.

- ☁️ It is **cloud neutral**. The same concepts work on a laptop, on AWS, on Google Cloud and on Azure.
- 🏛️ Google built it from its experience with an internal system named **Borg**. It became open source in 2014.

🎯 **Interview Tip:** "Docker packages a service. Kubernetes runs many of them across many servers. I describe the desired state in YAML. Kubernetes then gives me rollouts, rollbacks, self-healing and scaling."

---

</details>

---

2. **🏗️ Explain the Kubernetes architecture. What runs on the control plane, and what runs on a worker node? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A cluster has two kinds of nodes. The **control plane** (master node) manages the cluster. The **worker nodes** run our services.

**Control plane:**

| Component | Job |
|---|---|
| 🚪 **kube-apiserver** | The front door. Every command and every internal call goes through it. It is the only part that talks to etcd. |
| 🗄️ **etcd** | The cluster's database. A distributed key-value store. It holds the desired state and the current state of every object. |
| 🧭 **Scheduler** | Picks a worker node for each new pod. It compares the pod's resource requests with the free capacity of each node. |
| 🔁 **Controller manager** | Runs the controllers. Each one compares the actual state with the desired state, and fixes the gap. |

**Worker node:**

| Component | Job |
|---|---|
| 🤖 **kubelet** | The agent on each node. It gets pod specs from the API server, starts the containers, runs the probes and reports the status. |
| 📦 **Container runtime** | Pulls images and runs containers. Examples: containerd, CRI-O. |
| 🔀 **kube-proxy** | Keeps the network rules on the node. The rules send traffic for a Service to one of its pods. |
| 🫛 **Pod** | The place where our containers run. |

```mermaid
flowchart LR
    U["kubectl"] -->|"YAML"| API["kube-apiserver<br/>control plane"]
    API <--> ETCD[("etcd<br/>cluster state")]
    SCH["Scheduler"] <--> API
    CM["Controller manager"] <--> API
    API <--> KL["kubelet<br/>worker node"]
    KL --> POD["Pod<br/>accounts container"]
    KP["kube-proxy<br/>worker node"] -.->|"network rules"| POD

    classDef user fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef api fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef store fill:#D97706,stroke:#D97706,color:#fff
    classDef worker fill:#059669,stroke:#059669,color:#fff
    classDef pod fill:#DC2626,stroke:#DC2626,color:#fff
    class U user
    class API,SCH,CM api
    class ETCD store
    class KL,KP worker
    class POD pod
```

🔑 **Key Point:** no component calls another one directly. Each one **watches the API server** and reacts. So the API server is the centre of every flow.

**What if a part fails?**

| Failure | Result |
|---|---|
| A worker node | Its pods are created again on healthy nodes |
| The control plane | Pods that already run keep running. But nothing is scheduled, scaled or healed until it is back. |

So a large cluster runs **more than one** control plane node.

📝 **Note:** since version 1.24, the kubelet does not use Docker Engine to run containers. It uses a runtime such as containerd. Images built with Docker, or with Jib as in this repo, still run. They follow the standard OCI (Open Container Initiative) image format.

---

</details>

---

3. **🔁 What is "desired state", and how does the reconcile loop work? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Term | Meaning | Example |
|---|---|---|
| **Desired state** | What you asked for in a manifest. Stored in etcd. | "Run 3 pods of accounts" |
| **Actual state** | What runs right now | 2 pods run. One has crashed. |
| **Controller** | A loop that compares the two and fixes the gap | It creates 1 new pod |

The loop never stops:

1. **Observe:** read the actual state from the API server.
2. **Compare:** is it equal to the desired state?
3. **Act:** if not, create, update or delete objects.
4. **Repeat.**

This is the **declarative** approach. You say **what** you want. Kubernetes decides **how**.

| | Imperative | Declarative |
|---|---|---|
| Example | `kubectl create namespace peoplebank` | `kubectl apply -f kubernetes/00_namespace.yml` |
| Run it twice | Error: it already exists | `unchanged`. Safe to repeat. |
| Record | Only your terminal history | A file in Git. The team can review it. |
| Another cluster | Type every command again | Apply the same files |

🔑 **Key Point:** the loop does not depend on one event. It keeps comparing the full state. If it misses an event, the next check still sees the gap. This is why Kubernetes recovers by itself after many kinds of failure.

🎯 **Interview Tip:** "A manifest is my desired state. Controllers watch the actual state and work until both match. Self-healing, scaling and rollouts are all the same loop."

---

</details>

---

4. **🚀 What happens step by step after `kubectl apply -f kubernetes/09_accounts.yml`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

1. kubectl reads the YAML and sends it to the **kube-apiserver**.
2. The API server checks who you are and what you may do. Then it validates the object.
3. It stores the Deployment in **etcd**. kubectl prints `created`.
4. The **Deployment controller** sees the new Deployment. It creates a ReplicaSet.
5. The **ReplicaSet controller** sees 0 pods, but 1 is wanted. It creates a Pod object. The pod has no node yet, so it is `Pending`.
6. The **scheduler** sees a pod with no node. It picks a node with room for the requests (`250m` CPU, `384Mi` memory).
7. The **kubelet** on that node sees the pod. It asks the container runtime to pull `vikas9dev/accounts:s14` and start the container.
8. The kubelet runs the startup probe, then the readiness and liveness probes. It reports the status to the API server.
9. When the pod is ready, its IP is added to the `accounts` Service. **kube-proxy** updates the network rules. Now traffic reaches the pod.

⚠️ **Caution:** kubectl returns after step 3. So `created` does **not** mean "running". To wait for the pod, use:

```bash
kubectl rollout status deployment/accounts-deployment -n peoplebank
```

---

</details>

---

5. **📦 What is a Pod? How is it different from a container, and why can one Pod hold more than one container? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **Pod** is the smallest unit that Kubernetes deploys. Kubernetes does not run a container directly on a node. It puts the container inside a pod.

| | Container | Pod |
|---|---|---|
| What it is | One running process from an image | A wrapper around one or more containers |
| IP address | Uses the pod's IP | **One IP per pod** |
| Who manages it | The container runtime | Kubernetes |
| Unit of scaling | — | Kubernetes adds and removes **pods**, not containers |

Containers in the same pod share a lot:

- 🌐 **Network:** one IP address. They call each other on `localhost`. Two of them cannot use the same port.
- 💾 **Storage:** they can share volumes.
- 🧭 **Placement:** they always run on the same node. They start and stop together.

**Why more than one container?** For the **sidecar pattern**. A sidecar is a helper container that the main container needs. Two common examples: a log shipper, and a service mesh proxy.

| Rule | Reason |
|---|---|
| ✅ One pod = one microservice (plus its helpers) | Each service scales and restarts alone |
| ❌️ accounts and loans in one pod | You cannot scale one without the other |

📝 **Note:** in this repo, every pod has **one** container. There are no sidecars.

🔑 **Key Point:** pods are short-lived. A replaced pod gets a **new name and a new IP**. So we never create pods by hand: a Deployment does it. And we never call a pod IP: a Service gives a stable address.

---

</details>

---

<a id="k8s-objects"></a>

## 2. First Objects: Pod, Deployment, ConfigMap, Secret

1. **🧱 Why do we create a Deployment and not a bare Pod? Explain Deployment → ReplicaSet → Pod. 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A bare pod has no owner:

- If it is deleted, nothing creates it again.
- If its node fails, the pod is gone.
- It gets no rollout, no rollback and no scaling.

So we use a **Deployment**. It says: "I want N copies of a pod with this image." Kubernetes keeps that true.

| Object | Its one job | Created by |
|---|---|---|
| **Deployment** | Holds the desired state: the pod template and the replica count. Handles rollouts and rollbacks. | You |
| **ReplicaSet** | Keeps the right number of pods running | The Deployment |
| **Pod** | Runs the container | The ReplicaSet |

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: redis-deployment
  namespace: peoplebank
spec:
  replicas: 1
  selector:
    matchLabels:
      app: redis
  template:
    metadata:
      labels:
        app: redis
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
| `apiVersion: apps/v1` | Deployment is in the `apps` API group. Core objects (Pod, Service, ConfigMap, Secret, Namespace) use plain `v1`. |
| `replicas` | How many pods to keep running |
| `selector.matchLabels` | Which pods this Deployment owns |
| `template` | The blueprint for each pod |
| `containerPort` | Mostly documentation. It does not open or block a port. |

- 🔗 The pod name shows the chain: `redis-deployment-<replicaset-hash>-<pod-id>`.
- 🔄 A new image makes a **new ReplicaSet**. The Deployment scales it up and scales the old one down.
- ⏪ The old ReplicaSet stays, with 0 pods. This is why a rollback is fast.

📝 **Note:** a Deployment fits **stateless** services. A database, or Kafka in production, uses a **StatefulSet**. It gives each pod a stable name and its own storage. This repo runs one Kafka broker as a Deployment, which is fine for learning.

---

</details>

---

2. **🏷️ What are labels and selectors? What breaks when they do not match? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

- A **label** is a key-value tag on an object. Example: `app: accounts`.
- A **selector** is a query on labels: "give me every pod with `app: accounts`".

Kubernetes objects do not point to each other by ID. They find each other by labels.

| Who selects | Field | What it finds |
|---|---|---|
| Deployment | `spec.selector.matchLabels` | The pods it owns |
| Service | `spec.selector` | The pods that get its traffic |
| You | `kubectl get all -n peoplebank -l app.kubernetes.io/part-of=peoplebank` | Every object of the app |

In this repo, the selectors use the short label `app: accounts`. Every object also has `app.kubernetes.io/part-of: peoplebank`.

**What breaks:**

| Mistake | Result |
|---|---|
| `selector.matchLabels` differs from `template.metadata.labels` | The API server **rejects** the Deployment |
| The Service selector matches no pod | The Service has **no endpoints**. The pods run fine, but every call to the Service fails. |

🛠️ **Test:** `kubectl describe service accounts -n peoplebank` has an **Endpoints** field. It must show a pod IP and port 8080. If it is empty, the selector is wrong, or no pod is ready.

⚠️ **Caution:**

- Labels are **not inherited**. A label on the namespace is not copied to the objects inside it.
- You cannot change a Deployment's selector after you create it. Delete the Deployment and create it again.

📝 **Note:** an **annotation** is also a key-value pair. But you cannot select by it. It holds extra data for tools. Example: `kubernetes.io/change-cause` for the rollout history.

---

</details>

---

3. **📁 What is a namespace, and when do you create one? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **namespace** is a folder inside the cluster. It groups related objects.

| Benefit | Meaning |
|---|---|
| 🗂️ Organization | All objects of one app or one environment stay together |
| 🏷️ No name conflicts | Two namespaces can each have a Service named `accounts` |
| 🧹 Easy cleanup | Delete the namespace, and everything inside it goes |
| 🔐 Control | Teams can set access rules and resource quotas for one namespace |

- An object with no namespace goes to `default`. Kubernetes keeps its own parts in `kube-system`.
- This repo puts every object in `peoplebank` (`00_namespace.yml`).
- You can split by **environment** (dev, QA, prod), by **application**, or by **team**.
- The namespace must exist **before** the objects that use it. So `00_namespace.yml` is the first file.
- A name may use only lowercase letters, numbers and hyphens.

⚠️ **Caution:**

- `kubectl delete namespace peoplebank` removes the **whole application** in one command.
- A namespace does not block network traffic. A pod in one namespace can still call a Service in another one. To block that, you need a NetworkPolicy.
- Always check the current context (`kubectl config get-contexts`) before `apply` or `delete`. It tells you which cluster you are on.

---

</details>

---

4. **🔐 ConfigMap vs Secret: what is the difference, and is a Secret encrypted? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

We build **one image** and run it in dev, QA and prod. So the configuration must live **outside** the image. Kubernetes has two objects for it:

| | ConfigMap | Secret |
|---|---|---|
| Stores | Non-sensitive values: URLs, ports, profile names | Sensitive values: usernames, passwords, API keys |
| `kubectl describe` shows | Every value in plain text | Only the key names and the size in bytes |
| Access rules | Usually open to the team | Can be limited to a few people |
| In this repo | `peoplebank-configmap` | `peoplebank-secrets` (the Keycloak admin login) |

The Secret of this repo (`02_secrets.yml`) has two keys: `KC_BOOTSTRAP_ADMIN_USERNAME` and `KC_BOOTSTRAP_ADMIN_PASSWORD`.

- `type: Opaque` is the general type: your own key-value pairs.
- With `stringData` you write plain text, and Kubernetes converts it to Base64. With `data` you write Base64 yourself.

**Is a Secret encrypted? No.** It is only **Base64-encoded**. Encryption needs a key to read the value. Encoding needs no key, so anyone can decode it:

```bash
kubectl get secret peoplebank-secrets -n peoplebank \
  -o jsonpath='{.data.KC_BOOTSTRAP_ADMIN_PASSWORD}' | base64 --decode
```

This prints `admin`. The stored value was `YWRtaW4=`.

**So what does a Secret give you?**

- 🔒 It is a separate object, so the cluster can limit **who** may read it.
- 🙈 `describe` does not print the values.
- 📌 The Deployment holds only a reference (`secretKeyRef`), not the password.

**What a real project adds:**

| Do | Do not |
|---|---|
| Turn on encryption at rest for etcd. By default it stores Secrets with no encryption. | Think that Base64 protects anything |
| Limit who can read Secrets | Commit real passwords to Git |
| Load the values from a secrets tool: HashiCorp Vault, Sealed Secrets, External Secrets Operator | Keep real passwords in a plain manifest |

⚠️ **Caution:** `kubectl apply` saves a copy of your manifest in an annotation (`kubectl.kubernetes.io/last-applied-configuration`). With `stringData`, that copy holds the **plain** values. `kubectl get secret ... -o yaml` shows it.

<details>
<summary><strong>🤔 Doubt: I changed the ConfigMap and applied it. Why does the service still use the old value?</strong></summary>

A value that arrives as an **environment variable** is read **once**, when the container starts.

- `kubectl apply` updates the ConfigMap object.
- The running container still has the old environment.
- So you must restart the pods:

```bash
kubectl rollout restart deployment/accounts-deployment -n peoplebank
```

This replaces the pods one by one, like a rolling update.

📝 **Note:** a ConfigMap can also be mounted as **files** in a volume. Kubernetes updates those files after a short delay. But the app must read the file again to see the new value.

---

</details>
<br/>

🎯 **Interview Tip:** "A Secret is Base64-encoded, not encrypted. Anyone who can read it can decode it. So we limit read access, encrypt etcd at rest, and keep real passwords in a tool such as Vault."

---

</details>

---

<a id="k8s-deploying"></a>

## 3. Deploying the Infrastructure & the Microservices

1. **⚖️ What are resource requests and limits? What happens when a container goes over its limit? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

```yaml
          resources:
            requests:
              cpu: 250m
              memory: 384Mi
            limits:
              cpu: 500m
              memory: 700Mi
```

These are the values of accounts, loans, cards and the gateway in this repo.

| Part | Meaning | Who uses it |
|---|---|---|
| `requests` | The **minimum** the container needs | The **scheduler**. It picks a node with this much free capacity. |
| `limits` | The **maximum** the container may use | The **node**, while the container runs |

| Unit | Meaning |
|---|---|
| `250m` CPU | 250 millicores = one quarter of a core. `1000m` = `"1"` = one full core. |
| `384Mi` memory | 384 mebibytes, close to 384 MB |

**Over the limit:**

| Resource | Result | Why |
|---|---|---|
| CPU | The container is **throttled**. It gets slower, but it keeps running. | CPU time can be shared |
| Memory | The container is **killed** (`OOMKilled`) and restarted | Memory cannot be taken back from a process |

**Wrong values:**

| Setting | Problem |
|---|---|
| No node has room for the requests | The pod stays `Pending` |
| Requests too high | Capacity is wasted. Fewer pods fit on a node. |
| Requests too low | The node gets too many pods. They fight for CPU and memory. |
| Memory limit too low | The container is killed again and again |

💡 **Pro Tip:** when a node runs out of memory, Kubernetes removes pods from it. Pods with no requests and limits go first. Pods with requests equal to limits go last. So set both for important services.

🎯 **Interview Tip:** "Requests are for the scheduler. Limits are the cap at run time. Over the CPU limit, the container is throttled. Over the memory limit, it is OOM-killed and restarted."

---

</details>

---

2. **🩺 Explain the liveness, readiness and startup probes. What happens when each one fails? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A probe is a health check. The **kubelet** runs it again and again.

| Probe | Question | If it fails |
|---|---|---|
| **Startup** | Has the app finished starting? | The other two probes wait. After too many failures, the container is restarted. |
| **Readiness** | Can it take traffic now? | **No restart.** The pod is removed from the Service until it passes again. |
| **Liveness** | Is it still alive? | The container is **restarted** |

The accounts probes in this repo:

```yaml
          startupProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8080
            failureThreshold: 60
            periodSeconds: 5
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8080
            periodSeconds: 10
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8080
            periodSeconds: 15
```

**Why a startup probe?** A slow app can get stuck in a restart loop:

1. The app is still starting. It does not answer.
2. The liveness probe fails. Kubernetes restarts the container.
3. It starts again, is slow again, and is restarted again.

The startup probe gives the app a start budget: `failureThreshold` × `periodSeconds`.

| Service | Budget |
|---|---|
| accounts | 60 × 5 s = 300 s |
| loans, cards, gateway, config server, Eureka | 30 × 5 s = 150 s |

If the app is up after 20 s, the probe passes at 20 s. Then readiness and liveness take over.

A probe can call an HTTP path (`httpGet`), open a TCP connection (`tcpSocket`) or run a command (`exec`). In this repo, Redis and Kafka use `tcpSocket`. Everything else uses `httpGet`.

- 🍃 Spring Boot Actuator has two health groups for Kubernetes: `/actuator/health/liveness` and `/actuator/health/readiness`. Spring Boot turns them on when it runs on Kubernetes.
- 🚦 A rolling update depends on the readiness probe. Without it, traffic goes to a pod that is still starting.

⚠️ **Caution:** keep the **liveness** check small. Do not let it check the database or another service. If the database is slow, every pod fails liveness and restarts. That makes the outage worse. A dependency check belongs in **readiness**.

🎯 **Interview Tip:** "Readiness failure means no traffic. Liveness failure means restart. The startup probe protects a slow app from liveness restarts."

---

</details>

---

3. **🔧 How do values from a ConfigMap or a Secret reach a Spring Boot container? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Through **environment variables** in the Deployment. There are three ways to set one:

| Way | Reads from | Example in this repo |
|---|---|---|
| `value` | The Deployment itself | `SPRING_APPLICATION_NAME: "accounts"` |
| `valueFrom.configMapKeyRef` | A key in a ConfigMap | The Eureka URL, the Kafka broker |
| `valueFrom.secretKeyRef` | A key in a Secret | The Keycloak admin password |

```yaml
          env:
            - name: SPRING_APPLICATION_NAME
              value: "accounts"
            - name: SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS
              valueFrom:
                configMapKeyRef:
                  name: peoplebank-configmap
                  key: KAFKA_BROKER
```

- 🏷️ The **key** (`KAFKA_BROKER`) and the **variable name** can differ. The key is only a label. Each Deployment picks the variable name its app expects.
- 🍃 Spring Boot uses **relaxed binding**. `SPRING_PROFILES_ACTIVE` becomes `spring.profiles.active`.
- 🙈 `kubectl describe pod` shows a Secret value only as a reference, never as text.
- 🔤 Every ConfigMap value must be a **string**. So the file has `REDIS_PORT: "6379"`, with quotes.

⚠️ **Caution:** the host names in the ConfigMap are **Service names**: `configserver:8071`, `eurekaserver:8070`, `kafka:9092`, `keycloak:7080`. They must match the Service names exactly. A wrong name fails only at run time, as a DNS error in the app's logs.

💡 **Pro Tip:** `envFrom` loads **every** key of a ConfigMap as a variable in one step. This repo picks the keys one by one, because the variable names differ from the key names.

---

</details>

---

4. **⏳ Kubernetes has no `depends_on`. How do you handle the start order, and what is `CrashLoopBackOff`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Say accounts starts before the config server is ready:

1. accounts cannot load its config. The container exits.
2. Kubernetes restarts it. It fails again.
3. Kubernetes waits longer before each restart. The pod shows **`CrashLoopBackOff`**.
4. When the config server is up, the next restart works.

`CrashLoopBackOff` is a **state**, not a root cause. It means: "the container keeps exiting, and I wait before the next try". The wait grows from 10 seconds up to 5 minutes.

**How to handle the order:**

| Option | How | Trade-off |
|---|---|---|
| Let it retry | `kubectl apply -f kubernetes/` and wait | Simple. But the start is slow, and the pod list looks broken for a while. |
| Deploy in order | Apply one file, then `kubectl rollout status`, then the next file | Clean start. But more commands or a script. |
| Init container | A small container in the pod waits for the dependency first | The wait is part of the manifest. More YAML. |

The order for this repo:

```bash
kubectl apply -f kubernetes/07_configserver.yml
kubectl rollout status deployment/configserver-deployment -n peoplebank

kubectl apply -f kubernetes/08_eurekaserver.yml
kubectl rollout status deployment/eurekaserver-deployment -n peoplebank
```

Infrastructure first (Redis, Grafana, Kafka, Keycloak). Then the config server, Eureka, the four services, and the gateway last.

🔑 **Key Point:** the order helps only on the first start. In a real cluster, any pod can restart at any time. So each service must survive a missing dependency **at any moment**: with retries, timeouts and a readiness probe. This is why Kubernetes has no `depends_on`.

---

</details>

---

5. **🩻 A pod is not healthy. How do you debug `Pending`, `ImagePullBackOff` and `CrashLoopBackOff`? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Status | Meaning | Where to look |
|---|---|---|
| `Pending` | No node has room for the pod's **requests** | `describe pod` → Events. Add capacity, or lower the requests. |
| `ImagePullBackOff` | The image cannot be pulled: wrong tag, or no access to the registry | `describe pod` → Events show the image name |
| `CrashLoopBackOff` | The container starts and exits, again and again | `logs --previous` shows why the last run died |
| `Running`, but `0/1` | The startup or readiness probe does not pass | `describe pod` → probe failures. Then the logs. |
| `RESTARTS` keeps growing | The liveness probe fails, or the container is `OOMKilled` | `describe pod` → `Last State` and its reason |

```bash
kubectl get pods -n peoplebank -o wide
kubectl describe pod <pod-name> -n peoplebank
kubectl logs <pod-name> -n peoplebank --previous
kubectl get events -n peoplebank --sort-by=.metadata.creationTimestamp
kubectl exec -it deploy/redis-deployment -n peoplebank -- redis-cli ping
```

A good order: **status → events → logs → inside the container**. The **Events** at the bottom of `describe pod` are the first place to look. `logs --previous` shows the container that crashed, not the new one.

- 🖥️ On a laptop, `Pending` usually means Docker Desktop has too little memory. Give it more in **Settings → Resources**.
- 🔌 For a Service problem, check `kubectl describe service <name>`. An empty **Endpoints** field means no ready pod matches the selector.

💡 **Pro Tip:** **k9s** is a terminal UI over the same kubeconfig. It shows a live pod list. One key gives describe (`d`), logs (`l`) or a shell (`s`). It does not replace kubectl: scripts and pipelines still use kubectl. On a production cluster, start it with `k9s --readonly`.

---

</details>

---

<a id="k8s-rollouts"></a>

## 4. Self-Healing, Scaling & Rollouts

1. **🩹 How does self-healing work in Kubernetes? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Self-healing** means: when something stops working, Kubernetes replaces it. Nobody has to act. It works on three levels:

| Level | Who acts | Trigger | What happens |
|---|---|---|---|
| Container | kubelet | The container crashes, or the liveness probe fails | The container restarts in the same pod. `RESTARTS` goes up. |
| Pod | ReplicaSet controller | A pod is deleted | A **new** pod is created: new name, new IP |
| Node | Control plane | A node stops reporting | After a timeout of about 5 minutes, its pods are created again on healthy nodes |

The demo from the course runs accounts with `replicas: 2` and deletes one pod. The ReplicaSet sees `current = 1` and `desired = 2`, so it creates a new pod within seconds. The events show it: `Killing` → `SuccessfulCreate` → Scheduled → Pulled → Created → Started.

- ✅ The second pod kept running the whole time. The Service sends traffic only to **ready** pods. So users notice nothing.
- ➖ The ReplicaSet also removes **extra** pods. Set `replicas` back to 1, and it deletes one.

**What self-healing does not do:**

| Limit | Detail |
|---|---|
| It does not fix a bug | A broken config just restarts again and again (`CrashLoopBackOff`) |
| It does not bring back data | This repo has no volumes. A new Keycloak pod has lost its clients and roles. |
| One replica still has a gap | While the only pod restarts, nobody serves the requests. Run at least 2 replicas. |

🎯 **Interview Tip:** "Self-healing is the reconcile loop. The kubelet restarts a failed container. The ReplicaSet replaces a missing pod. Pods of a failed node are created again on other nodes."

---

</details>

---

2. **📈 How do you scale a service on Kubernetes? What does autoscaling need? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**Manual scaling:**

| Way | Command | Note |
|---|---|---|
| Change the manifest | Set `replicas: 2`, then `kubectl apply -f kubernetes/09_accounts.yml` | ✅ The file in Git stays the source of truth |
| Quick command | `kubectl scale deployment/accounts-deployment --replicas=2 -n peoplebank` | ⚠️ The file still says 1. The next `apply` sets it back. |

The ReplicaSet creates one more pod. When the pod is ready, the Service sends traffic to both. In this part, the Eureka dashboard then shows two `ACCOUNTS` instances.

**Autoscaling** uses the **Horizontal Pod Autoscaler** (HPA). It changes the replica count by itself.

| HPA needs | Why |
|---|---|
| A metrics server in the cluster | It reads CPU and memory usage from there |
| CPU **requests** on the containers | The target is a percent of the request |
| A minimum and a maximum replica count | So it never scales to zero or without end |

This part does **not** use autoscaling. Every Deployment has a fixed `replicas: 1`. The local Docker Desktop cluster also has no metrics server.

**What makes a service easy to scale:**

- 🧊 It is **stateless**. Its data is in a database, in Redis or in Kafka, not in the pod's memory.
- 🚦 It has a readiness probe. So a new pod gets traffic only when it is ready.
- 💰 Each replica needs its full **requests**. If no node has room, the new pod stays `Pending`.

⚠️ **Caution:** not everything scales by a replica count. This repo runs **one** Kafka broker with a fixed node ID. Two copies of it would be two separate brokers, not one cluster.

---

</details>

---

3. **🔄 How does a rolling update work? What do `maxSurge` and `maxUnavailable` control? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **rolling update** replaces old pods with new pods step by step. Users always reach some healthy pods.

1. You change the **pod template**, for example the image tag. Then you run `kubectl apply`.
2. The Deployment saves a new **revision** and creates a new ReplicaSet.
3. It starts a few new pods.
4. It waits until a new pod passes its **readiness probe**.
5. Only then does it stop an old pod.
6. It repeats steps 3 to 5 until all pods are new.

| Setting | Meaning | Default |
|---|---|---|
| `maxSurge` | How many **extra** pods may run above `replicas` during the update | 25%, rounded up |
| `maxUnavailable` | How many pods may be **missing** below `replicas` during the update | 25%, rounded down |

An example with explicit values (not in this repo):

```yaml
spec:
  replicas: 4
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 0
```

Here the Deployment adds one new pod, waits for it, then removes one old pod. Capacity never drops below 4. The update is safe but slow. Higher values make it faster, with less spare capacity.

**Two strategies:**

| Strategy | How | Downtime | Used in this repo by |
|---|---|---|---|
| `RollingUpdate` (default) | New pod first, then the old pod stops | None | Every Deployment except Kafka |
| `Recreate` | All old pods stop first, then new pods start | Short | `05_kafka.yml`. Two brokers with the same node ID must not run together. |

**What zero downtime really needs:**

- 🚦 A **readiness probe**. Without it, traffic goes to a pod that is still starting.
- 🛑 A clean stop. The old pod gets a `SIGTERM` and a grace period of 30 seconds by default. It must finish its open requests in that time.
- 🔀 Old and new pods run **together** for a while. So the new version must work with the old API and the old database schema.

<details>
<summary><strong>🤔 Doubt: The gateway has one replica. 25% of 1 is 0.25. How can the update have no downtime?</strong></summary>

Kubernetes rounds the two values in different directions:

| Setting | 25% of 1 | Rounded | Meaning |
|---|---|---|---|
| `maxSurge` | 0.25 | **Up** to 1 | One extra pod may start |
| `maxUnavailable` | 0.25 | **Down** to 0 | No pod may be missing |

So the new gateway pod starts next to the old one. The old pod stops only after the new one is ready. At every moment, at least one gateway pod serves the users.

---

</details>
<br/>

🎯 **Interview Tip:** "Zero downtime is a Deployment with `RollingUpdate`, plus a readiness probe. The new pod must pass the probe before an old pod stops. `maxSurge` and `maxUnavailable` set the speed and the spare capacity."

---

</details>

---

4. **⏪ A release is broken. What does Kubernetes do, and how do you roll back? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The demo from the course uses an image tag that does not exist: `vikas9dev/gatewayserver:s111`.

| What you see | Why |
|---|---|
| The new pod shows `ImagePullBackOff` | The image cannot be pulled |
| The **old** pod is still `Running` | The new pod never gets ready, so the update never stops the old one |
| Requests still work | The Service sends traffic only to the old, ready pod |
| `kubectl rollout status` never finishes | It waits for the new pod |

After `progressDeadlineSeconds` (600 seconds by default), Kubernetes marks the rollout as **failed**.

⚠️ **Caution:** Kubernetes does **not** roll back by itself. It only keeps the old pods. The decision is yours.

```bash
kubectl rollout history deployment/gatewayserver-deployment -n peoplebank
kubectl rollout undo deployment/gatewayserver-deployment -n peoplebank
kubectl rollout undo deployment/gatewayserver-deployment --to-revision=1 -n peoplebank
```

Each change of the pod template is one **revision**. `rollout undo` goes back one revision. `--to-revision=1` goes back to a chosen one.

**How a rollback works:** the old ReplicaSet still exists, with 0 pods. Kubernetes scales it up again and scales the broken one down. Nothing is built. So a rollback is fast.

The history after the demo:

| Revision | Image | What happened |
|---|---|---|
| 1 | `s14` | The first deployment |
| 2 | `s11` | An upgrade |
| 3 | `s111` | The broken release |
| 4 | `s11` | The rollback. Revision 2 gets the **new** number 4, and 2 leaves the list. |

The highest number is always what runs now.

**Three traps:**

- 📄 A rollback changes only the **cluster**. The manifest still says `s111`. Fix the file in Git too. If you do not, the next `kubectl apply` brings the bug back.
- 🗄️ A rollback does not undo **data**. A database change made by the new version stays. So keep database changes backward compatible.
- 🐛 The readiness probe catches only a pod that cannot start. A release with a logic bug still passes the probe and rolls out fully. You need monitoring and alerts to catch that.

---

</details>

---

<a id="k8s-services"></a>

## 5. Service Types & Manual Manifests

1. **🔌 Why do we need a Service? How does it find its Pods, and how does DNS work inside the cluster? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Every pod has its own IP. But a replaced pod gets a **new** IP. So a client cannot use pod IPs.

A **Service** gives a group of pods:

- 🏷️ one **stable name**,
- 📍 one **stable IP** (the cluster IP),
- ⚖️ **load balancing** across the pods.

```yaml
apiVersion: v1
kind: Service
metadata:
  name: accounts
  namespace: peoplebank
spec:
  selector:
    app: accounts
  type: ClusterIP
  ports:
    - name: http
      protocol: TCP
      port: 8080
      targetPort: 8080
```

**How it finds its pods:**

1. The `selector` picks every pod with the label `app: accounts`.
2. Kubernetes keeps a list of the IPs of those pods. Only **ready** pods are on the list. These are the **endpoints**.
3. **kube-proxy** on each node turns the list into network rules.
4. A call to the cluster IP is sent to one of the pods.

**How DNS works:** the cluster runs its own DNS server. `metadata.name` of the Service becomes a DNS name.

| The caller is in | Name to use |
|---|---|
| The same namespace | `accounts:8080` |
| Another namespace | `accounts.peoplebank:8080` |
| Anywhere (full name) | `accounts.peoplebank.svc.cluster.local:8080` |

This is why the ConfigMap of this repo holds names such as `configserver:8071`, `kafka:9092` and `redis`. They are Service names.

📝 **Note:** not every Deployment needs a Service. In this repo, `message` has none. It only reads events from Kafka. Nothing calls it.

<details>
<summary><strong>🤔 Doubt: This part still runs Eureka. Who does the load balancing: Eureka or the Service?</strong></summary>

Both ways exist. They work at different places.

| | Eureka + Spring Cloud LoadBalancer | Kubernetes Service |
|---|---|---|
| Type | **Client-side** load balancing | **Server-side** load balancing |
| Who picks the instance | The calling service | The cluster network |
| Needs in the app | A discovery client library | Nothing. Only a DNS name. |
| Works for | Apps that use the library | Any container, in any language |

In this part, the services still register with Eureka. The calls between them use client-side load balancing, as before. The Services give stable names to the fixed parts (config server, Eureka, Kafka, Redis, Keycloak) and expose the gateway.

A later part of the course removes Eureka and lets the Kubernetes Services do this job.

📝 **Note:** a Service balances per **connection**, not per request. A client that keeps one long-lived connection keeps reaching the same pod.

---

</details>
<br/>

---

</details>

---

2. **🚪 Compare the Service types: ClusterIP, NodePort, LoadBalancer and ExternalName. 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Every Service gives a stable name and address. The **type** answers one question: who can reach it, and from where?

| Type | Who can reach it | How |
|---|---|---|
| `ClusterIP` (default) | Only pods **inside** the cluster | A stable internal IP |
| `NodePort` | Outside clients | A fixed port (30000–32767) opens on **every node** |
| `LoadBalancer` | Outside clients | **One** stable external address. In a cloud, it is a real load balancer. |
| `ExternalName` | Pods inside the cluster | A DNS alias for something **outside** the cluster. No selector, no pods. |

The first three are **layers**. Each type includes the one below it:

```mermaid
flowchart LR
    U["Users"] --> LB["LoadBalancer<br/>one external address"]
    LB --> N1["NodePort<br/>on node 1"]
    LB --> N2["NodePort<br/>on node 2"]
    N1 --> CIP["ClusterIP<br/>stable internal address"]
    N2 --> CIP
    CIP --> P["Ready pods"]

    classDef user fill:#D97706,stroke:#D97706,color:#fff
    classDef lb fill:#DC2626,stroke:#DC2626,color:#fff
    classDef np fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef cip fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef pod fill:#059669,stroke:#059669,color:#fff
    class U user
    class LB lb
    class N1,N2 np
    class CIP cip
    class P pod
```

**Three port fields:**

| Field | Where it lives | Who uses it |
|---|---|---|
| `port` | On the **Service** | Other pods: `cards:9000` |
| `targetPort` | On the **container** | The Service forwards to it. It must match `containerPort`. |
| `nodePort` | On **every node** | Clients outside the cluster: `<node-ip>:32000` |

`port` and `targetPort` can differ. The `keycloak` Service has `port: 7080` and `targetPort: 8080`. Pods call `keycloak:7080`. The container listens on 8080.

**Trade-offs:**

| Type | Good | Bad |
|---|---|---|
| `ClusterIP` | Safe. Free. | No outside access |
| `NodePort` | Simple. No cloud needed. | Clients must know a node IP and an odd port. Node IPs change. |
| `LoadBalancer` | One stable address for users | One cloud load balancer and one public IP **per Service**. That costs money. |
| `ExternalName` | Apps know only a name such as `database`. The real address can move. | Only a DNS alias. No load balancing. |

📝 **Note:** on a local Docker Desktop cluster, a `LoadBalancer` Service answers on `localhost`. So the gateway is at `http://localhost:8072`.

🎯 **Interview Tip:** "ClusterIP is internal and the default. NodePort opens a port on every node. LoadBalancer adds one external address on top of the node ports. ExternalName is only a DNS alias to something outside the cluster."

---

</details>

---

3. **🛡️ In this setup, only the gateway should be a LoadBalancer. Why? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

There are two reasons: **security** and **cost**.

**Security.** The gateway checks the access token. Suppose accounts is also a `LoadBalancer`:

| Call | Result |
|---|---|
| `POST localhost:8080/api/create` (direct to accounts) | ✅ Works, with **no token**. The call skips the gateway. |
| The same call when accounts is `ClusterIP` | ❌️ `Connection refused` |
| A call through the gateway on `localhost:8072` | ✅ Works. The gateway applies its rules first. |

So an internal service must not have an outside address.

**Cost.** In a cloud, each `LoadBalancer` Service creates one cloud load balancer with one public IP. 50 microservices mean 50 load balancers and 50 public IPs.

**The Service types of this repo:**

| Service | Type | Why |
|---|---|---|
| `gatewayserver` (8072) | LoadBalancer | The only way in for API calls |
| `accounts`, `loans`, `cards` | ClusterIP | Reached only through the gateway |
| `redis`, `kafka` | ClusterIP | Used only by other pods |
| `keycloak` (7080), `grafana-lgtm` (3000) | LoadBalancer | You open their web consoles in a browser |
| `configserver` (8071), `eurekaserver` (8070) | LoadBalancer | Only for local learning |
| `message` | No Service | Nothing calls it |

⚠️ **Caution:** in a real environment, make the config server and Eureka `ClusterIP` too. The config server can return secrets. It must not be open to the outside.

To test an internal service directly, forward a local port:

```bash
kubectl port-forward -n peoplebank svc/accounts 8080:8080
```

It works only while the command runs, and only on your machine.

💡 **Pro Tip:** real clusters often put an **Ingress** or the **Gateway API** in front. One load balancer then serves many HTTP apps, with routing by host name and path.

---

</details>

---

4. **😩 What are the problems with hand-written manifests, and why does Helm come next? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Plain manifests work. This part deploys the whole stack with 14 files. But the approach does not scale:

| # | Problem | Detail |
|---|---|---|
| 1 | ✍️ **Writing** | One file per service. Real projects have hundreds of services. |
| 2 | 📋 **Copying** | The files for accounts, loans and cards are almost the same. Only the name, image and port change. |
| 3 | 🌍 **Environments** | dev, QA and prod need different values. So each one needs its own copy of every file. |
| 4 | 🚀 **Installing and removing** | One `kubectl apply` or `kubectl delete` per file. No single "install the app" step. |

Problem 3 is the biggest. accounts may need 1 replica in dev, 3 in QA and 5 or more in prod. So 100 services × 3 environments = 300+ files. A change to all of them, such as a new label, means 300 edits.

`kubectl apply -f kubernetes/` applies a whole folder, and `kubectl delete namespace peoplebank` removes everything. But the files are still written and kept by hand.

**Helm** is a **package manager for Kubernetes**:

- 📄 You write **one template** per kind of object.
- 🔢 You keep **one values file** per environment: replicas, image tag, ports.
- 📦 Helm fills the templates and applies the result. The whole app installs, upgrades and uninstalls as **one unit**.

🔑 **Key Point:** Helm only **generates** the same manifests. If you cannot read a Deployment or a Service, you cannot fix a chart when its output is wrong. So learn the plain manifests first.

---

</details>

---
