# Helm Basics and Chart Structure

> [!NOTE]
> 📖 **CONCEPT** — theory with short demos.  
> ⬅️ Previous: [Service Types and Manual Manifest Problems](../../12_kubernetes/15_kubernetes/05_Service_Types_and_Manual_Manifest_Problems.md)  
> ➡️ Next: [The Big Picture and the Library Chart](02_The_Big_Picture_and_the_Library_Chart.md)

> 💡 **The repo already has the final charts** in `helm/`. This note covers the basics with two course demos: the public `podinfo` chart and a chart made by `helm create`. Neither of them is in the repo. Run them in any scratch folder if you want to follow along.

## Contents

1. [Where We Are](#1--where-we-are)
2. [What Helm Is — a Package Manager](#2--what-helm-is--a-package-manager)
3. [Templates + Values = Manifests](#3--templates--values--manifests)
4. [Charts, Subcharts and the Umbrella Chart](#4--charts-subcharts-and-the-umbrella-chart)
5. [The Three Problems Helm Solves](#5--the-three-problems-helm-solves)
6. [Installing Helm](#6--installing-helm)
7. [Demo — Install the podinfo Chart](#7--demo--install-the-podinfo-chart)
8. [Demo — Override Values and See the Final Manifest](#8--demo--override-values-and-see-the-final-manifest)
9. [helm create — Your First Chart](#9--helm-create--your-first-chart)
10. [Chart.yaml and values.yaml](#10--chartyaml-and-valuesyaml)
11. [The charts/ Folder and Chart.lock](#11--the-charts-folder-and-chartlock)
12. [The templates/ Folder and Special Files](#12--the-templates-folder-and-special-files)
13. [Course vs Repo](#13--course-vs-repo)
14. [Key Takeaways](#14--key-takeaways)

---

## 1. 🧭 Where We Are

Part 12 deployed PeopleBank to Kubernetes (K8s) with plain manifest files in `kubernetes/`. That worked, but it had four problems:

| # | Problem with plain manifests |
|---|---|
| 1 | Many files to write and keep, one per service |
| 2 | One `kubectl apply -f` per file |
| 3 | One copy of every file per environment (dev, QA, prod) |
| 4 | One `kubectl delete -f` per file |

Part 12 ended with one sentence: **Helm is a package manager for Kubernetes.** This note explains what that means.

The plan:

1. What a package manager is, and how Helm removes duplicate YAML.
2. The three problems Helm solves.
3. Install Helm and a real public chart.
4. Create a chart with `helm create` and look at every file in it.

---

## 2. 📦 What Helm Is — a Package Manager

> **Helm is a package manager for Kubernetes.** It helps developers and DevOps teams manage Kubernetes applications, and all their manifest files, in a much easier way.

A **package manager** is a tool that installs, upgrades, manages versions of, and uninstalls software packages in the same way every time.

You already use one every day:

| Ecosystem | Package manager | What you write | What it does for you |
|---|---|---|---|
| Java | Maven / Gradle | A dependency in `pom.xml` with a version | Downloads the JAR and its own dependencies. Upgrades it when you change the version |
| JavaScript | npm | A dependency in `package.json` | Installs libraries like React |
| Python | pip | A package name | Installs the package |
| **Kubernetes** | **Helm** | A **chart** name and version | Installs, upgrades, rolls back and uninstalls a whole application in the cluster |

You never download a JAR by hand and copy it into your project. In the same way, with Helm you do not apply manifest files one by one.

That is why the Helm website calls Helm "the best way to find, share, and use software built for Kubernetes".

---

## 3. 🧩 Templates + Values = Manifests

### The duplication

The lecture puts the Service part of the accounts, loans and cards manifests side by side. The **skeleton** is the same in all three:

```yaml
apiVersion: v1          # same in all three
kind: Service           # same in all three
metadata:
  name: accounts        # changes: accounts / loans / cards
spec:
  selector:
    app: accounts       # changes
  type: ClusterIP       # can change per service
  ports:
    - name: http
      protocol: TCP
      port: 8080        # changes: 8080 / 8090 / 9000
      targetPort: 8080  # changes
```

Only a few **values** change. The structure stays the same.

### The Helm idea

| Piece | What it holds | Written how often |
|---|---|---|
| **Template** | The static structure, with placeholders for the dynamic parts | **Once**, for any number of services |
| **values.yaml** | The real values for one service | Once per service. It is small |
| **Rendered manifest** | Template + values = a normal Kubernetes manifest | Helm makes it for you at install time |

A placeholder is written inside **double curly braces**, for example `{{ .Values.serviceName }}`. Helm uses a template syntax based on the **Go** programming language. At install time, Helm reads the key from `values.yaml` and puts its value in the placeholder.

The lecture's sketch uses a key named `deploymentLabel`. This repo uses `serviceName` and `appLabel`. Here is the real Service template from `helm/peoplebank-common/templates/_service.tpl` (the check for `global` at the top is left out):

```yaml
apiVersion: v1
kind: Service
metadata:
  name: {{ .Values.serviceName }}
  namespace: {{ .Values.global.namespace }}
  labels:
    {{- include "peoplebank.labels" (dict "ctx" . "name" .Values.appLabel) | nindent 4 }}
spec:
  selector:
    app: {{ .Values.appLabel }}
  type: {{ .Values.service.type | default "ClusterIP" }}
  ports:
    - name: http
      protocol: TCP
      port: {{ .Values.service.port }}
      targetPort: {{ .Values.service.targetPort }}
```

And the matching part of `helm/peoplebank-services/accounts/values.yaml`:

```yaml
serviceName: accounts
appLabel: accounts

service:
  port: 8080
  targetPort: 8080
```

Notice the `type` line. accounts sets no `service.type`, so the template uses the default `ClusterIP`. The gateway's `values.yaml` sets `type: LoadBalancer`. **The Service type is no longer hard-coded.** Each service decides it in its own values.

```mermaid
flowchart LR
    T["One template<br/>_service.tpl"] --> H["Helm<br/>(render)"]
    VA["accounts<br/>values.yaml"] --> H
    VG["gatewayserver<br/>values.yaml"] --> H
    H --> MA["Service accounts<br/>ClusterIP, 8080"]
    H --> MG["Service gatewayserver<br/>LoadBalancer, 8072"]
    classDef tpl fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef val fill:#D97706,stroke:#D97706,color:#fff
    classDef helm fill:#2563EB,stroke:#2563EB,color:#fff
    classDef out fill:#059669,stroke:#059669,color:#fff
    class T tpl
    class VA,VG val
    class H helm
    class MA,MG out
```

So the team keeps the template once, and only a small `values.yaml` per service. You also do not apply the rendered files yourself. One Helm command renders and applies all of them.

---

## 4. 🌂 Charts, Subcharts and the Umbrella Chart

Helm packages the templates and the `values.yaml` file in a format called a **chart**.

> **A chart is a collection of files that describes a related set of Kubernetes resources.**

A chart can be as small as one microservice. It can also be a full stack: HTTP servers, REST APIs, databases and caches.

A chart can depend on other charts. These are **subcharts**. It works like Maven: your `pom.xml` lists dependencies, and they have their own dependencies, so you get a tree.

The usual setup in a real company:

| Chart | Role |
|---|---|
| One chart per microservice | Holds that service's templates and values |
| One parent chart, the **umbrella chart** | Lists all the service charts as dependencies. You install this one |

This repo follows that setup, with one more chart for shared templates:

```mermaid
flowchart TB
    P["peoplebank-platform<br/>(umbrella)"] --> S1["configserver"]
    P --> S2["accounts"]
    P --> S3["... 5 more<br/>service charts"]
    S1 --> C["peoplebank-common<br/>(library)"]
    S2 --> C
    S3 --> C
    classDef umb fill:#DC2626,stroke:#DC2626,color:#fff
    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef lib fill:#7C3AED,stroke:#7C3AED,color:#fff
    class P umb
    class S1,S2,S3 svc
    class C lib
```

The next note explains this picture in detail.

---

## 5. 🎯 The Three Problems Helm Solves

| # | Benefit | What it means |
|---|---|---|
| 1 | **Packaging** | All the YAML files of an application go into **one chart**. The chart has a version, and you can share it through public or private repositories |
| 2 | **Easy installation** | Install, upgrade or uninstall the whole application with **one command**. No `kubectl apply` per file |
| 3 | **Release and version management** | Each install creates a **release**. Each upgrade adds a new **revision** to its history. One command rolls the whole release back |

### Where charts are stored

- Today charts are often stored in **OCI (Open Container Initiative) registries**. These are the same registries that hold Docker images: Docker Hub, GitHub Container Registry, Amazon ECR (Elastic Container Registry).
- To find public charts, use **[Artifact Hub](https://artifacthub.io/)**. Choose **Browse all packages**, then filter by kind **Helm charts** and **Official**.
- Example: to run HashiCorp Vault in Kubernetes, you do not write a chart. You use the official chart from Artifact Hub and follow its instructions.

### Rollback: kubectl vs Helm

| | Plain `kubectl` | Helm |
|---|---|---|
| Rollback scope | One Deployment at a time (`kubectl rollout undo`) | The whole release |
| Services, ConfigMaps, Secrets | Not versioned at all | Part of the release revision |
| Bring back the whole app | Many commands | One `helm rollback` command |

Note 4 shows `helm upgrade`, `helm history` and `helm rollback` on the real PeopleBank release.

---

## 6. 🛠️ Installing Helm

The install steps are on [helm.sh](https://helm.sh/docs/intro/install/). Pick the command for your OS (Operating System):

| OS | Command |
|---|---|
| macOS (Homebrew) | `brew install helm` |
| Windows (Chocolatey) | `choco install kubernetes-helm` |
| Windows (Scoop) | `scoop install helm` |
| Ubuntu (snap) | `sudo snap install helm --classic` |

On Windows, the lecture suggests Chocolatey. Chocolatey is a package manager for Windows, like Homebrew on macOS. Install Chocolatey first: on its install page choose **Individual** and run the given command in PowerShell.

Check the install:

```bash
helm version
```

If it prints a version, Helm is ready.

### Helm needs no extra cluster setup

Helm uses the **same connection details as `kubectl`** (your kubeconfig file). So if `kubectl` commands work against your cluster, Helm works too. Part 12 already set this up.

> 💡 This repo's charts work with **Helm 3 or 4** (see `helm/README.md`).

---

## 7. 🚀 Demo — Install the podinfo Chart

**podinfo** is a tiny web app written in Go. Stefan Prodan, one of the maintainers of the Flux project, wrote it to show good practices for microservices on Kubernetes.

| Feature | Detail |
|---|---|
| Endpoints | Health checks, Prometheus metrics, a simple UI. It can even simulate failures |
| Why use it | Small and quick to download. CNCF (Cloud Native Computing Foundation) projects use it for tests and workshops |
| Where the chart lives | Source in the podinfo GitHub repo under `charts/podinfo`. Published to GitHub Container Registry as an OCI artifact |

### Step 1 — Find the chart

```bash
helm search hub podinfo
```

This searches [Artifact Hub](https://artifacthub.io/). The lecture gets two results.

### Step 2 — Install it

There are two ways to install the chart. Pick **one**. Both create a release named `my-podinfo`, so a second install with the same name fails with `cannot re-use a name that is still in use`.

#### Option A — From the OCI registry (no repo setup)

```bash
helm install my-podinfo oci://ghcr.io/stefanprodan/charts/podinfo --version <version>
```

| Part | Meaning |
|---|---|
| `my-podinfo` | The **release name**. You choose it |
| `oci://ghcr.io/stefanprodan/charts/podinfo` | Registry (`ghcr.io`), user, then the chart name |
| `--version <version>` | The chart version. Use the one on the podinfo docs page |

#### Option B — From a chart repository

This is the way Artifact Hub shows under **Install**. First add the repository, then install from it:

```bash
helm repo add podinfo https://stefanprodan.github.io/podinfo
helm repo update
helm install my-podinfo podinfo/podinfo --version <version>
```

| Command | What it does |
|---|---|
| `helm repo add podinfo <url>` | Saves the repository on your machine under the local name `podinfo` |
| `helm repo update` | Downloads the latest chart list from every added repository |
| `podinfo/podinfo` | `<repo name>/<chart name>`: the chart `podinfo` from the repo you named `podinfo` |

> ⚠️ If you skip `helm repo add`, the install fails with `Error: INSTALLATION FAILED: repo podinfo not found`. `helm search hub` only searches Artifact Hub. It does not add any repository on your machine. Option A needs no `repo add`, because the `oci://` path already says where the chart is.

The output says the chart was pulled and deployed. At the end it prints **NOTES**: a command to reach the app.

### Step 3 — Look at the chart without installing

```bash
helm show chart oci://ghcr.io/stefanprodan/charts/podinfo
```

This prints the chart's `Chart.yaml`: name, versions, source links and maintainers.

### Step 4 — Open the app

The Kubernetes dashboard (namespace `default`) shows a Deployment, a pod and a Service named `my-podinfo`.

The NOTES give a port-forward command that sends local port 8080 to the pod's port 9898. A short form of it:

```bash
kubectl port-forward deploy/my-podinfo 8080:9898
```

Keep that terminal open. `Ctrl+C` stops the forwarding. Then open `http://localhost:8080`. The page shows the pod information and a greeting. Other paths from the README, like `/metrics` and `/healthz`, also work.

### Step 5 — List and uninstall

```bash
helm list
helm uninstall my-podinfo
```

| Command | What the lecture shows |
|---|---|
| `helm list` | All releases. `my-podinfo` is there, with the name given at install |
| `helm uninstall my-podinfo` | All pods, Deployments and Services of the release are deleted. The dashboard is empty again |

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant U as You
    participant H as Helm CLI
    participant R as ghcr.io (OCI registry)
    participant K as Kubernetes API
    rect rgba(37,99,235,0.25)
        U->>H: helm install my-podinfo oci://...
        H->>R: pull chart (given --version)
        R-->>H: chart package
        H->>H: render templates + values.yaml
        H->>K: create Deployment, Service
        H-->>U: STATUS deployed + NOTES
    end
    rect rgba(217,119,6,0.25)
        U->>H: helm uninstall my-podinfo
        H->>K: delete every object of the release
    end
```

---

## 8. 🎛️ Demo — Override Values and See the Final Manifest

The first install used the **default values** from the chart's `values.yaml`. podinfo's defaults include `replicaCount`, log level, the image, a UI colour, a UI message and a logo.

You can override any value in two ways:

| Way | Example | Good for |
|---|---|---|
| `--set key=value` on the command line | `--set replicaCount=2` | One or two quick changes |
| `-f <file>` with your own values file | `-f values-qa.yaml` | Many changes, one file per environment |

The lecture installs again with two overrides:

```bash
helm install my-podinfo oci://ghcr.io/stefanprodan/charts/podinfo --version <version> \
  --set replicaCount=2 \
  --set ui.message="Welcome to PeopleBank"
```

What the lecture shows:

| Check | Result |
|---|---|
| Pods | **Two** pods, because `replicaCount` is 2 |
| UI after port-forward | Shows the custom message and the name of the pod that served the request |

### helm get manifest

The lecturer's favourite command:

```bash
helm get manifest my-podinfo
```

It prints the **final** manifests that Helm made and applied. Every placeholder is replaced. The Deployment shows `replicas: 2`, not the default 1.

This is the full process:

1. Helm takes the chart's templates.
2. It merges in the default `values.yaml`.
3. It applies your overrides on top.
4. It produces plain Kubernetes manifests and applies them.

Clean up with `helm uninstall my-podinfo`.

> 💡 For this repo, `helm template peoplebank .` (in `helm/peoplebank-platform`) renders the manifests on your machine, with no cluster. `helm get manifest peoplebank` shows what an installed release used.

---

## 9. 🏗️ helm create — Your First Chart

A chart is not magic. **It is a folder with a few files in a standard layout.** It is like a Maven project: everyone knows where `pom.xml`, `src/main/java` and `src/main/resources` are.

The easiest way to see the layout is to let Helm make it:

```bash
helm create myfirstchart
```

Helm makes a folder with the chart name. By default the chart deploys an NGINX web server. The main parts:

```text
myfirstchart/
├── .helmignore
├── Chart.yaml
├── values.yaml
├── charts/                  # empty
└── templates/
    ├── _helpers.tpl
    ├── NOTES.txt
    ├── deployment.yaml
    ├── service.yaml
    ├── ingress.yaml
    ├── hpa.yaml
    ├── ...
    └── tests/
        └── test-connection.yaml
```

| File / folder | Maven or Spring comparison | Job |
|---|---|---|
| `Chart.yaml` | `pom.xml` | The chart's ID card: name, versions, dependencies |
| `values.yaml` | `application.yaml` | The default settings |
| `charts/` | `~/.m2` repository | Packaged dependency charts |
| `templates/` | `src/main/...` | The manifest templates |
| `.helmignore` | `.gitignore` | Files left out of the package |

> 💡 `myfirstchart` is a course step only. It is not in this repo.

---

## 10. 📄 Chart.yaml and values.yaml

### Chart.yaml — the ID card

| Key | Meaning |
|---|---|
| `apiVersion: v2` | The chart format. `v2` is the standard for modern Helm |
| `name` | The chart name. `helm create` uses the name you gave |
| `description` | One line about what the chart does |
| `type` | `application` or `library` (see below) |
| `version` | Version of the **chart**: the templates, packaging and default values. Must follow semantic versioning, like `1.0.0` or `1.2.3` |
| `appVersion` | Version of the **app** inside, usually the Docker image tag |
| `dependencies` | Other charts this chart needs: name, version, repository. Like `<dependencies>` in `pom.xml` |
| Optional | `keywords`, `maintainers`, `home`, `icon` |

**`application` vs `library`:**

| Type | Can you install it? | What it holds |
|---|---|---|
| `application` | Yes | Templates that become real objects, for example the accounts service |
| `library` | No | Only reusable templates for other charts. Like a shared utility JAR |

**`version` vs `appVersion`** — students often mix them up. Think of a product in a box:

- The **app** is the product. The **chart** is the box.
- You can redesign the box and keep the product. You can put a new product in the same box.
- So the two versions change independently.

The real `helm/peoplebank-services/accounts/Chart.yaml`:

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

The chart version is `0.1.0`. The app version is `s14`, the same as the image tag `vikas9dev/accounts:s14`. The dependency uses a `file://` path, because the library chart lives in the same repo. `peoplebank-common` has `type: library`.

### values.yaml — the settings panel

`values.yaml` holds the **default** settings of the chart. `helm create` fills it with NGINX values: `replicaCount`, `image` (repository and tag), `service` (type and port) and more.

| Spring Boot | Helm |
|---|---|
| `application.yaml` holds app settings | `values.yaml` holds chart settings |
| Separate property files for dev, QA, prod | Separate values files for each environment. The chart stays the same |
| Override with an environment variable | Override with `--set` or `-f` |

This one idea is a large part of Helm's power. This repo uses it: `helm/peoplebank-platform/values/values-qa.yaml` and `values-prod.yaml` are small overlay files on top of one chart.

---

## 11. 📚 The charts/ Folder and Chart.lock

`charts/` holds the **subcharts**. After `helm create` it is empty.

When `Chart.yaml` lists dependencies, a dependency command fills it:

| Command | What it does |
|---|---|
| `helm dependency update` | Reads `dependencies` in `Chart.yaml`, downloads the charts into `charts/` as packaged `.tgz` files, and writes **`Chart.lock`** |
| `helm dependency build` | Rebuilds `charts/` from `Chart.lock`. With no lock file, it works like `update` |

`Chart.lock` records the **exact versions** Helm found. So everyone in the team gets the same dependencies. It is like Maven downloading JARs into `~/.m2` and pinning their versions.

`myfirstchart` has no dependencies, so the lecture shows no `Chart.lock` yet.

> ⚠️ **This repo does not commit `charts/*.tgz` or `Chart.lock`.** `helm/.gitignore` leaves them out. After every clone, and after you change a service chart or `peoplebank-common`, build them. Order matters: service charts first, then the platform chart.
>
> ```bash
> cd helm
> for d in peoplebank-services/*/ peoplebank-platform; do
>   (cd "$d" && helm dependency build .)
> done
> ```

---

## 12. 🗂️ The templates/ Folder and Special Files

`templates/` is the **heart of the chart**. It holds the manifest templates with the `{{ }}` placeholders. `deployment.yaml` looks like a normal Deployment, but many values are placeholders.

> **Rule:** every YAML file in `templates/` becomes a Kubernetes object when the chart is installed.

Some files are special:

| File | Becomes an object? | Job |
|---|---|---|
| `deployment.yaml`, `service.yaml`, `ingress.yaml`, `hpa.yaml` | ✅ Yes | Normal templates. HPA = Horizontal Pod Autoscaler |
| `_helpers.tpl` | ❌️ No | A name that starts with `_` is never deployed. It holds **named templates**: small reusable parts, like the full resource name or a common set of labels |
| `NOTES.txt` | ❌️ No | Text shown after a successful install or upgrade. It is a template too, so it can show the release name or the Service port |
| `tests/test-connection.yaml` | Only during `helm test` | A tiny pod that connects to your Service. `helm test <release>` runs it as a smoke test |

`_helpers.tpl` is the same idea as moving repeated logic into one Java method. Define it once, use it everywhere.

This repo pushes that idea further. The library chart `peoplebank-common` has only `_` files: `_labels.tpl`, `_deployment.tpl`, `_service.tpl` and `_configmap.tpl`. Each service template is one line:

```yaml
{{ include "peoplebank.service" . }}
```

### Files at the chart root

| File | Job |
|---|---|
| `.helmignore` | Like `.gitignore`. Lists files that Helm leaves out of the package: IDE settings, backup files, version control folders |
| `README.md` (optional) | How to use the chart |
| `values.schema.json` (optional) | Rules for the values, for example "`replicaCount` must be a number". Helm catches mistakes before anything is deployed |

Every chart in this repo has a `.helmignore`. It lists `.git/`, `.gitignore`, `*.swp`, `*.bak`, `*.tmp`, `*.orig` and `.DS_Store`.

Once you know these few parts, you can open any chart (podinfo, Kafka, Keycloak) and see how it is organised.

---

## 13. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Demo charts | `podinfo` and a `helm create` chart in a `section_16` folder | Not in the repo. Course steps only |
| Template keys | Sketch uses `.Values.deploymentLabel` | `serviceName`, `appLabel`, `service.type` (default `ClusterIP`), in `peoplebank-common` |
| Chart names | The course's own bank name | `peoplebank-common`, `peoplebank-services/<svc>`, `peoplebank-platform` |
| `charts/*.tgz`, `Chart.lock` | Committed | Not committed (`helm/.gitignore`). Run `helm dependency build`, service charts first |
| Helm version | Whatever `brew install helm` gives | Helm 3 or 4 |
| Run status | Shown working in the lectures | Charts checked statically against `kubernetes/` (same 24 objects plus Helm's labels). Not yet run with real `helm lint`, `helm template` or `helm install` |

---

## 14. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| What Helm is | A package manager for Kubernetes, like Maven for Java |
| Template | Static structure with `{{ .Values.x }}` placeholders. Go template syntax. Written once |
| values.yaml | Default values per chart. Override with `--set` or `-f` |
| Chart | A folder of templates and values that describes a set of Kubernetes resources |
| Umbrella chart | A parent chart that lists one chart per microservice as dependencies |
| Three benefits | Packaging, one-command install, release history with one-command rollback |
| Chart storage | OCI registries. Find public charts on Artifact Hub |
| Release | `helm install <name> <chart>` makes one. `helm list`, `helm uninstall <name>` |
| Final manifests | `helm get manifest <release>` shows what Helm applied |
| `version` vs `appVersion` | Chart (the box) vs app (the product). They change independently |
| `type` | `application` installs. `library` holds shared templates only |
| `charts/` + `Chart.lock` | Packaged subcharts and pinned versions. Built locally in this repo |
| `_` files | Named templates. Never deployed |

> 🎯 **Interview Tip:** "Helm is a package manager for Kubernetes. Our service manifests had the same skeleton, so we wrote one template with placeholders and a small values file per service. Helm renders them and applies everything with one command. Each install is a release with a revision history, so one `helm rollback` brings back the whole app, not just one Deployment. A chart has `Chart.yaml` with the chart version and the app version, `values.yaml` with defaults, `templates/`, and `charts/` for subcharts. We used a library chart for the shared templates and an umbrella chart that installs all services. Environments are just different values files."
