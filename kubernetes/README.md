# Kubernetes manifests (part 12)

These files run the same PeopleBank stack as `docker-compose/compose.yml`, but on Kubernetes.
Everything goes into one namespace: `peoplebank`.

The settings are the same as in Docker Compose. Only the host names change: each one is now
the name of a Kubernetes Service (`configserver`, `eurekaserver`, `kafka`, `keycloak`,
`redis`, `grafana-lgtm`).

## The files

| File | What it creates |
|---|---|
| `00_namespace.yml` | The `peoplebank` namespace |
| `01_configmaps.yml` | `peoplebank-configmap`: profile, config server, Eureka, Kafka, Redis, Keycloak and OTLP URLs |
| `02_secrets.yml` | `peoplebank-secrets`: the Keycloak admin login (dev-only defaults `admin` / `admin`) |
| `03_redis.yml` | Redis for the gateway's rate limiter (ClusterIP) |
| `04_grafana-lgtm.yml` | Grafana + Loki + Tempo + Prometheus + OTLP collector (LoadBalancer) |
| `05_kafka.yml` | One Kafka broker in KRaft mode (ClusterIP, `kafka:9092`) |
| `06_keycloak.yml` | Keycloak in dev mode (LoadBalancer, port 7080) |
| `07_configserver.yml` | Config server (LoadBalancer, 8071) |
| `08_eurekaserver.yml` | Eureka server (LoadBalancer, 8070) |
| `09_accounts.yml` | accounts (ClusterIP, 8080) |
| `10_loans.yml` | loans (ClusterIP, 8090) |
| `11_cards.yml` | cards (ClusterIP, 9000) |
| `12_message.yml` | message (no Service: it only talks to Kafka) |
| `13_gateway.yml` | gatewayserver (LoadBalancer, 8072) |

Each Deployment has the same name as its Service, plus `-deployment`
(for example `accounts-deployment`).

## Before you start

- A local cluster with LoadBalancer support on `localhost`, for example the Kubernetes
  cluster in Docker Desktop. `kubectl` must point to it.
- The `vikas9dev/<service>:s14` images on Docker Hub (`./build-scripts/build-images.sh --push`).
  The app Deployments use `imagePullPolicy: Always`, so the cluster pulls them from Docker Hub.
- Stop the Docker Compose stack first. Both use the same host ports.

## Apply

```bash
kubectl apply -f kubernetes/
kubectl get pods -n peoplebank -w
```

`kubectl` applies the files in name order, so the numbers set the order.
Kubernetes has no `depends_on`. If accounts starts before the config server is ready,
it fails and Kubernetes restarts it (`CrashLoopBackOff` for a while). It starts once its
dependencies are up. To avoid this, apply the files one at a time and wait for each pod to be
`Running` and `1/1` ready before the next one.

## Reach the apps

| What | URL |
|---|---|
| Gateway (Postman) | <http://localhost:8072> |
| Keycloak admin console | <http://localhost:7080> |
| Grafana | <http://localhost:3000> (admin / admin) |
| Eureka dashboard | <http://localhost:8070> |
| Config server | <http://localhost:8071> |

accounts, loans and cards are ClusterIP Services: call them through the gateway.
To reach one directly for a test: `kubectl port-forward -n peoplebank svc/accounts 8080:8080`.

**No data survives a pod restart.** Keycloak, Grafana and Kafka have no volume here. After the
Keycloak pod restarts, create the client and roles again (see the part 09 notes).

## Delete

```bash
kubectl delete -f kubernetes/
# or, faster:
kubectl delete namespace peoplebank
```
