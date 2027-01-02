# The Big Picture and the Library Chart

> [!NOTE]
> 📖 **CONCEPT** — theory with short demos.  
> ⬅️ Previous: [Helm Basics and Chart Structure](01_Helm_Basics_and_Chart_Structure.md)  
> ➡️ Next: [Service Charts and the Umbrella Chart](03_Service_Charts_and_the_Umbrella_Chart.md)

> 💡 **The repo has all this code.** The charts are under `helm/`. The library chart is `helm/peoplebank-common/`. The code blocks in this note are copied from it. The charts were checked statically (a small renderer compared the output with `kubernetes/`). They were **not** checked with a real `helm lint`, `helm template` or install. Demo results below are what the lecture shows.

## Contents

1. [Where We Are](#1--where-we-are)
2. [How Would You Design the Charts?](#2--how-would-you-design-the-charts)
3. [The Three Layers](#3--the-three-layers)
4. [Environments Are Small Values Files](#4--environments-are-small-values-files)
5. [The Library Chart and Its Chart File](#5--the-library-chart-and-its-chart-file)
6. [Helm Template Syntax Basics](#6--helm-template-syntax-basics)
7. [The Label Templates](#7--the-label-templates)
8. [The Service Template](#8--the-service-template)
9. [The ConfigMap Template](#9--the-configmap-template)
10. [The Deployment Template](#10--the-deployment-template)
11. [How a Service Chart Uses the Library](#11--how-a-service-chart-uses-the-library)
12. [Course vs Repo](#12--course-vs-repo)
13. [Key Takeaways](#13--key-takeaways)

---

## 1. 🧭 Where We Are

Note 1 explained what Helm is, installed a sample chart, and walked through the folders of a chart. Now we write Helm charts for PeopleBank itself.

What we must deploy:

| Group | Components |
|---|---|
| Microservices (7) | accounts, loans, cards, configserver, eurekaserver, gatewayserver, message |
| Infrastructure | Redis, Kafka, Keycloak, Grafana (the LGTM observability stack: Loki, Grafana, Tempo, Mimir) |
| Environments | dev, QA (Quality Assurance), production |

This note covers three lectures:

1. The big picture: how the PeopleBank charts are organized.
2. The library chart `peoplebank-common`, part 1: the chart file, template syntax and labels.
3. The library chart, part 2: the Service, ConfigMap and Deployment templates.

---

## 2. 🤔 How Would You Design the Charts?

The lecture starts with a question: how would you design Helm charts for 7 services, 4 infrastructure parts and 3 environments?

| Idea | What it looks like | Problem |
|---|---|---|
| 1. One huge chart | Every Deployment and Service written out in one chart | Seven copies of almost the same Deployment YAML (YAML Ain't Markup Language). This is the problem Helm should solve |
| 2. One chart per service | Each chart has its own templates | Each chart has its own copy of the Deployment template. A new probe or label means 7 edits |
| 3. Three layers | Shared templates once, small service charts, one umbrella chart | — (this is the design we use) |

---

## 3. 🏗️ The Three Layers

All charts live in the `helm/` folder of the repo. It has three parts:

| Layer | Folder | Chart type | What it does |
|---|---|---|---|
| 1. Library chart | `helm/peoplebank-common/` | `library` | Holds the shared blueprints: what a Deployment, a Service and a ConfigMap look like. Deploys **nothing** by itself |
| 2. Service charts | `helm/peoplebank-services/<service>/` | `application` | One tiny chart per microservice. Each template is one line: "use the blueprint from `peoplebank-common`". The differences live in `values.yaml` |
| 3. Umbrella chart | `helm/peoplebank-platform/` | `application` | The **only** chart you install. It lists the library and all 7 service charts as dependencies. It also holds the namespace, Secret, shared ConfigMap, Redis, Kafka, Keycloak and Grafana |

```mermaid
flowchart TB
    P["peoplebank-platform<br/>(umbrella, you install this)"] --> S["7 service charts<br/>accounts, loans, cards, ..."]
    P --> I["Infra templates<br/>namespace, Secret, ConfigMap,<br/>Redis, Kafka, Keycloak, Grafana"]
    P --> L["peoplebank-common<br/>(library)"]
    S --> L
    classDef top fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef mid fill:#0891B2,stroke:#0891B2,color:#fff
    classDef infra fill:#D97706,stroke:#D97706,color:#fff
    classDef lib fill:#059669,stroke:#059669,color:#fff
    class P top
    class S mid
    class I infra
    class L lib
```

### Two ways to picture it

| Picture | Library chart | Service chart | Umbrella chart |
|---|---|---|---|
| Java | An **abstract class**. You never create it directly, but every child reuses its logic | A **concrete child class**. It only supplies its own values | — |
| Building | The **blueprint** | The **houses** built from the blueprint | The whole **township**, with roads, power and water, handed over in one go |

With one `helm install` of the umbrella chart, the whole PeopleBank platform comes up.

---

## 4. 🌍 Environments Are Small Values Files

A basic approach makes a separate chart for dev, QA and production. Each one repeats the same list of dependencies.

Here we have **one** umbrella chart, plus small override files in `helm/peoplebank-platform/values/`. Each file holds only the differences. Everything else comes from `values.yaml`.

| File | What it changes |
|---|---|
| `values.yaml` (default) | Namespace `peoplebank`, Spring profile `default`, 1 replica each |
| `values/values-qa.yaml` | Namespace `peoplebank-qa`, profile `qa` |
| `values/values-prod.yaml` | Namespace `peoplebank-prod`, profile `prod`, 2 replicas for accounts, loans, cards and gatewayserver |

### The three wins of this design

| Win | Why |
|---|---|
| Single source of truth | The Deployment template exists in **one** place. One change applies to all 7 microservices |
| One-command deployments | Infrastructure plus microservices install, upgrade and roll back as **one release** |
| Clean environments | A new environment is one small values file, not a copied chart |

The next lectures go layer by layer: the library chart first (this note), then the service charts and the umbrella chart (note 3), then a live install (note 4).

---

## 5. 📄 The Library Chart and Its Chart File

`helm/peoplebank-common/Chart.yaml`:

```yaml
apiVersion: v2
name: peoplebank-common
description: Shared Deployment, Service, ConfigMap and label templates for the PeopleBank service charts
# A library chart only holds named templates. It renders nothing by itself and cannot be installed.
type: library
version: 0.1.0
appVersion: "s14"
```

| Key | Meaning |
|---|---|
| `apiVersion: v2` | The format of this `Chart.yaml`. Charts for Helm 3 and later use `v2`. Write it in every chart |
| `name` | The chart name. Other charts use this exact name when they say "I depend on `peoplebank-common`" |
| `description` | A one-line summary for humans |
| `type: library` | The most important line. See below |
| `version` | The version of the **chart**. Raise it when the templates change |
| `appVersion` | `s14` is the tag of our Docker images. It is for information only. Helm does not use it |

### Application chart vs library chart

| Type | What happens on install |
|---|---|
| `application` (the default if `type` is missing) | Creates real Kubernetes objects: Deployments, Services and so on |
| `library` | Creates **nothing**. It only holds reusable template pieces that other charts borrow |

Because a library chart creates nothing, Helm does not let you install it. The lecture tries it from the `helm/` folder (release name `test`):

```bash
cd helm
helm install test peoplebank-common
```

The lecture shows that Helm stops at once with an error. The message says the installation failed because **library charts are not installable**.

This is a safety net. Nobody on the team can install it by mistake and get an empty release.

---

## 6. 🧩 Helm Template Syntax Basics

The library has four files in `templates/`:

| File | Named templates inside |
|---|---|
| `_labels.tpl` | `peoplebank.commonLabels`, `peoplebank.labels`, `peoplebank.podLabels` |
| `_service.tpl` | `peoplebank.service` |
| `_configmap.tpl` | `peoplebank.configmap` |
| `_deployment.tpl` | `peoplebank.deployment` |

### Files that start with `_`

- Normally Helm takes **every** file in `templates/`, fills in the values and sends the result to Kubernetes.
- Files whose name starts with `_` are **skipped**. They never become Kubernetes objects.
- They hold **named templates**: reusable blocks of text that other files pull in.
- `.tpl` is only a convention for "template helpers". Helm does not care about the extension.

### The syntax you need

| Syntax | Meaning | Java comparison |
|---|---|---|
| `{{ ... }}` | Helm code. Everything outside the braces is plain text, copied as it is | — |
| `.` (the dot) | "Everything Helm knows right now" | `this` |
| `.Values` | Values from `values.yaml`, plus anything given on the command line | — |
| `.Release.Name` | The release name you typed in `helm install` | — |
| `.Release.Service` | Always the word `Helm` | — |
| `.Chart.Name`, `.Chart.Version` | Fields from `Chart.yaml` | — |
| `define "x"` ... `end` | Creates a named template | Writing a method |
| `include "x" arg` | Uses a named template. Its text is pasted where you call it | Calling a method |
| `{{/* ... */}}` | A comment. Never appears in the output | `/* ... */` |
| `{{-` | Remove all spaces and blank lines **before** this tag | `trim()` on the left |
| `-}}` | Remove all spaces and blank lines **after** this tag | `trim()` on the right |
| `a \| f` | Pipe: pass the value on the left to the function on the right | Like a pipe in a Linux terminal |

Why the dashes matter: the output is YAML. In YAML, spaces and indentation have meaning. One extra space can break the file. So the templates trim with dashes almost everywhere.

---

## 7. 🏷️ The Label Templates

A **label** is a key-value tag on a Kubernetes object, like a sticker. Kubernetes uses labels in two ways:

1. **You** filter by them, for example "show me everything that belongs to PeopleBank".
2. **Kubernetes** connects objects with them. A Service finds its pods by label. A Deployment finds the pods it manages by label.

Labels are needed in every object, so `_labels.tpl` defines them once.

### Template 1: `peoplebank.commonLabels`

```yaml
{{/*
Labels shared by every PeopleBank object. Pass the root context (.).
Never use them in a selector: selectors cannot change after create, and
helm.sh/chart changes with every chart version.
*/}}
{{- define "peoplebank.commonLabels" -}}
app.kubernetes.io/instance: {{ .Release.Name }}
app.kubernetes.io/part-of: {{ .Values.global.partOf | default "peoplebank" }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
helm.sh/chart: {{ printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" | trunc 63 | trimSuffix "-" }}
{{- end -}}
```

| Label | Value | Why |
|---|---|---|
| `app.kubernetes.io/instance` | `.Release.Name` | Which install the object came from. Useful when one cluster runs `peoplebank` and `peoplebank-qa` |
| `app.kubernetes.io/part-of` | `.Values.global.partOf`, or `peoplebank` if empty | `global` is a values section the umbrella chart shares with every chart below it. `default` gives a fallback |
| `app.kubernetes.io/managed-by` | `.Release.Service` (always `Helm`) | Tells people: do not edit this object by hand, Helm manages it |
| `helm.sh/chart` | Chart name and version, made safe | See the steps below |

The `helm.sh/chart` line runs **four steps**, joined by pipes:

| Step | Function | What it does |
|---|---|---|
| 1 | `printf "%s-%s" .Chart.Name .Chart.Version` | Builds `accounts-0.1.0`. Works like `String.format` in Java |
| 2 | `replace "+" "_"` | A chart version may contain `+`. A label value may not |
| 3 | `trunc 63` | Cuts the text to 63 characters, the maximum length of a label value |
| 4 | `trimSuffix "-"` | A label value must end with a letter or a number. Cutting at 63 could leave a `-` at the end |

Each step makes the value a little safer. Many professional charts use this exact pattern.

> 💡 **`.Chart` means the chart that calls the template, not the library.** The library only gives the text. When the accounts chart includes it, `.Chart.Name` is `accounts`.

### The rule in the comment: never use these labels in a selector

- A **selector** is the part of a Deployment that says "the pods I manage have these labels".
- A Deployment selector is **immutable**. Kubernetes does not let you change it after the Deployment exists.
- `helm.sh/chart` holds the chart version. Raise the version from `0.1.0` to `0.2.0`, and the label changes.
- If that label were in the selector, the next `helm upgrade` would try to change an immutable field. Kubernetes would reject the upgrade.

So every selector uses **only** the simple `app` label. Its value never changes.

### Template 2: `peoplebank.labels`

```yaml
{{- define "peoplebank.labels" -}}
app: {{ .name }}
app.kubernetes.io/name: {{ .name }}
{{ include "peoplebank.commonLabels" .ctx }}
{{- end -}}
```

It adds `app` and `app.kubernetes.io/name`, then pulls in the 4 common labels. A template calls another template: reuse in action. That makes **6 labels** in total.

But what are `.name` and `.ctx`? The answer is in how it is called, for example in `_service.tpl`:

```yaml
{{- include "peoplebank.labels" (dict "ctx" . "name" .Values.appLabel) | nindent 4 }}
```

| Fact | Result |
|---|---|
| `include` passes **exactly one** value. Inside the template, that value becomes the new dot | We can pass only one thing |
| This template needs **two** things: a name and the Helm context (`.Release`, `.Chart`, `.Values`) | One is not enough |
| `dict` builds a small dictionary (a `Map` in Java) | We pass one map with two entries |
| `"ctx" .` holds the whole Helm context. `"name" .Values.appLabel` holds the component name | Inside, `.name` reads the name and `.ctx` reads the context |

The map that `dict "ctx" . "name" .Values.appLabel` builds, when the accounts chart calls it:

| Key | Value passed in | Read inside the template as | Value for accounts |
|---|---|---|---|
| `ctx` | `.` (the whole Helm context) | `.ctx` | The full context: `.Release`, `.Chart`, `.Values` of the accounts chart |
| `name` | `.Values.appLabel` | `.name` | `accounts` |

In Java it would look like `Map.of("ctx", context, "name", "accounts")`.

> 💡 **What `| nindent 4` does:** `include` returns plain text with no indent. `nindent 4` adds a **new line** first, then puts **4 spaces** in front of **every** line of that text. YAML uses spaces to decide where a line belongs, so this places the labels under `labels:`. The `-` in `{{-` removes the line break before the tag, and `nindent` adds one clean line break back.
>
> ```yaml
> metadata:
>   labels:
>     app: accounts                       # 4 spaces, added by nindent 4
>     app.kubernetes.io/name: accounts
> ```
>
> `indent 4` does the same but adds **no** new line first. The full indent rule comes later, in the Service template.

`.ctx` is then handed to `peoplebank.commonLabels`, which needs the full context.

Why no dashes on `{{ include "peoplebank.commonLabels" .ctx }}`? It already starts at the beginning of a line. And `commonLabels` trims itself with its own dashes.

For the accounts Deployment and release `peoplebank`, the 6 labels come out like this:

```yaml
app: accounts
app.kubernetes.io/name: accounts
app.kubernetes.io/instance: peoplebank
app.kubernetes.io/part-of: peoplebank
app.kubernetes.io/managed-by: Helm
helm.sh/chart: accounts-0.1.0
```

### Template 3: `peoplebank.podLabels`

```yaml
{{- define "peoplebank.podLabels" -}}
app: {{ .name }}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/instance: {{ .ctx.Release.Name }}
app.kubernetes.io/part-of: {{ .ctx.Values.global.partOf | default "peoplebank" }}
{{- end -}}
```

It gives 4 labels for the **pod template** of a Deployment. It does **not** call `commonLabels`. It writes `instance` and `part-of` itself. Why?

| Reason | Detail |
|---|---|
| `commonLabels` brings two unwanted labels | `managed-by` and `helm.sh/chart` |
| A pod label change means a new pod version | Kubernetes replaces all running pods. This is a **rollout** |
| `helm.sh/chart` changes with each chart version | Only raising the chart version, with no real app change, would restart every pod in the platform |

So the version label stays on the Deployment itself, never on the pods. A small detail, but it saves many restarts.

---

## 8. 🔌 The Service Template

`_service.tpl` defines `peoplebank.service`, a complete Kubernetes Service:

```yaml
{{- define "peoplebank.service" -}}
{{- if not .Values.global }}
{{- fail (printf "%s: .Values.global is not set. Install this chart through peoplebank-platform, not on its own. See helm/README.md." .Chart.Name) }}
{{- end }}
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
{{- end -}}
```

| Part | What it does |
|---|---|
| `if not .Values.global` ... `fail` | A **safety check**, like an `if` in Java. No `global` values means the chart was not installed through the umbrella chart. Helm stops with a clear error |
| `name`, `namespace` | From the service chart's `serviceName` and from `global.namespace` |
| `labels` + `nindent 4` | The 6 labels. `nindent 4` starts a new line and indents each line by 4 spaces, so they sit under `labels:` (which has 2) |
| `selector` | Only `app`, as the rule in section 7 says |
| `type` | From `service.type`. `default "ClusterIP"` is used when the value is missing |
| `ports` | Protocol TCP (Transmission Control Protocol). `port` and `targetPort` come from values |

> 💡 **Indent rule for `nindent`:** count the spaces before the parent key, then add 2. `labels:` has 2 spaces, so `nindent 4`.

---

## 9. 🗂️ The ConfigMap Template

`_configmap.tpl` defines `peoplebank.configmap`. Only the umbrella chart renders it (`peoplebank-platform/templates/02-configmap.yaml`). The service charts only read its keys by name (`global.configMapName`).

```yaml
{{- define "peoplebank.configmap" -}}
{{- if not .Values.global }}
{{- fail "peoplebank-common: .Values.global is not set when rendering peoplebank.configmap." }}
{{- end }}
apiVersion: v1
kind: ConfigMap
metadata:
  name: {{ .Values.global.configMapName }}
  namespace: {{ .Values.global.namespace }}
  labels:
    {{- include "peoplebank.commonLabels" . | nindent 4 }}
data:
  SPRING_PROFILES_ACTIVE: {{ .Values.global.springProfilesActive | quote }}
  SPRING_CONFIG_IMPORT: {{ .Values.global.springConfigImport | quote }}
  EUREKA_CLIENT_SERVICEURL_DEFAULTZONE: {{ .Values.global.eurekaServiceUrl | quote }}
  SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI: {{ .Values.global.jwkSetUri | quote }}
  KAFKA_BROKER: {{ .Values.global.kafkaBroker | quote }}
  REDIS_HOST: {{ .Values.global.redisHost | quote }}
  REDIS_PORT: {{ .Values.global.redisPort | quote }}
  REDIS_CONNECT_TIMEOUT: {{ .Values.global.redisConnectTimeout | quote }}
  REDIS_TIMEOUT: {{ .Values.global.redisTimeout | quote }}
  OTLP_TRACES_ENDPOINT: {{ .Values.global.otlpTracesEndpoint | quote }}
  OTLP_LOGS_ENDPOINT: {{ .Values.global.otlpLogsEndpoint | quote }}
  OTLP_METRICS_ENDPOINT: {{ .Values.global.otlpMetricsEndpoint | quote }}
{{- end -}}
```

| Part | Why |
|---|---|
| `commonLabels`, not `labels` | Only the 4 common labels. A ConfigMap runs no app, so it needs no `app` or `app.kubernetes.io/name` |
| All values from `global` | One place for the namespace, profile and every address |
| `quote` | Wraps each value in double quotes. ConfigMap values must be strings (the port `6379` too) |

OTLP means OpenTelemetry Protocol. JWK means JSON (JavaScript Object Notation) Web Key.

---

## 10. 🚀 The Deployment Template

`_deployment.tpl` defines `peoplebank.deployment`: one Deployment for one Spring Boot app. A Deployment says "run this image, this many copies, with these settings, and keep it running".

### The top part

```yaml
{{- define "peoplebank.deployment" -}}
{{- if not .Values.global }}
{{- fail (printf "%s: .Values.global is not set. This is a dependency chart: install it through peoplebank-platform (which sets global.namespace, global.configMapName and the rest), not on its own. See helm/README.md." .Chart.Name) }}
{{- end }}
apiVersion: apps/v1
kind: Deployment
metadata:
  name: {{ .Values.deploymentName }}
  namespace: {{ .Values.global.namespace }}
  labels:
    {{- include "peoplebank.labels" (dict "ctx" . "name" .Values.appLabel) | nindent 4 }}
spec:
  replicas: {{ .Values.replicaCount }}
  selector:
    matchLabels:
      app: {{ .Values.appLabel }}
  template:
    metadata:
      labels:
        {{- include "peoplebank.podLabels" (dict "ctx" . "name" .Values.appLabel) | nindent 8 }}
    spec:
      containers:
        - name: {{ .Values.appLabel }}
          image: "{{ .Values.image.repository }}:{{ .Values.image.tag }}"
          {{- /* Left out when empty, so Kubernetes uses its own default. */}}
          {{- with .Values.image.pullPolicy }}
          imagePullPolicy: {{ . }}
          {{- end }}
          {{- if .Values.containerPort }}
          ports:
            - name: http
              containerPort: {{ .Values.containerPort }}
          {{- end }}
```

| Part | Detail |
|---|---|
| Safety check | Same idea as the Service. The message names the calling chart (`.Chart.Name`) |
| Deployment `labels` | All 6 labels, `nindent 4` |
| `replicas` | From `replicaCount`. prod sets 2 for some services |
| `selector.matchLabels` | Only `app` |
| Pod template `labels` | `podLabels`, and `nindent 8`: the parent `labels:` has 6 spaces, plus 2 |
| `image` | `image.repository` + `:` + `image.tag`, for example `vikas9dev/accounts:s14` |
| `with .Values.image.pullPolicy` | Writes `imagePullPolicy` only when the value is set. Inside `with`, the dot is that value |
| `if .Values.containerPort` | Writes the named `http` port only when the chart sets `containerPort` |

### The env section: on/off flags

The services need different environment variables. For example, the config server does not use `SPRING_PROFILES_ACTIVE`. So each variable group sits inside an `if` on a flag. Each service chart sets the flags in its own `values.yaml`.

One group as an example:

```yaml
            {{- if .Values.profileEnabled }}
            - name: SPRING_PROFILES_ACTIVE
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: SPRING_PROFILES_ACTIVE
            {{- end }}
```

When the flag is `false`, the whole block is left out for that service. The value always comes from the shared ConfigMap.

| Flag | Variables it adds | ConfigMap key(s) |
|---|---|---|
| `springApplicationName` (a value, not a flag) | `SPRING_APPLICATION_NAME`, written only when set (via `with`) | — (direct value) |
| `profileEnabled` | `SPRING_PROFILES_ACTIVE` | `SPRING_PROFILES_ACTIVE` |
| `configImportEnabled` | `SPRING_CONFIG_IMPORT` | `SPRING_CONFIG_IMPORT` |
| `eurekaEnabled` | `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` | same name |
| `jwkEnabled` | `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI` | same name |
| `redisEnabled` | `SPRING_DATA_REDIS_CONNECT-TIMEOUT`, `_HOST`, `_PORT`, `_TIMEOUT` | `REDIS_CONNECT_TIMEOUT`, `REDIS_HOST`, `REDIS_PORT`, `REDIS_TIMEOUT` |
| `kafkaEnabled` | `SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS` | `KAFKA_BROKER` |
| `otelEnabled` | `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT`, `MANAGEMENT_OPENTELEMETRY_LOGGING_EXPORT_OTLP_ENDPOINT`, `MANAGEMENT_OTLP_METRICS_EXPORT_URL` | `OTLP_TRACES_ENDPOINT`, `OTLP_LOGS_ENDPOINT`, `OTLP_METRICS_ENDPOINT` |

The flags in this repo's service charts:

| Service | profile | configImport | eureka | jwk | redis | kafka | otel |
|---|---|---|---|---|---|---|---|
| configserver | ❌️ | ❌️ | ❌️ | ❌️ | ❌️ | ❌️ | ✅ |
| eurekaserver | ✅ | ✅ | ❌️ | ❌️ | ❌️ | ❌️ | ✅ |
| accounts | ✅ | ✅ | ✅ | ❌️ | ❌️ | ✅ | ✅ |
| loans | ✅ | ✅ | ✅ | ❌️ | ❌️ | ❌️ | ✅ |
| cards | ✅ | ✅ | ✅ | ❌️ | ❌️ | ❌️ | ✅ |
| gatewayserver | ✅ | ✅ | ✅ | ✅ | ✅ | ❌️ | ✅ |
| message | ❌️ | ❌️ | ❌️ | ❌️ | ❌️ | ✅ | ✅ |

Read the table like this:

- Only the **gateway** checks tokens (it downloads Keycloak's public keys), so only it has `jwk`.
- Only the **gateway** uses Redis (for the rate limiter).
- **accounts** and **message** talk to Kafka.
- configserver and message do not load config from the config server.

### Resources and probes

```yaml
          resources:
            {{- toYaml .Values.resources | nindent 12 }}
          {{- /* Spring Boot Actuator probes. The startup probe gives the app time to start; the other two begin after it passes. */}}
          {{- if .Values.containerPort }}
          startupProbe:
            httpGet:
              path: /actuator/health/readiness
              port: {{ .Values.containerPort }}
            failureThreshold: {{ .Values.startupProbe.failureThreshold }}
            periodSeconds: {{ .Values.startupProbe.periodSeconds }}
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: {{ .Values.containerPort }}
            periodSeconds: 10
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: {{ .Values.containerPort }}
            periodSeconds: 15
          {{- end }}
{{- end -}}
```

| Part | Detail |
|---|---|
| `toYaml .Values.resources` | `resources` in values is a YAML block (requests and limits). `toYaml` turns it back into YAML text. `nindent 12` puts it under `resources:` (10 spaces + 2) |
| Probes | Only when `containerPort` is set. All three use Spring Boot Actuator health paths |
| Startup probe timing | From values. accounts sets `failureThreshold: 60` (up to 300 s to start); the others use their own values |
| Readiness and liveness timing | Fixed in the template: every 10 s and every 15 s |

So one file is the Deployment blueprint for all 7 microservices. Each one's differences come **only** from its values. And the output has the exact shape of a normal Kubernetes manifest.

---

## 11. 🔗 How a Service Chart Uses the Library

Note 3 covers the service charts. Here is a preview, so the library makes sense.

`helm/peoplebank-services/accounts/templates/deployment.yaml` is one line:

```yaml
{{ include "peoplebank.deployment" . }}
```

The accounts `Chart.yaml` lists the library as a dependency:

```yaml
dependencies:
  - name: peoplebank-common
    version: 0.1.0
    repository: "file://../../peoplebank-common"
```

What happens when Helm renders the accounts Deployment:

```mermaid
%%{init: {'theme':'base', 'themeVariables': {'actorBkg':'#7C3AED','actorBorder':'#7C3AED','actorTextColor':'#fff','actorLineColor':'#94A3B8','signalColor':'#94A3B8','signalTextColor':'#94A3B8','noteBkgColor':'#0891B2','noteTextColor':'#fff','noteBorderColor':'#0891B2','loopTextColor':'#fff','labelBoxBkgColor':'#D97706','labelBoxBorderColor':'#D97706','labelTextColor':'#fff'}}}%%
sequenceDiagram
    participant U as helm install peoplebank
    participant P as peoplebank-platform
    participant A as accounts chart
    participant L as peoplebank-common
    rect rgba(37,99,235,0.25)
        U->>P: render the umbrella chart
        P->>A: pass global.* (namespace, configMapName, ...)
    end
    rect rgba(217,119,6,0.25)
        A->>L: include "peoplebank.deployment" with accounts' dot
        L->>L: check .Values.global is set
        L->>L: include labels and podLabels (dict ctx + name)
    end
    rect rgba(5,150,105,0.25)
        L-->>A: Deployment YAML text
        A-->>U: accounts-deployment in namespace peoplebank
    end
```

The values come from two places:

| Source | Example values |
|---|---|
| `accounts/values.yaml` | `deploymentName: accounts-deployment`, `appLabel: accounts`, `image.tag: s14`, `containerPort: 8080`, the flags |
| `global` in `peoplebank-platform/values.yaml` | `namespace: peoplebank`, `configMapName: peoplebank-configmap` |

> ⚠️ **Build the dependencies first.** This repo does not commit `charts/*.tgz` or `Chart.lock` (see `helm/.gitignore`). Run `helm dependency build .` in each service chart, then in `peoplebank-platform`. `helm/README.md` has the loop. Note 3 explains it.

---

## 12. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Folder and chart names | A `helm-<bank>` folder with the course's bank name in each chart | `helm/` with `peoplebank-common`, `peoplebank-services`, `peoplebank-platform` |
| Template names | `<bank>.commonLabels`, `<bank>.deployment`, ... | `peoplebank.commonLabels`, `peoplebank.labels`, `peoplebank.podLabels`, `peoplebank.deployment`, `peoplebank.service`, `peoplebank.configmap` |
| Library install demo | `helm install test <bank>-common` | `helm install test peoplebank-common` (same error) |
| `charts/*.tgz`, `Chart.lock` | Committed | Not committed. Run `helm dependency build` (service charts first, then platform) |
| `SPRING_APPLICATION_NAME` | Not in the template | Optional `springApplicationName`, written with `with` (configserver leaves it out) |
| `imagePullPolicy` | Not in the template | Optional `image.pullPolicy`. The service charts set `Always` |
| Port | `containerPort` only | Named port `http` on the container and the Service |
| Redis env | Redis connection details for the gateway | Also `SPRING_DATA_REDIS_CONNECT-TIMEOUT` and `SPRING_DATA_REDIS_TIMEOUT` (`2s`, `1s`), as in part 12 |
| message | No `containerPort`, so no probes; `otelEnabled` false | `containerPort: 9010` with probes, and `otelEnabled: true` (OTLP), as in part 12. Still no Service |
| eurekaserver | No profile | `profileEnabled: true`, as in part 12 |
| accounts startup probe | — | `failureThreshold: 60` in its own `values.yaml` |
| Images | Course images | `vikas9dev/<service>:s14` |
| Run status | Shown working in the lectures | Checked statically only. Not run with real `helm lint`, `helm template` or `helm install` |

---

## 13. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Design | Three layers: library chart, 7 small service charts, one umbrella chart |
| Library chart | `type: library`. Holds named templates only. Helm refuses to install it |
| Service chart | One-line templates that `include` the library. Differences live in `values.yaml` |
| Umbrella chart | The one chart you install. Depends on all the others and holds the infrastructure |
| Environments | One chart plus small override files: `values-qa.yaml`, `values-prod.yaml` |
| `_` files | Not rendered into objects. They hold `define` blocks |
| `define` / `include` | Write a method / call a method. `include` passes one value, so use `dict` for two |
| Dashes | `{{-` and `-}}` trim spaces, because YAML indentation matters |
| Pipes | `printf`, `replace`, `trunc 63`, `trimSuffix "-"` make a safe label value |
| Selector rule | Selectors are immutable. Use only `app`, never `helm.sh/chart` |
| Pod labels | No `helm.sh/chart` on pods, so a chart version bump does not restart every pod |
| `nindent` | Spaces of the parent key + 2 |
| Flags | `profileEnabled`, `kafkaEnabled`, ... turn env variable groups on or off per service |
| `global` | Values the umbrella chart shares with every chart below it. The templates `fail` without it |

> 🎯 **Interview Tip:** "We did not copy a Deployment YAML seven times. We built a library chart with named templates for the Deployment, Service, ConfigMap and labels. Each microservice has a tiny chart whose template is one `include` line, and its differences are only values, like the image, the port and on/off flags for environment variables. An umbrella chart depends on all of them, holds the infrastructure, and is the one thing we install. Environments are small values files, not separate charts. One detail I like: selectors use only the `app` label, because selectors are immutable, and the chart-version label is kept off the pods so a version bump alone does not restart them."
