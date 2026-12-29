# Deploying to Google Kubernetes Engine

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Helm Changes and Demo](../../14_server_side_service_discovery_and_load_balancing/17_kubernetes_service_discovery/02_Helm_Changes_and_Demo.md)  
> ➡️ Next: [Kubernetes Gateway API](../../16_kubernetes_gateway_api_and_tips/19_gateway_api_service_mesh_istio/01_Kubernetes_Gateway_API.md)

> 💡 **No file in the repo changes in this part.** It installs the same Helm charts from part 14 (`helm/`). Only the target cluster changes: a cloud cluster instead of Docker Desktop.

> ⚠️ **Not run by us.** Nobody ran this part on a real cloud account for this repo. The console steps, command output and demo results below are what the lecture shows. Cloud console screens and prices change often.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Kubernetes in the Cloud](#2--kubernetes-in-the-cloud)
3. [Cost Before You Start](#3--cost-before-you-start)
4. [Demo — Create a GKE Cluster](#4--demo--create-a-gke-cluster)
5. [Install and Set Up the gcloud CLI](#5--install-and-set-up-the-gcloud-cli)
6. [Connect kubectl and Helm to the Cluster](#6--connect-kubectl-and-helm-to-the-cluster)
7. [Demo — Install the Platform with Helm](#7--demo--install-the-platform-with-helm)
8. [Demo — Test with External IPs](#8--demo--test-with-external-ips)
9. [Clean Up — Delete Everything](#9--clean-up--delete-everything)
10. [Course vs Repo](#10--course-vs-repo)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 🧭 Where We Are

Until now, the whole platform ran on a **local** Kubernetes cluster (Docker Desktop). Part 14 made Helm the only way to install it:

```bash
cd helm/peoplebank-platform
helm install peoplebank .
```

This part runs the **same chart** on a cluster in the cloud. Nothing in the charts changes. Only two things are different:

| | Local cluster (Docker Desktop) | Cloud cluster (GKE) |
|---|---|---|
| Where the nodes run | Your laptop | Virtual machines in a Google data center |
| Who answers `kubectl` and `helm` | The local cluster | The remote cluster, through your kubeconfig |
| A `LoadBalancer` Service gets | `localhost` | A **public external IP** |
| Memory limit | Your laptop RAM | The machine type you pick per node |
| Cost | Free | You pay per hour while the cluster exists |

```mermaid
flowchart LR
    DEV["Your machine<br/>gcloud, kubectl, helm"] --> API["GKE control plane<br/>(managed by Google)"]
    API --> N1["Node 1"]
    API --> N2["Node 2"]
    API --> N3["Node 3"]
    LB["LoadBalancer<br/>public external IPs"] --> N1
    USER["Postman / browser"] --> LB
    classDef local fill:#2563EB,stroke:#2563EB,color:#fff
    classDef cloud fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef node fill:#059669,stroke:#059669,color:#fff
    classDef edge fill:#D97706,stroke:#D97706,color:#fff
    class DEV,USER local
    class API cloud
    class N1,N2,N3 node
    class LB edge
```

---

## 2. ☁️ Kubernetes in the Cloud

Kubernetes can run anywhere: on-premises, in a third-party data center, or with a cloud provider. One setup can even span more than one cloud.

But to build and run a cluster yourself is hard, most of all on-premises. So most companies use a **managed** Kubernetes service from a cloud provider. The provider runs the control plane for you.

| Cloud provider | Managed Kubernetes product | Full form |
|---|---|---|
| AWS (Amazon Web Services) | EKS | Elastic Kubernetes Service |
| GCP (Google Cloud Platform) | GKE | Google Kubernetes Engine |
| Azure (Microsoft) | AKS | Azure Kubernetes Service |

### Why the lecture uses GCP

| Reason | Detail from the lecture |
|---|---|
| Free credit | A new GCP account gets **$300** of free credit |
| Credit covers GKE | The credit is enough to create a GKE cluster and run all the services |
| Other clouds | AWS and Azure also give credits. The lecture says the AWS free credit cannot run a Kubernetes cluster |
| Time limit | The credit must be used within **90 days**. After that, it expires |

> 💡 The steps are close to the same on EKS and AKS. Only the console and the CLI tool change (`aws` or `az` instead of `gcloud`). The Helm part does not change at all.

---

## 3. 💰 Cost Before You Start

> ⚠️ **A cloud cluster costs money every hour it exists.** It does not matter if you use it or not. Delete it at the end of the demo (section 9).

| Item | What the lecture says |
|---|---|
| Sign-up | You must add a payment method (a credit card) |
| Existing customer | No free credit. You pay from the start |
| Demo length | About one hour |
| Cost of one hour | About $1 to $2 |
| Price shown for the default nodes | $0.24 per hour |
| Price shown after the bigger machine type | $0.95 per hour |
| If you forget to delete | "A surprise bill at the end of the month" |

If you do not want to give card details or spend money, that is fine. You can just watch the demo. The commands are the same as on Docker Desktop.

---

## 4. 🏗️ Demo — Create a GKE Cluster

### Step 1 — Create an account

1. Go to `cloud.google.com`.
2. Click **Get started for free** (or **Start free**).
3. Sign in with a Google account, or create a new one.
4. Add basic details and a payment method.
5. After login, the dashboard shows a banner to claim the $300 credit. Follow it.

The exact screens change by country and over time. So the lecture does not show every step.

### Step 2 — Create a project

The console lives at `console.cloud.google.com`.

1. Click the project picker → **New project**.
2. Give it a name (the lecture uses a demo name like "Kubernetes Cluster Setup Demo").
3. Click **Create**, then select the new project.
4. Make sure a **billing account** is linked to the project.

A project groups everything you create: the cluster, its VMs (virtual machines) and its load balancers. To delete the project later also deletes all of them.

### Step 3 — Enable Kubernetes Engine

1. In the search box, type **Kubernetes Engine** and open it.
2. The first time, GCP asks you to **enable** the API for this project. Click **Enable**.
3. Open **Clusters**. A new project shows no clusters.

### Step 4 — Pick Standard, not Autopilot

Click **Create**. GCP suggests **Autopilot** mode by default.

| Mode | Who manages the nodes | When to use |
|---|---|---|
| Autopilot | Google. It adds worker nodes based on the load | The recommended choice in real companies |
| Standard | You. You pick the node count and machine type | The lecture uses this to learn how a cluster is built |

To get Standard, click **Configure** next to Standard. On the newer screen, click **Switch to Standard cluster**.

### Step 5 — Set the cluster options

| Option | Value in the lecture | Why |
|---|---|---|
| Name | The default name (`cluster-1`) | No need to change it |
| Location type | **Zonal** | Cheaper than regional |
| Zone | `us-central1-a` | The zone also used in `gcloud init` later |
| Node pool → number of nodes | **3** (the default) | Three worker nodes |
| Node pool → Nodes → machine type | **`e2-standard-8`** | The default is too small |

The default machine type is too small for this platform:

| Machine type | vCPUs (virtual CPUs) | Memory | Enough? |
|---|---|---|---|
| `e2-medium` (default) | 2 | 4 GB | ❌️ No. The platform runs many containers |
| `e2-standard-8` | 8 (the lecture says "four cores") | 32 GB | ✅ Yes, the lecture's choice |

> 💡 One vCPU is one hardware thread. 8 vCPUs are 4 physical cores with 2 threads each. That is why the lecture says "four cores".

The price on the right side changes when you pick the bigger type: from **$0.24** to **$0.95** per hour in the lecture.

### Step 6 — Create

Click **Create**. The cluster takes **at least five minutes**. The status shows on the Clusters page. Use this time to install the CLI.

### The same thing with one command

The lecture uses the console. The `gcloud` CLI can do the same. This is not shown in the lecture:

```bash
gcloud container clusters create cluster-1 \
  --zone us-central1-a \
  --num-nodes 3 \
  --machine-type e2-standard-8
```

---

## 5. 🛠️ Install and Set Up the gcloud CLI

To talk to the remote cluster from your machine, you need the **Google Cloud CLI** (the Cloud SDK). The same tool works with every GCP product, not only Kubernetes. You could even create the cluster with it.

### Install

1. Go to `cloud.google.com/sdk` (stay logged in).
2. Click **Install Google Cloud CLI**.
3. Pick your operating system (Windows, macOS or Linux) and follow the steps.

Check the install:

```bash
gcloud version
```

If it prints the SDK version and its components, the install worked.

### Log in and pick the project

```bash
gcloud init
```

What the lecture does in the prompts:

| Prompt | Answer in the lecture |
|---|---|
| An old configuration exists | Option 1: re-initialize it with new settings |
| Login | The browser opens. Log in to your Google account |
| Choose an account | The account that owns the project |
| Pick a project | The new project (`<project-id>`) |
| Set a default compute region and zone? | Yes → `us-central1-a`, the same zone as the cluster |

At the end, gcloud says the CLI is configured and ready to use. It saves the login details on your machine.

### Check the cluster

Back in the console, the Clusters page now shows the cluster:

| Column | Value in the lecture |
|---|---|
| Nodes | 3 |
| Status | Healthy (green) |
| Cost | An estimated monthly cost |

Click the cluster name → **Nodes** to see the three worker nodes and their details.

---

## 6. 🔌 Connect kubectl and Helm to the Cluster

`kubectl` and `helm` do not know about GKE. They send commands to the cluster named in your **kubeconfig** file (`~/.kube/config`). So you add the GKE cluster to that file.

### Step 1 — Get the connect command

In the console, open the cluster → click **Connect**. GCP shows a ready command. Copy it and run it in your terminal:

```bash
gcloud container clusters get-credentials cluster-1 \
  --zone us-central1-a \
  --project <project-id>
```

The output says a **kubeconfig entry was generated** for `cluster-1`. The new entry also becomes the **current context**.

> 💡 Newer GKE versions also need the `gke-gcloud-auth-plugin` for `kubectl` to log in. Install it with `gcloud components install gke-gcloud-auth-plugin` if kubectl asks for it. The lecture does not show this step.

### Step 2 — Make sure no local cluster answers

In the lecture, the local cluster is fully off:

| Check | Result |
|---|---|
| Part 14 release | Uninstalled |
| Docker Desktop | Kubernetes stopped and Docker Desktop closed |
| `docker version` | Error: failed to connect to the Docker API |

So every `kubectl` and `helm` command now goes to the cluster in Google Cloud.

You do not have to close Docker Desktop. The **current context** decides where commands go:

```bash
kubectl config current-context
kubectl config get-contexts
kubectl config use-context docker-desktop
```

The GKE context name looks like `gke_<project-id>_us-central1-a_cluster-1`. Use `use-context` to switch between the two clusters.

### Step 3 — Check the connection

```bash
helm ls
kubectl get nodes
```

| Command | Result in the lecture |
|---|---|
| `helm ls` | No releases. The cluster is empty |
| `kubectl get nodes` | Three nodes, all `Ready` |

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant You as Your terminal
    participant G as gcloud
    participant K as kubeconfig
    participant C as GKE cluster
    rect rgba(5,150,105,0.25)
        You->>G: gcloud container clusters get-credentials
        G->>C: read the API address and CA (Certificate Authority) data
        G->>K: write a new entry, set the current context
    end
    rect rgba(37,99,235,0.25)
        You->>K: kubectl get nodes
        K->>C: send the call to the GKE API server
        C-->>You: 3 nodes, Ready
    end
```

---

## 7. 🚀 Demo — Install the Platform with Helm

The chart is the same one from part 14. Build the dependencies first if you have a fresh clone (see `helm/README.md`):

```bash
cd helm
for d in peoplebank-services/*/ peoplebank-platform; do
  (cd "$d" && helm dependency build .)
done
```

Then install from the platform folder:

```bash
cd peoplebank-platform
helm install peoplebank .
```

- `peoplebank` is the release name.
- `.` is the umbrella chart in the current folder.
- Do **not** add `-n peoplebank --create-namespace`. The chart creates the `peoplebank` namespace itself.

Helm prints a confirmation, the same as on Docker Desktop.

### Watch the pods

The lecture uses k9s. Type `:namespace`, pick `peoplebank`, and watch the pods. With plain kubectl:

```bash
kubectl get pods -n peoplebank -w
```

| Time | What the lecture shows |
|---|---|
| First minutes | Pods are being created. Some restart |
| After about 5 minutes | All pods run |

The restarts are expected, the same as on a laptop. A service waits for the config server and the discovery server.

### Look at the Services

In k9s, type `:svc`. With kubectl:

```bash
kubectl get svc -n peoplebank
```

This time, each `LoadBalancer` Service gets an **EXTERNAL-IP**. GKE creates a cloud load balancer for each one. These are **real public IP addresses**. Anyone on the internet can reach them.

In this repo, these Services are `LoadBalancer`:

| Service | Port | Open in a browser or Postman as |
|---|---|---|
| gatewayserver | 8072 | `http://<GATEWAY-EXTERNAL-IP>:8072` |
| keycloak | 7080 | `http://<KEYCLOAK-EXTERNAL-IP>:7080` |
| grafana-lgtm | 3000 | `http://<GRAFANA-EXTERNAL-IP>:3000` |
| configserver | 8071 | `http://<CONFIGSERVER-EXTERNAL-IP>:8071` |

accounts, loans, cards and the discovery server stay `ClusterIP`. You reach the business services only through the gateway.

> 💡 The EXTERNAL-IP column can show `<pending>` for a minute or two. GKE is still creating the load balancer. Run the command again.

> ⚠️ **No HTTPS, and the passwords are admin / admin.** The lecture says anyone with the IP can open your Keycloak and Grafana. In a real company, the DevOps team adds HTTPS (TLS = Transport Layer Security), real passwords and firewall rules. Keep the cluster up only for the demo.

---

## 8. 🧪 Demo — Test with External IPs

### Step 1 — Set up Keycloak again

Keycloak has no volume, so the new install starts empty. Open `http://<KEYCLOAK-EXTERNAL-IP>:7080` and log in with admin / admin. Then, as in the part 09 notes:

1. **Realm roles** → create `ACCOUNTS`, `LOANS` and `CARDS`.
2. **Clients** → create `peoplebank-callcenter-cc`.
3. Turn on **Client authentication** and **Service accounts roles**. Save.
4. In the client → **Service accounts roles** → **Assign role** → pick the three roles → **Assign**.
5. **Credentials** tab → copy the client secret (`<client-secret>`).
6. In Postman, paste it into the `cc-client-secret` collection variable.

### Step 2 — Point Postman at the cloud

In the lecture, the first call fails:

| Try | Result | Why |
|---|---|---|
| New token with the Keycloak IP, but the request URL still `localhost:8072` | `connection refused` | Nothing listens on `localhost` now |
| Request URL changed to the gateway external IP | `201` | The call reaches the gateway in GKE |

The lecture edits the URL in each request and the token URL in each Authorization tab.

> 💡 **Tip for this repo:** the Postman collection uses two variables for this. Change them once and every request follows:
>
> | Collection variable | Local value | Cloud value |
> |---|---|---|
> | `gateway-server` | `http://localhost:8072` | `http://<GATEWAY-EXTERNAL-IP>:8072` |
> | `keycloak` | `http://localhost:7080` | `http://<KEYCLOAK-EXTERNAL-IP>:7080` |
>
> The token URL is `{{keycloak}}/realms/master/protocol/openid-connect/token`, so it follows too.

### Step 3 — Call the APIs

Each POST needs a new client-credentials token (**Get New Access Token** in the Authorization tab).

| Request | Token? | Result in the lecture |
|---|---|---|
| Accounts create | Yes | `201` |
| Cards create (`mobileNumber=1234567890`) | Yes | `201` |
| Loans create (`mobileNumber=1234567890`) | Yes | `201` |
| `GET /peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=1234567890` | No | `404 Not Found` |

### Why the GET gave 404

The `404` is not a failure of the cloud setup. It comes from the data store:

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant P as Postman
    participant G as gatewayserver
    participant S as accounts Service
    participant A1 as accounts pod 1 (H2)
    participant A2 as accounts pod 2 (H2)
    rect rgba(5,150,105,0.25)
        P->>G: POST /accounts/api/create
        G->>S: forward
        S->>A1: saved in pod 1 memory only
    end
    rect rgba(220,38,38,0.25)
        P->>G: GET fetchCustomerDetails
        G->>S: forward
        S->>A2: pod 2 has no such customer
        A2-->>P: 404 Not Found
    end
```

- accounts runs **2 pods** (`replicaCount: 2` in `helm/peoplebank-services/accounts/values.yaml`).
- Each pod uses its own in-memory H2 database (`jdbc:h2:mem:testdb`).
- The create call saved the customer in one pod. The GET went to the other pod.

The lecture says this result still proves the point: the request went through the gateway, Keycloak and the Kubernetes Service, end to end, in the cloud. Send the GET a few more times. When it lands on the first pod, you get the full details.

> 💡 A real system uses a shared database (for example MySQL from part 04). Then every pod sees the same data.

### Grafana

Grafana is open at `http://<GRAFANA-EXTERNAL-IP>:3000`. The lecture does not open it in this demo. The same checks as part 13 apply: metrics, logs with a trace ID, and the trace.

---

## 9. 🧹 Clean Up — Delete Everything

The lecture is clear: **always delete the cluster after the demo.** Otherwise the nodes and load balancers keep running and you get a bill.

### Step 1 — Uninstall the release

```bash
helm uninstall peoplebank
```

This deletes the pods, Services and every other object of the release. It also deletes the `peoplebank` namespace, because the chart created it. Wait for it to finish.

Do this **before** you delete the cluster. Deleting the `LoadBalancer` Services also removes the cloud load balancers that GKE created for them.

### Step 2 — Delete the cluster

1. Console → **Kubernetes Engine** → **Clusters**.
2. Select the cluster → **Delete**.
3. Type the cluster name to confirm.
4. Wait. The delete takes a few minutes (about five in the lecture).

| Lecture advice | Why |
|---|---|
| Stay on the page until the list is empty | You can see when it is done |
| Click **Refresh** now and then | The page does not always update by itself |
| If it is still there after 5 minutes, delete it again | Sometimes the delete does not start in the background |

At the end, the list is empty and a notification says the cluster was deleted.

The CLI can do the same. This is not shown in the lecture:

```bash
gcloud container clusters delete cluster-1 --zone us-central1-a
gcloud container clusters list
```

### Step 3 — Point kubectl back home

The kubeconfig still has the GKE entry as the current context. Switch back before your next local session:

```bash
kubectl config use-context docker-desktop
```

```mermaid
flowchart LR
    U["helm uninstall<br/>peoplebank"] --> D["Delete cluster<br/>in the console"]
    D --> W["Wait and refresh<br/>until the list is empty"]
    W --> C["kubectl config<br/>use-context docker-desktop"]
    classDef step fill:#DC2626,stroke:#DC2626,color:#fff
    classDef check fill:#D97706,stroke:#D97706,color:#fff
    classDef done fill:#059669,stroke:#059669,color:#fff
    class U,D step
    class W check
    class C done
```

---

## 10. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Names | The course bank's chart, release, namespace and client names | Chart `peoplebank-platform`, release `peoplebank`, namespace `peoplebank`, client `peoplebank-callcenter-cc` |
| Chart used | The chart from the course's previous section | The part 14 charts in `helm/`, unchanged |
| `charts/*.tgz` | Committed | Not in Git. Run `helm dependency build` first (section 7) |
| Images | Course images | `vikas9dev/<svc>:s17` on Docker Hub |
| Discovery | Spring Cloud Kubernetes discovery server | The same (part 14) |
| LoadBalancer Services | gatewayserver, keycloak, grafana | Also configserver (8071) |
| accounts pods | 2 | 2 (`replicaCount: 2`) |
| Postman | Edits the URL in each request | Change the `gateway-server` and `keycloak` collection variables once |
| `e2-standard-8` | "Four cores, 32 GB" | 8 vCPUs (4 cores, 2 threads each), 32 GB |
| Run status | Shown working in the lecture | Not run on a cloud for this repo |

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Managed Kubernetes | GKE (Google), EKS (AWS), AKS (Azure). The provider runs the control plane |
| Why GCP here | $300 free credit for 90 days, enough to run a GKE cluster |
| Autopilot vs Standard | Autopilot: Google manages the nodes. Standard: you pick node count and machine type |
| Cluster size | 3 nodes of `e2-standard-8` (8 vCPUs, 32 GB). The `e2-medium` default is too small |
| Cost | About $0.95 per hour for this cluster. Delete it after the demo |
| `gcloud init` | Logs in and sets the default project, region and zone |
| `get-credentials` | Adds the cluster to kubeconfig and makes it the current context |
| Same commands | `helm install peoplebank .` and `kubectl` work the same as on a laptop |
| `LoadBalancer` | Gets a public external IP in the cloud, not `localhost` |
| Security | No HTTPS and admin / admin. Anyone with the IP can reach the UIs |
| 404 on GET | 2 accounts pods, each with its own H2 database. Not a cloud problem |
| Clean up | `helm uninstall`, then delete the cluster, then switch the kube context back |

> 🎯 **Interview Tip:** "The same Helm chart runs on a laptop and on GKE. Only the kubeconfig context changes. `gcloud container clusters get-credentials` adds the cluster to kubeconfig, and then `helm install peoplebank .` deploys the whole platform. On the cloud, each LoadBalancer Service gets a public IP, so we must add HTTPS and real passwords before real use. In a real company we would use Autopilot or a managed node pool, a shared database instead of in-memory H2, and we always delete demo clusters, because they cost money every hour."
