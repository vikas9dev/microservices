# Helm charts (part 13)

These charts install the same PeopleBank stack as `kubernetes/`, with one command.
The rendered objects match the plain manifests: same names, images, ports, ConfigMap keys,
probes and resources. Helm only adds its standard labels.

## Structure

| Chart | Type | What it holds |
|---|---|---|
| `peoplebank-common/` | library | Shared templates: `peoplebank.deployment`, `peoplebank.service`, `peoplebank.configmap` and the label helpers. It renders nothing by itself and cannot be installed. |
| `peoplebank-services/<service>/` | application | One small chart per service: configserver, eurekaserver, accounts, loans, cards, message, gatewayserver. Each template is one line, for example `{{ include "peoplebank.deployment" . }}`. The differences live in the chart's `values.yaml`. |
| `peoplebank-platform/` | application (umbrella) | The chart you install. It depends on the library and all 7 service charts, and has its own templates for the namespace, Secret, ConfigMap, Redis, Grafana LGTM, Kafka and Keycloak. |

How the values fit together:

- `global.*` in `peoplebank-platform/values.yaml` (namespace, ConfigMap name, Spring profile,
  config server, Eureka, Keycloak, Kafka, Redis and OTLP addresses) goes down to every chart.
  It is the only place for these values.
- A service's own settings (image tag, replicas, resources, probe timing) sit in its
  `values.yaml`. Override them in the platform chart under the service name, for example
  `accounts: {replicaCount: 2}`.
- Environments are small overlay files, not separate charts:
  `values/values-qa.yaml` (namespace `peoplebank-qa`, profile `qa`) and
  `values/values-prod.yaml` (namespace `peoplebank-prod`, profile `prod`, 2 replicas).
- A service chart installed on its own stops with a clear error: it needs `global` from the
  platform chart.

## Before you start

- Helm 3 or 4, a local cluster with LoadBalancer support on `localhost` (for example Docker
  Desktop Kubernetes), and the `vikas9dev/<service>:s14` images on Docker Hub.
- Remove the part 12 objects first (`kubectl delete namespace peoplebank`) and stop Docker
  Compose. They use the same names and host ports.

## Build the dependencies

The packaged dependencies (`charts/*.tgz`, `Chart.lock`) are not in Git. Build them after
each clone, and again after you change a service chart or `peoplebank-common`.
Order matters: the service charts first, then the platform chart (it packs the service charts).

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

Pods restart a few times until the config server and Eureka are up. That is expected.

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
| Eureka dashboard | <http://localhost:8070> |
| Config server | <http://localhost:8071> |

accounts, loans and cards are ClusterIP: call them through the gateway. Keycloak has no
volume, so after a new install or a pod restart create the client and roles again (see the
part 09 notes). Only one release at a time can hold these host ports.
