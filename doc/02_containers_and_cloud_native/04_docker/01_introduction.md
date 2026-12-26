# Docker — Introduction

In the previous chapters we built the **accounts**, **loans** and **cards** microservices and decided their boundaries. Each one runs on our laptop with `mvn spring-boot:run`.

**The next challenge:** how do we **deploy** many microservices, **move** them between environments, and **scale** them, without "it works on my machine" problems? The answer is **containers**, and the most popular container tool is **Docker**.

## 📂 Files in This Chapter

| File | Type | What it contains |
|---|---|---|
| `01_introduction.md` (this file) | Index | The challenge and the reading order |
| [02_Containers_and_Docker_Basics.md](02_Containers_and_Docker_Basics.md) | 📖 **Theory** | VMs vs containers, what Docker is, Docker architecture, installation and Docker Hub |
| [03_Docker_Image_with_Dockerfile.md](03_Docker_Image_with_Dockerfile.md) | 🛠️ **Process** | Build the **accounts** image with a Dockerfile, run it as a container, port mapping |
| [04_Buildpacks_and_Jib.md](04_Buildpacks_and_Jib.md) | 🛠️ **Process** | Build the **loans** image with Buildpacks and the **cards** image with Jib, then compare all three approaches |
| [05_Docker_Hub_and_Compose.md](05_Docker_Hub_and_Compose.md) | 🛠️ **Process** | Push images to Docker Hub, then start all three services with Docker Compose |
| [06_Docker_Commands_Cheat_Sheet.md](06_Docker_Commands_Cheat_Sheet.md) | 📋 **Reference** | Day-to-day Docker and Docker Compose commands, and Docker Desktop extensions |
| [03_Docker_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/03_Docker_QnA.md) | Revision | Important questions and answers from this chapter |

> 💡 Suggested order: read 02 for the ideas, then build along with 03 → 04 → 05. Keep 06 open as a reference. Before an interview, read 02 and the Q&A file.

## 🧭 What We Build

```mermaid
flowchart LR
    A["accounts<br/>Dockerfile"] --> H["Docker Hub<br/>vikas9dev/*:s4"]
    L["loans<br/>Buildpacks"] --> H
    C["cards<br/>Jib"] --> H
    H --> DC["docker compose up<br/>3 containers"]

    classDef svc fill:#0891B2,stroke:#0891B2,color:#fff
    classDef reg fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef run fill:#059669,stroke:#059669,color:#fff
    class A,L,C svc
    class H reg
    class DC run
```

Each service uses a **different** image-building approach on purpose, so we can compare them:

| Service | Approach | Image | Port |
|---|---|---|---|
| accounts | Dockerfile | `vikas9dev/accounts:s4` | 8080 |
| loans | Buildpacks | `vikas9dev/loans:s4` | 8090 |
| cards | Google Jib | `vikas9dev/cards:s4` | 9000 |

The next chapter, [Cloud Native Applications](../05_cloud_native_and_15_factor/01_Cloud_Native_Applications.md), explains the principles that containers help us follow.
