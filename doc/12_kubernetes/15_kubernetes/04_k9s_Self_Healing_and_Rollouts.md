# k9s, Self-Healing and Rollouts

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Deploying Infrastructure and Microservices](03_Deploying_Infrastructure_and_Microservices.md)  
> ➡️ Next: [Service Types and Manual Manifest Problems](05_Service_Types_and_Manual_Manifest_Problems.md)

> 💡 **No file in the repo changes in this note.** The demos edit `kubernetes/09_accounts.yml` and `kubernetes/13_gateway.yml` for a short time and then put them back. The committed files keep `replicas: 1` and the image `vikas9dev/<service>:s14`.

> ⚠️ The repo manifests were checked statically (the YAML parses, and keys, selectors, ports and probes match). They have **not** been run on a cluster yet. The demo results below are what the lecture shows.

## Contents

1. [Where We Are](#1--where-we-are)
2. [What k9s Is](#2--what-k9s-is)
3. [Install and Start k9s](#3--install-and-start-k9s)
4. [Move Around in k9s](#4--move-around-in-k9s)
5. [kubectl Tasks the k9s Way](#5--kubectl-tasks-the-k9s-way)
6. [Read-Only Mode](#6--read-only-mode)
7. [Demo — Self-Healing with a ReplicaSet](#7--demo--self-healing-with-a-replicaset)
8. [How a Rolling Update Works](#8--how-a-rolling-update-works)
9. [Demo — Roll Out a New Gateway Version](#9--demo--roll-out-a-new-gateway-version)
10. [Demo — A Bad Release and a Rollback](#10--demo--a-bad-release-and-a-rollback)
11. [Course vs Repo](#11--course-vs-repo)
12. [Key Takeaways](#12--key-takeaways)

---

## 1. 🧭 Where We Are

Note 3 deployed the full PeopleBank stack into the `peoplebank` namespace. Every Deployment runs one pod.

At the start of this section, the course listed problems that plain Docker Compose cannot solve. This note shows two of them in action:

| Problem | Kubernetes feature | Section |
|---|---|---|
| A container dies and nobody restarts it | **Self-healing** by the ReplicaSet | 7 |
| A new release needs downtime, and going back is hard | **Rolling update** and **rollback** | 8–10 |

First, the note adds a tool that makes the cluster easier to watch: **k9s**.

---

## 2. 🐶 What k9s Is

So far we typed many `kubectl` commands (`get pods`, `describe pod`, `logs`, `get services`). kubectl is the Kubernetes CLI (Command Line Interface). Two things get boring fast:

- You type `-n peoplebank` every time.
- You copy a long, random pod name every time.

**k9s** is a terminal UI (User Interface) for Kubernetes.

| | kubectl | k9s |
|---|---|---|
| Output | One-time output per command | A live screen that refreshes by itself |
| How you work | Type a full command | Move with the arrow keys, act with one key |
| Example | `kubectl describe pod <long-name>` | Select the pod, press `d` |

The name is a play on K8s (Kubernetes). It sounds like "canines" (dogs), so the logo is a dog.

### Why learn kubectl first?

k9s does **not** replace kubectl.

- k9s uses the same connection settings as kubectl. It shows the same data in an easier way.
- Scripts and CI/CD (Continuous Integration / Continuous Delivery) pipelines use kubectl.
- Some servers do not let you install extra tools.
- Interviewers expect you to know kubectl commands.

> 🎯 kubectl is the base skill. k9s makes your daily work faster once you know the base.

---

## 3. 📥 Install and Start k9s

k9s is open source. It runs on macOS, Linux and Windows. The official website has an **Installation** page:

| OS | Package manager shown on the site |
|---|---|
| macOS | Homebrew, MacPorts |
| Linux | Homebrew, pacman, and others |
| Windows | Scoop or Chocolatey (install the package manager first) |

On macOS:

```bash
brew install derailed/k9s/k9s
```

<details>
<summary>🐧 Commands to install k9s on Linux / Ubuntu (no sudo)</summary>

These commands take the latest release from the k9s GitHub page, check it, and put it in `~/.local/bin`. This is the same folder as `kubectl` in note 2.

```bash
cd /tmp
V=$(curl -fsSL https://api.github.com/repos/derailed/k9s/releases/latest | grep -m1 '"tag_name"' | cut -d'"' -f4)
echo "k9s $V"                                          # e.g. k9s v0.60.0
curl -fsSLO "https://github.com/derailed/k9s/releases/download/${V}/k9s_Linux_amd64.tar.gz"
curl -fsSLO "https://github.com/derailed/k9s/releases/download/${V}/checksums.sha256"
grep ' k9s_Linux_amd64.tar.gz$' checksums.sha256 | sha256sum --check   # must print: OK
tar -xzf k9s_Linux_amd64.tar.gz k9s
mkdir -p ~/.local/bin
install -m 0755 k9s ~/.local/bin/k9s
rm k9s k9s_Linux_amd64.tar.gz checksums.sha256
k9s version --short
```

| Line | Why |
|---|---|
| `releases/latest` | Finds the newest version tag, so the commands do not go out of date |
| `checksums.sha256` | One file with the checksum of every download. `grep` picks our file's line, and `sha256sum --check` checks it. Stop if it does not print `OK` |
| `tar -xzf … k9s` | Takes only the `k9s` program out of the archive (it also has a README and a licence) |
| `~/.local/bin` | No `sudo` needed. If `k9s` is not found, open a new terminal |

- On an ARM laptop, change `amd64` to `arm64` in both places.
- Other ways: `brew install derailed/k9s/k9s` works on Linux too (if you use Homebrew), and `sudo snap install k9s --devmode` uses Snap.
- To update later, run the same commands again.

</details>

Check the install with `k9s version`. If it prints the version, the install worked.

### Which cluster does k9s use?

k9s reads the **same kubeconfig** as kubectl. It connects to the current kubectl context (see `kubectl config get-contexts`). Note 2 set `docker-desktop` as the current context. So k9s connects to the local cluster with no extra setup.

Start it with `k9s`, or start it inside the namespace directly. This saves one step:

```bash
k9s -n peoplebank
```

### The main screen

| Area | What it shows |
|---|---|
| Top left | Context, cluster name, k9s version, Kubernetes version |
| Top middle | Keyboard shortcuts for the current screen (they change per screen) |
| Top right | The k9s logo |
| Main area | A list of resources. Pods by default |

The pod list shows the name, READY, STATUS, RESTARTS, IP, NODE and AGE. This is the same data as `kubectl get pods -o wide`, but it refreshes every few seconds.

- Healthy pods look normal. A pod that has a problem or is still starting shows in another colour (red in the lecture).
- The CPU and memory columns show `n/a`. Live usage needs the **metrics server** add-on. The local Docker Desktop cluster does not have it. Everything else works.

---

## 4. 🧭 Move Around in k9s

### Namespaces

| Key | Shows pods from |
|---|---|
| `0` | All namespaces (including `kube-system`) |
| `1` | `peoplebank` |
| `2` | `default` |

The number keys appear only for namespaces you visited. For any other namespace, use the command bar.

### The command bar: `:`

The **colon** is the most important key. It opens a small command bar at the top. Type a resource name and press **Enter**.

| Type | Shows | Same as |
|---|---|---|
| `:pods` or `:po` | Pods | `kubectl get pods` |
| `:deploy` | Deployments with the ready count | `kubectl get deployments` |
| `:svc` | Services: type (ClusterIP / LoadBalancer), IPs, ports | `kubectl get services` |
| `:cm` | ConfigMaps. Select `peoplebank-configmap`, press Enter to see the keys | `kubectl get configmaps` |
| `:secrets` | Secrets, for example `peoplebank-secrets` | `kubectl get secrets` |
| `:ns` | Namespaces. Select one and press Enter | `kubectl get namespaces` |
| `:rs` | ReplicaSets | `kubectl get replicasets` |
| `:events` | Recent events | `kubectl get events` |
| `:ctx` | kubectl contexts (clusters) | `kubectl config get-contexts` |

- Full names and short names both work.
- k9s suggests a name while you type. Type `de`, press **Tab** to accept `deploy`, then press **Enter**.

### Two fun views

| Command | What it shows |
|---|---|
| `:xray deploy` | A tree: namespace → Deployment → pod → container → the ConfigMap or Secret it uses. The Keycloak tree shows the Secret |
| `:pulses` | A dashboard: how many pods, Deployments and other resources run, and their health |

### Other keys

| Key | Action |
|---|---|
| `/` + text | Filter the current list. `/gateway` shows only the gateway pod |
| `Esc` | Clear the filter, or go back one screen |
| `?` | Show every shortcut for the current screen |
| `:q` or `Ctrl+C` | Quit k9s |

---

## 5. 🛠️ kubectl Tasks the k9s Way

Go to `:pods` and select a pod with the arrow keys. Then press one key:

| kubectl command | k9s key | Notes |
|---|---|---|
| `kubectl describe pod <name>` | `d` | Full output, with the **Events** at the bottom. `Esc` goes back |
| `kubectl logs -f <name>` | `l` | The logs keep streaming while the screen is open |
| `kubectl get pod <name> -o yaml` | `y` | The live object. It has many more fields than your manifest, because Kubernetes adds its own |
| `kubectl exec -it <name> -- sh` | `s` | Opens a shell inside the container |
| `kubectl delete pod <name>` | `Ctrl+D` | Asks for confirmation first |

### Shell into Redis

In note 3 we checked Redis with a long `kubectl exec` command. In k9s:

1. Select the `redis` pod.
2. Press `s`.
3. Run `redis-cli ping`. Redis replies `PONG`.
4. Type `exit` to leave the container.

### Decode a Secret

1. Type `:secrets`.
2. Select `peoplebank-secrets`.
3. Press `x`.

k9s decodes the Base64 values and shows the plain username and password. With kubectl you decode each value by hand:

```bash
kubectl get secret peoplebank-secrets -n peoplebank \
  -o jsonpath='{.data.KC_BOOTSTRAP_ADMIN_PASSWORD}' | base64 --decode
```

> ⚠️ This also shows a risk. Anyone with access to the cluster can read a Secret in one second. Base64 is an encoding, not encryption. Real projects protect Secrets in other ways (see the comment in `02_secrets.yml`).

---

## 6. 🔒 Read-Only Mode

k9s is powerful. On a local cluster that is good for learning. On a production cluster, one wrong key can delete a resource.

Start k9s in read-only mode:

```bash
k9s --readonly
```

Next to the context, k9s now shows `[R]` (read-only: you can only look). A normal session shows `[RW]` (you can also edit, scale and delete).

> 💡 Make `--readonly` a habit when you connect to a real production cluster.

The demos in the next sections change the cluster. So start k9s in **normal** mode for them.

---

## 7. 🩹 Demo — Self-Healing with a ReplicaSet

**Self-healing** means: when a container stops working, Kubernetes replaces it with a new, healthy one. Nobody has to act.

### Who does the work

A Deployment creates a **ReplicaSet**. The ReplicaSet keeps the right number of pods running.

In k9s, type `:rs`. Each ReplicaSet has three columns:

| Column | Meaning |
|---|---|
| DESIRED | How many pods we asked for (`replicas`) |
| CURRENT | How many pods exist now |
| READY | How many pods are ready to serve traffic |

All of them show `1`, because every manifest sets `replicas: 1`. Kubernetes always works to make the current state equal the desired state.

```mermaid
flowchart LR
    A["Desired state<br/>replicas: 2"]:::violet --> B["ReplicaSet<br/>controller"]:::blue
    C["Current state<br/>pods running"]:::cyan --> B
    B -->|"too few"| D["Create pod"]:::green
    B -->|"too many"| E["Delete pod"]:::red
    classDef violet fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef blue fill:#2563EB,stroke:#2563EB,color:#fff
    classDef cyan fill:#0891B2,stroke:#0891B2,color:#fff
    classDef green fill:#059669,stroke:#059669,color:#fff
    classDef red fill:#DC2626,stroke:#DC2626,color:#fff
```

### Step 1 — Run two accounts pods

Open `kubernetes/09_accounts.yml` and change the Deployment's replica count from 1 to 2:

```yaml
spec:
  replicas: 2
  selector:
    matchLabels:
      app: accounts
```

Apply the file:

```bash
kubectl apply -f kubernetes/09_accounts.yml
```

The output says the Deployment is `configured` and the Service is `unchanged`. Kubernetes finds the one field that changed and updates only that.

Watch it in k9s:

| View | What the lecture shows |
|---|---|
| `:rs` | accounts: DESIRED `2`, CURRENT `2`, READY `1` at first |
| `:pods` | A second accounts pod, not ready yet (shown in red) |
| A little later | Both pods `1/1 Running`. The ReplicaSet shows `2 / 2 / 2` |
| Eureka dashboard (`http://localhost:8070`) | Two `ACCOUNTS` instances registered |

> 💡 In the lecture, the second pod took a while to start. The likely reason: too many containers on one laptop. Each accounts pod has a 700Mi memory limit.

### Step 2 — Break it on purpose

1. Go to `:pods`.
2. Select one accounts pod. (The lecture picks the newer one by its AGE. Either one works.)
3. Press `Ctrl+D`. Confirm with **Tab** and **Enter**.

What happens next:

| Moment | What you see |
|---|---|
| Right away | The old pod is `Terminating` |
| A few seconds later | A **new** accounts pod appears. Its AGE is a few seconds |
| While it starts | READY is `0/1`. The **startup probe** gives Spring Boot time to start |
| After a while | `1/1 Running` |
| `:rs` meanwhile | READY is lower than DESIRED, so the row shows in red |

We did nothing. The ReplicaSet saw `current = 1` and `desired = 2`, so it created a pod.

The other accounts pod kept running the whole time. So the `accounts` Service kept sending traffic to it. Users would notice nothing. This is one more reason to run more than one replica.

> 🎯 Plain Docker and Docker Compose cannot do this. A container orchestration platform watches the containers all the time and fixes them.

### Step 3 — See what happened

**Events.** Type `:events` (same as `kubectl get events`). Filter with `/accounts`.

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant U as You (k9s)
    participant P as Old accounts pod
    participant RS as accounts ReplicaSet
    participant N as New accounts pod
    rect rgba(220,38,38,0.25)
        U->>P: Ctrl+D (delete)
        P-->>RS: Killing (container stopped)
    end
    rect rgba(5,150,105,0.25)
        RS->>N: SuccessfulCreate (new pod)
        N->>N: Scheduled → Pulled → Created → Started
        N-->>RS: startup probe passes → Ready 1/1
    end
```

`Killing` is the moment we deleted the pod. `SuccessfulCreate` is the ReplicaSet creating a new one. The rest are the normal start events of the new pod.

**Describe the ReplicaSet.** Go to `:rs`, select the accounts ReplicaSet, press `d`. At the bottom, an event says it **created** a pod with the new pod's name.

Deleting a pod is only one case. Kubernetes also steps in when:

- the container crashes, or
- the **liveness probe** finds that the app is stuck.

### Step 4 — Put it back

Two replicas use more memory on a laptop. Set `replicas: 1` again in `09_accounts.yml` and apply it:

```bash
kubectl apply -f kubernetes/09_accounts.yml
```

The Deployment is `configured` again, and Kubernetes deletes the extra pod. So the ReplicaSet does not only add missing pods. It also removes extra ones. Either way, it matches the desired state.

---

## 8. 🔄 How a Rolling Update Works

In real projects we release often: every few days, or every few hours. Two questions come up:

1. How do we release a new version with **no downtime**?
2. If the new version is broken, how do we **go back** fast?

### Revisions

Each time the Deployment's **pod template** changes (for example, the image tag), Kubernetes saves a new **revision**. It is like the version history of a shared document.

```bash
kubectl rollout history deployment/gatewayserver-deployment -n peoplebank
```

At the start, the lecture shows one revision, `1`, with `CHANGE-CAUSE` `<none>`. The change cause is a short note, like a Git commit message.

### Two strategies

| Strategy | How it works | Used by |
|---|---|---|
| `Recreate` | Stop the old pod first, then start the new one. Short downtime | `05_kafka.yml` (two brokers must not run at once) |
| `RollingUpdate` | Start the new pod first. Wait until it passes the **readiness probe**. Only then stop the old pod | Every other Deployment. It is the **default** when `strategy` is not set |

`13_gateway.yml` sets no strategy, so the gateway uses `RollingUpdate`.

With one replica and the default settings (`maxSurge: 25%`, `maxUnavailable: 25%`), Kubernetes may add **one** extra pod and may remove **zero** pods early. So at every moment, at least one healthy gateway pod serves users.

### Why the readiness probe matters

Without a readiness probe, Kubernetes cannot know when the new pod is ready. It could send traffic to a pod that is still starting. This is the gateway's probe in the repo:

```yaml
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8072
            periodSeconds: 10
```

> 🎯 Always keep the startup, readiness and liveness probes in your manifests. A zero-downtime rollout depends on them.

---

## 9. 🚀 Demo — Roll Out a New Gateway Version

The demo uses the gateway. Every request goes through it, so it is a good place to show that users notice nothing.

### Step 1 — Change the image tag

Open `kubernetes/13_gateway.yml`. Change the image from `s14` to `s11`:

```yaml
        - name: gatewayserver
          image: vikas9dev/gatewayserver:s11
          imagePullPolicy: Always
```

Why `s11`? It is a gateway build from **before** the security part. With it, the gateway forwards requests with no token. So the change is easy to see. In a real project, this would be a new feature or a bug fix.

`imagePullPolicy: Always` tells Kubernetes to pull the image from Docker Hub on every start. It does **not** use images that exist only in your local Docker. So the tag must exist in your Docker Hub account.

### Step 2 — Apply and add a change cause

```bash
kubectl apply -f kubernetes/13_gateway.yml

kubectl annotate deployment/gatewayserver-deployment \
  kubernetes.io/change-cause="upgrade gateway to s11" -n peoplebank
```

The apply output: the Deployment is `configured`, the Service is `unchanged`. The annotation fills the `CHANGE-CAUSE` column.

### Step 3 — Watch the rollout in k9s

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant D as Deployment
    participant Old as Old pod (s14)
    participant New as New pod (s11)
    participant S as gatewayserver Service
    rect rgba(37,99,235,0.25)
        D->>New: create pod (new ReplicaSet)
        S->>Old: traffic still goes here
    end
    rect rgba(5,150,105,0.25)
        New->>New: startup → readiness probe passes
        S->>New: traffic now goes here too
        D->>Old: terminate
    end
```

| What the lecture shows | Meaning |
|---|---|
| Two gateway pods. The old one is hours old | The new pod starts next to the old one |
| The new pod becomes ready, then the old one is deleted | Rolling update, no downtime |
| `d` on the new pod shows the image tag `s11` | The new version runs |

### Step 4 — Test it

In Postman, use a request from the gateway folder that has **no** authorization. Create an account (for example with mobile number `1234567890`).

| Result | Why |
|---|---|
| `400 Bad Request` | A customer with this mobile number already exists. Use another number |
| `201 Created` | The gateway now runs without security |

We did not stop or start anything by hand. We changed one line, and Kubernetes rolled it out.

Run `kubectl rollout history` again. Now there are two revisions. Revision `2` has the change cause `upgrade gateway to s11`.

---

## 10. ⏪ Demo — A Bad Release and a Rollback

Not every release works. Let us make a broken one on purpose.

### Step 1 — Deploy a tag that does not exist

Change the tag to `s111`. No such image exists on Docker Hub.

```yaml
          image: vikas9dev/gatewayserver:s111
```

```bash
kubectl apply -f kubernetes/13_gateway.yml

kubectl annotate deployment/gatewayserver-deployment \
  kubernetes.io/change-cause="upgrade gateway to s111" -n peoplebank
```

### Step 2 — See the failure

| What the lecture shows | Meaning |
|---|---|
| A new gateway pod with status `ImagePullBackOff`, in red | Kubernetes cannot find the image. It retries and waits longer each time (same idea as `CrashLoopBackOff`) |
| The **old** pod (`s11`) is still `Running` | The new pod never becomes ready, so the rolling update never stops the old pod |
| A Postman request with a new mobile number still works | Users are not affected |

```bash
kubectl rollout status deployment/gatewayserver-deployment -n peoplebank
```

This command waits for the rollout to finish. It never finishes, because the new pod never becomes ready. Press `Ctrl+C` to stop it.

If you wait about **10 minutes** (`progressDeadlineSeconds`, default 600), Kubernetes marks the rollout as **failed**.

> ⚠️ Kubernetes does **not** roll back by itself. It protects you by keeping the old pod. The rollback decision is yours. Some teams add extra tools on top of Kubernetes for automatic rollback.

### Step 3 — Roll back one step

```bash
kubectl rollout undo deployment/gatewayserver-deployment -n peoplebank
```

The output says the Deployment is `rolled back`. In k9s:

- The broken `ImagePullBackOff` pod is gone.
- The gateway runs the previous working version (`s11`).
- `:rs` shows that Kubernetes did not build anything new. It scaled the old ReplicaSet back up.

### Step 4 — Read the history again

Run `kubectl rollout history` again. The lecture shows revisions `1`, `3` and `4`. Revision `2` is gone. Why?

| Revision | Image | What happened |
|---|---|---|
| 1 | `s14` | The first deployment |
| 2 | `s11` | The first upgrade |
| 3 | `s111` | The broken release |
| 4 | `s11` | The rollback. Kubernetes copied revision 2 into a **new** number 4 and removed 2 |

```mermaid
flowchart LR
    R1["Rev 1<br/>s14"]:::blue --> R2["Rev 2<br/>s11"]:::green
    R2 --> R3["Rev 3<br/>s111 broken"]:::red
    R3 -->|"rollout undo"| R4["Rev 4<br/>s11 (copy of 2)"]:::green
    classDef blue fill:#2563EB,stroke:#2563EB,color:#fff
    classDef green fill:#059669,stroke:#059669,color:#fff
    classDef red fill:#DC2626,stroke:#DC2626,color:#fff
```

> 💡 The highest revision number is always what runs now.

### Step 5 — Go back to a specific revision

`rollout undo` goes back **one** step by default. To go back to the original `s14` image:

```bash
kubectl rollout undo deployment/gatewayserver-deployment --to-revision=1 -n peoplebank
```

A new pod starts with `s14`. When it is ready, the `s11` pod is deleted. Check the new pod's logs (`l` in k9s) to confirm it started.

Now a request with no token gets **`401 Unauthorized`**. The `s14` gateway expects an access token again.

### Step 6 — Fix the manifest too

> ⚠️ The rollback changed only the **cluster**. The file `13_gateway.yml` still says `s111`.

If someone runs `kubectl apply -f kubernetes/13_gateway.yml` now, the broken version comes back. The manifest is the source of truth. After every rollback, update the manifest to match what runs. Here, set the tag back to `s14`:

```yaml
          image: vikas9dev/gatewayserver:s14
```

---

## 11. 🔀 Course vs Repo

| Topic | Course | This repo |
|---|---|---|
| Namespace | The course's own name | `peoplebank` (`k9s -n peoplebank`, `-n peoplebank` on every command) |
| ConfigMap / Secret names | The course's own names | `peoplebank-configmap`, `peoplebank-secrets` |
| Secret keys decoded with `x` | Keycloak admin username and password | Same: `KC_BOOTSTRAP_ADMIN_USERNAME` / `KC_BOOTSTRAP_ADMIN_PASSWORD` (dev-only `admin` / `admin`) |
| accounts Service | LoadBalancer | ClusterIP. The self-healing demo does not need outside access. Check the two instances on the Eureka dashboard (`localhost:8070`) |
| Gateway image for the rollout | The course author's `s11` image | `vikas9dev/gatewayserver:s11` is this repo's part 08 (observability) build, the last one without security. Use it only if that tag is on your Docker Hub |
| Change cause | Lecture calls it a "change-cause" label | It is an **annotation** with the key `kubernetes.io/change-cause` |
| k9s delete key | Lecture 12 says `d` deletes, lecture 13 uses `Ctrl+D` | `d` is describe. `Ctrl+D` is delete |

---

## 12. 🎯 Key Takeaways

| Topic | Remember |
|---|---|
| k9s | A live terminal UI over the same kubeconfig as kubectl. It does not replace kubectl |
| k9s basics | `:` + resource (`:pods`, `:deploy`, `:svc`, `:rs`, `:events`), `/` to filter, `?` for help |
| k9s actions | `d` describe, `l` logs, `y` YAML, `s` shell, `x` decode Secret, `Ctrl+D` delete |
| Safety | `k9s --readonly` on production clusters. Anyone with access can read Secrets |
| Self-healing | The ReplicaSet keeps CURRENT equal to DESIRED. It adds missing pods and removes extra ones |
| Triggers | A deleted pod, a crashed container, a failed liveness probe |
| Rolling update | The default strategy. New pod first, readiness probe passes, then the old pod stops |
| Bad release | The new pod never gets ready, so the old pod keeps serving. No automatic rollback |
| Rollback | `kubectl rollout undo` (one step) or `--to-revision=N`. A rollback creates a new revision number |
| Source of truth | After a rollback, fix the manifest too, or the next `apply` brings the bug back |

> 🎯 **Interview Tip:** When asked "how do you deploy with zero downtime on Kubernetes?", say: a Deployment with the `RollingUpdate` strategy, plus a readiness probe. The new pod must pass the probe before the old pod stops. If the release fails, the old pod keeps running, and `kubectl rollout undo` goes back. Then add: "I also update the manifest in Git, so the next apply does not bring the bad version back."
