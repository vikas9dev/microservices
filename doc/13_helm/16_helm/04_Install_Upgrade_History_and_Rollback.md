# Install, Upgrade, History and Rollback

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Service Charts and the Umbrella Chart](03_Service_Charts_and_the_Umbrella_Chart.md)  
> ➡️ Next: [Server-Side Discovery with Spring Cloud Kubernetes](../../14_server_side_service_discovery_and_load_balancing/17_kubernetes_service_discovery/01_Server_Side_Discovery_with_Spring_Cloud_Kubernetes.md)

> 💡 **No file in the repo changes in this note.** The upgrade demo edits `helm/peoplebank-services/gatewayserver/values.yaml` for a short time and then puts it back. The committed file keeps `tag: s14`.

> ⚠️ The charts were checked statically. A small renderer compared their output with the plain `kubernetes/` manifests. They have **not** been run with a real `helm lint`, `helm template` or `helm install` yet. The command output and demo results below are what the lecture shows.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Before You Install](#2--before-you-install)
3. [Build the Dependencies](#3--build-the-dependencies)
4. [Check the Chart Before You Install](#4--check-the-chart-before-you-install)
5. [Demo — Install the Whole Platform](#5--demo--install-the-whole-platform)
6. [Test the Platform](#6--test-the-platform)
7. [QA and Prod Releases](#7--qa-and-prod-releases)
8. [Demo — helm upgrade](#8--demo--helm-upgrade)
9. [Demo — helm history and helm rollback](#9--demo--helm-history-and-helm-rollback)
10. [Demo — helm uninstall](#10--demo--helm-uninstall)
11. [Course vs Repo](#11--course-vs-repo)
12. [Key Takeaways](#12--key-takeaways)

---

## 1. 🧭 Where We Are

The earlier notes built three kinds of chart:

| Chart | Type | Job |
|---|---|---|
| `peoplebank-common` | Library | Shared templates. Installs nothing by itself |
| `peoplebank-services/<svc>` | Application | One small chart per service (7 charts) |
| `peoplebank-platform` | Application (umbrella) | The chart you install. It pulls in all the others |

This note uses them. It covers the full life of a Helm **release**:

```mermaid
flowchart LR
    B["dependency build"] --> L["lint"]
    L --> T["template"]
    T --> D["install<br/>--dry-run=server"]
    D --> I["install"]
    I --> U["upgrade"]
    U --> R["rollback"]
    R --> X["uninstall"]
    classDef prep fill:#2563EB,stroke:#2563EB,color:#fff
    classDef check fill:#0891B2,stroke:#0891B2,color:#fff
    classDef run fill:#059669,stroke:#059669,color:#fff
    classDef change fill:#D97706,stroke:#D97706,color:#fff
    classDef stop fill:#DC2626,stroke:#DC2626,color:#fff
    class B prep
    class L,T,D check
    class I run
    class U,R change
    class X stop
```

A **release** is one installed copy of a chart. It has a name (here `peoplebank`). Helm gives it a new **revision** number each time it changes.

---

## 2. 🧰 Before You Install

The whole platform runs many containers. A laptop needs a lot of memory for it.

| Check | What the lecture does |
|---|---|
| Kubernetes is on | Docker Desktop → Kubernetes is enabled and shows **running** at the bottom |
| Enough resources | Docker Desktop → Settings → Resources. CPU (Central Processing Unit) to the maximum, memory to the maximum (about 12 GB), swap 1 or 2 GB |

The repo README adds two more checks:

| Check | Why |
|---|---|
| Delete the part 12 objects: `kubectl delete namespace peoplebank` | The Helm chart uses the same names and the same namespace |
| Stop Docker Compose | It uses the same host ports (8072, 7080, 3000 and so on) |

### One value to check

In the lecture, the platform `values.yaml` still had `springProfilesActive: prod`. The lecture changes it to `default`, because prod has its own overlay file.

In this repo it is already `default`:

```yaml
global:
  namespace: peoplebank
  partOf: peoplebank
  configMapName: peoplebank-configmap
  springProfilesActive: default
```

---

## 3. 📦 Build the Dependencies

The umbrella chart does not read the service chart folders directly. It uses **packaged copies** (`.tgz` files) inside its `charts/` folder. `helm dependency build` makes those copies.

> ⚠️ **Course vs repo:** the course commits `charts/*.tgz` and `Chart.lock`. This repo does **not**. `helm/.gitignore` ignores them. You must build them after every clone.

Order matters:

1. Each service chart first. Each one packs `peoplebank-common` into its own `charts/` folder.
2. The platform chart last. It packs the common chart and all 7 service charts.

From the `helm/` folder (this is the loop in the README):

```bash
cd helm
for d in peoplebank-services/*/ peoplebank-platform; do
  (cd "$d" && helm dependency build .)
done
```

Then check the result from the platform folder:

```bash
cd helm/peoplebank-platform
helm dependency list .
```

The output lists every dependency with its version, repository and **status**. Every status must be `ok`.

| | Course | This repo |
|---|---|---|
| Dependencies listed | 7 charts | 8 charts: `peoplebank-common` plus the 7 service charts (`configserver`, `eurekaserver`, `accounts`, `loans`, `cards`, `gatewayserver`, `message`) |

> 💡 Run `helm dependency build .` in `peoplebank-platform` again after **any** change to a service chart or to `peoplebank-common`. If you skip it, the umbrella chart still uses the old packed copy. Section 8 shows this.

---

## 4. 🔍 Check the Chart Before You Install

Helm gives three checks. Each one catches a different kind of mistake.

| Command | Talks to the cluster? | What it catches |
|---|---|---|
| `helm lint .` | No | A bad `Chart.yaml`, templates that do not render, output that is not valid YAML |
| `helm template peoplebank .` | No | Wrong values in the final YAML. You read the output yourself |
| `helm install peoplebank . --dry-run=server` | **Yes** | Object kinds and API versions the cluster does not know, and clashes with objects that already exist |

### helm lint

```bash
helm lint .
helm lint . -f values/values-qa.yaml
helm lint . -f values/values-prod.yaml
```

What the lecture shows:

| Line in the output | Meaning |
|---|---|
| `1 chart(s) linted, 0 chart(s) failed` | The chart is fine |
| `[INFO] Chart.yaml: icon is recommended` | Only a hint. An icon matters for charts you publish to a chart repository. `INFO` is not an error, so ignore it |

Lint with each overlay file too. A value that exists only in QA or prod can break a template.

### helm template

```bash
helm template peoplebank .
```

- `peoplebank` is the **release name**.
- Helm renders every template on your machine and prints the final Kubernetes YAML.
- It does not contact the cluster at all.

The output is long, because it holds the whole platform. The lecture reads the gateway Deployment in it:

| Part of the output | What it shows |
|---|---|
| `# Source: ...` comment | The template file this object came from |
| `metadata.labels` | All six labels |
| `metadata.namespace` | `peoplebank` |
| `spec.replicas`, the pod template labels | Filled from the values |
| `image`, `containerPort`, `env` | Filled from the values |

In this repo, the six labels on a Deployment come from `peoplebank.labels`:

```yaml
app: gatewayserver
app.kubernetes.io/name: gatewayserver
app.kubernetes.io/instance: peoplebank
app.kubernetes.io/part-of: peoplebank
app.kubernetes.io/managed-by: Helm
helm.sh/chart: gatewayserver-0.1.0
```

To render only **one** file, add `--show-only` with the template path inside the chart:

```bash
helm template peoplebank . --show-only charts/accounts/templates/deployment.yaml
```

This prints only the accounts Deployment.

> 🎯 **Debug rule from the lecture:** if the cluster does not look the way you expect, run `helm template` first. It shows the exact YAML that Helm sends. The answer is usually in there.

### helm install --dry-run=server

`helm template` never asks the cluster if it can accept the objects. A server dry run does:

```bash
helm install peoplebank . --dry-run=server
```

Helm connects to the cluster and goes through the install. It creates nothing.

| Output in the lecture | Meaning |
|---|---|
| `STATUS: pending-install` | Nothing was installed |
| `DESCRIPTION: Dry run complete` | All checks passed |
| Then all the YAML | What it would install |

What it catches that `helm template` misses:

- **Unknown kind or API version.** Suppose a template says `apiVersion: apps/v1beta9`. That version does not exist. The dry run fails with an error like `no matches for kind "Deployment" in version "apps/v1beta9"`. You find out before the real install.
- **Clashes** with objects that already exist in the cluster.

---

## 5. 🚀 Demo — Install the Whole Platform

From `helm/peoplebank-platform`:

```bash
helm install peoplebank .
```

Helm reads `Chart.yaml` in the current folder (`.`) and installs everything it describes.

### First try: the name is taken

In the lecture, the first install fails:

```text
Error: INSTALLATION FAILED: cannot re-use a name that is still in use
```

An older release with the same name was still there. The fix:

```bash
helm ls
helm uninstall peoplebank
helm install peoplebank .
```

`helm ls` (short for `helm list`) shows the releases. `helm uninstall` removes the old one. The second install works:

| Field | Value in the lecture |
|---|---|
| `STATUS` | `deployed` |
| `REVISION` | `1` |
| Description | `Install complete` |

### Where the namespace and the release live

The chart creates the `peoplebank` namespace itself, because `namespace.create: true` in `values.yaml`:

```yaml
{{- if .Values.namespace.create }}
apiVersion: v1
kind: Namespace
metadata:
  name: {{ .Values.global.namespace }}
  labels:
    {{- include "peoplebank.commonLabels" $ | nindent 4 }}
{{- end }}
```

So you do **not** add `-n peoplebank --create-namespace`:

| Flag set | What happens |
|---|---|
| `helm install peoplebank .` | ✅ Works. The chart creates the namespace |
| `helm install peoplebank . -n peoplebank --create-namespace` | ❌️ Helm 3 creates the namespace first, then the chart tries to create it again: "namespaces already exists" |

Helm stores its **release record** in the namespace it runs against. Here that is `default`, not `peoplebank`. So list releases with:

```bash
helm list -A
```

`-A` means all namespaces.

### Watch the pods start

```bash
kubectl get pods -n peoplebank -w
```

What the lecture shows in k9s, in the `peoplebank` namespace:

| Time | What you see |
|---|---|
| First | Only grafana, kafka, message and redis are running |
| Next minutes | Most other pods show 2 restarts, then more |
| End | Config server starts, then Eureka, then the business services. All pods run |

The restarts are expected. A service cannot start until the config server and Eureka are up. Kubernetes keeps restarting it until they are.

### Check the other objects

| Object | What the lecture shows |
|---|---|
| Services | gatewayserver, grafana and keycloak are `LoadBalancer`. The rest are `ClusterIP` |
| ConfigMap | One ConfigMap with all the values from `global` |
| Secret | One Secret with two keys |

In this repo, configserver (8071) and eurekaserver (8070) are also `LoadBalancer`, the same as part 12. The Secret's two keys are `KC_BOOTSTRAP_ADMIN_USERNAME` and `KC_BOOTSTRAP_ADMIN_PASSWORD`.

One command created the whole stack: 24 objects. With plain manifests that took one `kubectl apply` per file.

---

## 6. 🧪 Test the Platform

### Set up Keycloak again

Keycloak has no volume. A new install starts with an empty Keycloak. So create the client and roles again, like in the part 09 notes:

1. Open the admin console at `http://localhost:7080` (admin / admin).
2. **Clients** → create `peoplebank-callcenter-cc`.
3. Turn on **Client authentication**. In the flows, keep only **Service accounts roles**. Save.
4. Copy the client secret from the **Credentials** tab. In Postman, paste it into the `cc-client-secret` variable.
5. **Realm roles** → create `ACCOUNTS`, `CARDS` and `LOANS`.
6. Back in the client → **Service accounts roles** → **Assign role** → pick the three realm roles → **Assign**.

### Call the APIs through the gateway

| Request (gateway at `localhost:8072`) | Token? | Result in the lecture |
|---|---|---|
| Accounts create | Yes, a new client-credentials token | `201` |
| Cards create (same mobile number) | Yes, a new token | `201` (slow, but it works) |
| Loans create (same mobile number) | Yes, a new token | `201` |
| `GET /peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=1234567890` | No. GET calls are open | First try: cards and loans are `null`. Second try: all details |

The first `null` is a timeout. The laptop was slow under the load. The second call worked.

### Check observability

In Grafana (`http://localhost:3000`) → **Drilldown**:

| Check | Result in the lecture |
|---|---|
| Metrics | Metrics show for the services |
| Logs | gatewayserver logs show, with a trace ID |
| Click the trace ID | The full trace opens |

The install is complete and working. The lecture keeps this release for the next demos.

---

## 7. 🌍 QA and Prod Releases

A QA or prod setup is **another release** with another name and an overlay file:

```bash
helm install peoplebank-qa . -f values/values-qa.yaml
helm install peoplebank-prod . -f values/values-prod.yaml
```

The overlay holds only the changes:

| File | Namespace | Profile | Replicas |
|---|---|---|---|
| `values.yaml` (default) | `peoplebank` | `default` | 1 each |
| `values/values-qa.yaml` | `peoplebank-qa` | `qa` | 1 each |
| `values/values-prod.yaml` | `peoplebank-prod` | `prod` | 2 for accounts, loans, cards and gatewayserver |

The prod overlay sets the replica count per service, under the service's chart name:

```yaml
accounts:
  replicaCount: 2

loans:
  replicaCount: 2
```

> ⚠️ The lecture warns: **do not run prod on a laptop.** Two pods per service needs too much memory.

> ⚠️ **Repo note:** only one release at a time can hold the host ports (8072, 7080, 3000, 8070, 8071). The namespaces differ, but the LoadBalancer ports on `localhost` are shared.

---

## 8. ⬆️ Demo — helm upgrade

Sooner or later you change something: more replicas, or a new image. With plain manifests you used `kubectl apply` and `kubectl rollout`. With Helm you use `helm upgrade`.

### Step 1 — Change the gateway image tag

Open `helm/peoplebank-services/gatewayserver/values.yaml`. Change the tag from `s14` to `s11`:

```yaml
image:
  repository: vikas9dev/gatewayserver
  tag: s11
  pullPolicy: Always
```

`s11` is a gateway build from **before** the security part. It forwards requests with no token. So the change is easy to see.

### Step 2 — Rebuild the dependencies

The umbrella chart uses a **packed copy** of the gateway chart. It does not see your edit yet. Rebuild it from `helm/peoplebank-platform`:

```bash
helm dependency build .
```

This packs the changed gateway chart into `charts/` again.

### Step 3 — Run the upgrade

```bash
helm upgrade peoplebank .
```

- `peoplebank` is the same release name as the install.
- `.` is the chart folder.
- Pass the **same** values files you used at install. The lecture installed with defaults, so it passes none. A QA release would need `helm upgrade peoplebank-qa . -f values/values-qa.yaml`.

Helm compares the new YAML with the release and changes only what is different. The output shows **revision 2**.

### Step 4 — Watch and check

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant H as helm upgrade
    participant D as gatewayserver Deployment
    participant Old as Old pod (s14)
    participant New as New pod (s11)
    rect rgba(37,99,235,0.25)
        H->>D: new image tag s11 (revision 2)
        D->>New: create pod
    end
    rect rgba(217,119,6,0.25)
        Note over Old: still serves traffic
        New->>New: startup, then readiness probe passes
        D->>Old: terminate
    end
```

| What the lecture shows | Meaning |
|---|---|
| A new gateway pod starts next to the old one | Kubernetes does a rolling update |
| The new pod becomes healthy, then the old pod is deleted | No downtime |
| `d` (describe) on the new pod shows image tag `s11` | The upgrade worked |
| Postman: accounts create through the gateway, **no token** | `201 Created`. The gateway has no security now |

Only the gateway pod changed. Helm did not touch the other services.

> 💡 The same way works for any change, for example `replicaCount: 3` in a service's values. Edit, rebuild the dependencies, then `helm upgrade`.

---

## 9. ⏪ Demo — helm history and helm rollback

### Why Helm rollback is better

| | kubectl | Helm |
|---|---|---|
| What rolls back | One Deployment at a time (`kubectl rollout undo`) | The **whole release** |
| 5 services changed | 5 commands | 1 command |

### Step 1 — See the history

```bash
helm history peoplebank
```

The lecture shows two revisions:

| REVISION | STATUS | DESCRIPTION |
|---|---|---|
| 1 | superseded | Install complete |
| 2 | deployed | Upgrade complete |

Revision 2 is live. Revision 1 had the secure gateway.

### Step 2 — Roll back to revision 1

```bash
helm rollback peoplebank 1
```

The format is `helm rollback <release> <revision>`. The lecture shows `Rollback was a success`.

| What the lecture shows | Meaning |
|---|---|
| k9s: a new gateway pod starts with tag `s14` | Kubernetes rolls out the old values |
| The old `s11` pod is deleted | Rolling update again |
| `d` on the new pod shows `s14` | The pod runs the revision 1 image |
| Postman: accounts create, no token | `401 Unauthorized`. Security is back |

### Step 3 — History again

```bash
helm history peoplebank
```

| REVISION | STATUS | DESCRIPTION |
|---|---|---|
| 1 | superseded | Install complete |
| 2 | superseded | Upgrade complete |
| 3 | deployed | Rollback to 1 |

A rollback does **not** go back to revision 1. It makes a **new** revision (3) with the values of revision 1. The description `Rollback to 1` tells anyone later what happened.

```mermaid
flowchart LR
    R1["Rev 1<br/>install<br/>s14"] --> R2["Rev 2<br/>upgrade<br/>s11"]
    R2 --> R3["Rev 3<br/>rollback to 1<br/>s14"]
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef changed fill:#D97706,stroke:#D97706,color:#fff
    class R1,R3 ok
    class R2 changed
```

### Step 4 — Fix your files too

> ⚠️ **A rollback changes the cluster, not the files on your machine.** The gatewayserver `values.yaml` still says `s11`. The next `helm upgrade` would bring `s11` back.

So the lecture sets the tag back to `s14` in `helm/peoplebank-services/gatewayserver/values.yaml`. Then the files and the cluster match again.

---

## 10. 🗑️ Demo — helm uninstall

One command removes the whole release:

```bash
helm uninstall peoplebank
helm ls
```

What the lecture shows:

| Check | Result |
|---|---|
| `helm ls` | No release left |
| Dashboard, `peoplebank` namespace | Deployments and pods are deleted |
| After a few seconds | The namespace is deleted too |

The namespace goes too, because the chart created it. Compare with part 12:

| Task | Plain manifests | Helm |
|---|---|---|
| Install | `kubectl apply -f` per file (or the folder) | `helm install peoplebank .` |
| Change | Edit the file, `kubectl apply`, one Deployment at a time | Edit values, `helm upgrade peoplebank .` |
| Go back | `kubectl rollout undo` per Deployment | `helm rollback peoplebank 1` |
| Remove | `kubectl delete -f` per file, or delete the namespace | `helm uninstall peoplebank` |

---

## 11. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Names | The course bank's own chart, release and namespace names | `peoplebank-common`, `peoplebank-services`, `peoplebank-platform`, release `peoplebank`, namespace `peoplebank` |
| `charts/*.tgz`, `Chart.lock` | Committed | Not committed (`helm/.gitignore`). Run `helm dependency build`: service charts first, then the platform chart |
| `helm dependency list` | 7 dependencies | 8: the library chart plus 7 service charts |
| Default profile | Changed from `prod` to `default` in the lecture | Already `default` |
| Install command | `helm install <release> .` | `helm install peoplebank .` with no `-n` or `--create-namespace`. The chart creates the namespace |
| QA and prod overlays | Use `--create-namespace` | No namespace flags. Each overlay sets its own `global.namespace` |
| Prod replicas | 2 for all services | 2 for accounts, loans, cards and gatewayserver |
| LoadBalancer Services | gatewayserver, grafana, keycloak | Also configserver (8071) and eurekaserver (8070), the same as part 12 |
| Keycloak client | The course's own client name | `peoplebank-callcenter-cc`; Postman variable `cc-client-secret` |
| Images | Course images | `vikas9dev/<svc>:s14`, `redis:8`, `grafana/otel-lgtm:0.43.0`, `quay.io/keycloak/keycloak:26.7.3`, `apache/kafka:4.3.1` |
| Extra values | — | `image.pullPolicy` (Always), `springApplicationName`, gateway Redis timeouts, named ports, message port 9010 with probes and OTLP, profile for eurekaserver, accounts startup `failureThreshold: 60`, Kafka `enableServiceLinks: false` |
| Run status | Shown working in the lectures | Checked statically only (a renderer compared the output with `kubernetes/`). Not run with real Helm yet |
| Postman | — | Unchanged |

---

## 12. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Release | One installed copy of a chart, with a name and a revision number |
| Dependencies | `helm dependency build`: service charts first, then the platform. Again after any service chart change |
| `helm lint` | Checks the chart is well formed. `INFO` lines are not errors |
| `helm template` | Renders the final YAML on your machine. The best debug tool |
| `--show-only` | Renders one template, e.g. `charts/accounts/templates/deployment.yaml` |
| `--dry-run=server` | Asks the cluster. Catches unknown API versions and clashes. Creates nothing |
| `helm install` | One command for 24 objects. Pods restart until config server and Eureka are up |
| Namespace | The chart creates it. Do not add `--create-namespace`. Release record is in `default`: use `helm list -A` |
| Environments | Another release name plus `-f values/values-qa.yaml` or `values-prod.yaml` |
| `helm upgrade` | Pass the same `-f` files as at install. Only changed objects roll out. Revision goes up |
| `helm history` | Lists every revision with status and description |
| `helm rollback` | Rolls back the whole release in one command. Makes a **new** revision |
| Files vs cluster | A rollback does not change your files. Fix them by hand |
| `helm uninstall` | Removes every object, and the namespace the chart created |

> 🎯 **Interview Tip:** "We install the whole platform with one umbrella chart: `helm install peoplebank .`. Before that, `helm lint` checks the chart and `helm template` shows the exact YAML. A `--dry-run=server` install also checks API versions against the cluster. For a change, we edit the values, rebuild the dependencies and run `helm upgrade`, with the same values files as the install. Each install, upgrade or rollback is a numbered revision. `helm history` shows them. `helm rollback peoplebank 1` restores the whole release in one command, not one Deployment at a time. It creates a new revision, and it does not change the files in Git, so we fix those too. `helm uninstall` removes everything."
