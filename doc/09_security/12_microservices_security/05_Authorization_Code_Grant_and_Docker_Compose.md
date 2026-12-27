# Authorization Code Grant and Docker Compose

> [!NOTE]
> 📖 **PROCESS** — theory first, then hands-on.  
> ⬅️ Previous: [Gateway as OAuth2 Resource Server](04_Gateway_as_OAuth2_Resource_Server.md)  
> ➡️ Next: [Event-Driven Microservices and RabbitMQ](../../10_event_driven_with_rabbitmq/13_event_driven_with_rabbitmq/01_Event_Driven_Microservices_and_RabbitMQ.md)

> 💡 **The repo has all this code.** The gateway security code from the previous note does not change. The new parts are in `docker-compose/compose.yml` (the `keycloak` service, the gateway's JWK set URI, no host ports for accounts, loans and cards), the image tag `s12` in all six `pom.xml` files and in `.env`, `qa.env`, `prod.env`, and the Postman folder **"Gateway Server - Security"** (the three "Authorization Code" requests).

## Contents

1. [When to Use the Authorization Code Grant](#1--when-to-use-the-authorization-code-grant)
2. [The Flow Step by Step](#2--the-flow-step-by-step)
3. [The Parameters in Each Request](#3--the-parameters-in-each-request)
4. [Why Two Steps and Not One](#4--why-two-steps-and-not-one)
5. [The Flow in PeopleBank](#5--the-flow-in-peoplebank)
6. [Step 1: Register the Client in Keycloak](#6--step-1-register-the-client-in-keycloak)
7. [Step 2: Create an End User](#7--step-2-create-an-end-user)
8. [Step 3: Postman Demo with a Browser Login](#8--step-3-postman-demo-with-a-browser-login)
9. [The Side Path: Calling a Service Directly](#9--the-side-path-calling-a-service-directly)
10. [Step 4: Docker Compose Changes](#10--step-4-docker-compose-changes)
11. [The Keycloak Volume Name](#11--the-keycloak-volume-name)
12. [Step 5: Test Everything in Docker](#12--step-5-test-everything-in-docker)
13. [Course vs Repo](#13--course-vs-repo)
14. [Key Takeaways](#14--key-takeaways)

---

## 1. 🧭 When to Use the Authorization Code Grant

The client credentials grant (note 3) has **no end user**. One backend server calls another backend server.

Many clients are different. A web UI or a mobile app has a **person** using it. That person owns the data. For this case, OAuth2 (Open Authorization 2.0) gives the **authorization code grant**.

| | Client credentials | Authorization code |
|---|---|---|
| Who uses the client | Nobody. A backend calls a backend. | An end user, in a browser or a mobile app |
| Who proves identity | Only the client (client ID + secret) | The end user (username + password) **and** the client |
| Steps to get a token | One request | Two: first a code, then a token |
| Who owns the token | The client | The end user. The client only uses it for them. |
| Keycloak name | "Service accounts roles" | "Standard flow" |

The four OAuth2 roles stay the same: **user**, **client**, **auth server** and **resource server**. The "Login with GitHub" example from note 1 uses this grant. You (the user) use a website (the client). The website reads your GitHub data through GitHub's auth server and resource server.

> 💡 **Rule:** if an end user is involved, use the authorization code grant. If no end user is involved, use client credentials.

---

## 2. 🔄 The Flow Step by Step

![Sequence diagram in three phases. The end user logs in at the auth server and the client gets an authorization code. The client swaps the code, its client ID and secret for an access token. The client calls the resource server with the token.](img/05-authorization-code-flow.png)

> 🖼️ *Authorization code grant: the user logs in at the auth server, never at the client.* Source: drawn for this repo with Mermaid ([`img/05-authorization-code-flow.mmd`](img/05-authorization-code-flow.mmd)).

1. The end user opens the client app and asks for their data.
2. The client redirects the user to the **login page of the auth server**.
3. The user enters their own credentials there. They also give **consent**: "let this client read my data".
4. The auth server checks the user. It does **not** send an access token yet. It sends a short-lived **authorization code**. This gives the grant its name.
5. The client calls the auth server again, in the backend. It sends the code **and** its own client ID and client secret.
6. The auth server checks the code and the client credentials. If both are good, it issues the access token.
7. The client calls the resource server with the token.
8. The resource server checks the token and returns the data.

Two points to remember:

- The user **never gives their password to the client**. They type it only on the auth server's page.
- The code is **not** an access token. The client must swap it for a token in step 5.

---

## 3. 📋 The Parameters in Each Request

**Steps 2–3: the redirect to the login page.** The client builds an authorization URL with these values:

| Parameter | Value | Why |
|---|---|---|
| `client_id` | The client's ID | The auth server shows the user which app asks for access. Only the ID is sent, **never the secret**. |
| `redirect_uri` | A URL in the client app | Where the auth server sends the user (and the code) after login |
| `scope` | e.g. `openid email profile` | What the client asks to access. Same idea as in client credentials. |
| `state` | A random value | Protects against CSRF (Cross-Site Request Forgery). The client checks that the same value comes back. |
| `response_type` | `code` | Tells the auth server: "I use the authorization code grant. Send me a code." |

**Step 5: the token request.** The client sends a POST to the token endpoint:

| Parameter | Value |
|---|---|
| `code` | The authorization code from step 4 |
| `client_id` and `client_secret` | The client proves its own identity |
| `grant_type` | `authorization_code` |
| `redirect_uri` | The same redirect URI as before |

### The OAuth 2.0 Playground demo

The course runs the flow on the **OAuth 2.0 Playground** website (`oauth.com/playground`). Try it yourself. It shows each request.

1. Pick **Authorization Code**. Register a client. The site creates a client ID, a client secret and a test end user (login + password). Note them down.
2. Step 1 builds the authorization URL: `response_type=code`, `client_id`, `redirect_uri`, `scope` (photo and offline access) and a random `state`.
3. Click **Authorize**. Log in as the test user. A consent screen asks: "the app would like to access your photos". Approve it.
4. You land back on the playground with a `state` and a `code`. Check that the `state` is the **same** value you sent. Then nobody has changed the request on the way.
5. The client sends a POST with `grant_type=authorization_code`, client ID, client secret, redirect URI and the code. The response has the access token.

---

## 4. 🔐 Why Two Steps and Not One

Why not give the token right after the login?

- In the client credentials grant, **no browser** is involved. The call goes from backend to backend.
- In the authorization code grant, a **browser or mobile app** is involved. An attacker has a better chance to read traffic between the client and the auth server.
- So the flow has **two checks**: the user proves who they are (step 3), and the client proves who it is (step 5). The token never passes through the browser redirect. Only the short-lived code does.

The **implicit grant** gave the token in one step, straight to the browser. It is less secure, so it is deprecated. Use the authorization code grant in its place.

> 💡 **PKCE** (Proof Key for Code Exchange) is a version of the authorization code grant for apps that cannot keep a secret, like single-page apps and mobile apps. The course only mentions it. The gateway code is the same for every grant type.

---

## 5. 🏦 The Flow in PeopleBank

In PeopleBank, the client is a call-center UI. Keycloak is the auth server. The gateway is the resource server.

![Sequence diagram in four phases. A POST without a token gets 401. The call-center user logs in at Keycloak and the UI app gets a code. The app swaps the code for an access token. The app calls the gateway with the token, and the gateway forwards it to the service and returns 201 Created.](img/05-call-center-auth-code-flow.png)

> 🖼️ *The authorization code grant in PeopleBank, from the first 401 to 201 Created.* Source: drawn for this repo with Mermaid ([`img/05-call-center-auth-code-flow.mmd`](img/05-call-center-auth-code-flow.mmd)).

- Both the client **and** the end user must be registered in Keycloak first. Steps 1 and 2 below do this.
- The token belongs to the **end user**. The client only acts for them, so it must not misuse the data.
- The gateway checks the token with Keycloak's public keys (JWK = JSON Web Key). JWT means JSON Web Token.

> 💡 **No code change in the gateway.** The `SecurityConfig` and `KeycloakRoleConverter` from the previous note work for both grant types. Only the way the client gets the token changes.

---

## 6. 🛠️ Step 1: Register the Client in Keycloak

We already have the client `peoplebank-callcenter-cc`. We do **not** reuse it. It is set up for client credentials only. The new grant needs different settings, so we create a second client.

Open the Keycloak admin console at `http://localhost:7080` (login `admin` / `admin`). Stay in the realm `master`. Go to **Clients** and create a new client:

| Page | Field | Value |
|---|---|---|
| General settings | Client ID | `peoplebank-callcenter-ac` (AC = authorization code) |
| General settings | Name / description | e.g. `PeopleBank Call Center UI App` |
| Capability config | Client authentication | On |
| Capability config | Authentication flow | Only **Standard flow**. Turn off all other flows. |
| Login settings | Root URL, Home URL | Leave empty |
| Login settings | Valid redirect URIs | `*` (demo only) |
| Login settings | Valid post logout redirect URIs | Leave empty |
| Login settings | Web origins | `*` (demo only) |

Save. The **Credentials** tab now shows the client secret.

> 💡 In Keycloak, **"Standard flow" is the authorization code grant**.

### Valid redirect URIs

- After login, Keycloak sends the user (and the code) to a redirect URI. In a real app this is a page like a dashboard.
- Keycloak accepts only the URIs in this list. This is a **security check**. Without it, an attacker could ask Keycloak to send the code to the attacker's website.
- In a real project, list the **exact** URL. The course uses `*` because there is no real UI app. A tighter choice for this demo is Postman's callback: `https://oauth.pstmn.io/v1/callback`.

### Web origins

- The UI may run on one domain and port. Keycloak and the services run on another.
- The browser then blocks the calls with a CORS (Cross-Origin Resource Sharing) error. CORS stops calls between two origins unless the backend allows them.
- **Web origins** tells Keycloak which origins to accept. `*` accepts all. In a real project, list the domain of your UI.

---

## 7. 👤 Step 2: Create an End User

Go to **Users**. Only the `admin` user exists. Click **Create new user**:

| Field | Value |
|---|---|
| Username | e.g. `priya` |
| Email | `priya@example.com` |
| First name / last name | `Priya` / `Sharma` |
| Email verified | Yes (or Keycloak asks the user to verify the email) |

Click **Create**. Then open the **Credentials** tab and set a password:

- Type the password twice.
- Turn **Temporary** off. If it stays on, the user must change the password at the first login.

> 💡 **In real life, the admin does not create every user by hand.** Keycloak has an **Admin REST API**. Every action in the admin UI is also a REST call. A signup page can send the user's details to this API, and Keycloak creates the user. The Keycloak docs list the API under "Administration REST API".

---

## 8. 📮 Step 3: Postman Demo with a Browser Login

We have no UI app. Postman acts as the client. Open the folder **"Gateway Server - Security"** and the request **"Accounts create - Authorization Code"**.

**Without a token, the POST returns 401 Unauthorized.** This is expected.

Open the **Authorization** tab and fill it in:

| Field | Value |
|---|---|
| Auth Type | OAuth 2.0 |
| Header Prefix | `Bearer` |
| Token Name | any name, e.g. `authcode_accesstoken` |
| Grant Type | **Authorization Code** |
| Authorize using browser | **Checked**. Postman fixes the callback URL to `https://oauth.pstmn.io/v1/callback`. |
| Auth URL | `{{keycloak}}/realms/master/protocol/openid-connect/auth` |
| Access Token URL | `{{keycloak}}/realms/master/protocol/openid-connect/token` |
| Client ID | `{{ac-client-id}}` (`peoplebank-callcenter-ac`) |
| Client Secret | `{{ac-client-secret}}` |
| Scope | `openid email profile` |
| State | any random value, e.g. `a8f3k2` |
| Client Authentication | Send client credentials in body |

- The **Auth URL** is where the user logs in and gets the code. The **Access Token URL** is where the code becomes a token. Keycloak lists both as the "authorization endpoint" and the "token endpoint" in its OpenID endpoint configuration: `http://localhost:7080/realms/master/.well-known/openid-configuration`.
- The redirect URI `*` in Keycloak accepts Postman's fixed callback URL.
- The collection variable `ac-client-secret` is empty. Paste the secret from the client's **Credentials** tab in Keycloak.

### Run the flow

1. Click **Get New Access Token**. The Keycloak login page opens in your default browser.
2. Log in as the end user (`priya` and the password you set). The browser sends you back to Postman with a new token.
3. Click **Use Token**, then **Send**.

> ⚠️ **No login page?** If you are still logged in to the admin console in the same browser, Keycloak may reuse the **admin** session. Then the token is for the admin, not for the end user. Sign out of the admin console first.

### First result: 403 Forbidden

The token is valid, so the gateway does not return 401. But the user has **no roles**. The gateway needs `ROLE_ACCOUNTS` for `/peoplebank/accounts/**`, so it returns **403 Forbidden**.

### Fix: give the user the roles

1. Log in to the admin console again. Open the user `priya`.
2. Go to the **Role mapping** tab. Pick the **realm roles** and assign `ACCOUNTS`, `CARDS` and `LOANS`.
3. In Postman, click **Get New Access Token** again. Paste the token into a JWT decoder. The `realm_access.roles` claim now lists `ACCOUNTS`, `CARDS` and `LOANS`.
4. Click **Send**. The account is created: **201 Created**.

Do the same with **"Cards create - Authorization Code"** and **"Loans create - Authorization Code"**. Both return 201. Then check the data with a GET call, e.g. `{{gateway-server}}/peoplebank/accounts/api/fetchCustomerDetails?mobileNumber=1234567890`. GET calls need no token.

| Request | Token | Result |
|---|---|---|
| POST create | No token | 401 Unauthorized |
| POST create | User token, no roles | 403 Forbidden |
| POST create | User token with the role | 201 Created |
| GET fetch | No token | 200 OK |

---

## 9. 🚪 The Side Path: Calling a Service Directly

The gateway now checks every request that changes data. But what if a client skips the gateway?

On the local machine, accounts still listens on port 8080. Send the **Accounts → Create Account** request straight to `http://localhost:8080/api/create`. It **works**, with no token at all. The security at the gateway is useless if a side path is open.

- On a local machine this is fine. We only test APIs there.
- In Docker (and later in Kubernetes), it matters. The fix: **do not publish the ports of the internal services**. Only the gateway gets a host port.

```mermaid
flowchart LR
    CL["Client<br/>(Postman)"] -->|"8072 ✅"| GW["gatewayserver"]
    CL -.->|"8080 / 8090 / 9000 ❌️"| AC
    GW --> AC["accounts"]
    GW --> LO["loans"]
    GW --> CA["cards"]
    GW -->|"JWK set<br/>keycloak:8080"| KC["keycloak"]

    classDef client fill:#2563EB,stroke:#2563EB,color:#fff
    classDef gw fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef svc fill:#059669,stroke:#059669,color:#fff
    classDef kc fill:#D97706,stroke:#D97706,color:#fff
    class CL client
    class GW gw
    class AC,LO,CA svc
    class KC kc
```

---

## 10. 🐳 Step 4: Docker Compose Changes

### Build the s12 images

The Jib image tag is now `s12` in all six `pom.xml` files:

```xml
<image>vikas9dev/${project.artifactId}:s12</image>
```

Build all six images:

```bash
./build-scripts/build-images.sh
```

Before you start Compose, stop the Keycloak container you started with `docker run` in note 3. **Do not delete its volume.** It holds your clients, roles and users.

### Update the env files

Set `IMAGE_TAG=s12` in `docker-compose/.env`, `qa.env` and `prod.env`. The `compose.yml` default is `s12` too: `vikas9dev/accounts:${IMAGE_TAG:-s12}`.

### Add the keycloak service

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

| Line | Why |
|---|---|
| `127.0.0.1:7080:8080` | Host port 7080, because accounts already uses 8080. `127.0.0.1` opens it only on your own machine. |
| `KC_BOOTSTRAP_ADMIN_*` | The first admin user. The default is `admin` / `admin`. Set `KEYCLOAK_ADMIN` and `KEYCLOAK_ADMIN_PASSWORD` in the `.env` file to change it. |
| `keycloak-data` volume | Keeps clients, users and roles when the container is created again. Data goes both ways: old data loads at start, new changes are saved. |
| `start-dev` | Dev mode with an internal database. Fine for learning only. |
| `network-deploy-service` | Puts Keycloak on the same `peoplebank` network as the services |

At the end of the file, declare the volume next to `grafana-lgtm-data`:

```yaml
volumes:
    grafana-lgtm-data:
    keycloak-data:
```

### Tell the gateway where Keycloak is

The gateway downloads Keycloak's public keys to check tokens. In `application.yml` the URL uses `localhost:7080`. Inside Docker, that is wrong. So the gateway gets an environment variable:

```yaml
gatewayserver:
    environment:
        # Inside the Docker network Keycloak is keycloak:8080, not localhost:7080.
        SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI: "http://keycloak:8080/realms/master/protocol/openid-connect/certs"
```

- **Host name `keycloak`**: the service name is also the host name in the Docker network.
- **Port 8080, not 7080**: 7080 is the host port. Containers talk to each other on the container port.
- `certs` means certificates. It is the JWK set URL.

> 💡 **Why the token still passes in Docker.** Postman gets the token from `localhost:7080`, so the token's issuer is `http://localhost:7080/realms/master`. The gateway sets only `jwk-set-uri`, not `issuer-uri`. So Spring checks the signature and the expiry time, but not the issuer. That is why the two different host names do not break the check.

### Remove the host ports of accounts, loans and cards

Delete the `ports:` block of `accounts`, `loans` and `cards`. The repo leaves a comment in its place:

```yaml
accounts:
    image: "vikas9dev/accounts:${IMAGE_TAG:-s12}"
    container_name: accounts-ms
    # No host port from part 09 on: clients must go through the secured gateway (8072).
```

- Keep `8072:8072` on the gateway. It is the **only entry point** into the Docker network.
- The services still talk to each other inside the network. Only the outside world loses direct access.

### Bind configserver, eurekaserver and redis to `127.0.0.1`

The course keeps the host ports of `configserver` (8071), `eurekaserver` (8070) and `redis` (6379). That is handy while learning: you open the Eureka dashboard and read config values in Postman. But none of the three has security of its own:

| Open port | What anyone on the network could do |
|---|---|
| configserver `8071` | Read every service's config, for example `GET :8071/accounts/prod`. Config often holds passwords and URLs. |
| eurekaserver `8070` | See the whole service map, or **register a fake `ACCOUNTS` instance**. The gateway routes to `lb://ACCOUNTS`, so it may send real requests to it. That gets around the token check. |
| redis `6379` | Read and change the rate limiter data. Redis has no password here. |

So the repo binds these ports to `127.0.0.1`, the same as keycloak (`127.0.0.1:7080:8080`):

```yaml
configserver:
    ports:
        - "127.0.0.1:8071:8071"  # 127.0.0.1 only: reachable from this machine, not from the network. It has no security of its own.
```

- Your browser and Postman on the same machine still work.
- Other machines on the network cannot connect.
- ⚠️ In production, remove these ports completely, like accounts, loans and cards, or add security to these servers.

---

## 11. 📦 The Keycloak Volume Name

Start the containers from the `docker-compose` folder:

```bash
docker compose up -d
```

Without `--env-file`, Compose reads `.env`, so the profile is `default`. Wait a few minutes. There are many containers now.

Then log in to Keycloak at `http://localhost:7080`. In the course, **the clients, the users and the realm roles are all gone.**

**Why:** Compose adds the **project name** in front of every volume name. In the repo, `.env` sets `COMPOSE_PROJECT_NAME=default`. So Compose creates a new, empty volume `default_keycloak-data`. It does not reuse the volume from `docker run`.

| How you start Keycloak | Volume name |
|---|---|
| `docker run -v keycloak-data:...` (note 3) | `keycloak-data` |
| `docker compose up -d` (uses `.env`) | `default_keycloak-data` |
| `docker compose --env-file qa.env up -d` | `qa_keycloak-data` |

**The fix: copy the old volume into the new one.** Pick one of the two ways (click to open):

<details>
<summary><strong>🖱️ The course fix (Docker Desktop)</strong></summary>

1. Open **Volumes**. Open the old volume. On the **Exports** tab, click **Quick Export** and save the file to your computer.
2. Open the new Compose volume. Use **Import** and pick the saved file.
3. Refresh the Keycloak page and log in again. The clients, roles and users are back.

</details>

<details>
<summary><strong>⌨️ The same fix from the command line (Linux, or no Docker Desktop)</strong></summary>

Run it from the `docker-compose` folder:

```bash
# 1. Stop the Compose keycloak. Its H2 database must not be in use during the copy.
docker compose stop keycloak

# 2. Copy the old volume into the new one.
#    rm -rf clears the empty realm that Compose created. cp -a keeps the file owners,
#    so keycloak (uid 1000) can still write to the files.
docker run --rm \
  -v keycloak-data:/from:ro \
  -v default_keycloak-data:/to \
  alpine sh -c "rm -rf /to/* && cp -a /from/. /to/"

# 3. Start keycloak again.
docker compose start keycloak
```

- For QA, use `qa_keycloak-data` as the target volume.
- The client secrets come across too, so the Postman `cc-client-secret` and `ac-client-secret` values still work.

</details>
<br/>

**Or point Compose at the old volume.** Mark it `external` at the end of `compose.yml`. Compose then uses the name as it is, with no project prefix:

```yaml
volumes:
    keycloak-data:
        external: true
```

⚠️ The repo does not do this. With `external: true`, `docker compose up` fails on a new machine until someone runs `docker volume create keycloak-data`.

### New machine, empty Keycloak: one script

On a new laptop there is no old volume to copy. Creating the two clients, the three roles and the user by hand takes many clicks. The repo has a script that does it: [`docker-compose/keycloak-setup.sh`](../../../docker-compose/keycloak-setup.sh).

```bash
cd docker-compose
docker compose up -d
./keycloak-setup.sh        # asks for a password for the user priya
```

| It creates | Settings |
|---|---|
| Realm roles `ACCOUNTS`, `CARDS`, `LOANS` | In the `master` realm |
| Client `peoplebank-callcenter-cc` | Client authentication on, service account on, standard flow off. The service account gets the three roles |
| Client `peoplebank-callcenter-ac` | Client authentication on, standard flow on, redirect URI and web origin `*` |
| User `priya` | Email `priya@example.com`, the three roles, a password that is not temporary |

- It runs Keycloak's admin CLI (`kcadm.sh`) inside the `keycloak` container, so you need nothing else installed.
- It skips anything that already exists, so running it again is safe.
- Keycloak creates the client secrets. The script prints them at the end. Paste them into the Postman variables `cc-client-secret` and `ac-client-secret`. **No secret is stored in the repo.**
- 💡 Why not commit the Keycloak volume, or a realm export? The volume is a binary H2 file. It holds the secrets and password hashes, and it works only with one Keycloak version. A realm export cannot be imported over the built-in `master` realm, and this repo uses `master` everywhere.

The course still creates everything by hand (the client in note 03 §7, the roles in note 04 §6, the client and the user in §6–§7 above), because it teaches the Keycloak screens. Use the script when you only need a working setup.

---

## 12. ✅ Step 5: Test Everything in Docker

| Test | Result |
|---|---|
| **Accounts → Create Account** straight to `localhost:8080` | **Connection refused.** The port is not published. |
| GET requests through the gateway (e.g. "Accounts contact-info - GET is open") | 200 OK, no token needed |
| "Accounts / Cards / Loans create - Client Credentials" | Get a new token, send: **201 Created** |
| "Accounts / Cards / Loans create - Authorization Code" | Log in as the end user, send: **201 Created** |
| GET `fetchCustomerDetails?mobileNumber=1234567890` | 200 OK with all the created data |

- For the client credentials requests, change nothing. Just click **Get New Access Token**, then **Send**.
- For the authorization code requests, the login page opens only the **first** time. For cards and loans, the browser still has the user's Keycloak session. So Postman gets the token at once.

When you finish, stop and remove the containers:

```bash
docker compose down
```

> 💡 The same rule applies in Kubernetes later: **never expose internal services**. Every request enters through one edge server. That server is a resource server, so it rejects any request that breaks the security rules.

---

## 13. 🔀 Course vs Repo

| Topic | Course | Repo |
|---|---|---|
| Spring Boot | 4.1 | 4.2.0 (Spring Cloud 2026.0.0, Java 25) |
| Client name | Course brand name + `-callcenter-ac` | `peoplebank-callcenter-ac` |
| Postman variables | `AC-username`, `AC-password` (global variables) | Collection variables `ac-client-id`, `ac-client-secret` |
| Postman folder | `gateway_security`, requests "accounts post auth code" | "Gateway Server - Security", requests "Accounts / Cards / Loans create - Authorization Code" |
| Keycloak port mapping | `7080:8080` | `127.0.0.1:7080:8080` (only your own machine can reach it) |
| Volume name | `keycloak_data` | `keycloak-data` |
| Compose volume prefix | Taken from the `name` at the top of the Compose file | `COMPOSE_PROJECT_NAME` in the env file (`default`, `qa` or `prod`) |
| Docker network | Course brand name | `peoplebank` |

---

## 14. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| When to use it | Authorization code = an end user is involved. Client credentials = backend to backend. |
| Two steps | Login gives a short-lived **code**. The client swaps code + client ID + secret for the **token**. |
| Login request | `client_id` (no secret), `redirect_uri`, `scope`, `state`, `response_type=code` |
| Token request | `code`, `client_id`, `client_secret`, `grant_type=authorization_code`, `redirect_uri` |
| `state` | A random value that must come back unchanged. It protects against CSRF. |
| Implicit grant | One step, token in the browser. Deprecated. PKCE is the safe version for public clients. |
| Keycloak client | `peoplebank-callcenter-ac`, client authentication on, only **Standard flow** |
| Redirect URIs | Keycloak sends the code only to listed URIs. Use exact URLs in real projects. |
| End user | Email verified, password **not** temporary, realm roles via **Role mapping** |
| Postman | OAuth 2.0 tab, Authorization Code, "Authorize using browser" |
| Results | No token → 401. User without the role → 403. With the role → 201. GET → open. |
| Gateway code | No change. The resource server does not care which grant made the token. |
| Docker | Remove host ports of accounts, loans, cards. Only gateway 8072 is open. Bind configserver, eurekaserver and redis to `127.0.0.1`. |
| JWK set URI in Docker | `http://keycloak:8080/...`: service name and container port, not `localhost:7080` |
| Volume trap | Compose adds the project name: `keycloak-data` becomes `default_keycloak-data` |

> 🎯 **Interview Tip:** "When an end user is involved, I use the authorization code grant. The user logs in on the auth server's page, never in my app. The auth server returns a short-lived code to my redirect URI. My backend then swaps the code, with the client ID and secret, for the access token. So the token never travels through the browser redirect. The `state` value protects against CSRF, and PKCE is added for apps that cannot keep a secret. On the gateway nothing changes, because a resource server only checks the token. In Docker I also remove the host ports of the internal services, so the gateway is the only way in."
