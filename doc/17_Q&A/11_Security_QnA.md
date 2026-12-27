# Microservices Security — Q&A

**Microservices Security — Q&A** | Interview questions on securing microservices with OAuth2 and OpenID Connect: the roles, the tokens, the client credentials and authorization code grants, Keycloak, and the gateway as a JWT resource server.

- [1. Security Basics & OAuth2](#security-basics)
- [2. OpenID Connect & Keycloak](#oidc-keycloak)
- [3. Client Credentials Grant](#client-credentials)
- [4. The Gateway as a Resource Server (JWT)](#resource-server)
- [5. Authorization Code Grant & Docker Compose](#auth-code-docker)

📊 **Question Count by Section**

| # | Section | Questions |
|---|---|---|
| 1 | [Security Basics & OAuth2](#security-basics) | 6 |
| 2 | [OpenID Connect & Keycloak](#oidc-keycloak) | 5 |
| 3 | [Client Credentials Grant](#client-credentials) | 4 |
| 4 | [The Gateway as a Resource Server (JWT)](#resource-server) | 9 |
| 5 | [Authorization Code Grant & Docker Compose](#auth-code-docker) | 6 |
| | **Total** | **30** |

> 🔥🔥 Very High — asked in almost every Tier-1 loop &nbsp;·&nbsp; 🔥 High — very frequent in Tier-1 interviews &nbsp;·&nbsp; ⚡ Medium — commonly asked &nbsp;·&nbsp; 💤 Low — good to know, rarely asked

> 📘 Full notes: [Microservices security and OAuth2 basics](../09_security/12_microservices_security/01_Microservices_Security_and_OAuth2_Basics.md) · [OpenID Connect and Keycloak](../09_security/12_microservices_security/02_OpenID_Connect_and_Keycloak.md) · [Client credentials grant with Keycloak](../09_security/12_microservices_security/03_Client_Credentials_Grant_with_Keycloak.md) · [Gateway as OAuth2 resource server](../09_security/12_microservices_security/04_Gateway_as_OAuth2_Resource_Server.md) · [Authorization code grant and Docker Compose](../09_security/12_microservices_security/05_Authorization_Code_Grant_and_Docker_Compose.md)

---

<a id="security-basics"></a>

## 1. Security Basics & OAuth2

1. **🔐 What is the difference between authentication and authorization? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Authentication | Authorization |
|---|---|---|
| **Question** | **Who** is calling? | **What** may this caller do? |
| **How** | Check credentials or a token | Check roles, scopes or privileges |
| **When** | First | Only after authentication |
| **Fails with** | **401 Unauthorized** | **403 Forbidden** |
| **In this repo** | The gateway checks the token's signature and expiry | The gateway checks the role, for example `ACCOUNTS` |

- 👤 The caller can be a person or an application.
- 🔑 OAuth2 handles **authorization**. OpenID Connect adds **authentication** on top of it.

⚠️ **Caution:** the name of status 401 is "Unauthorized". But it means "not authenticated". Do not mix it up with 403.

🎯 **Interview Tip:** "Authentication proves who the caller is. Authorization decides what that caller may do. A failed authentication returns 401. A failed authorization returns 403."

---

</details>

---

2. **🏛️ Why should you not write security logic inside every microservice? What do you do instead? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Security inside each service causes three problems:

| Problem | Why it hurts |
|---|---|
| 🔁 **Many changes for one rule** | With hundreds of services, one new rule means you change, test and deploy all of them. |
| 🧩 **Different behaviour** | Each team builds it a little differently. Gaps appear. |
| 🗝️ **Credentials in many places** | Every service that stores credentials is one more place to attack. |

The fix is one central **IAM** (Identity and Access Management) setup:

| Piece | Job | In this repo |
|---|---|---|
| **Authorization server** | Stores clients, users and roles. Issues tokens. | Keycloak |
| **Edge check** | Validates the token on every request | The gateway (`gatewayserver`, port 8072) |
| **Services** | Business logic only | accounts, loans, cards |

🔑 **Key Point:** a security change then happens in **one place**. The services do not change.

📝 **Note:** this design trusts the internal network. Section 4, question 9 covers that weak point.

---

</details>

---

3. **🍪 Why do basic authentication and server-side sessions not fit microservices? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The classic login works like this:

1. The user types a username and password in a form.
2. The backend checks them and creates a **session**.
3. The browser stores the session ID in a cookie.
4. Every later request sends the cookie.

| Problem | Why it hurts |
|---|---|
| 🔗 **Auth and business logic in one server** | An auth change can break business code. Every change needs regression tests. |
| 🧠 **The server keeps state** | Every instance must find the session. You need sticky sessions or a shared session store. |
| 📱 **Made for browsers** | Cookies and login forms do not suit REST APIs and mobile apps. |
| 🔑 **Third parties need your password** | A photo-editing site would need your Google password. It then has full access. |
| 🤖 **No answer for backend callers** | A batch job has no user and no browser session. |

📝 **Note:** the course calls this classic login "basic authentication". Strictly, **HTTP Basic** sends `Authorization: Basic <base64(user:password)>` on every request. Base64 is encoding, not encryption. Both styles have the problems above.

<details>
<summary><strong>🤔 Doubt: Are sessions always the wrong choice?</strong></summary>

No. It is a trade-off.

| | Server session | Token (JWT) |
|---|---|---|
| **Where the state lives** | On the server | Inside the token |
| **Revoke access** | Easy. Delete the session. | Hard. The token works until it expires. |
| **Many services** | All of them need the shared session store | Each one can check the token alone |
| **Non-browser clients** | Poor fit | Good fit |

- One web app with a browser: a session is simple and safe.
- Many services, mobile apps and partner APIs: tokens fit better.

---

</details>
<br/>

---

</details>

---

4. **📜 What is OAuth2, and which problems does it solve? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**OAuth2** (Open Authorization, version 2) is an open standard for **delegated authorization**. One app gets limited access to your data in another app. You never give it your password.

| Problem | How OAuth2 solves it | Example |
|---|---|---|
| 🏢 **One login for many apps** | All auth logic moves to one **authorization server** | Gmail, YouTube and Google Photos use one Google account |
| 🤝 **Access without sharing the password** | The app gets an **access token** with limited rights | "Sign up with GitHub" on Stack Overflow |
| 🔀 **Different kinds of clients** | A **grant flow** for each case | Client credentials, authorization code |

What changes for a third-party app:

| | Password sharing | OAuth2 |
|---|---|---|
| **Who sees your password** | The third-party app | Only the authorization server |
| **What the app gets** | Full access | A token with limited rights |
| **How long it lasts** | Until you change the password | Until the token expires or is revoked |

💡 **Pro Tip:** use the hotel key card picture. Reception checks your booking and gives you a card. The card opens only your room. It stops working after checkout. The card is the access token.

📝 **Note:** OAuth 2.1 is in progress. It collects today's best practices into one document.

🎯 **Interview Tip:** "OAuth2 is a standard for delegated authorization. A separate authorization server checks credentials and issues access tokens. So client apps never see the user's password, and one server can protect many apps."

---

</details>

---

5. **🎭 What are the four OAuth2 roles? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Role | Meaning | "Sign up with GitHub" | In this repo |
|---|---|---|---|
| **Resource owner** | The end user who owns the data | You | A user registered in Keycloak |
| **Client** | The app that wants the data | Stack Overflow | A call-center app. Postman plays it. |
| **Authorization server** | Checks identity and issues tokens | GitHub's auth server | Keycloak, port 7080 |
| **Resource server** | Holds the data. Answers only for a valid token. | GitHub's API with your email | The gateway, port 8072 |

```mermaid
flowchart LR
    PM["Postman<br/>client"] -->|"1 get token"| KC["Keycloak :7080<br/>authorization server"]
    PM -->|"2 call + token"| GW["Gateway :8072<br/>resource server"]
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

How they work together:

1. The authorization server authenticates the resource owner.
2. It issues an access token to the client.
3. The client sends the token to the resource server.
4. The resource server validates the token and returns the data.

- 👤 The resource owner must have an account in the authorization server.
- 🤖 The client credentials grant has **no** resource owner. The client acts for itself.
- 🏢 Big companies often run the authorization server and the resource server separately.

---

</details>

---

6. **🎯 What is a scope? How is a scope different from a role? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **scope** is a small, named permission that the client asks for. The authorization server puts the granted scopes into the access token. The consent screen shows them to the user.

| | Scope | Role |
|---|---|---|
| **Says** | What the **client** may do with this token | What the **user or client** is in the business |
| **Who grants it** | The user (consent) and the admin (allowed scopes per client) | The admin |
| **Example** | `user:email`, `repo`, `openid`, `profile` | `ACCOUNTS`, `CARDS`, `LOANS` |
| **Checked by the gateway in this repo** | ❌️ No | ✅ Yes, with `hasRole("ACCOUNTS")` |

- 📋 A client does not get every scope it asks for. The admin decides which scopes a client may use.
- ⛔ A request for a scope that is not allowed returns an error.
- 🐙 GitHub example: `user:email` only reads your email. `repo` gives full access to your repositories.

🔑 **Key Point:** ask for the smallest set of scopes. This is the principle of least privilege.

📝 **Note:** the Postman requests in this repo ask for `openid email profile`. The gateway ignores them. It reads Keycloak **realm roles** from the token.

---

</details>

---

<a id="oidc-keycloak"></a>

## 2. OpenID Connect & Keycloak

1. **🆔 What does OpenID Connect add on top of OAuth2? Does it replace OAuth2? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

OAuth2 was built for **authorization only**. Its access token says what the client may access. It gives no standard way to know **who the user is**.

Companies still used OAuth2 for login. Each one invented its own way to share user details. **OpenID Connect (OIDC)** fixed this. It is a thin layer **on top of** OAuth2 that adds authentication.

| Layer | Built on | Gives |
|---|---|---|
| HTTP | — | Communication on the web |
| OAuth2 | HTTP | Authorization: an access token with scopes |
| OpenID Connect | OAuth2 | Authentication: an **ID token** with user details |

The flow stays the same. The client adds one scope, `openid`:

| Scopes in the request | Tokens in the response |
|---|---|
| Without `openid` | Access token only |
| With `openid` | Access token **and** ID token |

| ❌️ Wrong | ✅ Right |
|---|---|
| "OIDC replaces OAuth2." | OIDC is built on OAuth2. It needs OAuth2. |
| "OIDC is better than OAuth2." | They do different jobs. |

🔑 **Key Point:** OIDC handles identity. OAuth2 handles access. Together they give IAM (Identity and Access Management).

🎯 **Interview Tip:** "OAuth2 gives an access token for authorization. OpenID Connect is a thin layer on top. With the `openid` scope the client also gets an ID token, a JWT that says who the user is."

---

</details>

---

2. **🎫 What is the difference between an access token, an ID token and a refresh token? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | Access token | ID token | Refresh token |
|---|---|---|---|
| **Comes from** | OAuth2 | OpenID Connect | OAuth2 |
| **Purpose** | Says what the client may access | Says who the user is | Gets a new access token |
| **Who reads it** | The resource server (our gateway) | The client app | Only the authorization server |
| **Sent to the API** | ✅ As `Authorization: Bearer <token>` | ❌️ Never | ❌️ Never |
| **Lifetime** | Short | Short | Long |
| **Format** | A JWT in Keycloak. The standard also allows an opaque string. | Always a JWT | The authorization server decides |

- 🔄 With a refresh token, the user does not log in again when the access token expires. The client sends it to the token endpoint with `grant_type=refresh_token`.
- 🤖 The client credentials grant normally has no refresh token. The client sends its ID and secret again.
- 🏷️ In Keycloak, the access token payload has `typ: Bearer`. The ID token has `typ: ID`.

⚠️ **Caution:** a refresh token is powerful and lives long. Store it only on a backend or in secure device storage.

<details>
<summary><strong>🤔 Doubt: Why must an API not accept the ID token?</strong></summary>

- The ID token is made for the **client**. Its audience (`aud`) is the client ID, not the API.
- It carries identity details. It does not carry the roles and scopes for the API.
- Its only job is to tell the client who logged in.

So the resource server accepts only the **access token**.

---

</details>
<br/>

---

</details>

---

3. **🧩 Which standard features does OpenID Connect define? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Feature | Detail |
|---|---|
| 📋 **Standard scopes** | `openid` turns OIDC on. `profile`, `email` and `address` ask for groups of user details. |
| 🪪 **ID token as a JWT** | Any JWT library can read it. |
| 👤 **`/userinfo` endpoint** | The client calls it with the access token to get the user's details. |
| 🧭 **Discovery document** | `/.well-known/openid-configuration` lists every endpoint of the server. |

A decoded ID token looks like this (example values):

```json
{
  "iss": "http://localhost:7080/realms/master",
  "sub": "<user-id>",
  "aud": "peoplebank-callcenter-ac",
  "exp": 1765500000,
  "iat": 1765499700,
  "name": "Alice Example",
  "email": "alice@example.com"
}
```

| Claim | Meaning |
|---|---|
| `iss` | Issuer. The authorization server that made the token. |
| `sub` | Subject. The user's ID. |
| `aud` | Audience. The client the token is for. |
| `exp` / `iat` | Expiry time and issue time |
| `name`, `email` | User details from the `profile` and `email` scopes |

Keycloak endpoints for the `master` realm in this repo:

| Endpoint | URL |
|---|---|
| Discovery | `http://localhost:7080/realms/master/.well-known/openid-configuration` |
| Authorization (login) | `http://localhost:7080/realms/master/protocol/openid-connect/auth` |
| Token | `http://localhost:7080/realms/master/protocol/openid-connect/token` |
| JWK set (public keys) | `http://localhost:7080/realms/master/protocol/openid-connect/certs` |
| User info | `http://localhost:7080/realms/master/protocol/openid-connect/userinfo` |

💡 **Pro Tip:** you never need to guess a URL. Open the discovery document and read `token_endpoint` and `jwks_uri`.

---

</details>

---

4. **🏢 OAuth2 and OIDC are standards. Why do teams use an IAM product such as Keycloak? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A standard is a document. It is not a running server. A real organization needs much more than the token flows:

- 👥 User management
- 🔁 Single sign-on (SSO)
- 📲 Multi-factor authentication (MFA)
- 🌐 Social login and identity federation
- 🎫 Token and key management

Building all of this yourself is a lot of work, and mistakes are security holes. So teams pick a product that implements the standards.

| Product | Type | Good for |
|---|---|---|
| **Keycloak** | Open source, you run it | Full control, no licence fee. Supports OAuth2, OIDC and SAML. |
| **Okta**, **Auth0** | Managed, commercial | Teams that do not want to run an identity system |
| **Amazon Cognito** | Managed, on AWS | Organizations that use AWS heavily |
| **Spring Authorization Server** | A Spring project you build on | Teams that must customize their own authorization server |

| | Run it yourself | Managed service |
|---|---|---|
| **Work** | You patch, back up and scale it | The vendor does |
| **Control** | Full | Limited to what the vendor offers |
| **Cost** | Your servers and people | A fee, often per user |

🔑 **Key Point:** OAuth2 and OIDC are **standards**. Keycloak, Okta and Cognito are **products**. Your services depend on the standard, so you can change the product later.

📝 **Note:** the course picks Keycloak because it is open source and runs on a laptop in Docker.

---

</details>

---

5. **🗝️ What are a realm, a client and a role in Keycloak? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Term | Meaning | In this repo |
|---|---|---|
| **Realm** | A boundary. It holds one set of clients, users and roles. | `master` |
| **Client** | An app that may ask for tokens | `peoplebank-callcenter-cc`, `peoplebank-callcenter-ac` |
| **User** | An end user who can log in | For example `priya` |
| **Realm role** | A business role, valid in the whole realm | `ACCOUNTS`, `CARDS`, `LOANS` |
| **Client role** | A role that belongs to one client | Keycloak's own technical roles |

The client settings decide which grant a client may use:

| Keycloak setting | OAuth2 meaning | `…-cc` client | `…-ac` client |
|---|---|---|---|
| **Client authentication** | The client must prove who it is with a secret | On | On |
| **Service accounts roles** | Client credentials grant | On | Off |
| **Standard flow** | Authorization code grant | Off | On |
| **Direct access grants** | Password grant (not recommended) | Off | Off |

Where you assign the realm roles:

| Token is for | Assign roles in |
|---|---|
| A client (client credentials) | The client's **Service account roles** tab |
| An end user (authorization code) | The user's **Role mapping** tab |

- 🌍 A realm can stand for one environment, such as QA or production. QA must not share credentials with production.
- 🔐 Keycloak generates the client secret. You find it on the **Credentials** tab.

⚠️ **Caution:** role names are case-sensitive. `ACCOUNTS` in Keycloak must match `hasRole("ACCOUNTS")` in the gateway exactly.

---

</details>

---

<a id="client-credentials"></a>

## 3. Client Credentials Grant

1. **🤖 When do you use the client credentials grant, and how does it work? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Use it when **two backend applications** talk to each other. There is no end user and no UI. Examples: a batch job, a partner company's API, another internal service.

```mermaid
sequenceDiagram
    participant C as Client<br/>(backend app)
    participant K as Keycloak<br/>(authorization server)
    participant G as Gateway<br/>(resource server)
    participant A as accounts
    C->>K: POST token request<br/>client ID + client secret
    K-->>C: access token (JWT)
    C->>G: POST /peoplebank/accounts/api/create<br/>Authorization: Bearer token
    G->>G: check signature, expiry, role
    G->>A: forward the request
    A-->>G: 201 Created
    G-->>C: 201 Created
```

1. The client sends its **client ID** and **client secret** to the authorization server.
2. The authorization server checks them and returns an **access token**.
3. The client calls the resource server with `Authorization: Bearer <token>`.
4. The resource server validates the token and checks the client's rights.
5. If all is fine, it returns the data.

| Point | Detail |
|---|---|
| **Who proves identity** | Only the client. No user logs in. |
| **Who owns the token** | The client itself |
| **Before the first call** | An admin must register the client in Keycloak |
| **Steps to get a token** | One request. It is the simplest grant. |

⚠️ **Caution:** if a person or a UI is involved, do **not** use this grant. Use the authorization code grant.

🎯 **Interview Tip:** "For service-to-service calls with no user, I use client credentials. The caller posts its client ID and secret to the token endpoint. It gets a short-lived JWT and sends it as a Bearer token."

---

</details>

---

2. **📨 What does the token request contain, and what comes back? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The client sends a `POST` with a form body (`x-www-form-urlencoded`) to the token endpoint:

| Field | Value | Meaning |
|---|---|---|
| `grant_type` | `client_credentials` | Which flow to follow |
| `client_id` | `peoplebank-callcenter-cc` | The client's "username" |
| `client_secret` | `<client-secret>` | The client's "password" |
| `scope` | `openid email profile` | What the client asks for |

```bash
curl -X POST http://localhost:7080/realms/master/protocol/openid-connect/token \
  -d grant_type=client_credentials \
  -d client_id=peoplebank-callcenter-cc \
  -d client_secret=<client-secret> \
  -d "scope=openid email profile"
```

The response (shortened):

```json
{
  "access_token": "eyJhbGciOi...",
  "expires_in": 60,
  "token_type": "Bearer",
  "id_token": "eyJhbGciOi..."
}
```

| Field | Meaning |
|---|---|
| `access_token` | The token the client sends to the gateway |
| `expires_in` | Lifetime in seconds. 60 by default here. |
| `token_type` | `Bearer`. Send it as `Authorization: Bearer <token>`. |
| `id_token` | Present only because the scope has `openid` |

📝 **Note:** "Bearer" means: whoever holds the token can use it. No other proof is asked. So always send it over HTTPS in production.

---

</details>

---

3. **⏱️ The access token expires in 60 seconds. Should the client ask for a new token before every call? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

No. That doubles the calls and loads the authorization server.

What a good client does:

1. It keeps the token in memory.
2. It reuses the token until shortly before `expires_in` ends.
3. It gets a new token a few seconds early. Clocks and networks are not exact.
4. On a **401**, it gets a new token and retries **once**.

There is no refresh token to manage here. The client sends its ID and secret again.

**Why is the lifetime short?** A JWT cannot easily be revoked. A stolen token works until it expires. A short lifetime limits the damage.

| Lifetime | Good | Bad |
|---|---|---|
| **Short** (seconds to minutes) | A stolen token is useless soon. Role changes show up fast. | More token requests |
| **Long** (hours) | Fewer token requests | A stolen token works for hours. Role changes arrive late. |

💡 **Pro Tip:** you rarely write this by hand. Spring Security's OAuth2 client support can get, cache and renew the token for you.

📝 **Note:** 60 seconds is the default in this Keycloak realm. The admin can change it.

---

</details>

---

4. **🔑 How should a client handle its client secret? What if the client cannot keep a secret? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The client secret is the **password of the application**. Treat it like one.

| Rule | Detail |
|---|---|
| 🚫 **Never commit it** | In this repo, the Postman variable `cc-client-secret` is empty on purpose. |
| 🗄️ **Store it outside the code** | An environment variable or a secret store |
| 🔒 **Send it only over HTTPS** | And only to the token endpoint |
| 🔁 **Replace it when it leaks** | Create a new secret in the authorization server at once |
| 🎯 **Give the client few rights** | Only the roles and scopes it needs |

OAuth2 has two kinds of clients:

| | Confidential client | Public client |
|---|---|---|
| **Can keep a secret** | ✅ Yes | ❌️ No |
| **Example** | A backend service | A single-page app, a mobile app |
| **Why** | The secret stays on a server | The code runs on the user's device. Anyone can read it. |
| **Uses** | Client ID + secret | No secret. PKCE protects the flow. |

- 🧾 A secret is not the only option. Keycloak also supports a signed JWT or a certificate.
- 📮 The client can send its credentials in the form body or in an HTTP Basic header. The Postman requests here use the body.

🔑 **Key Point:** the client credentials grant needs a confidential client. Never put it in a browser or mobile app.

---

</details>

---

<a id="resource-server"></a>

## 4. The Gateway as a Resource Server (JWT)

1. **📜 What is a JWT? Explain its three parts. 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

A **JWT** (JSON Web Token, said "jot") is a compact, **signed** token. It has three Base64URL-encoded parts, joined by dots: `header.payload.signature`.

| Part | Holds | Example |
|---|---|---|
| **Header** | The signing algorithm and the key ID | `alg`, `typ`, `kid` |
| **Payload** | The **claims**: facts about the token and the caller | `iss`, `sub`, `exp`, `iat`, roles |
| **Signature** | A signature over header + payload, made with the issuer's private key | Proves the token is real and unchanged |

A Keycloak access token payload, shortened:

```json
{
  "iss": "http://localhost:7080/realms/master",
  "exp": 1765500000,
  "iat": 1765499940,
  "typ": "Bearer",
  "realm_access": {
    "roles": [
      "ACCOUNTS",
      "CARDS",
      "LOANS"
    ]
  },
  "scope": "openid email profile"
}
```

- 📦 A JWT is **self-contained**. The resource server needs no call to the authorization server to check it.
- ✍️ If anyone changes one character of the payload, the signature no longer matches.

⚠️ **Caution:** a JWT is **signed, not encrypted**. Anyone who holds it can decode and read it. Never put a password or other secret in the payload.

⚠️ **Caution:** never paste a production token into an online decoder. A token is a credential until it expires.

---

</details>

---

2. **🔍 How does the gateway validate a JWT without calling Keycloak on every request? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

It uses **asymmetric keys**.

| Who | Holds | Can do |
|---|---|---|
| Keycloak | The **private** key | Sign (create) tokens |
| Gateway | The **public** key | Check tokens. It cannot create one. |

Keycloak publishes its public keys as a **JWK set** (JSON Web Key set). The gateway downloads the set and caches it.

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: "http://localhost:7080/realms/master/protocol/openid-connect/certs"
```

What happens on each request:

1. The gateway reads the token from the `Authorization: Bearer` header.
2. It reads the `kid` (key ID) from the token header and picks that public key.
3. It checks the **signature**.
4. It checks the **time** claims, mainly `exp`.
5. It reads the roles and runs the authorization rules.

| Check | Stops | In this repo |
|---|---|---|
| **Signature** | A fake or changed token | ✅ |
| **Expiry (`exp`)** | An old token | ✅ |
| **Issuer (`iss`)** | A token from another issuer | ❌️ Not configured |
| **Audience (`aud`)** | A token that was made for another API | ❌️ Not configured |

- 🔄 **Key rotation:** a token with an unknown `kid` makes the gateway fetch the JWK set again.
- ⏳ **Lazy fetch:** the reactive decoder fetches the keys when the first token arrives. So the gateway can start before Keycloak.
- 💥 **Keycloak down:** the gateway can still validate tokens with cached keys. But clients cannot get new tokens.

<details>
<summary><strong>🤔 Doubt: `jwk-set-uri` or `issuer-uri` — what is the difference?</strong></summary>

| Property set | What Spring Security does |
|---|---|
| `jwk-set-uri` only | Fetches the keys from this URL. Checks the signature and the time claims. Does **not** check `iss`. |
| `issuer-uri` only | Finds the JWK set URL in the issuer's discovery document. Also checks that `iss` equals this value. |
| Both | Fetches the keys from `jwk-set-uri` and still checks `iss`. |

This repo sets only `jwk-set-uri`. That keeps the Docker setup simple. A production resource server should also check the issuer and the audience.

---

</details>
<br/>

🎯 **Interview Tip:** "The resource server downloads the issuer's public keys from the JWK set URL and caches them. For each request it checks the signature, the expiry, the issuer and the audience locally. No network call is needed per request."

---

</details>

---

3. **⚖️ JWT or opaque token: what is the trade-off? What is token introspection? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| | JWT (self-contained) | Opaque token (reference) |
|---|---|---|
| **Looks like** | Signed JSON with claims | A random string with no meaning |
| **Validation** | Local, with the public key | A call to the authorization server |
| **Network call per request** | ❌️ No | ✅ Yes (a short cache helps) |
| **Revocation** | Hard. Valid until `exp`. | Immediate |
| **Readable by the holder** | ✅ Yes | ❌️ No |
| **Authorization server is down** | Validation still works | Validation fails |

**Token introspection** is the standard way to check an opaque token. The resource server posts the token to the authorization server's introspection endpoint. The answer says `"active": true` or `"active": false`, plus the token's details.

| Choose | When |
|---|---|
| **JWT** | High traffic, many services, short token lifetime |
| **Opaque + introspection** | Instant revocation matters more than speed |
| **Both** | Short-lived JWTs for normal calls, introspection for high-risk actions |

🔑 **Key Point:** it is speed against control. A JWT is fast because nobody asks the authorization server. For the same reason, nobody can stop it early.

📝 **Note:** this repo uses JWTs. The gateway never calls Keycloak to check a single token.

---

</details>

---

4. **🚫 A JWT is stolen, or an admin removes a role. How do you revoke a JWT? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

You cannot truly revoke a JWT. The resource server validates it locally and never asks the authorization server. A signed token that has not expired keeps working.

You can see this in the repo:

1. Unassign the `CARDS` role from the client in Keycloak.
2. A token issued **before** the change still carries `CARDS`. It works until it expires.
3. A **new** token has no `CARDS` role. The gateway returns 403.

| Option | How it works | Cost |
|---|---|---|
| ⏱️ **Short expiry** | The token dies soon by itself (60 seconds here) | More token requests |
| 🔄 **Revoke the refresh token** | The client cannot get new access tokens | The current access token still works until `exp` |
| 📋 **Denylist** | Store the ID (`jti`) of revoked tokens, for example in Redis. Check it on each request. | A lookup per request. Some state comes back. |
| 🔎 **Introspection** | Ask the authorization server on each request | A network call per request |
| 🔑 **Rotate the signing key** | Every token from the old key becomes invalid | Everyone must get a new token. For emergencies only. |

💡 **Pro Tip:** a denylist entry only needs to live until the token's `exp`. After that the token is dead anyway.

🎯 **Interview Tip:** "A JWT is valid until it expires. So I keep access tokens short-lived and revoke the refresh token. For high-risk APIs I add a denylist of token IDs or use introspection."

---

</details>

---

5. **🚦 When does the gateway return 401, and when 403? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Status | What failed | Example in this repo |
|---|---|---|
| **401 Unauthorized** | **Authentication**. No valid identity. | POST with no token, or with an expired token |
| **403 Forbidden** | **Authorization**. The identity is fine, the rights are not. | A valid token without the `CARDS` role |
| **200 / 201** | Nothing. Allowed. | GET with no token, or POST with the right role |

```mermaid
flowchart LR
    R["Request to<br/>gateway :8072"] --> M{"GET?"}
    M -->|"yes"| O["200<br/>open"]
    M -->|"no"| V{"valid token?"}
    V -->|"no"| U["401"]
    V -->|"yes"| H{"has the role?"}
    H -->|"no"| X["403"]
    H -->|"yes"| S["201<br/>forwarded"]

    classDef req fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef chk fill:#D97706,stroke:#D97706,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class R req
    class M,V,H chk
    class O,S ok
    class U,X bad
```

What the client should do:

| Status | Client action |
|---|---|
| **401** | Get a new token and retry once |
| **403** | Do not retry. A new token with the same roles fails again. An admin must grant the role. |

🛠️ **Debug a 403:** decode the token and look at `realm_access.roles`. Check the spelling and the case of the role. After a role change, get a **new** token.

🛠️ **Debug a 401 with a token:** the token has most likely expired. The default lifetime here is 60 seconds.

---

</details>

---

6. **⚙️ How do you turn the gateway into an OAuth2 resource server? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Three changes in `gatewayserver`:

| # | Change | Detail |
|---|---|---|
| 1 | **Dependencies** | `spring-boot-starter-security`, `spring-boot-starter-security-oauth2-resource-server`, `spring-security-oauth2-jose` |
| 2 | **Property** | `spring.security.oauth2.resourceserver.jwt.jwk-set-uri` points to Keycloak's `certs` URL |
| 3 | **`SecurityConfig`** | The rules below |

```java
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        http.authorizeExchange(exchanges -> exchanges
                .pathMatchers(HttpMethod.GET).permitAll()
                .pathMatchers("/peoplebank/accounts/**").hasRole("ACCOUNTS")
                .pathMatchers("/peoplebank/cards/**").hasRole("CARDS")
                .pathMatchers("/peoplebank/loans/**").hasRole("LOANS"))
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(grantedAuthoritiesExtractor())));
        http.csrf(ServerHttpSecurity.CsrfSpec::disable);
        return http.build();
    }

}
```

| Code | Meaning |
|---|---|
| `@EnableWebFluxSecurity` | The gateway runs on the reactive stack. A servlet app uses `@EnableWebSecurity`. |
| `SecurityWebFilterChain` | The reactive security filter chain |
| `pathMatchers(HttpMethod.GET).permitAll()` | Every GET is open. No token needed. |
| `hasRole("ACCOUNTS")` | Any other method on this path needs the role |
| `oauth2ResourceServer(...).jwt(...)` | The gateway accepts JWT bearer tokens |

- 🥇 **Rule order matters.** Spring uses the first rule that matches. The GET rule is first, so GET stays open.
- 🧱 `anyExchange().authenticated()` is the strict option. It secures every request.

⚠️ **Caution:** open GET calls are a choice for the demos. Anyone can still read a customer by mobile number. A real bank protects reads too.

📝 **Note:** in Spring Boot 3 the starter was `spring-boot-starter-oauth2-resource-server`. Spring Boot 4 (this repo) names it `spring-boot-starter-security-oauth2-resource-server`.

---

</details>

---

7. **🔄 Why does the gateway need `KeycloakRoleConverter`? Why the `ROLE_` prefix? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Spring Security and Keycloak keep the rights in different places.

| | Where it looks |
|---|---|
| **Spring Security default** | The `scope` (or `scp`) claim. It creates authorities such as `SCOPE_email`. |
| **Keycloak realm roles** | The `realm_access.roles` claim |

So Spring does not see the Keycloak roles. A small converter reads them:

```java
public class KeycloakRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt source) {
        Map<String, Object> realmAccess = source.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof List<?> roles)) {
            return List.of();
        }
        return roles.stream()
            .map(roleName -> "ROLE_" + roleName)
            .map(SimpleGrantedAuthority::new)
            .map(GrantedAuthority.class::cast)
            .toList();
    }

}
```

**Why `ROLE_`?** `hasRole("ACCOUNTS")` does not look for `ACCOUNTS`. It looks for the authority `ROLE_ACCOUNTS`.

| Check | Looks for the authority |
|---|---|
| `hasRole("ACCOUNTS")` | `ROLE_ACCOUNTS` |
| `hasAuthority("ACCOUNTS")` | `ACCOUNTS` |

How it connects to the filter chain:

```java
private Converter<Jwt, Mono<AbstractAuthenticationToken>> grantedAuthoritiesExtractor() {
    JwtAuthenticationConverter jwtAuthenticationConverter = new JwtAuthenticationConverter();
    jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(new KeycloakRoleConverter());
    return new ReactiveJwtAuthenticationConverterAdapter(jwtAuthenticationConverter);
}
```

- 🧩 `JwtAuthenticationConverter` builds the authentication object from the JWT.
- 🌊 `ReactiveJwtAuthenticationConverterAdapter` wraps it to return a `Mono`. The gateway is reactive.

<details>
<summary><strong>🤔 Doubt: What happens when the token has no roles?</strong></summary>

- The converter returns an **empty list**.
- The caller has no authorities. `hasRole(...)` fails. The gateway returns **403**.

The course version casts the claim and calls `stream()` on it directly. A token without a `roles` list then throws a `NullPointerException`. The caller gets a **500**.

The lesson: a bad or weak token must end in 401 or 403. It must never crash the security code.

---

</details>
<br/>

---

</details>

---

8. **🛡️ Why is CSRF protection turned off on the gateway? Is that safe? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**CSRF** (Cross-Site Request Forgery) works like this:

1. You are logged in to a site. The browser holds its session cookie.
2. You open an attacker's page.
3. That page makes your browser send a request to the first site.
4. The browser adds the cookie **automatically**. The site thinks you sent the request.

The attack needs a credential that the browser sends by itself. A bearer token is not such a credential. The client code must add the `Authorization` header to each call.

| Credential | Sent automatically by the browser | CSRF protection needed |
|---|---|---|
| Session cookie | ✅ Yes | ✅ Yes |
| Bearer token in the `Authorization` header | ❌️ No | ❌️ No |
| Token stored in a cookie | ✅ Yes | ✅ Yes, again |

The gateway uses no sessions and no cookies. Every call carries a bearer token. So CSRF protection adds nothing, and the repo turns it off:

```java
http.csrf(ServerHttpSecurity.CsrfSpec::disable);
```

⚠️ **Caution:** this is safe only for token-in-header APIs. If you move the token into a cookie, turn CSRF protection on again.

📝 **Note:** XSS (cross-site scripting) is a different attack. A script that runs in your page can read a token from browser storage. Turning CSRF off does not change that risk.

---

</details>

---

9. **🧱 Only the gateway validates the token. Is that enough? Should accounts, loans and cards validate it too? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

In this repo, only the gateway is a resource server. The three services have **no security of their own**. The **network** protects them:

- 🐳 In Docker Compose, accounts, loans and cards publish no host port.
- 🚪 Only the gateway publishes `8072`. It is the only way in.

The course gives two reasons for this design. Security in every service adds complexity. And every internal call would need a token check.

**The weak point:** everything inside the network is trusted. One compromised container, or one wrong firewall rule, can call any service with no check at all.

| Approach | How | Cost |
|---|---|---|
| **Perimeter only** (this repo) | The gateway checks. The network hides the services. | Simple and fast. The inside is trusted. |
| **Pass the token on** | The gateway forwards the JWT. Each service validates it and checks roles itself. | Security config in every service |
| **mTLS** (mutual TLS) | Each service proves its identity with a certificate. A service mesh often does this. | Infrastructure work. It carries no user identity. |
| **Both** | mTLS says which **service** calls. The JWT says which **user** it is for. | The most work. The strongest setup. |

**Zero trust** means: do not trust a call because of where it comes from. Every call must prove its identity.

- ✅ A local JWT check is cheap. It is a signature check with a cached key, not a network call.
- ✅ A service that validates the token can also do fine-grained checks. For example: "this user may read only their own account".

🎯 **Interview Tip:** "The gateway validates at the edge. For defence in depth I also pass the JWT to the services, so each one validates it. For service identity I add mTLS, usually through a service mesh. The network alone is not a security boundary."

---

</details>

---

<a id="auth-code-docker"></a>

## 5. Authorization Code Grant & Docker Compose

1. **👤 How does the authorization code grant work? Why does it need two steps? 🔥🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Use it when an **end user** is involved: a web UI or a mobile app. "Sign up with GitHub" uses this grant.

```mermaid
sequenceDiagram
    actor U as End user
    participant C as Client app
    participant A as Authorization server
    participant R as Resource server
    U->>C: Open the app
    C->>U: Redirect to the login page of the authorization server
    U->>A: Log in + give consent
    A->>C: Authorization code (by redirect)
    C->>A: Code + client ID + client secret
    A->>C: Access token
    C->>R: Request + access token
    R->>C: Data
```

1. The user opens the client app.
2. The client redirects the user to the **login page of the authorization server**.
3. The user logs in there and gives consent.
4. The authorization server sends back a short-lived **authorization code**, not a token.
5. The client backend sends the code, its client ID and its client secret.
6. The authorization server checks both and returns the access token.
7. The client calls the resource server with the token.

**Why two steps?**

| Channel | What travels | Who can see it |
|---|---|---|
| **Front channel** (browser redirect) | Only the short-lived code | The browser, its history, proxies |
| **Back channel** (server to server) | Code + client secret, then the token | Only the client backend and the authorization server |

- 🔐 There are two checks. The user proves who they are. Then the client proves who it is.
- 🧯 A stolen code is useless without the client secret.
- 🙈 The user **never** types the password into the client app.

| | Client credentials | Authorization code |
|---|---|---|
| **End user** | None | Yes |
| **Who proves identity** | Only the client | The user **and** the client |
| **Requests to get a token** | One | Two: first a code, then a token |
| **Who owns the token** | The client | The user. The client acts for them. |

🎯 **Interview Tip:** "The user logs in on the authorization server's page. My app gets only a short-lived code by redirect. My backend swaps the code and the client secret for the token. So the token never passes through the browser redirect."

---

</details>

---

2. **🧷 What do `redirect_uri` and `state` protect against? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

The client builds the login URL with these parameters:

| Parameter | Value | Why |
|---|---|---|
| `response_type` | `code` | "I use the authorization code grant." |
| `client_id` | The client's ID | Which app asks. The secret is **never** sent here. |
| `redirect_uri` | A URL in the client app | Where the code goes after login |
| `scope` | For example `openid email profile` | What the client asks for |
| `state` | A random value | Protects the redirect back |

**`redirect_uri` stops code theft.**

- The authorization server sends the code only to a URI that is registered for the client.
- Without this check, an attacker could ask for the code to go to the attacker's site.
- Register **exact** URLs. This repo uses `*` in Keycloak because there is no real UI. That is for a demo only.

**`state` stops CSRF on the redirect.**

1. The client creates a random `state` and keeps it in the user's session.
2. The authorization server returns the same value with the code.
3. The client compares the two. If they differ, it rejects the response.

Without `state`, an attacker could trick your browser into finishing a login that the attacker started.

📝 **Note:** the token request repeats the `redirect_uri`. It must be the same value as in the login request.

💡 **Pro Tip:** a tighter redirect URI for the Postman demo is Postman's own callback, `https://oauth.pstmn.io/v1/callback`.

---

</details>

---

3. **📱 What is PKCE? Why are the implicit and password grants no longer recommended? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

**The problem:** a single-page app or a mobile app is a **public client**. Its code runs on the user's device, so it cannot keep a client secret. Then the second check of the authorization code grant is missing. Whoever steals the code can swap it for a token.

**PKCE** (Proof Key for Code Exchange, said "pixy") replaces the secret with a one-time proof:

1. The client creates a random string, the `code_verifier`. It keeps it.
2. It hashes the verifier with SHA-256. The result is the `code_challenge`.
3. It sends the `code_challenge` with the login request.
4. The authorization server stores the challenge next to the code.
5. The token request sends the code **and** the `code_verifier`.
6. The authorization server hashes the verifier and compares it with the stored challenge.

Only the app that started the flow knows the verifier. A stolen code alone is useless.

| Old grant | How it worked | Why it is a problem |
|---|---|---|
| **Implicit** | The token came back to the browser in the redirect, in one step | The token shows up in the URL and the browser history. The client is never checked. |
| **Password** | The user typed the password into the client app. The app sent it to the authorization server. | The client sees the password. That breaks the main idea of OAuth2. |

- ✅ Use the authorization code grant with PKCE in place of both.
- 📜 The OAuth 2.1 draft removes both grants. It makes PKCE required for the authorization code grant.
- 🧰 In Keycloak, "Direct access grants" is the password grant. Both clients in this repo keep it off.

📝 **Note:** the course only mentions PKCE. The gateway code stays the same for every grant.

---

</details>

---

4. **🧭 Which grant type do you choose for which client? 🔥**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Client | End user | Can keep a secret | Grant |
|---|---|---|---|
| Backend service, batch job, partner API | ❌️ No | ✅ Yes | **Client credentials** |
| Server-side web app | ✅ Yes | ✅ Yes | **Authorization code** (PKCE is still recommended) |
| Single-page app, mobile app | ✅ Yes | ❌️ No | **Authorization code + PKCE** |
| Smart TV, console, IoT device | ✅ Yes | — | **Device authorization grant** |

🔑 **Key Point:** an end user is involved → authorization code. No end user → client credentials.

**The resource server does not care which grant made the token.** In this repo, `SecurityConfig` and `KeycloakRoleConverter` are the same for both grants. Only two things change:

| | Client credentials | Authorization code |
|---|---|---|
| **Keycloak client** | `peoplebank-callcenter-cc` | `peoplebank-callcenter-ac` |
| **Roles come from** | The client's service account roles | The user's role mapping |

The demo shows this. A new user has no roles, so the user's token gets **403**. Assign `ACCOUNTS` in the user's role mapping. A new token then gets **201**.

---

</details>

---

5. **🐳 What changes in Docker Compose in this part? Why do accounts, loans and cards publish no host port? ⚡**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

| Change | Detail |
|---|---|
| 🆕 **`keycloak` service** | Image `quay.io/keycloak/keycloak:26.7.3`, port `127.0.0.1:7080:8080`, `start-dev`, volume `keycloak-data` |
| 🔑 **Gateway finds Keycloak** | An environment variable overrides the JWK set URL |
| 🚪 **No host ports** | accounts, loans and cards lose their `ports:` block. Only the gateway keeps `8072:8072`. |
| 🏷️ **Image tag** | `s12` in all six `pom.xml` files and the env files |

```yaml
    gatewayserver:
        environment:
            # Inside the Docker network Keycloak is keycloak:8080, not localhost:7080.
            SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI: "http://keycloak:8080/realms/master/protocol/openid-connect/certs"

    accounts:
        image: "vikas9dev/accounts:${IMAGE_TAG:-s12}"
        container_name: accounts-ms
        # No host port from part 09 on: clients must go through the secured gateway (8072).
```

**Why no host ports?** With a published port, a client can skip the gateway. A POST straight to `http://localhost:8080/api/create` works with **no token**. Security at the gateway is useless if such a side path is open.

| Call | Before | After |
|---|---|---|
| POST to `localhost:8080` (accounts, direct) | Works with no token | Connection refused |
| POST to `localhost:8072` (gateway) | Needs token and role | Needs token and role |

- 🔗 The services still talk to each other inside the Docker network.
- 🏠 `keycloak` is the service name. Inside the network it is also the host name.
- 🔢 Containers use the container port `8080`. Port `7080` exists only on the host.
- 🖥️ `127.0.0.1:7080` opens the Keycloak console only on your own machine.

<details>
<summary><strong>🤔 Doubt: The token says issuer `localhost:7080`, but the gateway calls `keycloak:8080`. Why does validation still pass?</strong></summary>

- Postman gets the token from `localhost:7080`. So the `iss` claim is `http://localhost:7080/realms/master`.
- The gateway fetches the keys from `keycloak:8080`. It is the same Keycloak with the same keys. The signature matches.
- The gateway sets only `jwk-set-uri`, not `issuer-uri`. So Spring checks the signature and the expiry, but **not** the issuer.

With an issuer check, the two host names would not match, and every token would fail. A real setup gives the authorization server one fixed URL. Clients and services both use it.

---

</details>
<br/>

---

</details>

---

6. **📦 After `docker compose up`, the Keycloak clients, roles and users are gone. Why? 💤**

<!-- -->
<details>
<summary>Answer</summary>

**Answer:**

Compose adds the **project name** in front of every volume name. In this repo, `.env` sets `COMPOSE_PROJECT_NAME=default`. So Compose creates a new, empty volume. It does not reuse the volume from `docker run`.

| How you start Keycloak | Volume name |
|---|---|
| `docker run -v keycloak-data:...` | `keycloak-data` |
| `docker compose up -d` (reads `.env`) | `default_keycloak-data` |
| `docker compose --env-file qa.env up -d` | `qa_keycloak-data` |

Two ways to fix it:

| Fix | How |
|---|---|
| **Move the data** | In Docker Desktop, export the old volume and import it into the new one |
| **Create it again** | Two clients, three realm roles and one user in the new Keycloak |

- 💾 The volume keeps the clients, users and roles when the container is created again.
- 🧪 `start-dev` stores the data in a local store on that volume. It is for learning only.
- 🏭 Production runs Keycloak with a separate database.

⚠️ **Caution:** `docker compose down -v` also deletes the volumes. Your Keycloak setup is gone after that. Use plain `docker compose down`.

---

</details>

---
