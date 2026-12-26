# Loans and Cards Microservices Development Task Document

> [!NOTE]
> **This is a TASK document.** It lists *what* to build, phase by phase, as a checklist. Try to build it yourself first.  
> The step-by-step process (*how* to build it, with code) is in [05 — Cards and Loans Microservices](05_Cards_and_Loans_Microservices.md).

**Project Overview:**

Build two Spring Boot microservices, `Loans Microservice` and `Cards Microservice`. Each one supports full CRUD operations (create, fetch, update, delete) on its own data. Both follow the same standards as the Accounts microservice: DTO pattern, validation, global exception handling, auditing and OpenAPI documentation. Each one uses its own H2 in-memory database.

The two services have the same structure. So each phase below lists the steps once, and a table shows what is different for Loans and Cards.

| | Loans | Cards |
|---|---|---|
| Port | `8090` | `9000` |
| Artifact / package | `loans` / `com.knowprogram.loans` | `cards` / `com.knowprogram.cards` |
| Table | `loans` | `cards` |
| Entity / repository | `Loans` / `LoansRepository` | `Cards` / `CardsRepository` |
| DTO | `LoansDto` | `CardsDto` |
| Service / controller | `LoansService` / `LoansController` | `CardsService` / `CardsController` |
| "Already exists" exception | `LoanAlreadyExistException` | `CardAlreadyExistsException` |

---

## Phase 1: Project Initialization

### Task 1.1: Set Up Projects Using Spring Initializr

Create **two** projects at [https://start.spring.io](https://start.spring.io), one for each service.

* Project settings (same for both):

  * Language: Java
  * Build Tool: Maven
  * Spring Boot Version: 4.2.0 (or a newer 4.x)
  * Group: `com.knowprogram`
  * Packaging: Jar
  * Java Version: 25
* Settings that differ:

  | Setting | Loans | Cards |
  |---|---|---|
  | Artifact / Name | `loans` | `cards` |
  | Description | `Loans Microservice` | `Cards Microservice` |
  | Package Name | `com.knowprogram.loans` | `com.knowprogram.cards` |

* Dependencies (same for both):

  * Spring Web
  * Spring Data JPA
  * H2 Database
  * Spring Boot DevTools
  * Spring Boot Actuator
  * Lombok
  * Validation
  * SpringDoc OpenAPI

### Expected Outcome

* Both projects build successfully with `mvn clean install`
* Both open in IntelliJ IDEA (or another IDE with Maven support)

---

## Phase 2: H2 Configuration and Schema

### Task 2.1: Configure application.yml

* Set the server port: `8090` for Loans, `9000` for Cards
* Set up the H2 datasource URL, credentials and console
* Configure the JPA properties

### Task 2.2: Define schema.sql

* Create `schema.sql` inside `src/main/resources` of each project
* Both tables have the same four audit columns (`created_at`, `created_by`, `updated_at`, `updated_by`)

**Loans:**

```sql
CREATE TABLE IF NOT EXISTS loans (
  loan_id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  mobile_number VARCHAR(15) NOT NULL,
  loan_number VARCHAR(100) NOT NULL,
  loan_type VARCHAR(100) NOT NULL,
  total_loan INT NOT NULL,
  amount_paid INT NOT NULL,
  outstanding_amount INT NOT NULL,
  created_at DATE NOT NULL,
  created_by VARCHAR(20) NOT NULL,
  updated_at DATE DEFAULT NULL,
  updated_by VARCHAR(20) DEFAULT NULL
);
```

**Cards:**

```sql
CREATE TABLE IF NOT EXISTS cards (
  card_id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  mobile_number VARCHAR(15) NOT NULL,
  card_number VARCHAR(100) NOT NULL,
  card_type VARCHAR(100) NOT NULL,
  total_limit INT NOT NULL,
  amount_used INT NOT NULL,
  available_amount INT NOT NULL,
  created_at DATE NOT NULL,
  created_by VARCHAR(20) NOT NULL,
  updated_at DATE DEFAULT NULL,
  updated_by VARCHAR(20) DEFAULT NULL
);
```

> ⚠️ Don't quote the table or column names (with `"..."` or backticks). H2 keeps quoted names in lowercase, while Hibernate looks for uppercase names. You then get two copies of each table.

### Expected Outcome

* H2 console accessible at `/h2-console` for each service
* `loans` and `cards` tables created at startup

---

## Phase 3: Entity and Repository Layer

### Task 3.1: Create BaseEntity Class

* A `@MappedSuperclass` with the audit fields:

  * createdAt
  * createdBy
  * updatedAt
  * updatedBy
* Annotated for JPA auditing (same class in both services)

### Task 3.2: Create the Entity

Each entity extends `BaseEntity`.

| Loans (`Loans`) | Cards (`Cards`) |
|---|---|
| loanId (primary key) | cardId (primary key) |
| mobileNumber | mobileNumber |
| loanNumber | cardNumber |
| loanType | cardType |
| totalLoan | totalLimit |
| amountPaid | amountUsed |
| outstandingAmount | availableAmount |

### Task 3.3: Create the Repository

* `LoansRepository extends JpaRepository<Loans, Long>`, with `findByMobileNumber` and `findByLoanNumber`
* `CardsRepository extends JpaRepository<Cards, Long>`, with `findByMobileNumber` and `findByCardNumber`

### Expected Outcome

* Entities mapped correctly to their tables
* Repositories give the needed access methods

---

## Phase 4: DTO Layer

### Task 4.1: Create the DTO

| `LoansDto` | `CardsDto` |
|---|---|
| mobileNumber | mobileNumber |
| loanNumber | cardNumber |
| loanType | cardType |
| totalLoan | totalLimit |
| amountPaid | amountUsed |
| outstandingAmount | availableAmount |

* Use validation annotations such as `@NotEmpty`, `@Pattern`, `@Positive` and `@PositiveOrZero`

### Task 4.2: Create ResponseDto and ErrorResponseDto

* Standard response structure for success and error outputs (same in both services)

### Expected Outcome

* DTOs do not expose internal fields like `loanId` or `cardId`
* DTOs are used in controller request and response bodies

---

## Phase 5: Service and Controller Layer

### Task 5.1: Create the Service

* Create one `@Service` class per microservice: `LoansService` and `CardsService`. **No `ILoanService` / `ICardsService` interface** (single implementation; see [the Q&A file](https://github.com/vikas9dev/microservices/blob/main/doc/17_Q%26A/01_Building_MS_QnA.md)).
* Public methods for create, fetch, update and delete.
* Logic:

  | Step | Loans | Cards |
  |---|---|---|
  | Create | Throw `LoanAlreadyExistException` if a loan exists for the mobile number | Throw `CardAlreadyExistsException` if a card exists for the mobile number |
  | Generate number | 12-digit loan number | 12-digit card number |
  | Defaults | Loan type and total loan limit from constants | Card type and total limit (for example 100000) from constants |
  | Update | Find by mobile number, copy DTO values, save | Find by card number, copy DTO values, save |
  | Delete | Delete by mobile number | Delete by mobile number |

### Task 5.2: Create the Controller

* Base path: `/api`
* Same endpoints in both services:

  * `POST /create?mobileNumber=`
  * `GET /fetch?mobileNumber=`
  * `PUT /update`
  * `DELETE /delete?mobileNumber=`

### Expected Outcome

* All endpoints accessible and working
* Validation errors returned for bad input
* Test all endpoints with Postman or Swagger UI

---

## Phase 6: Exception Handling

### Task 6.1: Define Custom Exceptions

* `ResourceNotFoundException` (both)
* `LoanAlreadyExistException` (Loans) and `CardAlreadyExistsException` (Cards)

### Task 6.2: Global Exception Handler

* Implement a `GlobalExceptionHandler` in each service
* Return structured error responses with the right status codes and messages

### Expected Outcome

* The same error structure across all APIs
* Correct status codes and messages

---

## Phase 7: Validation

### Task 7.1: Add Validation to DTO Fields

* Use annotations like `@NotEmpty`, `@Pattern`, `@Positive` and `@PositiveOrZero`

### Task 7.2: Enable Validation in the Controller

* Use `@Validated` at class level and `@Valid` on request bodies

### Expected Outcome

* Invalid input is blocked
* Clear error messages returned to clients

---

## Phase 8: Auditing

### Task 8.1: Enable JPA Auditing

* Annotate the main class with `@EnableJpaAuditing`
* Create an `AuditorAware` bean that returns a fixed name: `LOANS_MS` for Loans, `CARDS_MS` for Cards
* Annotate the `BaseEntity` fields

### Expected Outcome

* Audit fields filled automatically
* No manual setting of timestamps or authors in the services

---

## Phase 9: API Documentation

### Task 9.1: Integrate SpringDoc OpenAPI

* Add the SpringDoc dependency

### Task 9.2: Annotate DTOs and Controllers

* Use `@Schema`, `@Tag`, `@Operation`, `@ApiResponse` and similar annotations

### Expected Outcome

* Swagger UI available at `/swagger-ui/index.html` for each service
* All endpoints visible and testable from the UI

---

## Final Deliverables

* Two complete, working microservices (Loans and Cards), each with:

  * Clean architecture and consistent DTO usage
  * CRUD support
  * Validation and exception handling
  * JPA auditing
  * OpenAPI documentation
* All features tested with Postman and/or Swagger UI

---
