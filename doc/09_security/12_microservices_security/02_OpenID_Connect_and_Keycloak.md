# OpenID Connect and Keycloak

> [!NOTE]
> 📖 **CONCEPT** — what OpenID Connect adds on top of OAuth2, how the ID token differs from the access token, why we use an IAM product, and why this course picks Keycloak.  
> ⬅️ Previous: [Microservices Security and OAuth2 Basics](01_Microservices_Security_and_OAuth2_Basics.md)  
> ➡️ Next: [Client Credentials Grant with Keycloak](03_Client_Credentials_Grant_with_Keycloak.md)

> 💡 **No new code in this note.** It is theory. The Keycloak container it talks about is the `keycloak` service in `docker-compose/compose.yml`. Note 3 sets it up step by step.

## Contents

1. [Authentication vs Authorization](#1--authentication-vs-authorization)
2. [How OAuth2 Got Used for Login](#2--how-oauth2-got-used-for-login)
3. [What OpenID Connect Is](#3--what-openid-connect-is)
4. [The openid Scope Gives Two Tokens](#4--the-openid-scope-gives-two-tokens)
5. [ID Token vs Access Token](#5--id-token-vs-access-token)
6. [Three Standard Features of OIDC](#6--three-standard-features-of-oidc)
7. [OAuth2 and OIDC Together Make IAM](#7--oauth2-and-oidc-together-make-iam)
8. [Why Use an IAM Product](#8--why-use-an-iam-product)
9. [Popular IAM Products](#9--popular-iam-products)
10. [Why Keycloak, and How This Repo Runs It](#10--why-keycloak-and-how-this-repo-runs-it)
11. [Course vs Repo](#11--course-vs-repo)
12. [Key Takeaways](#12--key-takeaways)

---

## 1. 🔑 Authentication vs Authorization

Some developers say: "Do not use OAuth2. Use OpenID Connect. It is better, and it replaces OAuth2." This is wrong. To see why, start with two words that people often mix up.

| | Authentication | Authorization |
|---|---|---|
| Question it answers | **Who are you?** | **What are you allowed to do?** |
| How | Check the user's credentials (for example, username and password) | Check the user's roles or privileges |
| When | First | Only **after** authentication |
| Result | The user is a known, real user | The user can use only some pages and actions |

OAuth2 (Open Authorization 2.0) was built for **authorization only**. Its goal is to give a third-party app **limited or temporary access** to your data. It was not built to tell an app who you are.

---

## 2. 🧩 How OAuth2 Got Used for Login

OAuth2 became very popular. So many companies started to use it for **authentication** too. Remember the Stack Overflow example from note 1:

1. You have no Stack Overflow account. You click "Log in with GitHub".
2. GitHub asks you: "Can Stack Overflow read your email address?" You say yes.
3. GitHub issues an **access token** that lets Stack Overflow read your email.
4. GitHub thinks Stack Overflow only wants to read your email.
5. But Stack Overflow also uses that email to **create an account** for you and **log you in**.

So OAuth2 was used for a job it was not designed for. This caused a real problem:

- An access token is for **accessing protected resources** behind a resource server.
- It gives the client **no standard way** to know who the end user is.
- So each company invented its own way. Some put the user's email inside the access token. Others put a mobile number there. Others used a separate call.
- There was **no standard**.

The industry wanted one standard way to share the end user's details. That standard is OpenID Connect.

---

## 3. 🧱 What OpenID Connect Is

**OpenID Connect (OIDC)** is a protocol that sits **on top of** OAuth2. It is a thin layer (a wrapper) around OAuth2.

- **OAuth2** gives **authorization**. It issues an **access token** that carries **scopes**.
- **OIDC** adds **authentication**. It issues a new token, the **ID token**. The ID token carries details about the **end user** (the resource owner).

Think of it as three layers:

```mermaid
flowchart BT
    HTTP["HTTP<br/>base protocol of the web"] --> OAUTH["OAuth2<br/>authorization<br/>access token"]
    OAUTH --> OIDC["OpenID Connect<br/>authentication<br/>ID token"]

    classDef base fill:#2563EB,stroke:#2563EB,color:#fff
    classDef oauth fill:#059669,stroke:#059669,color:#fff
    classDef oidc fill:#7C3AED,stroke:#7C3AED,color:#fff
    class HTTP base
    class OAUTH oauth
    class OIDC oidc
```

| Layer | Built on | Gives |
|---|---|---|
| HTTP | — | Communication on the web |
| OAuth2 | HTTP | Authorization (access token with scopes) |
| OpenID Connect | OAuth2 | Authentication (ID token with user details) |

Key point: **without OAuth2 there is no OpenID Connect.** OIDC does not replace OAuth2. It needs OAuth2 to work.

---

## 4. 🎫 The openid Scope Gives Two Tokens

The OIDC flow looks **the same** as the OAuth2 flow. There is only one difference: the client adds the scope **`openid`** to its request.

The auth server looks at the scopes:

| Scopes in the request | Tokens you get back |
|---|---|
| Without `openid` | Access token only |
| With `openid` | Access token **and** ID token |

![Sequence diagram. The client asks Keycloak for tokens with scope openid profile email. Keycloak returns an access token and an ID token. The client reads the ID token to know the user, then calls the gateway with the access token.](img/02-openid-token-flow.png)

> 🖼️ *With the openid scope, the client gets an ID token as well as the access token.* Source: drawn for this repo with Mermaid ([`img/02-openid-token-flow.mmd`](img/02-openid-token-flow.mmd)).

In this repo, the Postman token request (folder **Keycloak**, request **Client Credentials - Access Token**) sends `scope` = `openid email profile`. Notes 3 and 5 show the tokens that Keycloak returns.

---

## 5. 🆚 ID Token vs Access Token

Both tokens use the same format: **JWT (JSON Web Token)**. But they have different jobs.

| | Access token | ID token |
|---|---|---|
| Comes from | OAuth2 | OpenID Connect |
| Answers | What can the client access? | Who is the end user? |
| Contains | Scopes (and, in our repo, roles) | Details about the end user |
| Who reads it | The **resource server** (our gateway) | The **client app** |
| Sent with API calls? | Yes, as `Authorization: Bearer <token>` | No. It stays with the client. |
| When you get it | Always | Only when the request has the `openid` scope |
| Format | JWT | JWT |

A decoded ID token looks roughly like this. The values here are only an example; note 5 shows a real one from Keycloak.

```json
{
  "iss": "http://localhost:7080/realms/master",
  "sub": "<user-id>",
  "aud": "peoplebank-callcenter-ac",
  "exp": 1765500000,
  "iat": 1765499700,
  "name": "Jane Doe",
  "preferred_username": "janedoe",
  "email": "jane.doe@example.com"
}
```

- `iss` (issuer) — the auth server that made the token.
- `sub` (subject) — the end user's id.
- `aud` (audience) — the client the token is for.
- `exp` / `iat` — expiry time and issue time.
- `name`, `email` — user details. They come from the `profile` and `email` scopes.

> ⚠️ Do not send the ID token to an API to get access. The resource server checks the **access token**. The ID token only tells the client who logged in.

---

## 6. 🎁 Three Standard Features of OIDC

When an organization uses OIDC with OAuth2, it gets three standard features.

### 6.1 Standard scopes for user details

OIDC defines standard scopes. Each one asks for a group of end-user details:

| Scope | Asks for |
|---|---|
| `openid` | Turns on OIDC. You get an ID token. |
| `profile` | Profile details (for example, name and username) |
| `email` | Email details |
| `address` | Address details |

If a client needs the user's profile, it asks for the `profile` scope. It does not need a custom, company-specific way.

### 6.2 The ID token uses the JWT standard

The ID token follows the same standard as the access token: JWT. So any library that can read a JWT can also read an ID token.

### 6.3 A standard `/userinfo` endpoint

OIDC defines a standard endpoint: **`/userinfo`**. A client can call it at any time to get the details of the logged-in user (the resource owner).

In Keycloak, all OIDC endpoints of a realm sit under one path. For the `master` realm used in this repo:

| Endpoint | URL (host) | Used in this repo by |
|---|---|---|
| Token | `http://localhost:7080/realms/master/protocol/openid-connect/token` | Postman (note 3) |
| JWK set (public keys) | `http://localhost:7080/realms/master/protocol/openid-connect/certs` | Gateway `jwk-set-uri` (note 4) |
| User info | `http://localhost:7080/realms/master/protocol/openid-connect/userinfo` | Not called in this repo |

JWK means JSON Web Key. The gateway downloads these public keys to check the signature of each access token.

---

## 7. 🔐 OAuth2 and OIDC Together Make IAM

The course shows this as a Venn diagram:

```mermaid
flowchart LR
    OIDC["OpenID Connect<br/>Authentication<br/>Who is the user?"] --> IAM["IAM<br/>Identity and<br/>Access Management"]
    OAUTH["OAuth2<br/>Authorization<br/>Access control with scopes"] --> IAM

    classDef oidc fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef oauth fill:#059669,stroke:#059669,color:#fff
    classDef iam fill:#D97706,stroke:#D97706,color:#fff
    class OIDC oidc
    class OAUTH oauth
    class IAM iam
```

- **OIDC** handles **identity**: it finds out who the end user is.
- **OAuth2** handles **access**: it controls what the user or client can do, with scopes.
- Together they give **IAM — Identity and Access Management**.

An auth server must do both, in this order:

1. **Identify** the end user first.
2. Only after that, **give access**.

### Three wrong statements to avoid

| ❌️ Wrong | ✅ Right |
|---|---|
| "OIDC replaces OAuth2." | OIDC is built **on top of** OAuth2. It needs OAuth2. |
| "OIDC is better than OAuth2." | They do different jobs. You cannot compare them like that. |
| "OAuth2 replaces OIDC." | Without OAuth2 there is no OIDC. Together they give IAM. |

---

## 8. 🏢 Why Use an IAM Product

OAuth2 and OpenID Connect are **standards and protocols**. They describe:

- the flows,
- the roles,
- the tokens,
- the security rules that apps should follow.

But a standard is only a document. It is **not a ready-to-use product**.

And almost every organization needs security. It usually needs all of these:

- User management
- Authentication and authorization
- Single sign-on (SSO)
- Multi-factor authentication (MFA)
- Social login (for example, "Log in with GitHub")
- Identity federation
- Token management
- Integration with the company's existing identity providers

Building all of this from scratch is a lot of work. So companies and open-source projects built **IAM platforms**. These platforms follow standards such as OAuth2, OpenID Connect and SAML (Security Assertion Markup Language).

---

## 9. 📋 Popular IAM Products

| Product | Type | Key points |
|---|---|---|
| **Keycloak** | Open source, you run it yourself | Your own identity provider and authorization server. Supports OpenID Connect, OAuth2 and SAML. Has SSO, identity brokering, social login and central user management. |
| **Okta** | Managed (commercial) | IAM for organizations and enterprise apps. You do not build or run the identity system yourself. |
| **Auth0** | Managed (commercial) | Very similar to Okta. Okta bought Auth0, but the two still work as separate products. |
| **Amazon Cognito** | Managed, on AWS | A good choice if the organization uses AWS heavily. Gives authentication and authorization without running your own identity system. |
| **Spring Authorization Server** | A Spring project you build on | For teams that must build and customize their **own** authorization server with Spring. Building and running it is still a big responsibility. |

The course also says that Keycloak keeps getting new features. Recent versions added support for:

- passkeys,
- OpenTelemetry,
- the OAuth2 device authorization grant,
- token exchange,
- authorization for MCP-based (Model Context Protocol) apps.

> 💡 **Standards vs products.** OAuth2 and OpenID Connect are **standards**. Keycloak, Okta, Auth0 and Amazon Cognito are **products**. The products implement the standards and add features around them.

---

## 10. 🗝️ Why Keycloak, and How This Repo Runs It

### Why the course picks Keycloak

- It is **open source**. You can download it and run it on your machine.
- You do **not** depend on a commercial identity platform.
- The goal of this part is to learn how OAuth2 and OIDC work, and how microservices connect to an identity provider. The goal is **not** to build an authorization server from scratch.
- So Keycloak is a good tool for learning and practice.

### How this repo runs it

The repo runs Keycloak as a container. The full setup is in note 3. Here is the short version, from `docker-compose/compose.yml`:

| Item | Value in this repo |
|---|---|
| Image | `quay.io/keycloak/keycloak:26.7.3` |
| Port | `127.0.0.1:7080:8080` — host port 7080, loopback only. Inside Docker it is 8080. |
| Admin login | `KC_BOOTSTRAP_ADMIN_USERNAME` / `KC_BOOTSTRAP_ADMIN_PASSWORD` (default `admin` / `admin`) |
| Data | Volume `keycloak-data:/opt/keycloak/data` |
| Mode | `command: start-dev` (development mode, for learning only) |
| Realm | `master` |

The Keycloak names this repo uses later:

| Name | What it is | Used in |
|---|---|---|
| `peoplebank-callcenter-cc` | Client for the client credentials grant | Note 3 |
| `peoplebank-callcenter-ac` | Client for the authorization code grant | Note 5 |
| `ACCOUNTS`, `CARDS`, `LOANS` | Realm roles | Note 4 |

```mermaid
flowchart LR
    PM["Postman<br/>client app"] -->|"1. get token"| KC["Keycloak<br/>auth server<br/>port 7080"]
    PM -->|"2. call API with<br/>access token"| GW["Gateway<br/>resource server<br/>port 8072"]
    GW -->|"checks signature<br/>with JWK set"| KC
    GW --> MS["accounts / loans / cards"]

    classDef client fill:#2563EB,stroke:#2563EB,color:#fff
    classDef auth fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#0891B2,stroke:#0891B2,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class PM client
    class KC auth
    class GW gw
    class MS svc
```

The gateway (port 8072) is the only entry point. In Docker Compose, accounts, loans and cards no longer publish host ports.

---

## 11. 🔀 Course vs Repo

| Topic | Course | Repo |
|---|---|---|
| Spring Boot | 4.1 | 4.2.0 (Spring Cloud 2026.0.0, Java 25) |
| Keycloak | Version not named in these lectures | `quay.io/keycloak/keycloak:26.7.3` |
| User info endpoint | Shown on the slide as "/userifo" (a typo) | The real path is `/userinfo` (`.../protocol/openid-connect/userinfo` in Keycloak) |
| Client names | Course brand names | `peoplebank-callcenter-cc` and `peoplebank-callcenter-ac` |

---

## 12. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Authentication vs authorization | Authentication = who you are. Authorization = what you can do. Authorization comes after authentication. |
| OAuth2's purpose | Authorization only: limited or temporary access for a third-party app |
| The problem | Companies used OAuth2 for login too, with no standard way to share user details |
| OpenID Connect (OIDC) | A thin layer **on top of** OAuth2 that adds authentication |
| `openid` scope | With it: access token + ID token. Without it: access token only. |
| ID token | JWT with end-user details. Read by the **client**. Never sent to the API. |
| Access token | JWT with scopes (and roles here). Sent to the **resource server** as `Bearer`. |
| OIDC standard features | Scopes `openid`, `profile`, `email`, `address`; ID token as JWT; `/userinfo` endpoint |
| IAM | OIDC (identity) + OAuth2 (access) = Identity and Access Management |
| IAM products | Keycloak (open source), Okta, Auth0 (owned by Okta), Amazon Cognito, Spring Authorization Server |
| Standards vs products | OAuth2 and OIDC are standards. Keycloak and others are products that implement them. |
| This repo | Keycloak 26.7.3, host port 7080, realm `master`, `start-dev` mode |

> 🎯 **Interview Tip:** "OAuth2 is only for authorization. It gives an access token with scopes, but it says nothing standard about the user. OpenID Connect is a thin layer on top of OAuth2. When the client sends the `openid` scope, the auth server also returns an ID token, a JWT with the user's details. The client reads the ID token to know who logged in. The resource server checks only the access token. So OIDC does not replace OAuth2. Together they give identity and access management. In our project we use Keycloak, an open-source IAM server. Our gateway checks Keycloak's access tokens."
