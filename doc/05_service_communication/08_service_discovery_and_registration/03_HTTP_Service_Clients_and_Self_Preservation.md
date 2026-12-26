# HTTP Service Clients and Self-Preservation

> [!NOTE]
> 📖 **CONCEPT + PROCESS** — accounts calls loans and cards by their Eureka names with Spring HTTP service clients, and Eureka keeps its registry safe during network problems.  
> ⬅️ Previous: [Eureka Server and Clients](02_Eureka_Server_and_Clients.md)  
> ➡️ Next: [Eureka with Docker Compose](04_Eureka_with_Docker_Compose.md)

> 📝 Revision questions for this chapter: [07_Service_Discovery_QnA.md](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/07_Service_Discovery_QnA.md)

## Contents

1. [The Goal: One API From Three Services](#1--the-goal-one-api-from-three-services)
2. [HTTP Service Clients vs OpenFeign](#2--http-service-clients-vs-openfeign)
3. [Add the Dependencies and Turn the Clients On](#3--add-the-dependencies-and-turn-the-clients-on)
4. [Write the Client Interfaces](#4--write-the-client-interfaces)
5. [The Combined DTO and the Mapper](#5--the-combined-dto-and-the-mapper)
6. [The Service Layer](#6--the-service-layer)
7. [The Controller](#7--the-controller)
8. [Run and Test](#8--run-and-test)
9. [How the Client Finds an Instance](#9--how-the-client-finds-an-instance)
10. [Eureka Self-Preservation Mode](#10--eureka-self-preservation-mode)
11. [Self-Preservation Properties and the Warning](#11--self-preservation-properties-and-the-warning)
12. [Key Takeaways](#12--key-takeaways)

---

## 1. 🎯 The Goal: One API From Three Services

All services now register with Eureka. Now we use Eureka for its real job: **one service finds and calls another**.

We build one new REST API in **accounts**. It takes a mobile number and returns everything about that customer:

| Part of the answer | Comes from | How |
|---|---|---|
| Name, email, mobile number | accounts (`customer` table) | Local database |
| Account details | accounts (`accounts` table) | Local database |
| Loan details | **loans** service | HTTP call |
| Card details | **cards** service | HTTP call |

accounts does not store loan or card data. So it must call loans and cards **inside the network**.

The important rule: accounts uses **no host name and no port** for loans or cards. It only knows their logical names, `loans` and `cards`. Eureka knows where they run.

Three parts work together:

| Part | Job |
|---|---|
| **Eureka client** | Gets the list of registered instances from the Eureka server |
| **Spring Cloud LoadBalancer** | Picks one instance from that list |
| **HTTP service client** | Builds the HTTP call from a Java interface |

> 💡 This is **client-side** service discovery. accounts itself asks "where is loans?" and picks the instance. No load balancer sits in the middle.

---

## 2. 🧩 HTTP Service Clients vs OpenFeign

The repo (like the course) uses Spring **HTTP service clients**. The `@HttpExchange` interfaces exist since Spring Framework 6. Spring Framework 7 and Spring Boot 4 add the easy setup: `@ImportHttpServices` and the base URL in YAML. The repo runs Spring Boot **4.2.0** with Spring Cloud **2026.0.0**.

The idea is simple:

1. You write only an **interface**.
2. Spring creates the implementation at runtime.
3. A service name (not a real host and port) tells it which service to call.

> 💡 Spring Data JPA works the same way. You declare `findByMobileNumber(...)` in a repository interface and never write the query. An HTTP service client does this for REST calls instead of database queries.

Older guides use **Spring Cloud OpenFeign** for the same job. Both use an interface, a service name and Spring Cloud LoadBalancer. The table shows where they differ:

| | HTTP service clients (this repo) | OpenFeign (older approach) |
|---|---|---|
| Comes from | Spring Framework (`@HttpExchange` since 6, `@ImportHttpServices` since 7) + Spring Boot 4 | Spring Cloud |
| Dependency | `spring-boot-starter-restclient` + `spring-cloud-starter-loadbalancer` | `spring-cloud-starter-openfeign` |
| Turn on | `@ImportHttpServices(group = "loans", types = LoansClient.class)` per group | `@EnableFeignClients` on the main class |
| Interface annotation | `@HttpExchange("/api")` | `@FeignClient("loans")` |
| Method annotation | `@GetExchange("/fetch")` | `@GetMapping("/api/fetch")` |
| Where the service name goes | In YAML: `spring.http.serviceclient.loans.base-url: lb://loans` | In the `@FeignClient` annotation |
| Error on a 4xx answer | `HttpClientErrorException` (for example `NotFound`) | `FeignException` |

The rest of this note shows the repo's HTTP service client code.

---

## 3. 📦 Add the Dependencies and Turn the Clients On

All changes are in the **accounts** service only. loans and cards do not change, because only accounts calls the others.

### Step 1 — Dependencies

In `accounts/pom.xml`, next to the Eureka client from the previous note:

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-netflix-eureka-client</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-restclient</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-loadbalancer</artifactId>
</dependency>
```

| Dependency | Why |
|---|---|
| `spring-boot-starter-restclient` | `RestClient` and the HTTP service client setup (`@ImportHttpServices`) |
| `spring-cloud-starter-loadbalancer` | Reads `lb://` base URLs and picks one instance |
| `spring-cloud-starter-netflix-eureka-client` | Gives LoadBalancer the list of instances from Eureka |

No version is needed. The Spring Boot parent (`4.2.0`) and the Spring Cloud BOM (`2026.0.0`) in `dependencyManagement` set them.

> 💡 In this setup, the Eureka client gives LoadBalancer its list of instances. Without it, `lb://loans` finds no instance.

### Step 2 — Register the clients

```java
@ImportHttpServices(group = "loans", types = LoansClient.class)
@ImportHttpServices(group = "cards", types = CardsClient.class)
```

Add one `@ImportHttpServices` per **group** to `AccountsApplication`. Spring then creates a bean for each listed interface.

```java
@SpringBootApplication
@ImportHttpServices(group = "loans", types = LoansClient.class)
@ImportHttpServices(group = "cards", types = CardsClient.class)
@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")
@OpenAPIDefinition(
    // ... unchanged
)
public class AccountsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AccountsApplication.class, args);
    }

}
```

The import is `org.springframework.web.service.registry.ImportHttpServices`.

### Step 3 — Give each group a base URL

In the accounts `application.yml`, under `spring:`:

```yaml
  http:
    serviceclient:
      loans:
        base-url: lb://loans
      cards:
        base-url: lb://cards
```

- The key under `serviceclient` (`loans`, `cards`) is the **group name** from `@ImportHttpServices`.
- `lb://loans` means "ask Spring Cloud LoadBalancer for an instance of `loans`". LoadBalancer gets the instances from the Eureka registry.
- So the service name lives in **YAML**, not in an annotation.

> ⚠️ A plain `http://host:port` here would skip Eureka and LoadBalancer completely. Keep the `lb://` prefix.

---

## 4. 📝 Write the Client Interfaces

Create a package `com.knowprogram.accounts.service.client` with two interfaces.

### `LoansClient`

```java
package com.knowprogram.accounts.service.client;

import com.knowprogram.accounts.dto.LoansDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange("/api")
public interface LoansClient {

    @GetExchange(value = "/fetch", accept = "application/json")
    ResponseEntity<LoansDto> fetchLoanDetails(@RequestParam String mobileNumber);
}
```

### `CardsClient`

```java
package com.knowprogram.accounts.service.client;

import com.knowprogram.accounts.dto.CardsDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange("/api")
public interface CardsClient {

    @GetExchange(value = "/fetch", accept = "application/json")
    ResponseEntity<CardsDto> fetchCardDetails(@RequestParam String mobileNumber);
}
```

### What must match

The interface method describes the **remote** API. Compare it with the real controller in the target service:

| Item | In `LoansClient` (+ YAML) | In `LoansController` (loans) | Must match? |
|---|---|---|---|
| Service name | `base-url: lb://loans` | `spring.application.name: loans` | ✅ Yes |
| HTTP method | `@GetExchange` | `@GetMapping` | ✅ Yes |
| Path | `@HttpExchange("/api")` + `@GetExchange("/fetch")` | `@RequestMapping("/api")` + `@GetMapping("/fetch")` | ✅ Yes (full path `/api/fetch`) |
| Parameter | `@RequestParam String mobileNumber` | `@RequestParam String mobileNumber` | ✅ Yes (same name) |
| Return type | `ResponseEntity<LoansDto>` | `ResponseEntity<LoansDto>` | ✅ Same JSON shape |
| Method name | `fetchLoanDetails` | `fetchLoanDetails` | ❌️ No, any name works |
| Validation (`@Pattern`) | not repeated | on the controller | ❌️ No |

> ⚠️ The host in `lb://loans` is the **Eureka application name**. It must be equal to `spring.application.name` of the loans service. A typo here gives a "No instances available" error at runtime, not at startup.

> 💡 The class-level `@HttpExchange("/api")` and the method-level `@GetExchange("/fetch")` join into `/api/fetch`. This mirrors the loans controller.

> 💡 `accept = "application/json"` sets the `Accept` header of the outgoing request. It asks loans to answer with JSON.

### Copy the DTOs

`LoansDto` and `CardsDto` live in the loans and cards services. accounts cannot see them. So copy both classes into `com.knowprogram.accounts.dto`. Jackson maps the JSON fields by name, so the field names must stay the same.

| DTO in accounts | Fields |
|---|---|
| `LoansDto` | `mobileNumber`, `loanNumber`, `loanType`, `totalLoan`, `amountPaid`, `outstandingAmount` |
| `CardsDto` | `mobileNumber`, `cardNumber`, `cardType`, `totalLimit`, `amountUsed`, `availableAmount` |

> 💡 Each service keeps its own copy of the DTO. This is normal in microservices. A shared JAR would couple the services: one change would force all of them to rebuild together.

---

## 5. 🧱 The Combined DTO and the Mapper

We need one DTO that holds the full answer. The repo names it `CustomerAllDetailsDto`. The course calls it `CustomerDetailsDto`, but the repo already has a `CustomerDetailsDTO` with flat account fields, so the new class has a different name.

```java
@Schema(name = "CustomerAllDetailsDto", description = "Schema to hold Customer, Account, Cards and Loans information")
@Data
public class CustomerAllDetailsDto {
    @Schema(description = "Name of the customer", example = "John Doe")
    @NotEmpty(message = "Name should not be null or empty")
    @Size(min = 5, max = 30, message = "The length of the customer name should be between 5 and 30 characters")
    private String name;

    @Schema(description = "Email of the customer", example = "iR4E7@example.com")
    @NotEmpty(message = "Email should not be null or empty")
    @Email(message = "Invalid email address")
    private String email;

    @Schema(description = "Mobile Number of the customer", example = "1234567890")
    @Pattern(regexp = "(^$|[0-9]{10})", message = "Mobile Number must be 10 digits")
    private String mobileNumber;

    @Schema(description = "Account Details of the customer")
    private AccountDTO accountDTO;
    @Schema(description = "Loans Details of the customer")
    private LoansDto loansDto;
    @Schema(description = "Cards Details of the customer")
    private CardsDto cardsDto;
}
```

The first three fields are the customer's personal details. The last three are **nested objects**: the existing `AccountDTO`, plus the two copied DTOs.

Add one method to `CustomerMapper`. It copies the personal details from the `Customer` entity into the new DTO:

```java
public static CustomerAllDetailsDto mapToCustomerAllDetailsDto(Customer customer, CustomerAllDetailsDto customerAllDetailsDto) {
    customerAllDetailsDto.setName(customer.getName());
    customerAllDetailsDto.setEmail(customer.getEmail());
    customerAllDetailsDto.setMobileNumber(customer.getMobileNumber());
    return customerAllDetailsDto;
}
```

---

## 6. ⚙️ The Service Layer

The controller only handles HTTP. The business logic goes into a service.

### Interface

```java
package com.knowprogram.accounts.service;

import com.knowprogram.accounts.dto.CustomerAllDetailsDto;

public interface ICustomerService {
    CustomerAllDetailsDto fetchCustomerDetails(String mobileNumber);
}
```

### Implementation

```java
@Service
@AllArgsConstructor
public class CustomerServiceImpl implements ICustomerService {
    private AccountRepository accountRepository;
    private CustomerRepository customerRepository;
    private LoansClient loansClient;
    private CardsClient cardsClient;

    @Override
    public CustomerAllDetailsDto fetchCustomerDetails(String mobileNumber) {
        Customer customer =
                customerRepository.findByMobileNumber(mobileNumber).orElseThrow(() -> new ResourceNotFoundException(
                        "Customer", "mobileNumber", mobileNumber));
        Account account =
                accountRepository.findByCustomerId(customer.getCustomerId()).orElseThrow(() -> new ResourceNotFoundException("Account", "customerId", String.valueOf(customer.getCustomerId())));
        CustomerAllDetailsDto customerAllDetailsDto = CustomerMapper.mapToCustomerAllDetailsDto(customer,
                new CustomerAllDetailsDto());
        customerAllDetailsDto.setAccountDTO(AccountMapper.mapToAccountDTO(account, new AccountDTO()));

        ResponseEntity<LoansDto> loansDtoResponseEntity = loansClient.fetchLoanDetails(mobileNumber);
        if (loansDtoResponseEntity.getBody() != null)
            customerAllDetailsDto.setLoansDto(loansDtoResponseEntity.getBody());

        ResponseEntity<CardsDto> cardsDtoResponseEntity = cardsClient.fetchCardDetails(mobileNumber);
        if (cardsDtoResponseEntity.getBody() != null)
            customerAllDetailsDto.setCardsDto(cardsDtoResponseEntity.getBody());

        return customerAllDetailsDto;
    }
}
```

`@AllArgsConstructor` (Lombok) creates a constructor with all four fields. Spring injects the beans through it. The two clients are only interfaces, but Spring created a bean for each one at startup.

What the method does, step by step:

1. Find the `Customer` by mobile number. If none → `ResourceNotFoundException` (404).
2. Find the `Account` by customer id. If none → `ResourceNotFoundException` (404).
3. Copy the personal details into a new `CustomerAllDetailsDto`.
4. Map the account into an `AccountDTO` and set it.
5. Call `loansClient.fetchLoanDetails(...)`. This looks like a normal method call. In fact the client sends `GET /api/fetch?mobileNumber=...` to one loans instance.
6. Take the body of the `ResponseEntity` and set it as `loansDto`.
7. Do the same for cards.
8. Return the full DTO.

> ⚠️ The `getBody() != null` check does **not** cover a missing loan. If loans has no loan for this number, it returns **404**. The client then throws `HttpClientErrorException.NotFound`. The accounts `GlobalExceptionHandler` catches it with its generic `Exception` handler, so the whole API returns **500**. The same happens if loans or cards is down. The repo does not handle this case yet. So test with a customer that has a loan **and** a card.

---

## 7. 🌐 The Controller

A new controller in `com.knowprogram.accounts.controller`:

```java
@Tag(name = "CRUD REST APIs for Customers", description =
        "CRUD REST APIs for PeopleBank to fetch customer details")
@RestController
@RequestMapping("/api")
@Validated
@AllArgsConstructor
public class CustomerController {

    private ICustomerService customerService;

    @Operation(summary = "Fetch Customer Details REST API", description = "REST API to fetch Customer All details")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "HTTP Status 200 - OK"),
            @ApiResponse(responseCode = "500", description = "HTTP Status 500 - Internal Server Error", content =
            @Content(schema = @Schema(implementation = ErrorResponseDTO.class)))})
    @GetMapping("/fetchCustomerDetails")
    public ResponseEntity<CustomerAllDetailsDto> fetchCustomerDetails(@RequestParam @Pattern(regexp = "(^$|[0-9]{10})", message
            = "Mobile Number must be 10 digits") String mobileNumber) {
        CustomerAllDetailsDto customerAllDetailsDto = customerService.fetchCustomerDetails(mobileNumber);
        return ResponseEntity.status(HttpStatus.OK).body(customerAllDetailsDto);
    }

}
```

| Part | Purpose |
|---|---|
| `@RequestMapping("/api")` + `@GetMapping("/fetchCustomerDetails")` | The path: `GET /api/fetchCustomerDetails` |
| `@Validated` + `@Pattern` | Rejects a mobile number that is not 10 digits (400) |
| `@Tag`, `@Operation`, `@ApiResponses` | OpenAPI docs in Swagger UI |
| `customerService.fetchCustomerDetails(...)` | All logic is in the service layer |

---

## 8. ▶️ Run and Test

### Start order

| # | What | Port | Why this order |
|---|---|---|---|
| 1 | configserver | 8071 | Everyone reads config from it |
| 2 | eurekaserver | 8070 | Services register with it |
| 3 | accounts, loans, cards | 8080 / 8090 / 9000 | Any order |

Open `http://localhost:8070` and check that **ACCOUNTS**, **LOANS** and **CARDS** are all in the instance list.

### Create data with one mobile number

Like the course, the repo runs on **H2** in memory here. Part 04 used MySQL ([MySQL notes](../../04_mysql_database/07_mysql_database/01_MySQL_Containers_and_Code_Changes.md)), but from part 05 the repo goes back to H2 to keep RAM low. So the data is lost on every restart. Each service has its own database. After each restart, create the data again with the Postman collection `Microservices.postman_collection.json`:

| Postman request | Call |
|---|---|
| Accounts → Create Customer | `POST {{accounts}}/api/create` with JSON `name`, `email`, `mobileNumber` |
| Loans → Post data | `POST {{loans}}/api/create?mobileNumber=1234567890` |
| Cards → Post data | `POST {{cards}}/api/create?mobileNumber=1234567890` |

Use the **same** mobile number in all three.

### Call the new API

The Postman collection has **no** request for this API yet. Add one under Accounts, or use curl:

```bash
curl "http://localhost:8080/api/fetchCustomerDetails?mobileNumber=1234567890"
```

Expected answer (`200`), shortened (`...` marks values left out):

```text
{
    "name": "Hari Om",
    "email": "test1@gmail.com",
    "mobileNumber": "1234567890",
    "accountDTO": { "accountNumber": ..., "accountType": "Savings", "branchAddress": "..." },
    "loansDto": { "loanNumber": "...", "loanType": "Home Loan", "totalLoan": 100000, ... },
    "cardsDto": { "cardNumber": "...", "cardType": "Credit Card", "totalLimit": 100000, ... }
}
```

The exact values depend on what the create APIs stored.

> 💡 Look at what accounts did **not** contain: no `localhost:8090`, no `localhost:9000`. It knew only the names `loans` and `cards`.

> ⚠️ Right after startup, the call can fail with "No instances available for loans". accounts has not yet refreshed its copy of the Eureka registry. It does this every 30 seconds. Wait a little and call again.

---

## 9. 🔍 How the Client Finds an Instance

When `loansClient.fetchLoanDetails(...)` runs, this happens:

```mermaid
flowchart LR
    A["accounts<br/>CustomerServiceImpl"]:::app --> F["HTTP service client<br/>proxy for lb://loans"]:::client
    F --> L["Spring Cloud<br/>LoadBalancer"]:::lb
    L --> C["Local registry copy<br/>(Eureka client)"]:::cache
    C -. "refresh every 30 s" .-> E["Eureka server<br/>:8070"]:::eureka
    L --> I1["loans instance 1"]:::svc
    L -. "next call" .-> I2["loans instance 2"]:::svc

    classDef app fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef client fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef lb fill:#D97706,stroke:#D97706,color:#fff
    classDef cache fill:#0891B2,stroke:#0891B2,color:#fff
    classDef eureka fill:#059669,stroke:#059669,color:#fff
    classDef svc fill:#DC2626,stroke:#DC2626,color:#fff
```

1. The client proxy reads the group's base URL: `lb://loans`. It has no real host or port.
2. The `lb://` prefix sends the request to **Spring Cloud LoadBalancer** with the name `loans`.
3. LoadBalancer asks the **Eureka client** for the instances of `loans`.
4. The Eureka client answers from its **local copy** of the registry. It does not call the Eureka server on every request. It refreshes the copy in the background, every **30 seconds** by default (`eureka.client.registry-fetch-interval-seconds`).
5. LoadBalancer picks **one** instance. The default rule is **round robin**: call 1 → instance 1, call 2 → instance 2, and so on.
6. The client sends the HTTP request to that instance's IP and port, and turns the JSON answer into `LoansDto`.

| What you write | What Spring does for you |
|---|---|
| An interface with `@HttpExchange("/api")`, listed in `@ImportHttpServices` | Creates the implementation bean |
| `@GetExchange("/fetch")` + `@RequestParam` | Builds the URL and query string |
| Return type `ResponseEntity<LoansDto>` | Turns the JSON body into a Java object |
| `base-url: lb://loans` in YAML | Looks up instances in Eureka and picks one |

> 💡 Because of the local copy, a new instance can take up to about 30 seconds (plus its own registration time) before accounts starts to call it. The same delay causes the "No instances available" error right after startup. A stopped instance can also stay in the copy for a short time. This is why the earlier note made services **de-register** on a clean shutdown.

---

## 10. 🧘 Eureka Self-Preservation Mode

You may see a red warning on the Eureka dashboard. It comes from a safety feature called **self-preservation**.

### Normal behaviour

- Each instance sends a **heartbeat** (a "renewal") every 30 seconds.
- If Eureka gets no heartbeat from an instance for **90 seconds**, it treats the instance as dead.
- A background task then **evicts** (removes) it from the registry. Other services can no longer find it.

This keeps the registry clean: only live instances are in it.

### The problem: a network glitch

Now imagine a network problem between Eureka and the services for 5 minutes. The services are fine. Only the heartbeats do not arrive.

Without protection, Eureka would evict **every** instance. The registry would be empty. Every client call would then fail with "no instances available", even though all services are still running.

### The fix: stop evicting

Eureka watches the **total** number of heartbeats it receives:

| Heartbeats received | What Eureka thinks | What it does |
|---|---|---|
| A few missing | Those instances are probably dead | Evicts them (normal mode) |
| Many missing at once | Probably a network problem, not crashes | **Self-preservation:** evicts nothing |

In self-preservation mode:

- Eureka **keeps** all instances in the registry, even without heartbeats.
- It keeps serving that list to clients. The problem may only be between Eureka and the services, so the services may still reach each other.
- It leaves the mode by itself when the heartbeats go back above the threshold.

### How the threshold is calculated

1. Eureka counts the **expected** heartbeats per minute. With a 30-second interval, each instance sends 2 per minute.
2. The **threshold** is 85% of that (`renewal-percent-threshold = 0.85`).
3. If the heartbeats received in the last minute are **below** the threshold, Eureka enters self-preservation.
4. It recalculates the expected number every **15 minutes**, because instances come and go.

**Example:** 5 loans instances are registered.

| | Value |
|---|---|
| Expected heartbeats per minute | 5 × 2 = **10** |
| Threshold (85%) | **8.5** |
| 2 instances lose network | 3 × 2 = **6** per minute |
| 6 < 8.5 | **Self-preservation on.** No instance is evicted |

```mermaid
flowchart TD
    T["Eviction task<br/>(every 60 s)"]:::task --> Q{"Heartbeats last minute<br/>≥ 85% of expected?"}:::check
    Q -- "Yes" --> N["Normal mode<br/>evict instances silent for 90 s"]:::ok
    Q -- "No" --> S["Self-preservation<br/>evict nothing"]:::safe

    classDef task fill:#3B82F6,stroke:#3B82F6,color:#fff
    classDef check fill:#7C3AED,stroke:#7C3AED,color:#fff
    classDef ok fill:#059669,stroke:#059669,color:#fff
    classDef safe fill:#D97706,stroke:#D97706,color:#fff
```

> 💡 Self-preservation chooses **availability** over **accuracy**. A list with a few dead instances is better than an empty list. Clients can still retry another instance.

---

## 11. ⚙️ Self-Preservation Properties and the Warning

### The properties

| Property | Set on | Default | Meaning |
|---|---|---|---|
| `eureka.instance.lease-renewal-interval-in-seconds` | Client | `30` | How often an instance sends a heartbeat |
| `eureka.instance.lease-expiration-duration-in-seconds` | Client | `90` | How long Eureka waits without a heartbeat before the instance can be evicted |
| `eureka.server.eviction-interval-timer-in-ms` | Server | `60000` (60 s) | How often the eviction task runs. It skips eviction when self-preservation is on |
| `eureka.server.renewal-percent-threshold` | Server | `0.85` | Share of expected heartbeats needed to stay in normal mode |
| `eureka.server.renewal-threshold-update-interval-ms` | Server | `900000` (15 min) | How often Eureka recalculates the expected heartbeats |
| `eureka.server.enable-self-preservation` | Server | `true` | Turns the feature on or off |

The repo sets **none** of these. `eurekaserver.yml` in the config repo (`https://github.com/vikas9dev/peoplebank-config`) only has the port and the standalone settings. So all defaults apply.

### The warning on the dashboard

```text
EMERGENCY! EUREKA MAY BE INCORRECTLY CLAIMING INSTANCES ARE UP WHEN THEY'RE NOT.
RENEWALS ARE LESSER THAN THRESHOLD AND HENCE THE INSTANCES ARE NOT BEING EXPIRED JUST TO BE SAFE.
```

Read it piece by piece:

| Part of the message | Meaning |
|---|---|
| "may be incorrectly claiming instances are up" | Some instances in this list may be dead |
| "Renewals are lesser than threshold" | Fewer heartbeats than 85% of the expected number arrived |
| "not being expired just to be safe" | So Eureka is in self-preservation and evicts nothing |

You often see it on a laptop. You start and stop services many times, and with only a few instances a small change moves the numbers a lot. It is not an error in your code. When enough heartbeats arrive again, the warning goes away by itself.

### Turning it off

In the Eureka **server** config:

```yaml
eureka:
  server:
    enable-self-preservation: false
```

> ⚠️ Do not turn it off in production. During a network glitch, Eureka would then evict every instance. The registry would be empty, and all service-to-service calls would fail. Some teams turn it off only in local development, so dead instances disappear faster.

---

## 12. 🎯 Key Takeaways

| Topic | Key point |
|---|---|
| Goal | `GET /api/fetchCustomerDetails` on accounts (8080) returns customer, account, loan and card data in one answer |
| Client library | Spring **HTTP service clients** (Spring Boot 4): `@ImportHttpServices` per group, `@HttpExchange` interfaces. OpenFeign is the older way to do the same |
| Client interface | Same HTTP method, full path (`/api` + `/fetch`), parameter name and JSON shape as the target controller. Method name is free |
| Service name | Host in `spring.http.serviceclient.loans.base-url: lb://loans` = target's `spring.application.name` = name in Eureka |
| DTOs | `LoansDto` and `CardsDto` are copied into accounts; `CustomerAllDetailsDto` nests them with `AccountDTO` |
| Layers | `CustomerController` → `ICustomerService` / `CustomerServiceImpl` → repositories + `LoansClient` / `CardsClient` |
| Lookup | Client (`lb://loans`) → LoadBalancer → Eureka client's local copy (refresh every 30 s) → round robin picks one instance |
| Error trap | A 404 makes the client throw `HttpClientErrorException.NotFound`; a down service also throws. accounts answers 500. Not handled yet in the repo |
| Self-preservation | When heartbeats fall below 85% of expected, Eureka stops evicting, to survive network glitches |
| Timers | Heartbeat 30 s, expiry 90 s, eviction task 60 s, threshold recalculation 15 min |
| Dashboard warning | "Renewals are lesser than threshold" = self-preservation is on. Not a bug; it clears by itself |
| Disable | `eureka.server.enable-self-preservation: false` — not for production |

> 🎯 **Interview Tip:** "In accounts I call loans with an HTTP service client: an `@HttpExchange` interface whose base URL is `lb://loans` in YAML. The `lb://` prefix hands the name to Spring Cloud LoadBalancer, which reads the instance list from the Eureka client's local cache and picks one round robin, so no URL is hard-coded. On the server side, Eureka's self-preservation stops evictions when heartbeats drop below 85%, because a mass drop usually means a network problem, not mass crashes."
