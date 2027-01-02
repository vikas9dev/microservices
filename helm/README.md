# Helm charts (part 13, discovery server from part 14)

These charts install the whole PeopleBank stack with one command. In part 13 the rendered
objects matched the plain `kubernetes/` manifests: same names, images, ports, ConfigMap keys,
probes and resources. Helm only adds its standard labels.

**From part 14 on, Helm is the only way to run the stack.** Part 14 replaces Eureka with the
Spring Cloud Kubernetes discovery server, which needs a Kubernetes cluster, so `docker-compose/`
and `kubernetes/` are removed (they stay on the part 03–13 branches).

## Structure

| Chart | Type | What it holds |
|---|---|---|
| `peoplebank-common/` | library | Shared templates: `peoplebank.deployment`, `peoplebank.service`, `peoplebank.configmap` and the label helpers. It renders nothing by itself and cannot be installed. |
| `peoplebank-services/<service>/` | application | One small chart per service: configserver, discoveryserver, accounts, loans, cards, message, gatewayserver. Each template is one line, for example `{{ include "peoplebank.deployment" . }}`. The differences live in the chart's `values.yaml`. |
| `peoplebank-platform/` | application (umbrella) | The chart you install. It depends on the library and all 7 service charts, and has its own templates for the namespace, Secret, ConfigMap, Redis, Grafana LGTM, Kafka and Keycloak. |

How the values fit together:

- `global.*` in `peoplebank-platform/values.yaml` (namespace, ConfigMap name, Spring profile,
  config server, discovery server, Keycloak, Kafka, Redis and OTLP addresses) goes down to every chart.
  It is the only place for these values.
- A service's own settings (image tag, replicas, resources, probe timing) sit in its
  `values.yaml`. Override them in the platform chart under the service name, for example
  `accounts: {replicaCount: 2}`.
- Environments are small overlay files, not separate charts:
  `values/values-qa.yaml` (namespace `peoplebank-qa`, profile `qa`) and
  `values/values-prod.yaml` (namespace `peoplebank-prod`, profile `prod`, 2 replicas).
- A service chart installed on its own stops with a clear error: it needs `global` from the
  platform chart.

## Service discovery (part 14)

Eureka is gone. In its place runs the
[Spring Cloud Kubernetes discovery server](https://docs.spring.io/spring-cloud-kubernetes/reference/spring-cloud-kubernetes-discoveryserver.html)
(`peoplebank-services/discoveryserver`, image `springcloud/spring-cloud-kubernetes-discoveryserver:3.1.0`):

- It has no registry of its own and services do not register with it. It reads Pods, Services
  and Endpoints from the Kubernetes API and serves them over HTTP at
  `spring-cloud-kubernetes-discoveryserver:80` (container port 8761, ClusterIP only).
- To read the API it runs under the `spring-cloud-kubernetes-discoveryserver` ServiceAccount,
  with a read-only Role `namespace-reader` (get, list, watch on pods, services, endpoints) in
  the release namespace (`templates/rbac.yaml`). Without it the API answers 403 Forbidden.
- Charts with `discoveryEnabled: true` (accounts, loans, cards, gatewayserver) get
  `SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL` from `global.discoveryServerUrl`.
  Their `s17` images use `spring-cloud-starter-kubernetes-discoveryclient`.
- Service IDs are the Kubernetes Service names (`accounts`, `loans`, `cards`). The gateway
  routes go straight to `http://accounts:8080`, `http://loans:8090` and `http://cards:9000`,
  and the Kubernetes Service spreads the calls over the pods. accounts runs 2 pods to show this.

## Before you start

- Helm 3 or 4, a local cluster with LoadBalancer support on `localhost` (for example Docker
  Desktop Kubernetes), and the `vikas9dev/<service>:s17` images on Docker Hub.
- Remove the objects of an older part first (`kubectl delete namespace peoplebank` for part 12,
  `helm uninstall peoplebank` for part 13) and stop Docker Compose. They use the same names and
  host ports.

## Build the dependencies

The packaged dependencies (`charts/*.tgz`, `Chart.lock`) are not in Git. Build them after
each clone, and again after you change a service chart or `peoplebank-common`.
Order matters: the service charts first (this includes `discoveryserver`, which replaced
`eurekaserver` in part 14), then the platform chart (it packs the service charts).

```bash
cd helm
for d in peoplebank-services/*/ peoplebank-platform; do
  (cd "$d" && helm dependency build .)
done
```

## Install

```bash
cd helm/peoplebank-platform
helm lint .                          # also: helm lint . -f values/values-qa.yaml
helm template peoplebank .           # render on your machine, no cluster needed
helm template peoplebank . --show-only charts/accounts/templates/deployment.yaml
helm install peoplebank . --dry-run=server
helm install peoplebank .
kubectl get pods -n peoplebank -w
```

The chart creates the `peoplebank` namespace itself (`namespace.create: true`). Helm keeps
its release record in the namespace it runs against (`default` here), so use `helm list -A`.
Do not add `--create-namespace -n peoplebank`: Helm 3 then fails with "namespaces already exists".

QA or prod is another release with its own namespace (prod runs 2 pods per service, so it
needs a lot of RAM):

```bash
helm install peoplebank-qa . -f values/values-qa.yaml
```

Pods restart a few times until the config server and the discovery server are up. That is expected.

## Upgrade, history, rollback, uninstall

```bash
helm upgrade peoplebank .            # after a change; add the same -f file you installed with
helm history peoplebank
helm rollback peoplebank 1           # back to revision 1
helm uninstall peoplebank            # deletes every object, the namespace too
```

If you changed a service chart (for example the gateway image tag), run
`helm dependency build .` in `peoplebank-platform` before `helm upgrade`.

## Reach the apps

| What | URL |
|---|---|
| Gateway (Postman) | <http://localhost:8072> |
| Keycloak admin console | <http://localhost:7080> (admin / admin) |
| Grafana | <http://localhost:3000> (admin / admin) |
| Config server | <http://localhost:8071> |

accounts, loans and cards are ClusterIP: call them through the gateway. Only one release at
a time can hold these host ports.

## Keycloak setup

Keycloak runs `start-dev` with no volume, so its clients, roles and user are lost after a new
install or a pod restart. Re-create them from the repo root (Git Bash on Windows):

```bash
./helm/keycloak-setup.sh
```

It creates the roles `ACCOUNTS`, `CARDS` and `LOANS`, the clients `peoplebank-callcenter-cc`
and `peoplebank-callcenter-ac`, and the user `priya` (part 09), and skips anything that
already exists. Keycloak makes new client secrets each time: copy the printed values into the
Postman variables `cc-client-secret` and `ac-client-secret`.
