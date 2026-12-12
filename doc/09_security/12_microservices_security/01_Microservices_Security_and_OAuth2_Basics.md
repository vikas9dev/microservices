# Microservices Security and OAuth2 Basics

> [!NOTE]  
> 📖 **CONCEPT** — why microservices need security, the drawbacks of basic authentication, the two problems OAuth2 solves, what OAuth2 is, and its roles and scopes.  
> ⬅️ Previous: [Grafana Dashboards, Alerting and Docker Compose](../../08_observability_and_monitoring/11_observability_and_monitoring/05_Grafana_Dashboards_Alerting_and_Docker_Compose.md)  
> ➡️ Next: [OpenID Connect and Keycloak](02_OpenID_Connect_and_Keycloak.md)

> 💡 **What the repo has.** This note is theory. It has no code changes. Section 10 maps each OAuth2 role to a real part of this repo: Keycloak, the gateway and the Postman collection. The next notes build that setup step by step.

## Contents

1. [Challenge 9: Why We Must Secure Microservices](#1--challenge-9-why-we-must-secure-microservices)
2. [The Solution: OAuth2, OpenID Connect, Keycloak, Spring Security](#2--the-solution-oauth2-openid-connect-keycloak-spring-security)
3. [Basic Authentication and Its Drawbacks](#3--basic-authentication-and-its-drawbacks)
4. [Problem 1: One Auth Server for Many Apps](#4--problem-1-one-auth-server-for-many-apps)
5. [Problem 2: Access Without Sharing the Password](#5--problem-2-access-without-sharing-the-password)
6. [What Is OAuth2](#6--what-is-oauth2)
7. [Three Advantages of OAuth2](#7--three-advantages-of-oauth2)
8. [OAuth2 Roles](#8--oauth2-roles)
9. [Scopes: Limited Permissions](#9--scopes-limited-permissions)
10. [The Roles in This Repo](#10--the-roles-in-this-repo)
11. [Course vs Repo](#11--course-vs-repo)
12. [Key Takeaways](#12--key-takeaways)

---

## 1. 🚨 Challenge 9: Why We Must Secure Microservices

So far the course solved eight challenges of microservices. Challenge 9 is **security**.

Right now, anyone can call our services. For example, anyone can fetch the account details of a customer. They only need to pass a mobile number like `1234567890`. No company can accept this. Without security, we show sensitive data to everyone.

To secure microservices, we must answer three questions.

| # | Question | What it means |
|---|---|---|
| 1 | How do we protect services from unauthorized users? | Today every caller gets every answer. Only allowed callers should get data. |
| 2 | How do we do authentication and authorization? | Two different steps. See the table below. |
| 3 | How do we build one central IAM component? | IAM = Identity and Access Management. One place stores all credentials and checks every caller. |

### Authentication vs authorization

| Step | Question it answers | When |
|---|---|---|
| **Authentication** | **Who** is calling? A person or an application? | First |
| **Authorization** | **What** is this caller allowed to do? | After authentication |

Authorization enforces privileged access. Only callers with enough privileges can use a service.

### Why not put security inside every service?

Do not write security logic inside each microservice.

- Imagine you have hundreds of services.
- One small security rule changes.
- Now you must change, test and deploy every service.

Instead, use **one separate component**. It stores all user credentials. It handles authentication and authorization for the whole microservice network.

```mermaid
flowchart LR
    U["Caller"] --> GW["Gateway<br/>checks every request"]
    GW --> A["accounts"]
    GW --> L["loans"]
    GW --> C["cards"]
    GW -.->|"trusts tokens from"| IAM["Central IAM<br/>stores credentials"]

    classDef caller fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef gw fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    classDef iam fill:#D97706,stroke:#D97706,color:#fff
    class U caller
    class GW gw
    class A,L,C svc
    class IAM iam
```

---

## 2. 🧰 The Solution: OAuth2, OpenID Connect, Keycloak, Spring Security

The course answers all three questions with four tools.

| Tool | Type | Its job in this part |
|---|---|---|
| **OAuth2** (Open Authorization, version 2) | Security standard | Rules for how a client gets an access token and how a server checks it |
| **OIDC** (OpenID Connect) | Standard on top of OAuth2 | Adds identity: who the user is. Covered in the next note. |
| **Keycloak** | IAM product | The central auth server. It stores clients, users and roles, and it issues tokens. |
| **Spring Security** | Framework | Lets the gateway check tokens and roles |

> 📝 The course uses Spring Security only at a high level. It explains each step as it goes. It does not teach the full framework.

The lecture also shows some security memes. They all say the same thing:

- Securing one endpoint and leaving the others open gives no real protection.
- Never ship default credentials like `admin` / `admin`.
- Do not depend on luck. Build security in by design.
- Security is not optional, and it is not an afterthought. It is cheaper to invest before a breach than after it.

---

## 3. 🔑 Basic Authentication and Its Drawbacks

Before OAuth2, most websites used **basic authentication**. To see why OAuth2 is better, first look at how this worked.

1. The website shows an HTML form.
2. The user types a username and password.
3. The backend server checks the credentials.
4. On success, the server creates a session.
5. The server stores the session value in a browser cookie.
6. While the session is active, the user can open protected pages.

```mermaid
sequenceDiagram
    actor User
    participant Browser
    participant Server as Backend server<br/>(business + auth logic)
    User->>Browser: Types username + password in a form
    Browser->>Server: POST credentials
    Server->>Server: Check credentials
    Server-->>Browser: Session value in a cookie
    Browser->>Server: Later requests send the cookie
    Server-->>Browser: Protected page
```

### Drawback 1: Business logic and auth logic are tightly coupled

- Both kinds of logic live in **one server**.
- A change to the auth logic can break the business logic.
- So every auth change needs a lot of regression testing.
- This approach is also **not friendly for mobile apps or REST APIs**.

### Drawback 2: No safe way to give a third party temporary access

Example: you store photos in Google Photos. A third-party website can edit photos and make collages. It needs your photos.

- With basic authentication, you must give that website **your own Google password**.
- You must trust that the website will not misuse it.
- This is a serious problem. The website gets full access, not just your photos.

OAuth2 has a proper answer: give the website temporary access to the photos, **without** sharing your password. Section 5 shows how.

---

## 4. 🏢 Problem 1: One Auth Server for Many Apps

Google has many products: Gmail, Google Maps, YouTube, Google Photos, Google Drive. They are web apps and mobile apps.

You use the **same account** in all of them. If you log in to YouTube, you type the same credentials you use for Gmail. How does this work?

- Google follows the OAuth2 recommendation.
- It moves all authentication and authorization logic into **one separate component**.
- This component is the **authorization server** (also called the auth server).
- Every Google product sends the login to this same auth server.

```mermaid
flowchart LR
    G["Gmail"] --> AS["Google auth server<br/>one place for login"]
    Y["YouTube"] --> AS
    P["Google Photos"] --> AS
    M["Google Maps"] --> AS
    D["Google Drive"] --> AS

    classDef app fill:#0891B2,stroke:#0891B2,color:#fff
    classDef auth fill:#D97706,stroke:#D97706,color:#fff
    class G,Y,P,M,D app
    class AS auth
```

**The lesson:** keep all security logic in a single component. It does not matter how many apps or microservices you have. A security change happens in **one place**.

---

## 5. 🤝 Problem 2: Access Without Sharing the Password

The lecture shows a demo on Stack Overflow.

1. You open Stack Overflow and click **Sign up**.
2. You see several options: name + email + password, or **Sign up with Google, GitHub or Facebook**.
3. You click **Sign up with GitHub**.
4. The browser goes to the `github.com` domain.
5. You type your GitHub email and password **on GitHub**, not on Stack Overflow.
6. On success, you land back on Stack Overflow.
7. Stack Overflow now shows your email and your display name. These came from GitHub.

How does Stack Overflow get your details without your GitHub password?

```mermaid
sequenceDiagram
    actor You
    participant SO as Stack Overflow
    participant GH as GitHub
    You->>SO: Click "Sign up with GitHub"
    SO->>GH: Redirect you to GitHub login
    You->>GH: Type GitHub email + password
    GH-->>SO: Access token (limited privileges)
    SO->>GH: Read email + display name, using the token
    GH-->>SO: Email + display name
    SO-->>You: Account created, you are logged in
```

### What happened

- You **never** gave your GitHub password to Stack Overflow. You typed it only on GitHub.
- GitHub gave Stack Overflow an **access token**.
- The token has **limited privileges**. Stack Overflow can read your email and display name. That is all.
- Stack Overflow **cannot** create repositories or do anything else in your GitHub account.
- Stack Overflow can use the token later. For example, it can log you in again after two or three days.

**The lesson:** with OAuth2, you can give a third-party app temporary, limited access to your data. You do not share your password.

| | Basic authentication | OAuth2 |
|---|---|---|
| Who sees your password | The third-party app | Only the auth server (GitHub) |
| What the third party gets | Your full password | A token with limited privileges |
| How long the access lasts | Until you change your password | Until the token expires or is revoked |

---

## 6. 📜 What Is OAuth2

**OAuth** stands for **Open Authorization**.

| Fact | Detail |
|---|---|
| Type | A free and open protocol (a security specification) |
| Built on | IETF (Internet Engineering Task Force) standards |
| License | From the Open Web Foundation. Anyone can use it. |
| Current version | Version 2. That is why people say **OAuth2**. |
| Next version | **OAuth 2.1** is in progress |
| Works for | Web apps, mobile apps and microservices |

### Delegated authorization

With OAuth2, you allow one application to access your data in another application, **on your behalf**. You do not give it your password.

This process is called **authorization**, or more exactly **delegated authorization**. You delegate (hand over) a limited right to another app.

---

## 7. ⭐ Three Advantages of OAuth2

### Advantage 1: A grant flow for every scenario

A **grant flow** (grant type) is the set of steps a client follows to get a token. OAuth2 has different grant flows for different kinds of communication.

| Scenario | Grant flow | Where in this part |
|---|---|---|
| Two backend servers talk to each other | Client credentials | [Note 3](03_Client_Credentials_Grant_with_Keycloak.md) |
| A UI app or mobile app calls a backend for a user | Authorization code | [Note 5](05_Authorization_Code_Grant_and_Docker_Compose.md) |
| IoT devices, consoles, smart TVs | Their own grant flow | Not covered |

The course covers only some grant flows. The point is: whatever two apps or devices need to talk, OAuth2 has a flow for it.

### Advantage 2: Auth logic is separated

- OAuth2 asks you to build a separate **authorization server**.
- It receives requests from clients.
- It checks credentials and issues an **access token** on success.
- All apps in the company log in through it.
- **Third-party apps** can use it too. Stack Overflow used GitHub's auth server in section 5.

Why does this matter for third parties? If a company mixed business logic and auth logic in one server, it would never dare to open that server to other apps. A separate auth server makes this safe.

All credentials of users and client apps live in **one location**: the auth server.

### Advantage 3: No password sharing

The user does not share credentials with a third-party app. The auth server gives that app a **temporary access token** instead.

### The hotel key card analogy

You check in at a five-star hotel.

| Hotel | OAuth2 |
|---|---|
| Reception checks your booking | The auth server checks your credentials |
| Reception gives you a key card | The auth server issues an access token |
| Your card opens only your room and your floor in the lift | Your token allows only what its privileges say |
| The housekeeping card opens every room | A token for another role can have more privileges |
| A lost card is cancelled remotely and replaced | A token can be revoked, and a new one issued |
| The card is temporary | The token expires |

The auth server issues different tokens with different privileges, based on the business needs.

---

## 8. 🎭 OAuth2 Roles

You need these terms to explain OAuth2 in an interview. Each term is a **role** in an OAuth2 flow. The examples use the Stack Overflow + GitHub story from section 5.

| Role | Meaning | Stack Overflow example | Google Photos example |
|---|---|---|---|
| **Resource owner** | The end user who owns the data | You | You |
| **Client** | The website, mobile app or API that wants the data on behalf of the resource owner | Stack Overflow | The photo-editing website |
| **Authorization server** | The server that knows the resource owner, checks their identity and issues the access token | GitHub's auth server | Google's auth server |
| **Resource server** | The server that stores the resources and returns them for a valid token | GitHub's server with your email and display name | The Google Photos server with your photos |

### Notes on each role

- **Resource owner:** the resources can be your email, your profile or your photos. You own them, so you decide who can read them.
- **Client:** Stack Overflow is a client because it connects to GitHub's auth server for you.
- **Authorization server:** the resource owner **must have an account** in it. If GitHub does not know you, Stack Overflow cannot ask GitHub for your data.
- **Resource server:** big companies like GitHub, Google and Facebook often keep authentication and resource storage on **separate servers**.

### How the four roles work together

```mermaid
sequenceDiagram
    actor RO as Resource owner<br/>(you)
    participant C as Client<br/>(Stack Overflow)
    participant AS as Authorization server<br/>(GitHub auth)
    participant RS as Resource server<br/>(GitHub data)
    RO->>C: I want to sign up with GitHub
    C->>AS: Send the user to log in
    RO->>AS: Log in + give consent
    AS-->>C: Access token
    C->>RS: Request data + access token
    RS->>RS: Is the token valid?
    RS-->>C: Email + display name
```

1. The auth server **authenticates** the resource owner.
2. On success, it issues an **access token** to the client.
3. The client sends a request with that token to the resource server.
4. If the token is valid, the resource server returns the resources.

---

## 9. 🎯 Scopes: Limited Permissions

A **scope** is a granular permission that the client asks for. It can allow access to some data, or allow some action.

- The auth server issues an access token **based on the scopes**.
- The scopes decide what the client can do with the token.
- The client can only do the actions that the scopes allow.

### The consent screen

The lecture repeats the Stack Overflow demo:

1. Click **Sign up with GitHub** again.
2. GitHub does not ask for the password again. You already logged in earlier.
3. GitHub asks for your **consent**. Are you OK to share data with Stack Overflow (Stack Exchange)?
4. The screen shows the scope: **personal user data, email addresses (read-only)**. It says the app "will be able to read your private email address".
5. You click **Authorize**. The auth server issues the token. Stack Overflow reads your email and display name.

Why does GitHub ask you? The data belongs to you, the resource owner. GitHub cannot decide for you.

If Stack Overflow asked for write access to your repositories, the same screen would show it. You would deny it. You only want to share your email.

### GitHub scope examples

GitHub's documentation lists the scopes its auth server supports. Some examples:

| Scope | Grants | Power |
|---|---|---|
| `repo` | Full access to public and private repositories, read and write | ⚠️ Very powerful. Be careful. |
| `user:email` | Read access to the user's email addresses | Limited |
| `read:user` | Read access to the user's profile data | Limited |

Every auth server defines its own scopes. It controls the privileges of client apps through them.

---

## 10. 🗺️ The Roles in This Repo

This part builds the same roles for PeopleBank. The next notes set them up.

| OAuth2 role | In this repo |
|---|---|
| Authorization server | **Keycloak** 26.7.3, realm `master`. Port `7080` on the host, `8080` inside Docker. |
| Resource server | The **gateway** (`gatewayserver`, port `8072`). It checks every token before it routes the call. |
| Client | A call-center app. In the demos, **Postman** plays it, with the Keycloak clients `peoplebank-callcenter-cc` (client credentials) and `peoplebank-callcenter-ac` (authorization code). |
| Resource owner | An end user registered in Keycloak. Only the authorization code flow has one. |
| Resources | The accounts, loans and cards APIs behind `/peoplebank/<service>/**` |

```mermaid
flowchart LR
    PM["Postman<br/>(client)"] -->|"1. get token"| KC["Keycloak :7080<br/>(auth server)"]
    PM -->|"2. call + token"| GW["Gateway :8072<br/>(resource server)"]
    GW -.->|"public keys"| KC
    GW --> SVC["accounts / loans / cards"]

    classDef client fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef auth fill:#D97706,stroke:#D97706,color:#fff
    classDef gw fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    class PM client
    class KC auth
    class GW gw
    class SVC svc
```

### Scopes vs roles in this repo

- The Postman token requests ask for the scopes `openid email profile`.
- But the gateway does **not** check scopes. It checks Keycloak **realm roles**: `ACCOUNTS`, `CARDS`, `LOANS`.
- A small class, `KeycloakRoleConverter`, reads the roles from the token. [Note 4](04_Gateway_as_OAuth2_Resource_Server.md) explains it.

### What the gateway allows (preview)

| Request | No token | Token without the role | Token with the role |
|---|---|---|---|
| `GET` (any path) | ✅ Open | ✅ Open | ✅ Open |
| `POST` / `PUT` / `DELETE` on `/peoplebank/accounts/**` | ❌️ 401 | ❌️ 403 | ✅ Allowed (needs `ACCOUNTS`) |

Cards and loans work the same way with the `CARDS` and `LOANS` roles.

> ⚠️ **GET stays open.** The repo keeps all `GET` calls open so the demos can still fetch data without a token. So section 1's problem is only partly solved: anyone can still fetch a customer by mobile number. A real bank would protect reads too.

### What comes next

| Note | Topic |
|---|---|
| 2 | OpenID Connect, ID token vs access token, IAM products, why Keycloak |
| 3 | Client credentials grant, Keycloak in Docker, register a client, get a token in Postman |
| 4 | The gateway as a resource server: dependencies, JWK set URI, `SecurityConfig`, roles, 401 vs 403 |
| 5 | Authorization code grant, an end user in Keycloak, browser login from Postman, Docker Compose |

---

## 11. 🔀 Course vs Repo

| Topic | Course | This repo |
|---|---|---|
| Bank name and Keycloak clients | Its own brand name in client names | `PeopleBank`, clients `peoplebank-callcenter-cc` and `peoplebank-callcenter-ac` |
| Spring Boot version | Captions are for Spring Boot 4.1 | Spring Boot 4.2.0, Spring Cloud 2026.0.0, Java 25 |
| Memes and screenshots | Shown as images | Not copied. Section 2 lists their lessons. |
| Ad for a separate Spring Security course | In lecture 1 | Left out |

---

## 12. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Challenge 9 | Right now anyone can call our services and read customer data |
| Three questions | Stop unauthorized users, do authentication + authorization, build one central IAM component |
| Authentication | **Who** is calling. Comes first. |
| Authorization | **What** the caller may do. Comes after authentication. |
| No security in each service | Hundreds of services means hundreds of changes for one rule. Use one central component. |
| Solution stack | OAuth2 + OpenID Connect (standards), Keycloak (IAM product), Spring Security (framework) |
| Basic authentication drawbacks | Auth and business logic coupled in one server, not REST or mobile friendly, third parties need your password |
| OAuth2 problem 1 | One auth server for many apps (Google: Gmail, YouTube, Photos with one account) |
| OAuth2 problem 2 | Limited, temporary access for a third party without sharing your password (Sign up with GitHub) |
| OAuth2 | Open Authorization, version 2. Free and open, built on IETF standards. OAuth 2.1 is coming. |
| Delegated authorization | One app accesses your data in another app on your behalf, with no password |
| Grant flows | Different flows for different scenarios: client credentials (server to server), authorization code (user apps) |
| Hotel key card | The access token is a temporary card that opens only what its privileges allow |
| Four roles | Resource owner (user), client (app), authorization server (issues tokens), resource server (holds data) |
| Scopes | Granular permissions in the token. The user gives consent. Example: `user:email` vs `repo` |
| This repo | Keycloak = auth server, gateway = resource server, Postman = client. The gateway checks realm roles. GET stays open. |

> 🎯 **Interview Tip:** "I secure microservices with OAuth2, so the services hold no security logic. Keycloak is the authorization server. It stores the clients, users and roles, and it issues tokens. The gateway is the resource server. It checks the token on every request before it routes the call. OAuth2 has four roles: the resource owner, the client, the authorization server and the resource server. For server-to-server calls I use the client credentials grant. When a user logs in through a UI, I use the authorization code grant. The client never sees the user's password. It gets a token with limited permissions."
