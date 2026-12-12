# 00 Prerequisites

Install these tools **before** you start [Part 01](../01_foundations/). Every microservice in this repo needs them to build and run.

| # | Tool | Version | Guide |
|---|---|---|---|
| 1 | Java (JDK) | **25** | [01_Java_25.md](01_Java_25.md) |
| 2 | Apache Maven | **3.9.x** (tested with 3.9.16) | [02_Maven.md](02_Maven.md) |

> 💡 Install Java first. Maven uses `JAVA_HOME` to find the JDK.

When both are ready, this works in `accounts/`, `loans/` and `cards/`:

```bash
mvn clean package
```

Docker is needed from [Part 02](../02_containers_and_cloud_native/) onward. Its installation is covered there.
