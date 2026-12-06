# Microservices with Spring Boot, Docker and Kubernetes — Notes

The course has 21 chapters. These notes group them into **8 parts**, after a short **00 Prerequisites** setup part. Each part solves one kind of problem.

| Part | Chapters | Lectures | Theme |
|---|---|---|---|
| [00 Prerequisites](00_prerequisites/) | [Java 25](00_prerequisites/01_Java_25.md) · [Maven](00_prerequisites/02_Maven.md) | — | Tools to install before you start |
| [01 Foundations](01_foundations/) | [01 Introduction](01_foundations/01_introduction/) · [02 Building microservices using Spring Boot](01_foundations/02_building_microservices_using_spring_boot/) · [03 Right-sizing microservices](01_foundations/03_right_sizing_microservices/) | 37 | What microservices are, and building the first three services |
| [02 Containers & Cloud-Native](02_containers_and_cloud_native/) | [04 Docker](02_containers_and_cloud_native/04_docker/) · [05 Cloud-native & 15-factor](02_containers_and_cloud_native/05_cloud_native_and_15_factor/) | 27 | Packaging and running services anywhere |
| [03 Configuration & Data](03_configuration_and_data/) | [06 Configuration management](03_configuration_and_data/06_configuration_management/) · [07 MySQL database](03_configuration_and_data/07_mysql_database/) | 32 | Config outside the code, and a real database |
| [04 Service Communication](04_service_communication/) | [08 Service discovery & registration](04_service_communication/08_service_discovery_and_registration/) · [09 API Gateway & routing](04_service_communication/09_api_gateway_and_routing/) | 29 | How services find each other, and one entry point for clients |
| [05 Resilience & Observability](05_resilience_and_observability/) | [10 Resilience](05_resilience_and_observability/10_resilience/) · [11 Observability & monitoring](05_resilience_and_observability/11_observability_and_monitoring/) | 33 | Surviving failures, and seeing what happens inside |
| [06 Security](06_security/) | [12 Microservices security](06_security/12_microservices_security/) | 20 | OAuth2, securing the gateway and the services |
| [07 Event-Driven Microservices](07_event_driven_microservices/) | [13 RabbitMQ](07_event_driven_microservices/13_event_driven_with_rabbitmq/) · [14 Kafka](07_event_driven_microservices/14_event_driven_with_kafka/) | 20 | Asynchronous communication |
| [08 Kubernetes & Production](08_kubernetes_and_production/) | [15 Kubernetes](08_kubernetes_and_production/15_kubernetes/) · [16 Helm](08_kubernetes_and_production/16_helm/) · [17 K8s service discovery](08_kubernetes_and_production/17_kubernetes_service_discovery/) · [18 Cloud K8s deployment](08_kubernetes_and_production/18_cloud_kubernetes_deployment/) · [19 Gateway API, Istio & mTLS](08_kubernetes_and_production/19_gateway_api_service_mesh_istio/) · [20 Developer tips](08_kubernetes_and_production/20_developer_tips/) | 48 | Orchestration and deployment to the cloud |

Chapter folders keep the course chapter number (`01`–`20`), so they match the course and the caption files. Chapter 21 ("Thank You", 1 lecture) has no content, so it has no folder. Its lecture is counted in Part 08 (48 = 47 + 1).

## Q&A

[09 Q&A](09_Q%26A/) holds questions and answers for interview revision.
