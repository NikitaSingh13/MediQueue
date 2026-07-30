# MediQueue Developer Documentation

## Purpose

This document is an internal learning guide for the current MediQueue codebase. It
explains what the code actually implements, how requests move through the system,
where data is stored, and which expected hospital workflows do not exist yet.

This is not a public product description. When this document says that a capability
is missing, that means no implementation for it was found in the current repository.

## 1. System at a Glance

MediQueue is a Java 21, Spring Boot 3.5.5 multi-module Maven project. It uses:

- Spring Cloud Gateway Server Web MVC as the external entry point
- Spring Cloud Netflix Eureka for service discovery
- Spring Data JPA and Hibernate for persistence
- PostgreSQL in normal execution and H2 in tests
- Flyway for database schema migrations
- OpenFeign for synchronous Patient-to-Triage communication
- Spring AI with Groq's OpenAI-compatible API for appointment triage
- MapStruct for DTO/entity mapping
- Jakarta Bean Validation for input validation
- Spring Security's JWT support for gateway token validation
- Lombok for generated constructors, accessors, builders, and logging fields

The Maven reactor contains six modules:

| Module | Purpose | Port |
|---|---|---:|
| `eureka-server` | Service registry | 8761 |
| `api-gateway` | JWT validation and Eureka-based routing | 8080 |
| `patient-service` | Patients and appointments | 8081 |
| `triage-service` | Manual triage, AI assessment, and queue calculation | 8082 |
| `notification-service` | Notification-record CRUD only | 8083 |
| `common` | Small shared Java types; not a running service | none |

## 2. Runtime Architecture

```mermaid
flowchart LR
    Client["Client<br/>Patient / Doctor / Admin token"]
    Gateway["API Gateway :8080<br/>JWT validation + routing"]
    Eureka["Eureka Server :8761<br/>service registry"]
    Patient["Patient Service :8081"]
    Triage["Triage Service :8082"]
    Notification["Notification Service :8083"]
    Groq["Groq API<br/>via Spring AI"]
    PatientDB[("patient_db<br/>patients + appointments")]
    TriageDB[("triage_db<br/>triages")]
    NotificationDB[("notification_db<br/>notifications")]

    Client -->|"Bearer JWT"| Gateway
    Gateway -.->|"discover instances"| Eureka
    Patient -.->|"register/discover"| Eureka
    Triage -.->|"register"| Eureka
    Notification -.->|"register"| Eureka
    Gateway -->|"/patients and /appointments"| Patient
    Gateway -->|"/triages"| Triage
    Gateway -->|"/notifications"| Notification
    Patient -->|"OpenFeign internal assessment"| Triage
    Triage -->|"Spring AI ChatClient"| Groq
    Patient --> PatientDB
    Triage --> TriageDB
    Notification --> NotificationDB
```

### Architectural boundaries

- The gateway is the only code that validates JWTs.
- Downstream services trust `X-User-Id` and `X-User-Role`.
- The services own separate databases.
- There is no distributed transaction.
- There is no asynchronous messaging, Kafka, RabbitMQ, or Redis.
- There is no circuit breaker or fallback.
- Notification Service is not invoked by another service.
- There is no Auth Service, login endpoint, registration endpoint for credentials,
  user repository, or password storage.

## 3. Maven and Module Structure

The root `pom.xml` is an aggregator with packaging `pom`. It centralizes:

- Java 21
- Spring Cloud 2025.0.0 dependency management
- Spring AI 1.1.8 dependency management
- MapStruct 1.6.3
- Maven compiler configuration

Each runnable module has its own Spring Boot application class.

### Why the Common module exists

`common` contains:

- `ApiConstants`: currently exposes the `/api/v1` base-path constant
- `ApiResponse<T>`: a generic success/failure response record

Current controllers do not use `ApiResponse<T>`; they return their response DTOs
directly. The Common module therefore has little runtime impact today.

## 4. Startup and Infrastructure

### Databases

Three PostgreSQL databases are required:

| Database | Owner service | Tables |
|---|---|---|
| `patient_db` | Patient Service | `patients`, `appointments` |
| `triage_db` | Triage Service | `triages` |
| `notification_db` | Notification Service | `notifications` |

Each service runs Flyway before Hibernate validates the schema:

```text
Application starts
  -> DataSource is created
  -> Flyway checks flyway_schema_history
  -> pending SQL migrations run
  -> Hibernate ddl-auto=validate checks entity/table compatibility
  -> application context finishes starting
```

Flyway owns schema evolution. Hibernate does not create or update production tables.

### Recommended startup order

1. PostgreSQL
2. Eureka Server
3. Triage Service
4. Patient Service
5. Notification Service
6. API Gateway

Services can start in a different order, but discovery-dependent operations will
fail until Eureka and the destination service are available.

### Current configuration warning

The current application properties contain plaintext local database credentials,
a gateway secret, and Groq API material. This is convenient for local development
but unsafe for source control or deployment. The Groq credential should be revoked
and rotated if it is real. Future configuration should use environment variables
or a secret manager.

## 5. Eureka Server

### Main class

`EurekaServerApplication`

- `@SpringBootApplication` enables component scanning and Boot auto-configuration.
- `@EnableEurekaServer` turns the process into a service registry.

### Configuration

- Port: 8761
- Does not register with itself
- Does not fetch another registry
- Self-preservation is enabled

### What Eureka does

Eureka stores the network locations of registered service instances. The gateway
and OpenFeign use logical service names such as `patient-service` rather than
hard-coded host/port combinations.

Eureka does not:

- Route requests itself
- Validate JWTs
- Store application data
- Provide load-balancer resilience or a circuit breaker

## 6. API Gateway

### Main class

`ApiGatewayApplication`

- `@SpringBootApplication` starts the gateway application.
- `@EnableDiscoveryClient` enables registration and service discovery.
- The module uses Spring Cloud Gateway Server Web MVC, not the reactive Gateway.

### Routes

| Incoming path | Destination |
|---|---|
| `/api/v1/patients/**` | `lb://patient-service` |
| `/api/v1/appointments/**` | `lb://patient-service` |
| `/api/v1/triages/**` | `lb://triage-service` |
| `/api/v1/notifications/**` | `lb://notification-service` |

`lb://` means Spring Cloud LoadBalancer resolves a registered Eureka instance.

The internal triage path `/internal/v1/triages/**` is not gateway-routed.

### JWT configuration classes

#### `JwtProperties`

Binds properties with prefix `security.jwt`:

- `jwkSetUri`: external identity-provider signing-key endpoint
- `secret`: local HS256 shared secret
- `userIdClaim`: defaults to `sub`
- `roleClaim`: defaults to `role`
- `publicPaths`: paths that bypass token validation

#### `JwtConfiguration`

Creates one `JwtDecoder` bean:

1. If a JWKS URI is configured, use `NimbusJwtDecoder.withJwkSetUri`.
2. Otherwise, if a local secret is configured, require at least 32 UTF-8 bytes
   and build an HS256 decoder.
3. Otherwise, create a decoder that fails when used.

JWKS takes precedence over the local secret.

### Authentication filter

`AuthenticationFilter` extends `OncePerRequestFilter`, so it runs once per incoming
servlet request.

Public paths currently configured:

- `/error`
- `/actuator/health`

All other gateway requests require:

```http
Authorization: Bearer <JWT>
```

Required claims:

```json
{
  "sub": "PAT-000001",
  "role": "PATIENT",
  "iat": 1785350000,
  "exp": 1785353600
}
```

The filter lifecycle is:

```mermaid
flowchart TD
    Request["Incoming request"]
    Public{"Matches public path?"}
    Auth{"Bearer token present?"}
    Decode["JwtDecoder validates token"]
    Claims{"User and role claims present?"}
    Wrap["Wrap request and replace<br/>X-User-Id / X-User-Role"]
    Route["Continue to gateway routing"]
    Reject["401 JSON response"]

    Request --> Public
    Public -->|yes| Route
    Public -->|no| Auth
    Auth -->|no| Reject
    Auth -->|yes| Decode
    Decode -->|invalid / expired / bad signature| Reject
    Decode --> Claims
    Claims -->|missing| Reject
    Claims -->|valid| Wrap
    Wrap --> Route
```

The request wrapper deliberately replaces client-provided `X-User-Id` and
`X-User-Role` headers. This prevents a caller from presenting a valid token while
spoofing another patient's ID through a header.

If `role` is an array, the gateway joins values with commas.

### What gateway security does not do

- It does not issue JWTs.
- It does not authenticate usernames/passwords.
- It does not load users from a database.
- It does not validate issuer or audience explicitly.
- It does not authorize endpoints by role.
- It does not return 403 for a role mismatch because no role rules exist.
- It cannot protect a downstream service if that service port is directly exposed.

### Local token utility

`JwtTokenGenerator` is a test-source utility, not an endpoint. It:

- Reads `JWT_SECRET`
- Requires at least 32 bytes
- Generates HS256 ADMIN, DOCTOR, and PATIENT tokens
- Includes `sub`, `role`, `iat`, and one-hour `exp`

The PATIENT token uses `PAT-000001`; that ID must exist before it can create an
appointment.

## 7. Layered Request Pattern

The three data-owning services generally follow:

```mermaid
flowchart LR
    Controller["Controller<br/>HTTP + validation"]
    Service["Service<br/>business rules + transaction"]
    Mapper["MapStruct Mapper<br/>DTO/entity conversion"]
    Repository["Spring Data Repository"]
    Database[("PostgreSQL")]

    Controller --> Service
    Service --> Mapper
    Service --> Repository
    Repository --> Database
```

### Controller

- Declares URLs and HTTP methods.
- Deserializes JSON into request DTOs.
- Runs Bean Validation through `@Valid`.
- Selects success status codes.
- Delegates business decisions to the service.

### Service

- Defines domain rules.
- Coordinates repositories, mappers, and remote clients.
- Defines transaction boundaries with `@Transactional`.
- Throws domain exceptions.

### Repository

- Extends `JpaRepository`.
- Gets standard CRUD methods automatically.
- Uses derived method names for custom queries.

### Mapper

- MapStruct generates implementations at compile time.
- Request DTOs do not directly become managed database objects.
- Generated IDs, audit fields, and version fields are ignored during updates.

### Entity

- Maps Java state to one database table.
- Uses an internal numeric primary key and a public business ID.
- Uses `@CreatedDate` and `@LastModifiedDate`.
- Uses `@Version` for optimistic locking.

### DTO

- Defines the public or service-to-service data contract.
- Prevents direct exposure of JPA entities.
- Request DTOs contain validation rules.

### Complete DTO inventory

| Module | DTO | Role |
|---|---|---|
| Common | `ApiResponse<T>` | Optional generic outcome/message/data/timestamp envelope; current controllers do not use it |
| Patient | `CreatePatientRequest` | Validated patient-registration input |
| Patient | `UpdatePatientRequest` | Editable patient fields; excludes email and IDs |
| Patient | `PatientResponse` | Public patient representation |
| Patient | `CreateAppointmentRequest` | Doctor, date, time, and symptoms supplied by a caller |
| Patient | `UpdateAppointmentRequest` | Editable appointment slot and status |
| Patient | `AppointmentResponse` | Appointment plus transient create-time triage enrichment |
| Patient | `ErrorResponse` | Custom handled-error body with status, error, message, and timestamp |
| Patient Feign | `TriageAssessmentRequest` | Patient Service's outbound copy of the internal triage contract |
| Patient Feign | `TriageAssessmentResponse` | Patient Service's inbound copy of triage assessment fields |
| Triage | `CreateTriageRequest` | Validated manual triage input |
| Triage | `UpdateTriageRequest` | Editable severity, status, symptoms, department, and doctor |
| Triage | `AppointmentTriageRequest` | Internal AI-assessment request received from Patient Service |
| Triage | `AiTriageAssessment` | Raw structured result mapped by Spring AI |
| Triage | `AppointmentTriageResponse` | Validated AI result plus calculated queue position |
| Triage | `TriageResponse` | Public triage representation |
| Triage | `ErrorResponse` | Custom handled-error body |
| Notification | `CreateNotificationRequest` | Validated notification-record input |
| Notification | `UpdateNotificationRequest` | Editable notification content, type, and status |
| Notification | `NotificationResponse` | Public notification representation |
| Notification | `ErrorResponse` | Custom handled-error body |

Patient Service and Triage Service deliberately define separate Feign/request DTOs
instead of importing one service's Java classes into the other. That avoids a
compile-time shared-model dependency, although it means contract compatibility must
be tested.

### Complete service inventory

| Service type | Implementation | Responsibility |
|---|---|---|
| `PatientService` concrete class | itself | Patient CRUD, duplicate checks, business-ID generation |
| `AppointmentService` interface | `AppointmentServiceImpl` | Appointment rules, local transaction, and Feign orchestration |
| `TriageService` interface | `TriageServiceImpl` | Manual triage, AI assessment persistence, and queue calculation |
| `AiTriageService` interface | `SpringAiTriageServiceImpl` | Provider-neutral AI request and structured result mapping |
| `NotificationService` interface | `NotificationServiceImpl` | Notification-record CRUD |

### Complete mapper and repository inventory

| Component | Purpose |
|---|---|
| `PatientMapper` | Patient request/entity/response conversion |
| `AppointmentMapper` | Appointment request/entity/response conversion |
| `TriageMapper` | Triage request/entity/response conversion |
| `NotificationMapper` | Notification request/entity/response conversion |
| `PatientRepository` | Patient CRUD and email/phone/business-ID queries |
| `AppointmentRepository` | Appointment CRUD, patient ordering, and slot checks |
| `TriageRepository` | Triage CRUD, per-patient lookup, and queue count |
| `NotificationRepository` | Notification CRUD and business-ID lookup |

## 8. Patient Service

### Responsibility

Patient Service owns:

- Patient registration and maintenance
- Appointment scheduling and lifecycle
- The synchronous call to Triage Service before appointment persistence

It does not own:

- Doctor data
- Authentication
- Triage rows
- Notification delivery

### Application class

`PatientServiceApplication` enables:

- Spring Boot
- JPA auditing
- OpenFeign client generation

### Patient entity

Table: `patients`

| Field | Meaning |
|---|---|
| `id` | Internal PostgreSQL identity primary key |
| `patientId` | Public ID generated as `PAT-%06d` |
| `firstName`, `lastName` | Patient name |
| `email` | Required and unique |
| `phone` | Required and unique |
| `gender` | `MALE`, `FEMALE`, or `OTHER` |
| `dateOfBirth` | Required; no past-date validation currently |
| `bloodGroup` | Optional supported enum |
| `createdAt`, `updatedAt` | JPA audit timestamps |
| `version` | Optimistic-lock counter |

The first save generates `id`. The service then derives `patientId` from that ID
and saves again in the same transaction.

### Appointment entity

Table: `appointments`

| Field | Meaning |
|---|---|
| `id` | Internal primary key |
| `appointmentId` | Public ID generated as `APT-%06d` |
| `patientId` | Foreign key to `patients.patient_id` |
| `doctorId` | String identifier; no Doctor entity validates it |
| `appointmentDate`, `appointmentTime` | Scheduled slot |
| `appointmentStatus` | `SCHEDULED`, `CONFIRMED`, `COMPLETED`, or `CANCELLED` |
| `createdAt`, `updatedAt` | Audit timestamps |
| `version` | Optimistic-lock counter |

Database constraints:

- Patient foreign key
- Unique doctor/date/time slot
- Index on patient ID

The four triage response values are not columns in this table.

### Patient DTOs

#### `CreatePatientRequest`

- `firstName`: required, max 100
- `lastName`: required, max 100
- `email`: required, valid email, max 255
- `phone`: required, max 20
- `gender`: required
- `dateOfBirth`: required
- `bloodGroup`: optional

#### `UpdatePatientRequest`

Contains first name, last name, phone, gender, date of birth, and blood group.
Email and patient ID cannot be changed through this DTO.

#### `PatientResponse`

Returns patient ID, personal fields, and timestamps. It does not return the
optimistic-lock version.

### Appointment DTOs

#### `CreateAppointmentRequest`

- `doctorId`: required, max 50
- `appointmentDate`: required, future or present
- `appointmentTime`: required
- `symptoms`: required, max 1000

Priority, department, queue position, and wait time are intentionally absent.

#### `UpdateAppointmentRequest`

- `doctorId`
- `appointmentDate`
- `appointmentTime`
- `appointmentStatus`

All are required. Symptoms are not editable through this endpoint and triage is not
rerun during update.

#### `AppointmentResponse`

Returns:

- Appointment persistence fields
- `priority`
- `estimatedWaitTime`
- `recommendedDepartment`
- `queuePosition`
- `version`

Important: the four triage fields are populated only in the immediate create
response. They are not stored in the appointment entity, so normal GET/list/update
responses map them as `null`.

### Patient repository

`PatientRepository` extends `JpaRepository<Patient, Long>` and derives queries for:

- Finding by business patient ID
- Finding by email
- Finding by phone
- Checking duplicate email
- Checking duplicate phone
- Checking business patient ID existence

Some find/existence methods are currently unused but represent available persistence
operations.

### Appointment repository

`AppointmentRepository` derives:

- Find by appointment business ID
- Find all for a patient ordered by date and time
- Check occupied doctor/date/time
- Check occupied slot excluding the appointment being updated

The database unique constraint is the final protection against concurrent duplicate
bookings, even if two requests pass the service check simultaneously.

### Patient mapper

`PatientMapper`:

- Converts create request to entity
- Converts entity to response
- Updates an existing entity
- Ignores ID, business ID, timestamps, and version
- Ignores email on update

### Appointment mapper

`AppointmentMapper`:

- Leaves patient ID, appointment ID, status, audit data, and version to the service
  or persistence layer on create
- Ignores triage enrichment when mapping entity to response because the entity has
  no such values
- Preserves identity/audit/version fields during update

### Patient service methods

`PatientService` is a concrete `@Service`.

- `createPatient`: validates duplicate email/phone, saves, generates `PAT-...`,
  saves again, returns response
- `getPatientByPatientId`: returns patient or throws 404 exception
- `getAllPatients`: returns every row with no pagination
- `updatePatient`: maps allowed fields and saves
- `deletePatient`: hard-deletes; fails at the database level if appointments refer
  to the patient

The class is transactional. Read methods use `readOnly=true`.

### Appointment service methods

`AppointmentServiceImpl`:

- `createAppointment`: validates everything, calls Triage Service, then persists
- `getAppointmentById`: reads one appointment
- `getAllAppointments`: reads all appointments
- `getAppointmentsByPatientId`: validates patient then returns ordered rows
- `updateAppointment`: validates status transition and slot rules
- `deleteAppointment`: hard-deletes one row

Allowed status transitions:

```mermaid
stateDiagram-v2
    [*] --> SCHEDULED
    SCHEDULED --> SCHEDULED
    SCHEDULED --> CONFIRMED
    SCHEDULED --> CANCELLED
    CONFIRMED --> CONFIRMED
    CONFIRMED --> COMPLETED
    CONFIRMED --> CANCELLED
    COMPLETED --> COMPLETED
    CANCELLED --> CANCELLED
```

There is no transition out of `COMPLETED` or `CANCELLED`, except requesting the same
status again.

For `CANCELLED` or `COMPLETED`, service-level future/slot checks are skipped.
The database unique constraint still applies if slot fields are changed.

## 9. Triage Service

### Responsibility

Triage Service owns:

- Manual triage CRUD
- AI-based appointment assessment
- Conversion of AI priority to an internal priority score
- Current queue-position calculation
- One current triage row per patient

### Triage entity

Table: `triages`

| Field | Meaning |
|---|---|
| `id` | Internal primary key |
| `triageId` | Public ID generated as `TRI-%06d` |
| `patientId` | Unique patient reference, but not a cross-database foreign key |
| `severity` | `LOW`, `MEDIUM`, `HIGH`, or `CRITICAL` |
| `status` | `WAITING`, `IN_PROGRESS`, `COMPLETED`, or `CANCELLED` |
| `priorityScore` | Numeric score used by queue logic |
| `estimatedWaitMinutes` | Current estimated wait |
| `symptoms` | Patient-provided symptoms |
| `assignedDoctor` | String value; no Doctor entity relationship |
| `department` | Recommended or manually supplied department |
| `createdAt`, `updatedAt` | Audit timestamps |
| `version` | Optimistic-lock counter |

The unique patient ID means this table stores one current triage state per patient,
not a history of triage events.

### Triage DTOs

#### `CreateTriageRequest`

Used for manual triage:

- patient ID
- severity
- symptoms
- department
- optional assigned doctor

#### `UpdateTriageRequest`

Updates:

- severity
- status
- symptoms
- department
- optional assigned doctor

There are no status-transition restrictions.

#### `TriageResponse`

Returns the complete externally visible triage state, including calculated score,
wait, and timestamps.

#### `AppointmentTriageRequest`

Internal service-to-service contract:

- patient ID
- doctor ID
- appointment date
- appointment time
- symptoms

#### `AiTriageAssessment`

Structured raw Spring AI result:

- priority string
- estimated wait time
- recommended department

#### `AppointmentTriageResponse`

Response to Patient Service:

- validated priority
- estimated wait time
- recommended department
- calculated queue position

### Triage repository

Derived operations:

- Find by triage ID
- Find by patient ID
- Check whether a patient already has a triage
- Count other `WAITING` patients with `priorityScore >=` the new score

The last query is the current queue algorithm.

### Triage mapper

- Ignores generated IDs, status, calculated score/wait, audit data, and version on
  manual creation
- Maps entity to response
- Preserves identity, patient ID, score/wait, audit data, and version on update

### Manual triage business logic

Manual creation calculates:

| Severity | Priority score | Estimated wait |
|---|---:|---:|
| `LOW` | 25 | 60 minutes |
| `MEDIUM` | 50 | 30 minutes |
| `HIGH` | 75 | 15 minutes |
| `CRITICAL` | 100 | 5 minutes |

New manual triages start in `WAITING`.

Manual update recalculates score and wait from severity, even if other fields did
not change.

### Internal assessment controller

`InternalTriageController` exposes:

```text
POST /internal/v1/triages/assessments
```

It is called by OpenFeign, not routed through the gateway, and does not validate a
JWT itself.

## 10. AI Workflow

### Abstraction

`AiTriageService` is an interface. `SpringAiTriageServiceImpl` implements it with
Spring AI's `ChatClient`.

This separation matters because:

- Triage business logic depends on a Java interface, not Groq HTTP details.
- Tests can mock `AiTriageService`.
- A different AI provider can replace the implementation with limited service
  changes.

### Prompt construction

The system prompt tells the model to:

- Assess only supplied symptoms
- Return one of `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`
- Return a whole-minute wait from 0 to 240
- Return a concise hospital department
- Treat potentially life-threatening symptoms as critical
- Avoid diagnosis, treatment, and extra commentary

The user prompt includes:

- Symptoms
- Appointment date
- Appointment time
- Doctor ID

Patient ID is not included in the model prompt.

### Structured output

Spring AI calls:

```java
.call()
.entity(AiTriageAssessment.class)
```

Spring AI therefore attempts to deserialize model output into the DTO instead of
returning unstructured text to business logic.

### Validation after AI

Triage Service rejects an assessment when:

- Assessment is null
- Priority is null or unsupported
- Wait is null, below 0, or above 240
- Department is null or blank

Priority parsing trims and uppercases the string before enum conversion.

### AI assessment sequence

```mermaid
sequenceDiagram
    participant PS as Patient Service
    participant IC as InternalTriageController
    participant TS as TriageServiceImpl
    participant AI as AiTriageService
    participant CC as Spring AI ChatClient
    participant G as Groq
    participant TR as TriageRepository
    participant DB as triage_db

    PS->>IC: POST /internal/v1/triages/assessments
    IC->>TS: assessAppointment(request)
    TS->>AI: assess(request)
    AI->>CC: prompt(system + appointment context)
    CC->>G: provider request
    G-->>CC: model response
    CC-->>AI: AiTriageAssessment
    AI-->>TS: structured assessment
    TS->>TS: validate and parse priority
    TS->>TR: count waiting rows at equal/higher priority
    TR->>DB: SELECT COUNT(...)
    DB-->>TR: count
    TS->>TR: findByPatientId
    alt existing triage
        TS->>TR: update current row
    else no triage
        TS->>TR: insert and generate TRI ID
    end
    TR->>DB: commit triage transaction
    TS-->>IC: AppointmentTriageResponse
    IC-->>PS: HTTP 200
```

### AI failure behavior

AI parsing/provider errors are not handled by a dedicated Triage exception handler.
They become a server error from Triage Service. Patient Service receives a Feign
error and maps it to `502 Bad Gateway`.

No AI retry beyond the single configured attempt is used.

## 11. Current Queue Implementation

For an AI-assessed appointment:

1. Convert severity to score: 25, 50, 75, or 100.
2. Count other triages where:
   - status is `WAITING`
   - priority score is greater than or equal to the new score
   - patient ID is not the current patient
3. Add one.

Formula:

```text
queuePosition =
    1 + count(other WAITING triages with priorityScore >= currentPriorityScore)
```

### Example

Existing waiting patients:

| Patient | Score |
|---|---:|
| A | 100 |
| B | 75 |
| C | 50 |
| D | 25 |

A new `HIGH` patient has score 75. Patients A and B count, so position is 3.

### What is implemented

- Priority tiers
- Waiting-status filtering
- Higher/equal priority counting
- Exclusion of the current patient
- One current triage row per patient
- AI-derived wait and department

### What is not implemented in the queue

- Stable first-in-first-out ordering among equal priorities
- Arrival timestamp as a tie-breaker
- Persisted queue-position snapshots
- Automatic recalculation notifications
- Department-specific queues
- Doctor capacity or schedules
- Multiple hospital locations
- Estimated service duration
- Live check-in/no-show state
- Atomic queue claiming by doctors
- A queue history or audit trail
- Reordering when a triage status changes
- Push updates through WebSocket/SSE
- Metrics such as average wait and throughput
- A scheduler or worker that advances the queue

Because position is calculated from a count, two equal-priority concurrent
assessments can receive the same position. The system stores neither an explicit
queue sequence nor the returned position.

## 12. Notification Service

### Responsibility

Notification Service currently performs CRUD on notification records. It does not
send email, SMS, or push notifications.

### Notification entity

Table: `notifications`

| Field | Meaning |
|---|---|
| `id` | Internal primary key |
| `notificationId` | Public ID generated as `NOT-%06d` |
| `patientId` | String reference; no foreign key or remote validation |
| `recipientEmail` | Required email address |
| `subject` | Message subject |
| `message` | Message body |
| `notificationType` | `EMAIL`, `SMS`, or `PUSH` |
| `notificationStatus` | `PENDING`, `SENT`, or `FAILED` |
| `createdAt`, `updatedAt` | Audit timestamps |
| `version` | Optimistic-lock counter |

### DTOs

`CreateNotificationRequest` accepts patient ID, email, subject, message, and type.
The service assigns `PENDING`.

`UpdateNotificationRequest` accepts email, subject, message, type, and status.
Patient ID cannot be changed.

`NotificationResponse` returns all public notification fields and timestamps.

### Repository and mapper

`NotificationRepository` provides standard CRUD and find-by-business-ID.

`NotificationMapper`:

- Leaves status and generated/persistence fields to the service
- Maps entity to response
- Preserves ID, patient ID, audit fields, and version during update

### Service

`NotificationServiceImpl`:

- Creates with `PENDING`
- Generates `NOT-...`
- Gets one/all
- Updates content and status
- Hard-deletes

There is no validation that `patientId` exists in Patient Service.

## 13. Complete Endpoint Catalogue

All `/api/v1/**` paths require a gateway JWT when called through port 8080.
Direct calls to service ports bypass gateway JWT validation.

### Patient endpoints — `PatientController`

#### `POST /api/v1/patients`

- Called by: currently any client with a valid JWT
- Purpose: register a patient profile
- Input: `CreatePatientRequest`
- Service call: `PatientService.createPatient`
- Database change: inserts one patient, then updates it with generated `PAT-...`
- Other service communication: none
- Success: `201 Created`, `PatientResponse`
- Common failures: validation 400, duplicate email/phone 409

#### `GET /api/v1/patients/{patientId}`

- Called by: any valid JWT; no ownership/role check
- Purpose: retrieve one patient
- Database: read-only SELECT
- Other service communication: none
- Success: 200
- Missing patient: 404

#### `GET /api/v1/patients`

- Called by: any valid JWT
- Purpose: retrieve every patient
- Database: read-only SELECT all
- Other service communication: none
- Success: 200 array
- Current concern: no pagination and no Admin-only restriction

#### `PUT /api/v1/patients/{patientId}`

- Called by: any valid JWT
- Purpose: edit allowed patient fields
- Database: UPDATE patient and increment version
- Other service communication: none
- Success: 200
- Email and business ID remain unchanged

#### `DELETE /api/v1/patients/{patientId}`

- Called by: any valid JWT
- Purpose: hard-delete a patient
- Database: DELETE
- Other service communication: none
- Success: 204
- Database rejects deletion when appointments still reference the patient

### Appointment endpoints — `AppointmentController`

#### `POST /api/v1/appointments`

- Called by: intended patient client
- Identity: `X-User-Id` produced from JWT `sub`
- Purpose: create an appointment after AI triage
- Input: `CreateAppointmentRequest`
- Database: reads patient/slot; after triage succeeds, inserts appointment and
  updates generated `APT-...`
- Service communication: OpenFeign call to Triage Service
- Success: 201 `AppointmentResponse`
- Failure guarantee: no appointment is persisted when triage fails before save

#### `GET /api/v1/appointments/{appointmentId}`

- Called by: any valid JWT
- Purpose: retrieve one appointment
- Database: read-only SELECT
- Service communication: none
- Success: 200
- Triage enrichment is normally null on this response

#### `GET /api/v1/appointments`

- Called by: any valid JWT
- Purpose: list all or filter with `?patientId=...`
- Database: SELECT all, or ordered SELECT by patient
- Service communication: none
- Success: 200 array
- No ownership or Admin-only enforcement exists

#### `PUT /api/v1/appointments/{appointmentId}`

- Called by: any valid JWT
- Purpose: reschedule or change status
- Database: reads appointment, checks slot, updates row/version
- Service communication: none; AI is not rerun
- Success: 200
- Invalid transition: 400
- Duplicate slot: 409

#### `DELETE /api/v1/appointments/{appointmentId}`

- Called by: any valid JWT
- Purpose: hard-delete an appointment
- Database: DELETE
- Service communication: none
- Success: 204
- Corresponding triage is not deleted

### Public triage endpoints — `TriageController`

#### `POST /api/v1/triages`

- Called by: intended clinical/administrative client, but any valid JWT works
- Purpose: manually create deterministic triage
- Database: INSERT plus generated `TRI-...` update
- Service communication: none; does not call AI or Patient Service
- Success: 201
- Existing triage for patient: 409

#### `GET /api/v1/triages/{triageId}`

- Called by: any valid JWT
- Purpose: retrieve triage by triage ID
- Database: SELECT
- Communication: none
- Success: 200; missing: 404

#### `GET /api/v1/triages/patient/{patientId}`

- Called by: any valid JWT
- Purpose: retrieve current triage by patient
- Database: SELECT
- Communication: none
- Success: 200; missing: 404

#### `GET /api/v1/triages`

- Called by: any valid JWT
- Purpose: list all triages
- Database: SELECT all
- Communication: none
- Success: 200 array
- No sorting, pagination, or department filter exists

#### `PUT /api/v1/triages/{triageId}`

- Called by: intended doctor/staff client, but any valid JWT works
- Purpose: edit severity/status/details
- Database: UPDATE and version increment
- Communication: none
- Success: 200
- Score and wait are recalculated from severity

#### `DELETE /api/v1/triages/{triageId}`

- Called by: any valid JWT
- Purpose: hard-delete triage
- Database: DELETE
- Communication: none
- Success: 204

### Internal triage endpoint — `InternalTriageController`

#### `POST /internal/v1/triages/assessments`

- Called by: Patient Service OpenFeign client
- Purpose: obtain AI triage before appointment save
- Database: counts queue, then inserts or updates one triage row
- Communication: Spring AI to Groq
- Success: 200 `AppointmentTriageResponse`
- Gateway route: none
- Authentication in Triage Service: none

### Notification endpoints — `NotificationController`

#### `POST /api/v1/notifications`

- Called by: any valid JWT; no service calls it automatically
- Purpose: manually record a notification
- Database: INSERT and generated `NOT-...` update
- Communication: none
- Success: 201
- No email/SMS/push is sent

#### `GET /api/v1/notifications/{notificationId}`

- Called by: any valid JWT
- Purpose: retrieve one notification
- Database: SELECT
- Communication: none
- Success: 200; missing: 404

#### `GET /api/v1/notifications`

- Called by: any valid JWT
- Purpose: retrieve all notifications
- Database: SELECT all
- Communication: none
- Success: 200 array

#### `PUT /api/v1/notifications/{notificationId}`

- Called by: any valid JWT
- Purpose: change content/type/status
- Database: UPDATE and version increment
- Communication: none
- Success: 200
- Setting `SENT` does not prove delivery

#### `DELETE /api/v1/notifications/{notificationId}`

- Called by: any valid JWT
- Purpose: hard-delete a record
- Database: DELETE
- Communication: none
- Success: 204

## 14. Complete Appointment-Creation Lifecycle

```mermaid
sequenceDiagram
    autonumber
    participant C as Patient Client
    participant G as API Gateway
    participant JD as JwtDecoder
    participant E as Eureka
    participant AC as AppointmentController
    participant AS as AppointmentServiceImpl
    participant PR as PatientRepository
    participant AR as AppointmentRepository
    participant F as TriageClient (Feign)
    participant TC as InternalTriageController
    participant TS as TriageServiceImpl
    participant AI as Spring AI / Groq
    participant TDB as triage_db
    participant PDB as patient_db

    C->>G: POST /api/v1/appointments + Bearer JWT
    G->>JD: decode and validate token
    JD-->>G: claims: sub + role
    G->>G: overwrite X-User-Id and X-User-Role
    G->>E: resolve patient-service
    E-->>G: Patient Service instance
    G->>AC: forward HTTP request
    AC->>AC: deserialize and validate DTO
    AC->>AS: createAppointment(X-User-Id, request)
    AS->>PR: findByPatientId
    PR->>PDB: SELECT patient
    PDB-->>PR: patient
    AS->>AS: require future time
    AS->>AR: check doctor/date/time
    AR->>PDB: SELECT existence
    PDB-->>AR: free
    AS->>F: assessAppointment(request)
    F->>E: resolve triage-service
    E-->>F: Triage Service instance
    F->>TC: POST /internal/v1/triages/assessments
    TC->>TS: assessAppointment
    TS->>AI: symptoms + appointment context
    AI-->>TS: priority, wait, department
    TS->>TS: validate AI + calculate queue position
    TS->>TDB: insert/update triage
    TDB-->>TS: committed triage
    TS-->>F: triage response
    F-->>AS: triage response
    AS->>AR: save appointment
    AR->>PDB: INSERT
    PDB-->>AR: generated numeric ID
    AS->>AR: save generated APT ID
    AR->>PDB: UPDATE
    AS-->>AC: enriched AppointmentResponse
    AC-->>G: 201 Created
    G-->>C: appointment + triage fields
```

### Validation order

1. Gateway validates JWT.
2. Controller validates DTO shape.
3. Service validates patient existence.
4. Service validates combined date/time is strictly future.
5. Service checks doctor slot.
6. Triage Service and AI must succeed.
7. Appointment is saved.

This order avoids unnecessary AI calls for invalid patients or occupied slots.

### Transaction boundaries

Patient Service's `@Transactional` method covers only `patient_db`.
Triage Service has its own transaction covering only `triage_db`.

If Triage Service fails before returning, Patient Service never saves.

If Triage Service commits and Patient Service later fails:

- The appointment rolls back or is not committed.
- The triage remains committed.

That is expected without a distributed transaction or compensation mechanism.

## 15. Patient, Doctor, and Admin Workflows

### Patient workflow — partially implemented

Implemented:

1. Obtain an externally issued JWT.
2. Create/read/update/delete a patient through gateway APIs.
3. Create an appointment using JWT `sub` as patient ID.
4. Receive AI triage enrichment in the appointment-create response.
5. Read appointments using ID or patient filter.
6. Cancel an appointment through the general update endpoint.

Not implemented:

- Patient login or token issuance
- Ownership enforcement for patient/appointment reads
- A dedicated "my profile" endpoint
- A dedicated "my appointments" endpoint using JWT identity automatically
- Appointment reminders
- Live queue tracking
- Notification preferences
- Medical history

Future behavior should authorize PATIENT tokens to their own resources and derive
the patient filter from `X-User-Id` rather than accepting arbitrary IDs.

### Doctor workflow — mostly not implemented

The `DOCTOR` role can appear in a token, but no endpoint checks it.

Currently available building blocks:

- Appointments contain a `doctorId` string.
- Triages can contain an `assignedDoctor` string.
- A caller can list all appointments/triages.
- A caller can update appointment or triage status.

Missing:

- Doctor entity and table
- Doctor registration/profile
- Doctor schedule and availability
- Doctor-to-department relationship
- "My appointments" by authenticated doctor
- Secure queue claiming
- Clinical notes
- Role authorization

Future flow:

```mermaid
flowchart LR
    Doctor["Doctor token"]
    Gateway["Gateway validates role"]
    DoctorAPI["Doctor/Queue API"]
    Queue["Department queue"]
    Triage["Triage record"]
    Appointment["Appointment"]

    Doctor --> Gateway
    Gateway --> DoctorAPI
    DoctorAPI --> Queue
    DoctorAPI --> Triage
    DoctorAPI --> Appointment
```

A production implementation would validate a DOCTOR role, identify the doctor from
JWT `sub`, restrict records to assigned departments, atomically claim the next
patient, and record transitions/audit history.

### Admin workflow — not specifically implemented

An ADMIN token can pass JWT validation, but no Admin controller or authorization
rule exists. Any valid role can currently invoke the same endpoints.

Potential Admin operations using current generic APIs:

- List all patients
- List all appointments
- List all triages
- List all notifications
- Edit/delete records

Missing:

- Admin-only authorization
- Operational dashboard
- Doctor management
- Department management
- Queue policies
- Audit reports
- User/role management
- Metrics and configuration endpoints

Future Admin endpoints should be explicitly protected and separated from normal
patient-facing operations.

## 16. Error Handling

### Exception inventory

| Module | Exception/class | Meaning |
|---|---|---|
| Patient | `ResourceNotFoundException` | Patient or appointment business ID was not found |
| Patient | `DuplicateResourceException` | Email, phone, or appointment slot conflicts |
| Patient | `BusinessValidationException` | A domain rule such as future time or status transition failed |
| Patient | `TriageServiceException` | Downstream triage was unavailable or returned a failed/invalid response |
| Patient | `GlobalExceptionHandler` | Converts the four known exception types into HTTP responses |
| Triage | `ResourceNotFoundException` | Triage ID or patient triage was not found |
| Triage | `DuplicateResourceException` | A patient already has a manual triage |
| Triage | `GlobalExceptionHandler` | Converts known and validation exceptions into HTTP responses |
| Notification | `ResourceNotFoundException` | Notification business ID was not found |
| Notification | `GlobalExceptionHandler` | Converts not-found and validation exceptions into HTTP responses |

### Patient Service

Custom mappings:

| Exception | HTTP |
|---|---:|
| `ResourceNotFoundException` | 404 |
| `DuplicateResourceException` | 409 |
| `BusinessValidationException` | 400 |
| unavailable `TriageServiceException` | 503 |
| other `TriageServiceException` | 502 |

Patient Service does not currently customize request-validation, malformed JSON,
database, or optimistic-lock errors.

### Triage Service

Custom mappings:

- Not found: 404
- Duplicate: 409
- Invalid request body: 400 with combined field errors
- Constraint violation: 400

AI failures and optimistic-lock/database errors remain unhandled server errors.

### Notification Service

Custom mappings:

- Not found: 404
- Invalid request body: 400
- Constraint violation: 400

Database and optimistic-lock errors remain unhandled server errors.

### Gateway

All JWT failures use a fixed 401 JSON response. Internal validation details are not
returned to the caller.

## 17. Persistence Concepts

### Internal ID versus business ID

Each entity has:

- Numeric `id`: efficient database primary key
- String business ID: public domain-facing identifier

The current service saves twice so it can derive the business ID from the generated
numeric ID.

### Optimistic locking

`@Version` adds a version predicate to updates:

```sql
UPDATE appointments
SET ..., version = version + 1
WHERE id = ? AND version = ?;
```

If another transaction already updated the row, no row matches the stale version
and Hibernate raises an optimistic-lock exception. This prevents silent lost
updates.

The API does not accept a version in update requests, so clients cannot explicitly
use `If-Match` or submit a known version. A conflict is possible only when server
transactions overlap.

### Audit timestamps

`@EnableJpaAuditing`, `@CreatedDate`, and `@LastModifiedDate` fill entity timestamps.
These are persistence audit fields, not a complete user-action audit log.

## 18. Tests

The project has:

- Spring context tests for every runnable module
- Gateway authentication-filter tests
- Patient appointment integration tests with mocked Triage client
- Triage tests with mocked AI behavior
- Notification CRUD behavior in its application test

Tests use H2 in PostgreSQL mode and disable Eureka.

Strengths:

- Appointment is verified not to persist on triage failure.
- JWT acceptance/rejection and header replacement are exercised.
- Triage severity and AI queue behavior are exercised.
- Flyway migrations run in service tests.

Missing test categories:

- Full running-service end-to-end tests
- Testcontainers with real PostgreSQL
- Real Eureka/Gateway/Feign integration test
- Contract tests between Patient and Triage
- Groq sandbox integration test
- Concurrent optimistic-lock/slot-booking tests
- Security role-authorization tests because authorization does not exist

## 19. Current Limitations

### Security

- Plaintext secrets and credentials exist in properties.
- No issuer or audience validation is configured.
- No role-based authorization exists.
- Direct service ports bypass gateway security.
- Internal Triage endpoint has no service-to-service authentication.
- Any valid JWT can access all public business APIs.

### Domain model

- No Doctor entity or service.
- No Department entity.
- No hospital/location model.
- No user/account model by design.
- One triage per patient prevents history.
- Notification patient ID is not validated.
- Triage patient ID is not validated against Patient Service.

### Appointment behavior

- Triage enrichment is not persisted with the appointment.
- Appointment updates do not rerun triage.
- Symptoms are not persisted in the appointment table.
- Cancelled appointments still occupy the unique database slot until deleted.
- No appointment pagination or ownership enforcement.
- No compensation if triage commits and appointment persistence fails.

### Queue

- Position is a calculated count, not a durable ordered queue.
- Equal-priority FIFO is absent.
- Returned position can become stale immediately.
- No live updates or queue advancement process.
- No doctor/department capacity.

### Reliability

- No circuit breaker.
- No retry policy for Feign.
- AI retry is one attempt.
- No timeout/fallback policy is explicitly documented in code.
- No asynchronous event delivery.
- No observability stack, tracing, or correlation ID.

### API design

- No role-specific endpoints.
- Several list endpoints return unbounded collections.
- Error formats differ between services for unhandled validation/errors.
- Hard deletes are common.
- No OpenAPI/Swagger specification.
- No explicit API version migration strategy beyond `/api/v1`.

### Notification

- No email, SMS, or push provider.
- `SENT` is manually assignable.
- No automatic notification after appointment creation.
- No retry, template, delivery log, or dead-letter handling.

## 20. Future Improvements

These are possible future changes, not current behavior:

1. Move all credentials to environment variables or a secret manager and rotate
   exposed keys.
2. Validate issuer and audience for external JWTs.
3. Add gateway role authorization and ownership rules without building an Auth
   Service.
4. Restrict downstream ports at the network level and secure internal calls.
5. Add Doctor and Department domain models.
6. Add doctor schedule/availability and department-scoped queues.
7. Persist appointment triage snapshot fields or model a relationship to triage.
8. Preserve triage history instead of overwriting one row per patient.
9. Add FIFO tie-breaking with arrival sequence/time.
10. Add atomic "claim next patient" semantics.
11. Add live queue updates through SSE or WebSocket.
12. Add a compensating action or outbox/saga design if cross-service consistency
    becomes necessary.
13. Add notification delivery in a later phase.
14. Add pagination, sorting, and filters.
15. Replace hard deletes with appropriate lifecycle/soft-delete policies.
16. Add standardized error handling, including optimistic-lock conflicts.
17. Add OpenAPI documentation.
18. Add Testcontainers, contract tests, and full end-to-end tests.
19. Add Micrometer metrics, distributed tracing, structured logs, and request IDs.
20. Add health/readiness probes and production deployment configuration.

## 21. Interview Questions and Answers

### Architecture and microservices

#### 1. What architectural style does MediQueue use?

It is a synchronous Spring Boot microservice architecture with an API Gateway,
Eureka service discovery, database-per-service persistence, and OpenFeign for one
service-to-service call.

#### 2. Why is the API Gateway useful here?

It centralizes JWT validation and routing so downstream services do not duplicate
token parsing. It also hides logical service discovery from clients.

#### 3. What does Eureka solve?

It maps logical service names to live instances. The gateway and Feign client do
not need hard-coded service URLs.

#### 4. Is Eureka a load balancer?

Eureka is the registry. Spring Cloud LoadBalancer uses registry data to select an
instance for `lb://` routes and Feign calls.

#### 5. Why does each service have its own database?

It preserves service ownership and independent schemas. The cost is that a single
ACID transaction cannot cover Patient and Triage databases.

#### 6. Is this system event-driven?

No. It uses synchronous HTTP. Kafka, RabbitMQ, and other messaging systems are not
present.

#### 7. What happens if Triage Service is unavailable?

The Feign call fails before appointment persistence. Patient Service maps a
retryable unavailable error to 503 and does not save the appointment.

#### 8. Is there a distributed transaction?

No. Each service transaction covers only its own database.

#### 9. What consistency problem can occur across services?

Triage can commit successfully, then appointment persistence can fail. The triage
row remains because Patient Service cannot roll back Triage Service's transaction.

#### 10. How could that cross-service consistency issue be improved?

Depending on requirements, use compensation, an outbox/event-driven saga, an
idempotent cleanup operation, or store the workflow state explicitly. A distributed
two-phase commit is usually avoided in microservices.

### Gateway and JWT

#### 11. Who issues JWTs in this project?

No component does. Tokens are assumed to come from an external identity provider.
The test utility creates local tokens only.

#### 12. How does the gateway validate local tokens?

It creates a Nimbus `JwtDecoder` with the raw shared secret and HS256.

#### 13. How does production-style JWKS validation differ?

With JWKS, the gateway downloads public keys from an identity provider and validates
asymmetric signatures without holding the provider's private key.

#### 14. Which claims are required?

The configured user ID and role claims, defaulting to `sub` and `role`. Standard
time claims such as `exp` are processed by the decoder when present.

#### 15. Why replace identity headers instead of simply adding them?

A client could send a spoofed `X-User-Id`. Replacement ensures downstream services
see only values derived from the validated token.

#### 16. Does a PATIENT role restrict the user to patient endpoints?

No. The role is forwarded but never authorized.

#### 17. Why do downstream services not validate JWTs?

The chosen architecture centralizes validation at the gateway. This requires network
controls so clients cannot bypass the gateway.

#### 18. Why is direct-port exposure dangerous?

A direct caller can avoid the gateway filter. Appointment creation requires a
header, but a direct caller can supply any value.

#### 19. What is missing from JWT validation?

Explicit issuer and audience checks, plus role/ownership authorization.

#### 20. Why must an HS256 secret be at least 32 bytes?

HS256 uses a 256-bit key. Requiring at least 32 bytes avoids weak signing material.

### Spring MVC and validation

#### 21. What does `@RestController` provide?

It marks a Spring MVC controller whose return values are serialized into HTTP
response bodies, normally JSON.

#### 22. What is the purpose of `@RequestMapping` on a controller?

It supplies a shared base URL so individual method mappings remain focused on the
resource operation.

#### 23. What does `@Valid` do?

It runs Jakarta Bean Validation against the request DTO before the controller calls
the service.

#### 24. Why also validate the combined appointment date and time in the service?

`@FutureOrPresent` applies only to the date. A request for today at an already
passed time still needs a domain-level check.

#### 25. Why use request DTOs instead of entities?

DTOs define exactly what clients can send, contain validation, and prevent them
from modifying IDs, timestamps, versions, or internal persistence state.

### JPA, Flyway, and transactions

#### 26. Why use Flyway if JPA knows the entities?

Flyway provides versioned, repeatable schema history. Hibernate is configured only
to validate that the migrated schema matches the entities.

#### 27. What does `ddl-auto=validate` do?

It fails startup if entity mappings do not match the database, without modifying
the schema.

#### 28. Why are service write methods transactional?

Multiple repository operations—such as initial save and business-ID update—must
commit or roll back together.

#### 29. What does `readOnly=true` mean?

It communicates that a transaction is for reads, allowing persistence/provider
optimizations and reducing accidental writes. It is not a security boundary.

#### 30. Why save an entity twice during creation?

The first insert obtains the database-generated numeric ID. The service uses it to
build a public business ID, then persists that value.

#### 31. Why use both numeric and business IDs?

Numeric IDs are efficient database keys. Business IDs are readable, stable API
identifiers and do not directly expose a bare sequence number.

#### 32. What does `@Version` prevent?

It detects stale concurrent updates so one transaction does not silently overwrite
another transaction's changes.

#### 33. Does `@Version` prevent two requests from booking the same slot?

Not by itself because those requests create different rows. The database unique
constraint on doctor/date/time is the final concurrency guard.

#### 34. Why keep the database unique constraint when the service checks first?

The service produces a friendly early error, but concurrent requests can both pass
the check. Only the database can enforce uniqueness atomically.

#### 35. Why can patient deletion fail?

Appointments have a foreign key to patient business ID and no cascade delete.

### MapStruct and Lombok

#### 36. Why use MapStruct?

It generates compile-time, type-safe DTO/entity mapping instead of runtime
reflection or repeated manual copying.

#### 37. Why ignore IDs and versions in update mappings?

Those values represent identity and persistence concurrency state. Client updates
must not replace them.

#### 38. Why is email ignored in patient update mapping?

The update contract deliberately excludes email, making it immutable through that
endpoint.

#### 39. What does `componentModel = "spring"` do?

It makes the generated mapper a Spring bean so services can receive it through
constructor injection.

#### 40. Why use `@RequiredArgsConstructor`?

Lombok generates a constructor for final dependencies, supporting explicit
constructor injection without boilerplate.

### OpenFeign and service communication

#### 41. What does `@FeignClient(name = "triage-service")` mean?

Spring generates an HTTP client implementation and resolves the named service
through discovery/load balancing.

#### 42. Why not call Groq directly from Patient Service?

Triage Service owns assessment and queue rules. Keeping that responsibility there
avoids coupling Patient Service to AI-provider and triage details.

#### 43. Why is the triage endpoint under `/internal`?

It represents a service-to-service contract rather than a public gateway API.

#### 44. Why call Triage Service before saving the appointment?

The business rule says an appointment must not exist without a successful
assessment. Calling first allows the local transaction to avoid persistence on
failure.

#### 45. Is a Feign call part of the Patient database transaction?

The method's local transaction is open, but the remote Triage transaction is
independent. Feign cannot extend the ACID boundary across databases.

#### 46. Is there a fallback?

No. There is no circuit breaker, fallback method, or cached assessment.

### Spring AI and Groq

#### 47. Why define `AiTriageService` as an interface?

It separates business logic from provider implementation, enables mocking, and
allows another AI implementation later.

#### 48. Why use Spring AI rather than direct REST calls?

Spring AI provides provider-neutral prompting and structured-output abstractions.
The code can change configuration or implementation without embedding Groq HTTP
details in business logic.

#### 49. What data is sent to the AI?

Symptoms, appointment date, appointment time, and doctor ID, plus the system prompt.

#### 50. Does the AI diagnose the patient?

It is instructed not to diagnose or recommend treatment. It returns priority, wait,
and department guidance.

#### 51. Why validate AI output?

Model output is external and probabilistic. The service must enforce supported
priorities, wait bounds, and nonblank department before persistence.

#### 52. How is structured output produced?

Spring AI maps the model response into `AiTriageAssessment` using `.entity(...)`.

#### 53. What happens if the AI returns `URGENT`?

Enum parsing fails because only LOW, MEDIUM, HIGH, and CRITICAL are supported. The
internal call fails and appointment creation receives a downstream error.

#### 54. Why is temperature low?

A low temperature aims for more deterministic, consistent classification rather
than creative variation.

### Queue behavior

#### 55. How is queue position calculated?

It is one plus the number of other waiting triages with an equal or greater
priority score.

#### 56. Is queue position stored?

No. It is returned in the assessment response only.

#### 57. Is equal-priority ordering FIFO?

No. The count query has no arrival-order tie-breaker.

#### 58. Can two patients receive the same queue position?

Yes, especially with concurrent equal-priority assessments, because position is a
computed count rather than an allocated sequence.

#### 59. Why is there one triage per patient?

The table has a unique patient ID and assessment upserts that row. This models
current state but sacrifices historical records.

#### 60. What would a production queue need?

Durable arrival ordering, atomic claiming, department/doctor capacity, status
transitions, recalculation, live updates, history, and operational metrics.

### Roles and workflows

#### 61. Is a Doctor domain model implemented?

No. Doctor IDs are plain strings in appointments and triages.

#### 62. Is an Admin API implemented?

No. Generic list/update/delete APIs exist, but none is restricted to ADMIN.

#### 63. How should patient ownership be enforced later?

Use the trusted JWT-derived user ID and compare it to the resource owner in the
gateway or service authorization layer, avoiding caller-supplied patient IDs for
"my" operations.

#### 64. Does Notification Service send email?

No. It stores notification records only.

#### 65. Why is manually setting notification status to SENT misleading?

There is no provider delivery attempt or receipt. The value records caller-supplied
state, not verified delivery.

### Testing and operational concerns

#### 66. Why use H2 in tests?

It provides fast, isolated in-memory databases. PostgreSQL compatibility mode helps
Flyway SQL run, though it cannot reproduce every PostgreSQL behavior.

#### 67. Why would Testcontainers improve confidence?

It would run tests against real PostgreSQL, catching dialect, constraint, timestamp,
and transaction differences hidden by H2.

#### 68. What does the appointment integration test prove?

It exercises persistence and verifies key behavior such as no appointment save when
the mocked Triage client fails.

#### 69. What observability is missing?

Distributed tracing, correlation IDs, centralized logs, business metrics, queue
metrics, and service-level dashboards.

#### 70. What is the strongest interview summary of this project?

MediQueue demonstrates a synchronous Spring Boot microservice flow where a
JWT-validating gateway routes through Eureka, Patient Service enforces local
scheduling rules, OpenFeign invokes Triage Service before persistence, Spring AI
uses Groq for structured triage, and each service owns a Flyway-managed PostgreSQL
schema with explicit local transaction boundaries.

## 22. Suggested Code-Reading Order

For learning and interview preparation:

1. Root `pom.xml`
2. Each `application.properties`
3. Flyway migrations
4. Application entry classes
5. API Gateway JWT configuration and filter
6. Patient and Appointment controllers/DTOs
7. Patient and Appointment entities/repositories/mappers
8. `AppointmentServiceImpl`
9. `TriageClient` and its transport DTOs
10. Internal Triage controller
11. AI interface and Spring AI implementation
12. `TriageServiceImpl` and queue repository query
13. Notification stack
14. Global exception handlers
15. Tests

Following this order moves from system configuration to HTTP contracts, business
logic, persistence, integration boundaries, and finally verification.
