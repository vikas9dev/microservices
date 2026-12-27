# 17_Q&A — Directory Guide

This folder holds the **interview Q&A for every section of the microservices course**. Use one file per course section, named `NN_<Topic>_QnA.md`:

| File | Course section |
|---|---|
| `01_Building_MS_QnA.md` | 02 Building microservices using Spring Boot |
| `02_Right_Sizing_QnA.md` | 03 Right-sizing microservices |
| `03_Docker_QnA.md` | 04 Docker |
| `04_Cloud_Native_QnA.md` | 05 Cloud-native & 15-factor |
| `05_Config_Management_QnA.md` | 06 Configuration management |
| `06_…_QnA.md` | 07 MySQL database (not written yet; the number is kept free) |
| `07_Service_Discovery_QnA.md` | 08 Service discovery & registration |
| `08_API_Gateway_QnA.md` | 09 Gateway, routing & cross-cutting concerns |
| `09_Resilience_QnA.md` | 10 Resilience (circuit breaker, retry, rate limiter, bulkhead) |
| `10_Observability_QnA.md` | 11 Observability & monitoring |
| `11_Security_QnA.md` | 12 Microservices security (OAuth2, OpenID Connect, Keycloak) |
| `12_…_QnA.md` | 13 Event-driven with RabbitMQ (not written yet; the number is kept free) |
| `13_Kafka_QnA.md` | 14 Event-driven with Kafka |
| `14_Kubernetes_QnA.md` | 15 Kubernetes |
| `15_…_QnA.md` onwards | The next sections, in course order (not written yet) |

## 1. Follow the Java repo's Q&A standard

Every file here must use **the same Q&A format as the Java repo's interview Q&A files** (`java/1_interview_questions/`). Read these two files before you create or edit a Q&A file. They are the source of truth:

- [`java/CLAUDE.md` §4 — Formatting Rules for Interview Q&A Files](../../../java/CLAUDE.md)
- [`java/1_interview_questions/FORMATTING_GUIDE.md`](../../../java/1_interview_questions/FORMATTING_GUIDE.md)

> These links work only inside the local workspace, where `java/` sits next to `microservices/`. The Java repo is private, so the links do not open on GitHub.

Short version of that standard:

- **Header:** `# Title`, then a `**Title** | short description` line, then a TOC as a plain list of links (no `## Table of Contents` heading, no link to the H1).
- **Question count table** (`📊 **Question Count by Section**`), then the **priority legend** line right after it.
- **Sections** are numbered `##` headings with an explicit `<a id="…"></a>` anchor above each one.
- **Questions** are numbered list items in bold, each tagged with a priority: `🔥🔥`, `🔥`, `⚡` or `💤`.
- **Answers** go inside `<details><summary>Answer</summary> … </details>`. Every `<details>` block ends with `---` on its own line just before `</details>`. Never put `---` in the middle of an answer.
- **Follow-up doubts** use the `🤔 Doubt:` sub-`<details>` format, followed by `<br/>`. Tag setup/tooling doubts with a trailing `🛠️`.
- **Plain English** (short sentences, common words), multi-line code blocks, contextual emojis, and Mermaid diagrams in the dark-theme palette.
- Generic placeholders in examples (`"Alice"`, `"New York"`), never personal details.

## 2. Differences because this repo is PUBLIC

The `microservices` repo is public on GitHub. So, unlike the Java repo:

- ❌️ **No fintech-project stories** (`🏦 What to say` blocks) and no work-project details of any kind.
- ❌️ **No study trackers** — no Section Coverage tables, Review Queues, confidence scores or revision dates. Revision tracking stays in the private workspace.
- ❌️ **No images from the course PDF or other copyrighted sources.** Use Mermaid diagrams, or only openly licensed images.

## 3. Content rules

- Base every answer on the course notes in the part folders (`../01_foundations/…`). Link each Q&A file to its section's notes, and the notes back to the Q&A file.
- When an answer goes beyond what the course says, keep it correct and standard — don't add guesses.
- Check with `doc_lint.py` from the workspace (`vel_docs/scripts/doc_lint.py --triage <file>`). Ignore `QA_NO_TRACKER`, because trackers are not allowed here (see §2).
