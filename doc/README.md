# Microservices with Spring Boot, Docker and Kubernetes — Notes

The course has 21 chapters. These notes group them into **16 parts**, after a short **00 Prerequisites** setup part. Each part solves one kind of problem.

| Part | Chapters | Lectures | Theme |
|---|---|---|---|
| [00 Prerequisites](00_prerequisites/) | [Java 25](00_prerequisites/01_Java_25.md) · [Maven](00_prerequisites/02_Maven.md) | — | Tools to install before you start |
| [01 Foundations](01_foundations/) | [01 Introduction](01_foundations/01_introduction/) · [02 Building microservices using Spring Boot](01_foundations/02_building_microservices_using_spring_boot/) · [03 Right-sizing microservices](01_foundations/03_right_sizing_microservices/) | 37 | What microservices are, and building the first three services |
| [02 Containers & Cloud-Native](02_containers_and_cloud_native/) | [04 Docker](02_containers_and_cloud_native/04_docker/) · [05 Cloud-native & 15-factor](02_containers_and_cloud_native/05_cloud_native_and_15_factor/) | 27 | Packaging and running services anywhere |
| [03 Configuration](03_configuration/) | [06 Configuration management](03_configuration/06_configuration_management/) | 28 | Config outside the code: profiles, Spring Cloud Config, runtime refresh |
| [04 MySQL Database](04_mysql_database/) | [07 MySQL database](04_mysql_database/07_mysql_database/) | 4 | A real database for each service, with Docker and Compose |
| [05 Service Communication](05_service_communication/) | [08 Service discovery & registration](05_service_communication/08_service_discovery_and_registration/) | 17 | How services find each other |
| [06 API Gateway & Routing](06_api_gateway_and_routing/) | [09 API Gateway & routing](06_api_gateway_and_routing/09_api_gateway_and_routing/) | 12 | One entry point for clients, routing and cross-cutting concerns |
| [07 Resilience](07_resilience/) | [10 Resilience](07_resilience/10_resilience/) | 19 | Surviving failures |
| [08 Observability & Monitoring](08_observability_and_monitoring/) | [11 Observability & monitoring](08_observability_and_monitoring/11_observability_and_monitoring/) | 14 | Seeing what happens inside the services |
| [09 Security](09_security/) | [12 Microservices security](09_security/12_microservices_security/) | 20 | OAuth2, securing the gateway and the services |
| [10 Event-Driven with RabbitMQ](10_event_driven_with_rabbitmq/) | [13 RabbitMQ](10_event_driven_with_rabbitmq/13_event_driven_with_rabbitmq/) | 14 | Asynchronous communication with RabbitMQ |
| [11 Event-Driven with Kafka](11_event_driven_with_kafka/) | [14 Kafka](11_event_driven_with_kafka/14_event_driven_with_kafka/) | 6 | Asynchronous communication with Kafka |
| [12 Kubernetes](12_kubernetes/) | [15 Kubernetes](12_kubernetes/15_kubernetes/) | 16 | Container orchestration with Kubernetes |
| [13 Helm](13_helm/) | [16 Helm](13_helm/16_helm/) | 11 | Packaging Kubernetes manifests with Helm |
| [14 Server-Side Service Discovery & Load Balancing](14_server_side_service_discovery_and_load_balancing/) | [17 K8s service discovery](14_server_side_service_discovery_and_load_balancing/17_kubernetes_service_discovery/) | 5 | Service discovery and load balancing done by Kubernetes |
| [15 Deploying to Cloud Kubernetes](15_deploying_to_cloud_kubernetes/) | [18 Cloud K8s deployment](15_deploying_to_cloud_kubernetes/18_cloud_kubernetes_deployment/) | 3 | Running the services on a cloud Kubernetes cluster |
| [16 Kubernetes Gateway API & Tips](16_kubernetes_gateway_api_and_tips/) | [19 Gateway API, Istio & mTLS](16_kubernetes_gateway_api_and_tips/19_gateway_api_service_mesh_istio/) · [20 Developer tips](16_kubernetes_gateway_api_and_tips/20_developer_tips/) | 13 | Gateway API, service mesh, and tips for developers |

Chapter folders keep the course chapter number (`01`–`20`), so they match the course and the caption files. Chapter 21 ("Thank You", 1 lecture) has no content, so it has no folder. Its lecture is counted in Part 16 (13 = 12 + 1).

## Q&A

[17 Q&A](17_Q%26A/) holds questions and answers for interview revision.
