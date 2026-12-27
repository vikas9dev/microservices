# Gateway as an OAuth2 Resource Server

> [!NOTE]
> 📖 **PROCESS** — step-by-step, hands-on.  
> ⬅️ Previous: [Client Credentials Grant with Keycloak](03_Client_Credentials_Grant_with_Keycloak.md)  
> ➡️ Next: [Authorization Code Grant and Docker Compose](05_Authorization_Code_Grant_and_Docker_Compose.md)

> 💡 **The repo has all this code.** The gateway parts are in `gatewayserver/pom.xml`, `gatewayserver/src/main/resources/application.yml` and `gatewayserver/.../config/` (`SecurityConfig`, `KeycloakRoleConverter`). The Postman requests are in `Microservices.postman_collection.json`, folders **Keycloak** and **Gateway Server - Security**.

## Contents

1. [Where We Are](#1--where-we-are)
2. [Step 1 — Add the Security Dependencies](#2--step-1--add-the-security-dependencies)
3. [Step 2 — SecurityConfig: Authentication Only](#3--step-2--securityconfig-authentication-only)
4. [Step 3 — Tell the Gateway Where the Keys Are](#4--step-3--tell-the-gateway-where-the-keys-are)
5. [Step 4 — Test Authentication in Postman](#5--step-4--test-authentication-in-postman)
6. [Step 5 — Create the Roles in Keycloak](#6--step-5--create-the-roles-in-keycloak)
7. [Step 6 — KeycloakRoleConverter](#7--step-6--keycloakroleconverter)
8. [Step 7 — Final SecurityConfig with Roles](#8--step-7--final-securityconfig-with-roles)
9. [Step 8 — Test Authorization: 403 vs 201](#9--step-8--test-authorization-403-vs-201)
10. [Course vs Repo](#10--course-vs-repo)
11. [Key Takeaways](#11--key-takeaways)

---

## 1. 🧭 Where We Are

The previous note set up two of the three OAuth2 (Open Authorization 2.0) pieces:

| OAuth2 role | In our system | Ready? |
|---|---|---|
| **Authorization server** | Keycloak, port 7080 on the host, realm `master` | ✅ |
| **Client** | `peoplebank-callcenter-cc` (client credentials grant) | ✅ It can get an access token |
| **Resource server** | The gateway server, port 8072 | ❌️ Not yet. It accepts every request |

This note turns the gateway into the **resource server**. We do it in two parts:

1. **Authentication** (lectures 12–13): a request that changes data must carry a valid access token.
2. **Authorization** (lectures 14–15): the token must also carry the right **role** for the service.

The access token is a JWT (JSON Web Token). Keycloak signs it with its **private key**. The gateway checks the signature with Keycloak's **public key**.

![Sequence diagram. Postman gets an access token from Keycloak. It calls the gateway with the token. The gateway gets Keycloak's public keys, checks the signature, expiry and role, then forwards the request to accounts, which returns 201 Created.](img/04-gateway-token-check.png)

> 🖼️ *How the gateway checks a JWT before it forwards the request.* Source: drawn for this repo with Mermaid ([`img/04-gateway-token-check.mmd`](img/04-gateway-token-check.mmd)).

> 💡 The accounts, loans and cards services do **not** change. Only the gateway checks tokens. This is why, in Docker Compose, only the gateway publishes a host port (see the next note).

---

## 2. 🛠️ Step 1 — Add the Security Dependencies

Open `gatewayserver/pom.xml`. Add three dependencies:

```xml
<!-- Security: the gateway is an OAuth2 resource server. It checks the JWT access token from Keycloak. -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security-oauth2-resource-server</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.security</groupId>
    <artifactId>spring-security-oauth2-jose</artifactId>
</dependency>
```

| Dependency | Why |
|---|---|
| `spring-boot-starter-security` | Adds Spring Security to the gateway. |
| `spring-boot-starter-security-oauth2-resource-server` | Turns the gateway into an OAuth2 resource server. |
| `spring-security-oauth2-jose` | JOSE (JavaScript Object Signing and Encryption) support. It reads and checks JWT tokens. |

> ⚠️ **Boot 4 name.** In Spring Boot 3 the starter was `spring-boot-starter-oauth2-resource-server`. The lecture says that old name. In Spring Boot 4.2 (this repo) it is `spring-boot-starter-security-oauth2-resource-server`.

Reload Maven so the libraries download.

---

## 3. 🔐 Step 2 — SecurityConfig: Authentication Only

In the gateway's `config` package, create `SecurityConfig`. The class name is your choice.

### The annotations

| Annotation | Why |
|---|---|
| `@Configuration` | The class defines beans. Spring creates them at startup. |
| `@EnableWebFluxSecurity` | The gateway runs on the **reactive** stack (Spring WebFlux). A servlet app uses `@EnableWebSecurity` instead. |

### The first version (lecture 12)

The lecture first checks **authentication** only. This is a middle step. Section 8 shows the final repo code.

```java
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        http.authorizeExchange(exchanges -> exchanges
                .pathMatchers(HttpMethod.GET).permitAll()
                .pathMatchers("/peoplebank/accounts/**").authenticated()
                .pathMatchers("/peoplebank/cards/**").authenticated()
                .pathMatchers("/peoplebank/loans/**").authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(Customizer.withDefaults()));
        http.csrf(ServerHttpSecurity.CsrfSpec::disable);
        return http.build();
    }

}
```

### Line by line

| Code | Meaning |
|---|---|
| `SecurityWebFilterChain` | The reactive security filter chain. The method name is your choice. |
| `ServerHttpSecurity http` | The builder for the reactive security rules. |
| `authorizeExchange(...)` | Rules per request. An "exchange" is one request and its response. |
| `pathMatchers(HttpMethod.GET).permitAll()` | **Every GET request is open.** No token needed. |
| `pathMatchers("/peoplebank/accounts/**").authenticated()` | Any other method on this path needs a valid token. |
| `oauth2ResourceServer(...)` | Makes the gateway an OAuth2 resource server. |
| `.jwt(Customizer.withDefaults())` | The tokens are JWTs. Use the default JWT settings. `withDefaults()` passes an empty lambda. |
| `csrf(ServerHttpSecurity.CsrfSpec::disable)` | Turns off CSRF (Cross-Site Request Forgery) protection. |
| `http.build()` | Builds the `SecurityWebFilterChain` bean. |

### Why GET is open

This is a business choice for the course. Read-only data is fine to share. Create, update and delete need security. In a real project you would not open every GET API. You can secure GET too with `authenticated()`.

> 💡 **Rule order matters.** Spring checks the rules from top to bottom and uses the first match. A GET to `/peoplebank/accounts/...` matches `HttpMethod.GET` first, so it stays open.

### Why three `pathMatchers` calls?

One call can take all three patterns, comma-separated. The lecture keeps them separate on purpose. In Step 7 each path gets its **own role**, so each needs its own line.

### Why CSRF is off

CSRF protection is needed when a **browser** sends cookies. Here no browser is involved. Every call sends a bearer token in a header. If CSRF stays on, all POST, PUT and DELETE calls fail.

> 💡 `anyExchange().authenticated()` is the other option. It secures **every** request. We do not use it, because we want GET open.

---

## 4. 🔑 Step 3 — Tell the Gateway Where the Keys Are

The gateway does not know Keycloak yet. It needs Keycloak's **public keys** to check a token's signature. Add this to `gatewayserver/src/main/resources/application.yml`, under `spring`:

```yaml
spring:
  # Security: the gateway is an OAuth2 resource server. It downloads Keycloak's public keys
  # (the JWK set) from this URL and uses them to check the signature of each JWT access token.
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: "http://localhost:7080/realms/master/protocol/openid-connect/certs"
```

### Where this URL comes from

Keycloak lists all its endpoints in the OpenID configuration:

```text
http://localhost:7080/realms/master/.well-known/openid-configuration
```

Find the key `jwks_uri`. Its value is the URL above. The lecture uses `localhost` instead of the IP address. The path ends in `certs`: these are the certificates (public keys). The JSON at this URL is a JWK (JSON Web Key) set.

### How the keys work

| Who | Holds | Can do |
|---|---|---|
| Keycloak | The **private** key | Sign (create) new tokens |
| Gateway (resource server) | The **public** key | Check a token. It **cannot** create one |

The gateway checks two things: Keycloak really signed the token, and the token is still valid (not expired).

> 💡 The lecture says the gateway downloads the key **at startup**. In Spring Security, the reactive JWT decoder fetches the JWK set when the **first token** arrives, then caches it. So the gateway can start before Keycloak. But the first secured call fails if Keycloak is down at that moment.

> 💡 In Docker, Keycloak is `keycloak:8080`, not `localhost:7080`. `compose.yml` overrides the property with `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI`. The next note covers this.

That is three changes in total: the dependencies, `SecurityConfig`, and this property. Build the gateway.

---

## 5. 🧪 Step 4 — Test Authentication in Postman

### Start everything

Containers first:

1. Keycloak (from the previous note).
2. Grafana LGTM (for observability).
3. Redis (the gateway's rate limiter needs it).

Then the services, in this order: configserver, eurekaserver, accounts, cards, loans, gatewayserver.

### GET is open

Open the folder **Gateway Server - Security**. Send **Accounts contact-info - GET is open**:

```text
GET {{gateway-server}}/peoplebank/accounts/api/contact-info
```

The Authorization tab has no auth. You still get **200**. The lecture also checks a GET on cards (`java-version`) and loans (`build-info`). Both work with no token.

### POST without a token gives 401

Send **Accounts create - no token (401)**. It is a POST with this body and no token:

```json
{
    "name": "Hari Om",
    "email": "hari@example.com",
    "mobileNumber": "1234567890"
}
```

You get **401 Unauthorized**. The gateway is now secure.

### POST with a token: the Postman OAuth 2.0 tab

The manual way has two steps. Call the Keycloak token API, copy the `access_token`, and paste it as a Bearer token. That is slow. Postman can do both steps for you.

Open **Accounts create - Client Credentials**. Its **Authorization** tab uses type **OAuth 2.0**:

| Field | Value in the repo |
|---|---|
| Header Prefix | `Bearer` |
| Token Name | `client_credentials_token` (any name) |
| Grant Type | Client Credentials |
| Access Token URL | `{{keycloak}}/realms/master/protocol/openid-connect/token` |
| Client ID | `{{cc-client-id}}` |
| Client Secret | `{{cc-client-secret}}` |
| Scope | `openid email profile` |
| Client Authentication | **Send client credentials in body** |

| Collection variable | Value |
|---|---|
| `gateway-server` | `http://localhost:8072` |
| `keycloak` | `http://localhost:7080` |
| `cc-client-id` | `peoplebank-callcenter-cc` |
| `cc-client-secret` | empty. Paste it from the client's **Credentials** tab in Keycloak |

> ⚠️ Never commit a real client secret. Postman warns about sensitive values and offers to store them in variables. This keeps them out of a shared collection.

Why "in body"? The Keycloak token API accepts only HTTP POST, with the values in a form body.

Then:

1. Click **Get New Access Token**. Postman calls Keycloak and shows the token.
2. Click **Use Token**. Postman adds it as `Authorization: Bearer eyJhbGciOi...`.
3. Click **Send**. You get **201 Created**.

> 💡 In the lecture, the token expired after about one minute. If a call with a token gives 401, get a new token first.

Do the same with **Cards create - Client Credentials** and **Loans create - Client Credentials**. Use mobile number `1234567890` for all three. Each gives **201**.

### Check the data

Call the `fetchCustomerDetails` GET API with mobile number `1234567890`. No token is needed. You get **200** with the account, card and loan data.

> 🎯 From now on, every client that calls a non-GET API needs an access token. It gets one from Keycloak with its own client ID and secret.

---

## 6. 🏷️ Step 5 — Create the Roles in Keycloak

So far the gateway checks only **who** the client is (authentication). It does not check **what** the client may do (authorization). For that, we use roles.

### Client roles are Keycloak's own roles

Open **Clients** → `peoplebank-callcenter-cc`. You see two tabs: **Roles** and **Service account roles**.

| Tab | Use it for |
|---|---|
| Roles | Not here. |
| **Service account roles** | ✅ A client credentials client is an application, not an end user. Its roles go here. |

Under **Service account roles**, click **Assign role**. The **client roles** list has roles like `delete-account`. These are **technical** Keycloak roles. They give power inside Keycloak itself. We need **business** roles: accounts, cards, loans. Keycloak cannot know them, so the admin creates them.

### Create the realm roles

1. Open **Realm roles** → **Create role**.
2. Role name `ACCOUNTS`, description "accounts role". Save.
3. Do the same for `CARDS` and `LOANS`.

> ⚠️ The role name must match the name in `hasRole(...)` exactly. Names are case-sensitive. The repo uses upper case: `ACCOUNTS`, `CARDS`, `LOANS`.

### Assign them to the client

1. Open **Clients** → `peoplebank-callcenter-cc` → **Service account roles**.
2. Click **Assign role**, filter by **realm roles**.
3. Select `ACCOUNTS`, `CARDS` and `LOANS`. Assign.

### Look inside the token

Get a fresh token from **Keycloak → Client Credentials - Access Token**. Decode it. The lecture pastes it into jwt.io. The payload now has:

```json
{
  "realm_access": {
    "roles": [
      "<Keycloak default roles>",
      "ACCOUNTS",
      "CARDS",
      "LOANS"
    ]
  }
}
```

Remember this shape: `realm_access` → `roles` → a list. Our converter reads the roles from exactly here.

> ⚠️ Do not paste a production token into an online decoder. A token is a credential until it expires.

---

## 7. 🔄 Step 6 — KeycloakRoleConverter

The roles are in the token. But Spring Security does not know where Keycloak puts them. We need a class that reads them and gives them to Spring Security.

In the same `config` package, create `KeycloakRoleConverter`:

```java
package com.knowprogram.gatewayserver.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Reads the Keycloak realm roles from the JWT and turns them into Spring Security authorities.
 * Keycloak puts the roles in the "realm_access" claim: {"realm_access": {"roles": ["ACCOUNTS", ...]}}.
 * Spring's hasRole("ACCOUNTS") checks for the authority "ROLE_ACCOUNTS", so we add the "ROLE_" prefix.
 */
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

### Line by line

| Code | Meaning |
|---|---|
| `Converter<Jwt, Collection<GrantedAuthority>>` | A Spring Core interface. It converts a source `S` into a target `T`. Source: the JWT. Target: the roles. |
| `GrantedAuthority` | The Spring Security type for a role or privilege. Spring Security does not take plain strings. |
| `source.getClaimAsMap("realm_access")` | Reads the `realm_access` claim from the payload as a map. |
| `instanceof List<?> roles` | Pattern matching. If `roles` is a list, bind it to `roles`. If it is missing, the check fails. |
| `return List.of()` | No roles: return an empty list. The client then has no authorities. |
| `.map(roleName -> "ROLE_" + roleName)` | Adds the `ROLE_` prefix to each role. |
| `.map(SimpleGrantedAuthority::new)` | Wraps each name in a `SimpleGrantedAuthority`, which implements `GrantedAuthority`. |
| `.map(GrantedAuthority.class::cast)` | Makes it a `Stream<GrantedAuthority>`, so `toList()` gives the declared return type. |

<details>
<summary><strong>🤔 Doubt: <code>roles.stream()</code> uses <code>roles</code>, but where was <code>roles</code> declared and given its value?</strong></summary>

**In the `if` condition itself:**

```java
realmAccess.get("roles") instanceof List<?> roles
```

This is **pattern matching for `instanceof`** (standard since Java 16, JEP 394). One expression does three things:

1. It checks that `realmAccess.get("roles")` is a `List`.
2. If yes, it casts the value to `List<?>`.
3. It puts the result in a new variable `roles`.

Before Java 16, the same code needed a separate cast:

```java
Object value = realmAccess.get("roles");
if (realmAccess == null || !(value instanceof List)) {
    return List.of();
}
List<?> roles = (List<?>) value;   // explicit cast and assignment
return roles.stream()...
```

**Why `roles` can be used after the `if`: flow scoping.** The compiler follows the logic:

| Step | Reason |
|---|---|
| The `if` body ends with `return` | So the code after the `if` runs only when the condition is **false** |
| The condition is `A \|\| !(x instanceof List<?> roles)` | An OR is false only when **both** sides are false |
| So after the `if` | `realmAccess != null` **and** `x instanceof List<?> roles` was **true** |
| So | The match worked and `roles` has a value. `roles.stream()` compiles |

- ⚠️ Remove the `return` from the `if` body, and the compiler can no longer be sure the match worked. `roles.stream()` then gives a compile error.
- 💡 The type is `List<?>`, not `List<String>`. Java cannot check generic types at runtime (type erasure). Each element is an `Object`, and `"ROLE_" + roleName` turns it into a string.

🎯 **Interview Tip:** "`x instanceof List<?> roles` checks the type, casts and declares the variable in one step. The variable is in scope wherever the compiler can prove the match was true. With a negated check and an early `return`, that is the rest of the method."

---

</details>
<br/>

### Why the `ROLE_` prefix?

`hasRole("ACCOUNTS")` does not look for `ACCOUNTS`. It adds a prefix and looks for the authority **`ROLE_ACCOUNTS`**. The Javadoc of `hasRole` says this too.

| Token role | Converter output | `hasRole("ACCOUNTS")` |
|---|---|---|
| `ACCOUNTS` | `ROLE_ACCOUNTS` | ✅ match |
| `ACCOUNTS` (no prefix added) | `ACCOUNTS` | ❌️ no match → 403 |

So we add the prefix in the converter. The other option: name the roles `ROLE_ACCOUNTS` etc. in Keycloak itself. Either way works. Pick one place.

---

## 8. 🔗 Step 7 — Final SecurityConfig with Roles

Two changes in `SecurityConfig`:

1. Replace `authenticated()` with `hasRole(...)` on each path.
2. Replace `jwt(Customizer.withDefaults())` with our own converter.

This is the final code in the repo:

```java
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        http.authorizeExchange(exchanges -> exchanges
                // Read-only calls stay open, so the demos can still fetch data without a token.
                .pathMatchers(HttpMethod.GET).permitAll()
                // Any other method (POST, PUT, DELETE) needs the role of the target service.
                .pathMatchers("/peoplebank/accounts/**").hasRole("ACCOUNTS")
                .pathMatchers("/peoplebank/cards/**").hasRole("CARDS")
                .pathMatchers("/peoplebank/loans/**").hasRole("LOANS"))
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(grantedAuthoritiesExtractor())));
        // No browser sessions or cookies here (every call sends a bearer token), so CSRF protection is not needed.
        http.csrf(ServerHttpSecurity.CsrfSpec::disable);
        return http.build();
    }

    private Converter<Jwt, Mono<AbstractAuthenticationToken>> grantedAuthoritiesExtractor() {
        JwtAuthenticationConverter jwtAuthenticationConverter = new JwtAuthenticationConverter();
        jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(new KeycloakRoleConverter());
        return new ReactiveJwtAuthenticationConverterAdapter(jwtAuthenticationConverter);
    }

}
```

### How the pieces connect

| Piece | Job |
|---|---|
| `hasRole("ACCOUNTS")` | Allow the request only if the client has `ROLE_ACCOUNTS`. `hasAnyRole(...)` accepts any of several roles. |
| `KeycloakRoleConverter` | Our code. JWT → list of `GrantedAuthority`. |
| `JwtAuthenticationConverter` | Spring's class. It builds the authentication object from a JWT. `setJwtGrantedAuthoritiesConverter(...)` tells it to use our converter for the roles. |
| `ReactiveJwtAuthenticationConverterAdapter` | Wraps the normal (blocking) converter so it returns a `Mono`. The gateway is reactive, so it needs this. |
| `jwt.jwtAuthenticationConverter(...)` | Replaces the default JWT setup with ours. |

```mermaid
flowchart LR
    T["JWT access token"] --> KRC["KeycloakRoleConverter<br/>realm_access.roles + ROLE_"]
    KRC --> JAC["JwtAuthenticationConverter"]
    JAC --> AD["ReactiveJwtAuthentication<br/>ConverterAdapter (Mono)"]
    AD --> HR{"hasRole check"}
    HR -->|"role present"| OK["forward to service"]
    HR -->|"role missing"| F["403 Forbidden"]

    classDef tok fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef conv fill:#0891B2,stroke:#0891B2,color:#fff
    classDef chk fill:#D97706,stroke:#D97706,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class T tok
    class KRC,JAC,AD conv
    class HR chk
    class OK ok
    class F bad
```

Build the gateway and restart it.

---

## 9. 🧪 Step 8 — Test Authorization: 403 vs 201

Tokens from before Step 5 do not carry the roles. Get a **new** token for every request below.

### All roles assigned: 201

Send **Accounts create - Client Credentials** with a new token. Use a mobile number that is not registered yet (accounts uses an in-memory database). You get **201**. The client has the `ACCOUNTS` role.

### Remove one role: 403

1. In Keycloak, open the client → **Service account roles**.
2. Click **Unassign** on `CARDS`.
3. In Postman, open **Cards create - Client Credentials** and get a new token. It has no `CARDS` role now.
4. Send. You get **403 Forbidden**.

### 401 vs 403

| Status | Problem | Example in this repo |
|---|---|---|
| **401 Unauthorized** | **Authentication** failed. No valid identity | POST with no token, or an expired token |
| **403 Forbidden** | **Authorization** failed. Identity is fine, but not enough privileges | Valid token without the `CARDS` role |
| 200 / 201 | Allowed | GET with no token, or POST with the right role |

### Fix it

1. In Keycloak, assign the realm role `CARDS` to the client again.
2. Get a new token in Postman. Send. You get **201**.
3. Do the same for **Loans create - Client Credentials**. You get **201**.

Finally, call the `fetchCustomerDetails` GET API with the same mobile number. No token. You get **200** with all the data.

```mermaid
flowchart LR
    R["Request to<br/>gateway 8072"] --> M{"GET?"}
    M -->|"yes"| O["200, open"]
    M -->|"no"| V{"valid token?"}
    V -->|"no"| U["401"]
    V -->|"yes"| H{"has role?"}
    H -->|"no"| X["403"]
    H -->|"yes"| S["201, forwarded"]

    classDef req fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef chk fill:#D97706,stroke:#D97706,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef bad fill:#DC2626,stroke:#DC2626,color:#fff
    class R req
    class M,V,H chk
    class O,S ok
    class U,X bad
```

> 💡 Real projects have more complex rules. The approach stays the same: roles in the auth server, rules in the resource server.

This ends the client credentials grant flow. The next note covers the authorization code grant, where an end user logs in.

---

## 10. ⚖️ Course vs Repo

| Topic | Course (lectures) | This repo |
|---|---|---|
| Resource server starter | `spring-boot-starter-oauth2-resource-server` (the Boot 3 name) | `spring-boot-starter-security-oauth2-resource-server` (Boot 4.2) |
| Gateway path | `/<course-bank>/accounts/**` | `/peoplebank/accounts/**` (also cards, loans) |
| Keycloak client | the course's own call-center client name | `peoplebank-callcenter-cc` |
| Role names | lower case in the lecture (`accounts`, `cards`, `loans`) | upper case: `ACCOUNTS`, `CARDS`, `LOANS` (Keycloak and `hasRole`) |
| Role converter | `(Map<String, Object>) source.getClaims().get("realm_access")`, then `(List<String>) realmAccess.get("roles")`, then `collect(...)` | `getClaimAsMap("realm_access")` and `instanceof List<?> roles`. A token without roles gives an empty list. No unchecked casts |
| Postman folder | `gatewayserver_security` | `Gateway Server - Security` (plus a `Keycloak` folder for the raw token call) |
| Postman credentials | global variables for client ID and secret | collection variables `cc-client-id` and `cc-client-secret` (secret empty, paste from Keycloak) |
| Token name in Postman | `clientcredentials_accesstoken` | `client_credentials_token` |
| Mobile numbers | different numbers per demo | `1234567890` in the collection |

> 💡 **Why the converter change matters.** In the course code, a token with `realm_access` but no `roles` key gives a `NullPointerException` (`null.stream()`). The repo version returns an empty list instead. The request then gets 403, not a 500 error.

---

## 11. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Dependencies | `spring-boot-starter-security`, `spring-boot-starter-security-oauth2-resource-server`, `spring-security-oauth2-jose` |
| Reactive security | `@EnableWebFluxSecurity` + `SecurityWebFilterChain` + `ServerHttpSecurity` (the gateway runs on WebFlux) |
| Open reads | `pathMatchers(HttpMethod.GET).permitAll()` — first rule, so GET wins |
| Path rules | `/peoplebank/accounts/**` → `hasRole("ACCOUNTS")`, same for `CARDS` and `LOANS` |
| CSRF | Off. No browser, no cookies; every call sends a bearer token |
| Public keys | `spring.security.oauth2.resourceserver.jwt.jwk-set-uri` → Keycloak `.../protocol/openid-connect/certs` (the `jwks_uri`) |
| Key split | Keycloak signs with the private key. The gateway checks with the public key and cannot create tokens |
| Postman | OAuth 2.0 auth tab: Get New Access Token → Use Token. Credentials in the body |
| Keycloak roles | Realm roles `ACCOUNTS`, `CARDS`, `LOANS`, assigned under **Service account roles** |
| Token shape | `realm_access.roles` holds the roles |
| Converter | `KeycloakRoleConverter`: reads `realm_access.roles`, adds `ROLE_`, returns `SimpleGrantedAuthority` objects |
| Wiring | `JwtAuthenticationConverter` + `ReactiveJwtAuthenticationConverterAdapter` → `jwt.jwtAuthenticationConverter(...)` |
| Status codes | No token → 401. Token without the role → 403. Right role → 201. GET → 200 with no token |

> 🎯 **Interview Tip:** "Our gateway is the OAuth2 resource server. It gets Keycloak's public keys from the JWK set URI and checks each JWT's signature and expiry. GET calls are open. Every other call needs a role per service, like `hasRole("ACCOUNTS")`. Keycloak puts realm roles under `realm_access.roles`, which Spring does not read by default. So a small converter adds the `ROLE_` prefix and returns `GrantedAuthority` objects. A reactive adapter plugs it into WebFlux. No token gives 401. A valid token without the role gives 403."
