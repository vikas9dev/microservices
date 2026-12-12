# Grafana dashboard

> Adapted from [eazybytes/microservices](https://github.com/eazybytes/microservices/tree/4.1.0/section_11/grafana) (Apache License 2.0). Brand names changed.

`dashboards/peoplebank-microservices-dashboard.json` is the **PeopleBank Microservices** dashboard. It reads the metrics and logs that the six services send to the `grafana-lgtm` container.

| Row | What it shows |
|---|---|
| Fleet Overview | Services reporting, total request rate, error rate, average latency |
| Traffic & Latency | Request rate and latency per service, non-2xx responses, top 10 endpoints |
| Business Metrics | `accounts_operations_total`, `cards_operations_total`, `loans_operations_total` by operation |
| JVM & Resources | Heap used, process CPU, live threads |
| Resilience4j | Circuit breaker state, bulkhead free slots |
| Logs | Log volume by level, live logs with `traceId` and `spanId` |

## Import it

1. Start the stack with Helm: see [`helm/README.md`](../helm/README.md).
2. Open Grafana at <http://localhost:3000> (login `admin` / `admin`).
3. Go to **Dashboards → New → Import**, upload the JSON file and pick the Prometheus and Loki data sources.
