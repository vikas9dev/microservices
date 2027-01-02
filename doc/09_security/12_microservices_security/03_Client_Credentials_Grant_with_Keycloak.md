# Client Credentials Grant with Keycloak

> [!NOTE]
> 📖 **PROCESS** — theory first, then hands-on.  
> ⬅️ Previous: [OpenID Connect and Keycloak](02_OpenID_Connect_and_Keycloak.md)  
> ➡️ Next: [Gateway as OAuth2 Resource Server](04_Gateway_as_OAuth2_Resource_Server.md)

> 💡 **The repo has this setup.** The `keycloak` service is in `docker-compose/compose.yml`. The token request is in `Microservices.postman_collection.json`, folder **Keycloak**, request **Client Credentials - Access Token**. This note creates the client (`peoplebank-callcenter-cc`) by hand in the Keycloak admin console, so you learn each step. To skip the clicks later, run `./docker-compose/keycloak-setup.sh` (Git Bash on Windows). It creates this client, plus the roles, the second client and the user from notes 4 and 5, skips anything that already exists, and prints the client secrets for Postman.

## Contents

1. [When to Use the Client Credentials Grant](#1--when-to-use-the-client-credentials-grant)
2. [The Flow Step by Step](#2--the-flow-step-by-step)
3. [What the Token Request Contains](#3--what-the-token-request-contains)
4. [How This Secures the Gateway](#4--how-this-secures-the-gateway)
5. [Why Not Make Every Service a Resource Server](#5--why-not-make-every-service-a-resource-server)
6. [Step 1 — Run Keycloak in Docker](#6--step-1--run-keycloak-in-docker)
7. [Step 2 — Register the Client in Keycloak](#7--step-2--register-the-client-in-keycloak)
8. [Step 3 — Find the Token Endpoint](#8--step-3--find-the-token-endpoint)
9. [Step 4 — Get an Access Token in Postman](#9--step-4--get-an-access-token-in-postman)
10. [Step 5 — Look Inside the Tokens](#10--step-5--look-inside-the-tokens)
11. [Course vs Repo](#11--course-vs-repo)
12. [Key Takeaways](#12--key-takeaways)

---

## 1. 🧭 When to Use the Client Credentials Grant

OAuth2 (Open Authorization 2.0) has several **grant types**. A grant type is a flow. It says how a client gets an access token. You pick the flow by the type of communication.

The **client credentials** grant is for one case only:

- **Two backend applications talk to each other** through APIs (Application Programming Interfaces).
- There is **no end user**. Nobody types a username or password.
- There is **no UI** (User Interface) application.

Examples: an external backend service, another company's API, or a batch job that calls our microservices.

It is the **simplest** grant type in OAuth2. The auth server does not ask for an end user's login. It assumes there is no resource owner in this flow.

Three roles take part:

| Role | What it does | In PeopleBank |
|---|---|---|
| **Client** | Backend app that wants data. Proves who it is with a client ID and secret. | An external backend app (later: a call center app) |
| **Auth server** | Checks the client's credentials. Issues the access token. | Keycloak |
| **Resource server** | Holds the protected APIs. Answers only when the request has a valid access token. | The gateway server (`gatewayserver`, port 8072) |

> ⚠️ If an end user or a UI app is involved, do **not** use this grant. Use the authorization code grant instead (note 5).

---

## 2. 🔄 The Flow Step by Step

![Sequence diagram in two phases. Phase 1: the backend client sends its client credentials to Keycloak and gets an access token. Phase 2: the client sends the token to the gateway and gets the resource.](img/03-client-credentials-flow.png)

> 🖼️ *Client credentials grant: no user is involved, only the client's ID and secret.* Source: drawn for this repo with Mermaid ([`img/03-client-credentials-flow.mmd`](img/03-client-credentials-flow.mmd)).

1. **Client → auth server.** The client wants a protected resource. It sends its **client ID** and **client secret** to the auth server. No end user takes part.
2. **Auth server → client.** The auth server checks the credentials. If they are correct, it returns an **access token**.
3. **Client → resource server.** The client asks for the resource. It sends the access token in the `Authorization: Bearer <token>` header.
4. **Resource server → client.** The resource server validates the token and checks that the client has enough rights for that API. If all is fine, it returns the data.

In PeopleBank, the gateway is the resource server. Say the client wants to create an account. The gateway validates the token. Then it calls the accounts microservice and sends the response back to the client.

> 💡 The course says the gateway "validates the token with the auth server". In our code, the gateway downloads Keycloak's public keys (the JWK set, JSON Web Key set) and checks the token's signature itself. It does not call Keycloak for every request. Note 4 shows this.

---

## 3. 📨 What the Token Request Contains

The client sends four values to the token endpoint:

| Field | Value | Meaning |
|---|---|---|
| `grant_type` | `client_credentials` | Tells the auth server which flow to follow |
| `client_id` | `peoplebank-callcenter-cc` | The client's "username". The client gets it when it registers. |
| `client_secret` | `<client-secret>` | The client's "password". Keycloak generates it. |
| `scope` | `openid email profile` | What the client asks for. Scopes are similar to authorities. |

### Scope rules

- A scope is a named permission. For example, a client that needs email details asks for the `email` scope.
- The client does **not** get every scope it asks for.
- When the admin registers the client, the admin decides which scopes this client may use.
- If the client asks for a scope that is not allowed for it, it gets an **error** response.

---

## 4. 🛡️ How This Secures the Gateway

```mermaid
flowchart LR
    C["External client<br/>(backend service / API)"] -->|"1 client ID + secret,<br/>get an access token"| K["Keycloak<br/>auth server"]
    C -->|"2 call a gateway path<br/>with the access token"| G["Gateway / edge server<br/>resource server :8072"]
    G -.->|"3 validate the token"| K
    G -->|"4 token valid:<br/>forward the request"| NET

    subgraph NET["Docker network: no host ports, no security of their own"]
        ACC["accounts"]
        LOANS["loans"]
        CARDS["cards"]
    end

    classDef client fill:#D97706,stroke:#D97706,color:#fff
    classDef auth fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef gw fill:#2563EB,stroke:#2563EB,color:#fff
    classDef svc fill:#DC2626,stroke:#DC2626,color:#fff
    class C client
    class K auth
    class G gw
    class ACC,LOANS,CARDS svc
    style NET fill:#1F2937,stroke:#DC2626,stroke-dasharray:6 4,color:#fff
```

> **Before step 1: register the client.** An external client cannot just ask for a token. Its team must contact the Keycloak admin. The admin and the business leaders approve it. Then the admin registers it as a valid client.

1. **Get a token.** The client connects to Keycloak with its client ID and secret. Keycloak checks them and returns an access token.
2. **Call the gateway.** The client calls a gateway path and sends the access token with it.
3. **Validate the token.** The gateway is a **resource server**. It checks that Keycloak issued the token. It rejects any request that has no valid token.
4. **Forward.** If the token is valid, the gateway forwards the request to accounts, loans or cards.

The three services have **no security of their own**. They run inside the Docker network (or behind the Kubernetes firewall) and publish no host port. So a client cannot call them directly. The gateway is the only way in.

So only authenticated client apps can use the gateway (the edge server).

### The same story, step by step

| Step | Who | What happens |
|---|---|---|
| 1 | Client → Gateway | The client calls an API with **no token**. |
| 2 | Gateway → Client | "I only answer requests that have an access token from the auth server." |
| 3 | Client → Keycloak | "Please give me an access token." |
| 4 | Keycloak → Client | "I don't know you. Register with me first, with my admin's approval." |
| 5 | Client → Keycloak | After registration, it sends its client ID and secret again. |
| 6 | Keycloak → Client | Keycloak checks them and returns an access token. With OpenID Connect, it also returns an ID token. |
| 7 | Client → Gateway | The client sends the request again, now with the access token. |
| 8 | Gateway | The gateway checks that Keycloak really issued this token. |
| 9 | Gateway → services → Client | The gateway forwards the request to accounts, cards or loans and returns the response. |

> 💡 In this repo, step 1 gives **401 Unauthorized** for a POST with no token. GET calls are open. Note 4 shows the rules.

---

## 5. 🚧 Why Not Make Every Service a Resource Server

**Question:** only the gateway checks tokens. So what stops a rogue client from calling accounts, loans or cards directly?

**Answer:** the network. In higher environments, we deploy the services behind a firewall or inside a Docker network (or a Kubernetes cluster).

- Only a component inside the same network can reach the services.
- The gateway is that component.
- So external clients have only one way in: the gateway.

In this repo, `docker-compose/compose.yml` follows this rule. From part 09 on, accounts, loans and cards do **not** publish a host port. Only the gateway publishes `8072`.

```yaml
    accounts:
        image: "vikas9dev/accounts:${IMAGE_TAG:-s12}"
        container_name: accounts-ms
        # No host port from part 09 on: clients must go through the secured gateway (8072).
```

**Why not make accounts, loans and cards resource servers too?**

| Problem | Why |
|---|---|
| More complexity | Every service needs security config and token handling. |
| Slower | Every request needs a token, even internal calls inside our own network. Every service must validate tokens. |

This does not mean internal calls stay unsecured forever. The course covers better ways later, when we deploy to Kubernetes.

---

## 6. 🐳 Step 1 — Run Keycloak in Docker

We need our own auth server. We use **Keycloak**, an IAM (Identity and Access Management) product.

On the Keycloak website, go to **Guides → Getting started**. There are several options. We already use Docker, so pick **Docker**. That page gives a `docker run` command. The course adds one volume to it.

The command with this repo's values:

```bash
docker run -p 127.0.0.1:7080:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin \
  -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v keycloak-data:/opt/keycloak/data \
  quay.io/keycloak/keycloak:26.7.3 start-dev
```

| Part | Meaning |
|---|---|
| `-p 127.0.0.1:7080:8080` | Host port `7080`, container port `8080`. `127.0.0.1` means only your own machine can reach it. |
| Why 7080? | The Keycloak docs use host port `8080`. But accounts already uses `8080` on our machine. Two services cannot share one port. |
| `KC_BOOTSTRAP_ADMIN_USERNAME` | The first admin user. We use `admin`. |
| `KC_BOOTSTRAP_ADMIN_PASSWORD` | Its password. We use `admin`. |
| `-v keycloak-data:/opt/keycloak/data` | A named volume. Clients and users you create stay even if the container is created again. |
| `quay.io/keycloak/keycloak:26.7.3` | The Keycloak image, pinned to one version. A newer version is fine. The concepts stay the same. |
| `start-dev` | Development mode. Keycloak uses an internal database. Good for learning. In production, the DevOps team sets up a separate database. |

Notes:

- Make sure Docker is running first.
- You do **not** need Java on your machine. The Keycloak image has its own Java runtime.
- The first run downloads the image. This takes some time.
- Do not close the terminal or press `Ctrl + C`. That stops the container.

### The same container in Docker Compose

The repo already has Keycloak in `docker-compose/compose.yml`. It uses the same values:

```yaml
    keycloak:
        image: quay.io/keycloak/keycloak:26.7.3
        container_name: keycloak
        ports:
            - "127.0.0.1:7080:8080"
        environment:
            KC_BOOTSTRAP_ADMIN_USERNAME: "${KEYCLOAK_ADMIN:-admin}"
            KC_BOOTSTRAP_ADMIN_PASSWORD: "${KEYCLOAK_ADMIN_PASSWORD:-admin}"
        volumes:
            - keycloak-data:/opt/keycloak/data
        command: "start-dev"
        extends:
            file: common-config.yml
            service: network-deploy-service
```

- The admin username and password come from `KEYCLOAK_ADMIN` and `KEYCLOAK_ADMIN_PASSWORD`. If they are not set, both are `admin`.
- Compose adds the project name in front of the volume name. So this volume is not the same as the `docker run` volume. Clients you create in one setup do not appear in the other.

### Log in and meet the realm

1. Open `http://localhost:7080`.
2. Log in with `admin` / `admin`.
3. You land on the **Admin Console**. Here the admin creates clients, users and more.

On the left you see the **master** realm.

- A **realm** is a boundary. Inside it you create a set of clients and users.
- Think of it as an environment. You can create more realms, like Dev, QA and Prod.
- Why? Clients and users should not share credentials across environments. QA must not use production credentials.

We use only the **master** realm in this course.

---

## 7. 📝 Step 2 — Register the Client in Keycloak

Now we act as the external client app. A developer of that app cannot register it alone. The Keycloak admin registers it, after approval from the admin and the PeopleBank leaders.

The scenario: PeopleBank has a **call center** app. It talks to our microservices through backend APIs.

Steps in the admin console:

1. Check that you are in the right realm: **master**.
2. On the left, click **Clients**. You see a few default clients that Keycloak creates for itself.
3. Click **Create client** (you could also use **Import client**).
4. **General settings:**

   | Field | Value |
   |---|---|
   | Client type | **OpenID Connect** |
   | Client ID | `peoplebank-callcenter-cc` |
   | Name | PeopleBank Call Center App |
   | Description | PeopleBank Call Center App |

5. Click **Next**. Set **Capability config**:

   | Setting | Value | Why |
   |---|---|---|
   | Client authentication | **On** | The client must prove who it is before it gets a token. If off, any client could get tokens. |
   | Standard flow | **Off** | That is the authorization code grant. Not needed here. |
   | Direct access grants | **Off** | Not needed here. |
   | Service accounts roles | **On** | This turns on the **client credentials grant**. The help icon next to it says so. |

6. Click **Next**. Leave **Root URL** and **Home URL** empty. Click **Save**.

Points to know:

- There is no separate "OAuth2" client type. OpenID Connect is built on top of OAuth2, so choosing it gives you OAuth2 too.
- `cc` at the end of the client ID means **client credentials**. It reminds you which grant this client uses.
- You never typed a secret. Keycloak generates it.

### Get the client secret

Open the client and click the **Credentials** tab.

- **Client Authenticator** is **Client Id and Secret** by default. Other options exist (a signed JWT, a certificate). We keep the default.
- **Client secret** shows the generated value. Copy it.

Now the client has two values:

| Value | Acts like |
|---|---|
| Client ID `peoplebank-callcenter-cc` | Username |
| Client secret `<client-secret>` | Password |

The client sends both every time it asks Keycloak for an access token.

> ⚠️ Treat the client secret like a password. Do not commit it to Git. In this repo, the Postman variable `cc-client-secret` is empty on purpose. Paste your own value there.

---

## 8. 🔍 Step 3 — Find the Token Endpoint

The client must know which URL gives tokens.

1. In the admin console, click **Realm settings**.
2. Scroll down to the **Endpoints** section.
3. Click the link **OpenID Endpoint Configuration**.

This opens a JSON page with all the endpoints of the auth server. Look for `token_endpoint`. On this page you can also see every grant type the server supports.

The token endpoint has this shape:

```text
http://localhost:7080/realms/master/protocol/openid-connect/token
```

| Part | Meaning |
|---|---|
| `localhost:7080` | Where Keycloak is reachable on your machine. The page may show an IP address. `localhost` also works. |
| `realms/master` | The realm name. We opened the page from the master realm settings. |
| `protocol/openid-connect/token` | The token path |

---

## 9. 📮 Step 4 — Get an Access Token in Postman

In this repo's collection, open folder **Keycloak** → request **Client Credentials - Access Token**.

| Setting | Value |
|---|---|
| Method | `POST` |
| URL | `{{keycloak}}/realms/master/protocol/openid-connect/token` |
| Body type | `x-www-form-urlencoded` |

The `keycloak` collection variable is `http://localhost:7080`.

Body (the keys must match exactly):

| Key | Value |
|---|---|
| `grant_type` | `client_credentials` |
| `client_id` | `{{cc-client-id}}` → `peoplebank-callcenter-cc` |
| `client_secret` | `{{cc-client-secret}}` → paste from the **Credentials** tab |
| `scope` | `openid email profile` |

Postman only plays the client here. A real client sends the same request, with the same body, from its own backend code. The same request as `curl`:

```bash
curl -X POST http://localhost:7080/realms/master/protocol/openid-connect/token \
  -d grant_type=client_credentials \
  -d client_id=peoplebank-callcenter-cc \
  -d client_secret=<client-secret> \
  -d "scope=openid email profile"
```

### Where do the scopes come from?

We never gave scopes to the client. So why does `email profile` work?

- Open the client and click the **Client scopes** tab.
- Keycloak already assigns some default scopes, like `address`, `email`, `phone` and `profile`.
- For a custom scope, you would create a client scope and assign it here.
- `openid` is not in that list. The client type is OpenID Connect, so every client can use `openid` by default.

### The response

Click **Send**. The response looks like this (shortened):

```json
{
  "access_token": "eyJhbGciOi...",
  "expires_in": 60,
  "token_type": "Bearer",
  "id_token": "eyJhbGciOi..."
}
```

- `access_token` — the token the client sends to the gateway.
- `expires_in` — 60 seconds by default. You can change it in the Keycloak admin console.
- `token_type` — `Bearer`. The client sends it as `Authorization: Bearer <token>`.
- `id_token` — present because the scope contains `openid`.
- Tip: click **Unwrap lines** in Postman to see every field at once.

### What changes without `openid`

| `scope` value | `access_token` | `id_token` |
|---|---|---|
| `openid email profile` | Yes | Yes |
| `email profile` | Yes | No |

A client that needs no identity details can skip `openid`. But it is good practice to include it. It gives more details about the client or end user.

> ⚠️ When you remove `openid`, also remove the space before `email`. The demo had to fix this before it sent the request.

---

## 10. 🔓 Step 5 — Look Inside the Tokens

Both tokens are **JWTs** (JSON Web Tokens), said "jot". They are Base64-encoded, so you cannot read them directly.

To decode one:

1. Copy the whole token value, without the double quotes.
2. Open `jwt.io`.
3. Paste the token on the left. The decoded parts show on the right.

> ⚠️ Copy the full value. A partial token gives a validation error on the site. Paste only local test tokens into a public website, never production tokens.

A JWT has three parts:

```mermaid
flowchart LR
    H["Header<br/>alg, typ, kid"] --> P["Payload<br/>the claims"] --> S["Signature<br/>proves who issued it"]

    classDef head fill:#0891B2,stroke:#0891B2,color:#fff
    classDef pay fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef sig fill:#DC2626,stroke:#DC2626,color:#fff
    class H head
    class P pay
    class S sig
```

| Part | What you see |
|---|---|
| Header | `alg` (signing algorithm), `typ` (`JWT`), `kid` (key ID — which Keycloak key signed it) |
| Payload | Issue time, expiry time, issuer, client ID, roles and scopes |
| Signature | Used to check that the token is real and not changed |

### Access token vs ID token

| | Access token | ID token |
|---|---|---|
| Used for | Calling the resource server (gateway) | Telling the client who the client or user is |
| `typ` claim in payload | `Bearer` | `ID` |
| Roles and scopes | Yes | No |
| Basic details (client ID, preferred username, address) | Some | Yes |

Most details in the two tokens overlap. You can add more information to the ID token later if you need it.

> 💡 The roles inside the access token matter in note 4. The gateway reads them from the `realm_access.roles` claim to decide who may call accounts, cards and loans.

---

## 11. 🔀 Course vs Repo

| Topic | Course | Repo |
|---|---|---|
| Spring Boot | 4.1 | 4.2.0 (Spring Cloud 2026.0.0, Java 25) |
| Client ID | Course brand name + `-callcenter-cc` | `peoplebank-callcenter-cc` |
| Keycloak image | Version from the Keycloak website at the time | `quay.io/keycloak/keycloak:26.7.3` |
| Running Keycloak | `docker run` in this lecture. Compose comes later. | `keycloak` service already in `docker-compose/compose.yml` (loopback port `127.0.0.1:7080:8080`) |
| Admin login | Hard-coded `admin` / `admin` | `${KEYCLOAK_ADMIN:-admin}` / `${KEYCLOAK_ADMIN_PASSWORD:-admin}` |
| Postman request | `ClientCredentials_AccessToken`, values typed in the body | **Client Credentials - Access Token**, with collection variables `keycloak`, `cc-client-id`, `cc-client-secret` (secret left empty) |
| Service host ports | accounts, loans, cards still published | Removed. Only the gateway (`8072`) is reachable from the host. |

---

## 12. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| When to use | Client credentials = backend-to-backend. No end user, no UI. |
| Roles | Client (backend app), auth server (Keycloak), resource server (gateway) |
| Token request | `POST` to `/realms/master/protocol/openid-connect/token`, form body: `grant_type=client_credentials`, `client_id`, `client_secret`, `scope` |
| Scopes | Only scopes the admin allows for the client. Others give an error. `openid` is available to every OpenID Connect client. |
| Keycloak in Docker | `quay.io/keycloak/keycloak:26.7.3`, host port `7080` (8080 is taken by accounts), `start-dev` = internal database, for learning only |
| Realm | A boundary for clients and users, like one environment. We use `master`. |
| Client setup | OpenID Connect type, Client authentication **on**, only **Service accounts roles** on. Secret in the **Credentials** tab. |
| Response | `access_token` (60 s default), `token_type: Bearer`, plus `id_token` when the scope has `openid` |
| JWT | Header + payload + signature. Access token has roles and scopes. ID token has identity details (`typ: ID`). |
| Security model | Only the gateway is a resource server. The other services hide inside the Docker network (no host ports). |

> 🎯 **Interview Tip:** "For service-to-service calls with no user, I use the OAuth2 client credentials grant. The calling service is registered in Keycloak with client authentication on and only service accounts enabled. It posts its client ID, secret and scopes to the token endpoint and gets a short-lived JWT access token. It sends that as a Bearer token to our gateway, which is the only resource server. The internal services are not exposed outside the Docker network, so every external call must pass the gateway's token check."
