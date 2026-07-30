# MediQueue Complete Testing Guide

This guide is based on the controllers, DTOs, services, repositories, Feign client,
configuration, entities, and Flyway migrations currently present in this repository.
It documents implemented behavior only.

## Test conventions

- Gateway base URL: `http://localhost:8080`
- Direct service URLs:
  - Patient Service: `http://localhost:8081`
  - Triage Service: `http://localhost:8082`
  - Notification Service: `http://localhost:8083`
- Use ISO dates (`yyyy-MM-dd`) and times (`HH:mm:ss`).
- Replace sample future dates with dates that are still in the future when testing.
- Business IDs are generated from database IDs:
  - patient: `PAT-000001`
  - appointment: `APT-000001`
  - triage: `TRI-000001`
  - notification: `NOT-000001`
- All `/api/v1/**` examples below should normally be sent through the gateway with
  `Authorization: Bearer <JWT>`.
- Calls made directly to ports 8081-8083 bypass gateway JWT validation.

# 1. Project Startup

## Prerequisites

- Java 21
- Maven 3.9.x, or the Maven wrapper if it works in the local environment
- PostgreSQL listening on `localhost:5432`
- Internet access from Triage Service to `https://api.groq.com`
- A valid Groq API key for appointment assessment

The reactor uses Spring Boot 3.5.5, Spring Cloud 2025.0.0, and Spring AI 1.1.8.

## Environment variables

| Variable | Required | Used by | Current behavior |
|---|---:|---|---|
| `GROQ_API_KEY` | Yes for AI appointment tests | Triage Service | Defaults to `not-configured`, which will not authenticate successfully with Groq |
| `GROQ_MODEL` | No | Triage Service | Defaults to `openai/gpt-oss-120b` |
| `JWT_SECRET` | Yes for local HS256 testing unless JWKS is used | API Gateway | Raw UTF-8 secret; must contain at least 32 bytes |
| `JWT_JWK_SET_URI` | Alternative to `JWT_SECRET` | API Gateway | When nonblank, JWKS configuration takes precedence |
| `JWT_USER_ID_CLAIM` | No | API Gateway | Defaults to `sub` |
| `JWT_ROLE_CLAIM` | No | API Gateway | Defaults to `role` |

Database connection values are currently hard-coded, not environment-driven:

```text
host: localhost
port: 5432
username: mediqueue_app
password: MediQueue@123
```

## Databases and tables

Create three databases owned by, or accessible to, `mediqueue_app`:

```sql
CREATE ROLE mediqueue_app LOGIN PASSWORD 'MediQueue@123';
CREATE DATABASE patient_db OWNER mediqueue_app;
CREATE DATABASE triage_db OWNER mediqueue_app;
CREATE DATABASE notification_db OWNER mediqueue_app;
```

If the role already exists, omit the first statement. Flyway creates these tables
when each service starts:

| Database | Application tables | Flyway history |
|---|---|---|
| `patient_db` | `patients`, `appointments` | `flyway_schema_history` |
| `triage_db` | `triages` | `flyway_schema_history` |
| `notification_db` | `notifications` | `flyway_schema_history` |

Do not create application tables manually. JPA uses `ddl-auto=validate`; startup
fails if the Flyway-created schema does not match the entities.

## Build and automated tests

From the repository root:

```powershell
.\mvnw.cmd clean verify
```

If this checkout's wrapper cannot locate/download Maven, use an installed Maven:

```powershell
mvn clean verify
```

Build one module and its reactor dependencies:

```powershell
mvn -pl api-gateway -am clean test
mvn -pl patient-service -am clean test
mvn -pl triage-service -am clean test
mvn -pl notification-service -am clean test
```

Tests use H2 in PostgreSQL compatibility mode for the three database services.
Eureka is disabled in test properties.

## Startup order and commands

Set variables in each PowerShell window before starting the applicable service:

```powershell
$env:JWT_SECRET = "replace-with-a-local-secret-at-least-32-bytes"
$env:GROQ_API_KEY = "your-real-groq-key"
```

Recommended order:

1. PostgreSQL
2. Eureka Server
3. Triage Service
4. Patient Service
5. Notification Service
6. API Gateway

Run each in a separate terminal from the repository root:

```powershell
mvn -pl eureka-server spring-boot:run
mvn -pl triage-service spring-boot:run
mvn -pl patient-service spring-boot:run
mvn -pl notification-service spring-boot:run
mvn -pl api-gateway spring-boot:run
```

Expected ports:

| Application | Port | Eureka application name |
|---|---:|---|
| Eureka Server | 8761 | not registered with itself |
| API Gateway | 8080 | `API-GATEWAY` |
| Patient Service | 8081 | `PATIENT-SERVICE` |
| Triage Service | 8082 | `TRIAGE-SERVICE` |
| Notification Service | 8083 | `NOTIFICATION-SERVICE` |

Open `http://localhost:8761`. Confirm the gateway and all three business services
appear under registered instances and have status `UP`. Registration may take a
short interval. Eureka self-preservation is enabled.

# 2. API Gateway

## Routes

| Gateway path | Eureka destination |
|---|---|
| `/api/v1/patients/**` | `lb://patient-service` |
| `/api/v1/appointments/**` | `lb://patient-service` |
| `/api/v1/triages/**` | `lb://triage-service` |
| `/api/v1/notifications/**` | `lb://notification-service` |

`/internal/v1/triages/**` is intentionally not routed by the gateway.

## Public and protected paths

The filter's exact configured public paths are:

- `/error`
- `/actuator/health`

Every other request reaching the gateway requires a valid JWT, including every
gateway-routed business endpoint. The repository does not explicitly add Actuator
to every service; if `/actuator/health` is not available in the resolved runtime,
being public only means the JWT filter skips it—it does not guarantee a health
handler exists.

## JWT validation

`AuthenticationFilter`:

1. Requires `Authorization: Bearer <token>`.
2. Calls Spring Security's `JwtDecoder`.
3. Requires the configured user ID claim (default `sub`).
4. Requires the configured role claim (default `role`).
5. Replaces any client-supplied `X-User-Id` and `X-User-Role` values with trusted
   values from the JWT.
6. Forwards the request to the selected gateway route.

A role claim may be a string or a collection. Collections are forwarded as one
comma-separated `X-User-Role` value.

Invalid, missing, expired, or otherwise undecodable tokens return:

```json
{
  "timestamp": "2026-07-29T16:30:00Z",
  "status": 401,
  "error": "Unauthorized",
  "message": "Invalid or missing JWT token"
}
```

JWKS is chosen when `JWT_JWK_SET_URI` is nonblank. Otherwise, `JWT_SECRET` configures
HS256. The current decoder validates token integrity and standard time claims, but
the project does not configure issuer or audience validation.

The gateway does not perform login, registration, user lookup, or role-based
authorization. There is no implemented 403 role policy.

## Generate a valid local JWT

Use the same raw secret configured in `JWT_SECRET`. This PowerShell script creates
an HS256 token without requiring an authentication endpoint:

```powershell
$secret = "replace-with-a-local-secret-at-least-32-bytes"
$now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()

function ConvertTo-Base64Url([byte[]]$bytes) {
    [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}

$header = '{"alg":"HS256","typ":"JWT"}'
$payload = @{
    sub  = "PAT-000001"
    role = "PATIENT"
    iat  = $now
    exp  = $now + 3600
} | ConvertTo-Json -Compress

$headerPart = ConvertTo-Base64Url ([Text.Encoding]::UTF8.GetBytes($header))
$payloadPart = ConvertTo-Base64Url ([Text.Encoding]::UTF8.GetBytes($payload))
$unsigned = "$headerPart.$payloadPart"
$hmac = [Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($secret))
$signature = ConvertTo-Base64Url ($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($unsigned)))
$token = "$unsigned.$signature"
$token
```

Then:

```powershell
$env:JWT_SECRET = $secret
$jwt = $token
$headers = @{ Authorization = "Bearer $jwt" }
```

For appointment creation, `sub` must equal an existing Patient Service business
ID because the gateway-derived `X-User-Id` is used as the appointment's patient ID.
The role only needs to be present; its value is not authorized by downstream code.

# 3. Endpoint Documentation

## Shared response and error rules

- JSON enum values are uppercase names shown below.
- Timestamps are serialized from Java `LocalDateTime`.
- Patient Service's custom errors have `status`, `error`, `message`, `timestamp`.
- Triage and Notification validation errors use the same four fields and combine
  field messages as `field: message`.
- Patient Service does not currently have custom handlers for bean-validation,
  malformed JSON, database, or optimistic-lock exceptions. Those use Spring Boot's
  default error handling rather than the custom four-field response.
- Triage and Notification Services have custom handlers for bean validation (400),
  but unhandled AI/database/optimistic-lock errors use default error handling.

## PatientController

Controller: `com.mediqueue.patient_service.controller.PatientController`

### POST `/api/v1/patients`

- Gateway JWT: required
- Request fields:
  - `firstName`: required, nonblank, maximum 100
  - `lastName`: required, nonblank, maximum 100
  - `email`: required, valid email, maximum 255, unique
  - `phone`: required, nonblank, maximum 20, unique
  - `gender`: required; `MALE`, `FEMALE`, or `OTHER`
  - `dateOfBirth`: required date; the code does **not** require a past date
  - `bloodGroup`: optional; `A_POSITIVE`, `A_NEGATIVE`, `B_POSITIVE`,
    `B_NEGATIVE`, `AB_POSITIVE`, `AB_NEGATIVE`, `O_POSITIVE`, or `O_NEGATIVE`

```http
POST /api/v1/patients
Authorization: Bearer <JWT>
Content-Type: application/json

{
  "firstName": "Asha",
  "lastName": "Kumar",
  "email": "asha.kumar@example.com",
  "phone": "+919876543210",
  "gender": "FEMALE",
  "dateOfBirth": "1994-06-15",
  "bloodGroup": "O_POSITIVE"
}
```

Success: `201 Created`

```json
{
  "patientId": "PAT-000001",
  "firstName": "Asha",
  "lastName": "Kumar",
  "email": "asha.kumar@example.com",
  "phone": "+919876543210",
  "gender": "FEMALE",
  "dateOfBirth": "1994-06-15",
  "bloodGroup": "O_POSITIVE",
  "createdAt": "2026-07-29T22:10:00",
  "updatedAt": "2026-07-29T22:10:00"
}
```

Errors: `401` gateway JWT failure; `400` invalid body/default Patient Service error;
`409` duplicate email (`Email already exists.`) or phone
(`Phone number already exists.`); `500` database/unhandled failure.

### GET `/api/v1/patients/{patientId}`

- JWT required; no body.
- Success: `200` with the `PatientResponse` shape above.
- Errors: `401`; `404` with `Patient not found : PAT-...`.

### GET `/api/v1/patients`

- JWT required; no body.
- Success: `200` with a JSON array of `PatientResponse`; empty database returns `[]`.
- Errors: `401`, or `500` on unhandled database failure.

### PUT `/api/v1/patients/{patientId}`

Email and patient ID cannot be changed by this endpoint.

```json
{
  "firstName": "Asha",
  "lastName": "Sharma",
  "phone": "+919876543211",
  "gender": "FEMALE",
  "dateOfBirth": "1994-06-15",
  "bloodGroup": "A_POSITIVE"
}
```

Fields are all required except `bloodGroup`; name maxima are 100 and phone maximum
is 20. Success: `200 PatientResponse`. Errors: `401`, `400` validation/default
error, `404` unknown patient, or database unique-constraint/unhandled error if the
new phone belongs to another patient.

### DELETE `/api/v1/patients/{patientId}`

- JWT required; no body.
- Success: `204 No Content`.
- Errors: `401`, `404`, or an unhandled database constraint error when appointments
  still reference the patient. There is no cascading appointment delete.

## AppointmentController

Controller: `com.mediqueue.patient_service.controller.AppointmentController`

### POST `/api/v1/appointments`

The controller requires `X-User-Id`; through the gateway it is generated from the
JWT user-ID claim. Do not manually trust a client-supplied value.

Request fields:

- `doctorId`: required, nonblank, maximum 50
- `appointmentDate`: required and `@FutureOrPresent`
- `appointmentTime`: required
- `symptoms`: required, nonblank, maximum 1000

The service additionally requires the combined date/time to be strictly after the
server's current time.

```http
POST /api/v1/appointments
Authorization: Bearer <JWT whose sub is an existing patient ID>
Content-Type: application/json

{
  "doctorId": "DOC-100",
  "appointmentDate": "2027-01-20",
  "appointmentTime": "10:30:00",
  "symptoms": "Persistent fever, cough, and shortness of breath"
}
```

Success: `201 Created`

```json
{
  "appointmentId": "APT-000001",
  "patientId": "PAT-000001",
  "doctorId": "DOC-100",
  "appointmentDate": "2027-01-20",
  "appointmentTime": "10:30:00",
  "appointmentStatus": "SCHEDULED",
  "priority": "HIGH",
  "estimatedWaitTime": 15,
  "recommendedDepartment": "Pulmonology",
  "queuePosition": 1,
  "createdAt": "2026-07-29T22:15:00",
  "updatedAt": "2026-07-29T22:15:00",
  "version": 1
}
```

AI values vary. Errors: `401`; `400` validation or nonfuture combined time;
`404` when JWT `sub` is not an existing patient; `409` occupied doctor/date/time;
`502` Triage Service rejects the call, returns malformed data, or Groq/Triage
processing returns an HTTP error; `503` retryable/unavailable Triage Service;
`500` unhandled persistence failure.

The appointment is not saved when triage fails. There is no distributed transaction:
if Triage Service commits its triage and Patient Service later fails to save the
appointment, the triage remains.

### GET `/api/v1/appointments/{appointmentId}`

- JWT required; no body.
- Success: `200 AppointmentResponse`.
- Errors: `401`, `404` (`Appointment not found: ...`).
- Current limitation: `priority`, `estimatedWaitTime`, `recommendedDepartment`,
  and `queuePosition` are not appointment entity columns. They are populated only
  in the immediate create response and will be `null` on later reads.

### GET `/api/v1/appointments`

- Optional query: `patientId`.
- `GET /api/v1/appointments` returns every appointment.
- `GET /api/v1/appointments?patientId=PAT-000001` validates that patient and returns
  that patient's records ordered by appointment date and time.
- Blank `patientId` behaves as no filter.
- Success: `200` array of `AppointmentResponse`.
- Errors: `401`; `404` for an unknown nonblank patient filter.

There is no ownership check: any valid JWT can request all appointments or another
patient's appointments.

### PUT `/api/v1/appointments/{appointmentId}`

```json
{
  "doctorId": "DOC-100",
  "appointmentDate": "2027-01-20",
  "appointmentTime": "10:30:00",
  "appointmentStatus": "CONFIRMED"
}
```

All fields are required. Date is `@FutureOrPresent`. Status values are `SCHEDULED`,
`CONFIRMED`, `COMPLETED`, `CANCELLED`.

Allowed transitions:

- same status to same status
- `SCHEDULED` to `CONFIRMED` or `CANCELLED`
- `CONFIRMED` to `COMPLETED` or `CANCELLED`

For requested `CANCELLED` or `COMPLETED`, service-level future and duplicate-slot
checks are skipped. The database unique constraint still exists.

Success: `200 AppointmentResponse`. Errors: `401`, `400` validation/nonfuture time/
invalid transition, `404`, `409` duplicate slot, or unhandled database conflict.
This endpoint does not call Triage Service again.

### DELETE `/api/v1/appointments/{appointmentId}`

- JWT required; no body.
- Success: `204`.
- Errors: `401`, `404`, or unhandled database failure.
- This is a hard delete; no corresponding triage is deleted.

## TriageController

Controller: `com.mediqueue.triage_service.controller.TriageController`

### POST `/api/v1/triages`

This is the manual, deterministic triage creation endpoint. It does not call AI.

```json
{
  "patientId": "PAT-000001",
  "severity": "HIGH",
  "symptoms": "Persistent fever and shortness of breath",
  "department": "Pulmonology",
  "assignedDoctor": "DOC-100"
}
```

Validation: patient ID required/max 20; severity required (`LOW`, `MEDIUM`, `HIGH`,
`CRITICAL`); symptoms required/max 1000; department required/max 100;
assigned doctor optional/max 100.

Success: `201`

```json
{
  "triageId": "TRI-000001",
  "patientId": "PAT-000001",
  "severity": "HIGH",
  "status": "WAITING",
  "priorityScore": 75,
  "estimatedWaitMinutes": 15,
  "symptoms": "Persistent fever and shortness of breath",
  "assignedDoctor": "DOC-100",
  "department": "Pulmonology",
  "createdAt": "2026-07-29T22:16:00",
  "updatedAt": "2026-07-29T22:16:00"
}
```

Deterministic mapping is `LOW=25/60 minutes`, `MEDIUM=50/30`,
`HIGH=75/15`, `CRITICAL=100/5`. Errors: `401`, `400` validation,
`409` because one triage already exists for the patient, or `500`.
Triage Service does not verify the patient against Patient Service.

### GET `/api/v1/triages/{triageId}`

- JWT required; success `200 TriageResponse`.
- Errors: `401`, `404` (`Triage not found: ...`).

### GET `/api/v1/triages/patient/{patientId}`

- JWT required; success `200 TriageResponse`.
- Errors: `401`, `404` (`Triage not found for patient: ...`).

### GET `/api/v1/triages`

- JWT required; success `200` array; empty database returns `[]`.
- Errors: `401` or unhandled database failure.

### PUT `/api/v1/triages/{triageId}`

```json
{
  "severity": "CRITICAL",
  "status": "IN_PROGRESS",
  "symptoms": "Breathing difficulty has worsened",
  "department": "Emergency",
  "assignedDoctor": "DOC-200"
}
```

Validation: severity and status required; symptoms and department required with
maxima 1000/100; assigned doctor optional/max 100. Status values are `WAITING`,
`IN_PROGRESS`, `COMPLETED`, `CANCELLED`. Priority and wait are recalculated from
severity, regardless of values currently in the row.

Success: `200 TriageResponse`. Errors: `401`, `400`, `404`, or `500`.
No triage status-transition restrictions are implemented.

### DELETE `/api/v1/triages/{triageId}`

- JWT required; success `204`.
- Errors: `401`, `404`, or `500`.

## InternalTriageController

Controller: `com.mediqueue.triage_service.controller.InternalTriageController`

### POST `http://localhost:8082/internal/v1/triages/assessments`

This endpoint is called by Patient Service's OpenFeign client. It is not exposed by
the gateway route configuration and does not itself validate JWT.

```json
{
  "patientId": "PAT-000001",
  "doctorId": "DOC-100",
  "appointmentDate": "2027-01-20",
  "appointmentTime": "10:30:00",
  "symptoms": "Persistent fever, cough, and shortness of breath"
}
```

Validation: patient ID required/max 20; doctor ID required/max 50; date required
and future-or-present; time required; symptoms required/max 1000.

Success: `200`

```json
{
  "priority": "HIGH",
  "estimatedWaitTime": 15,
  "recommendedDepartment": "Pulmonology",
  "queuePosition": 1
}
```

The AI must return `LOW`, `MEDIUM`, `HIGH`, or `CRITICAL`, wait time 0-240, and a
nonblank department. Queue position is:

```text
1 + count(WAITING triages for other patients with priority_score >= this score)
```

The endpoint creates a triage if the patient has none or updates that patient's
existing triage. Errors: `400` validation; unhandled `500` for invalid AI output,
unsupported priority, Groq failure, or database failure.

## NotificationController

Controller: `com.mediqueue.notification_service.controller.NotificationController`

### POST `/api/v1/notifications`

```json
{
  "patientId": "PAT-000001",
  "recipientEmail": "asha.kumar@example.com",
  "subject": "Appointment scheduled",
  "message": "Your appointment has been scheduled.",
  "notificationType": "EMAIL"
}
```

Validation: patient ID required/max 20; recipient required/valid email/max 255;
subject required/max 255; message required/max 2000; type required and one of
`EMAIL`, `SMS`, `PUSH`.

Success: `201`

```json
{
  "notificationId": "NOT-000001",
  "patientId": "PAT-000001",
  "recipientEmail": "asha.kumar@example.com",
  "subject": "Appointment scheduled",
  "message": "Your appointment has been scheduled.",
  "notificationType": "EMAIL",
  "notificationStatus": "PENDING",
  "createdAt": "2026-07-29T22:20:00",
  "updatedAt": "2026-07-29T22:20:00"
}
```

Errors: `401`, `400`, or unhandled `500`. Patient existence is not checked.
No email, SMS, or push message is actually sent.

### GET `/api/v1/notifications/{notificationId}`

- JWT required; success `200 NotificationResponse`.
- Errors: `401`, `404` (`Notification not found: ...`).

### GET `/api/v1/notifications`

- JWT required; success `200` array; empty database returns `[]`.
- Errors: `401` or `500`.

### PUT `/api/v1/notifications/{notificationId}`

```json
{
  "recipientEmail": "asha.kumar@example.com",
  "subject": "Appointment confirmed",
  "message": "Your appointment is confirmed.",
  "notificationType": "EMAIL",
  "notificationStatus": "SENT"
}
```

All fields are required. Email and length rules match create. Status is `PENDING`,
`SENT`, or `FAILED`. Success: `200 NotificationResponse`. Errors: `401`, `400`,
`404`, or `500`. Any status transition is accepted; status does not prove delivery.

### DELETE `/api/v1/notifications/{notificationId}`

- JWT required; success `204`.
- Errors: `401`, `404`, or `500`.

# 4. End-to-End Flow Tests

## Primary appointment flow

1. Start PostgreSQL and all applications in the startup order.
2. Verify Eureka shows `PATIENT-SERVICE`, `TRIAGE-SERVICE`,
   `NOTIFICATION-SERVICE`, and `API-GATEWAY`.
3. Create a temporary JWT containing `sub` and `role`.
4. Create a patient through `POST /api/v1/patients`.
5. Regenerate the JWT so `sub` is the returned `patientId`.
6. Create an appointment through `POST /api/v1/appointments`.

Expected internal sequence:

```text
Client
  -> API Gateway validates JWT and overwrites X-User-Id/X-User-Role
  -> Patient Service validates patient, future time, and free doctor slot
  -> OpenFeign resolves triage-service through Eureka/load balancing
  -> POST /internal/v1/triages/assessments
  -> Triage Service calls Spring AI ChatClient
  -> Spring AI calls Groq's OpenAI-compatible endpoint
  -> AI result is validated
  -> Triage Service computes queue position and commits triages row
  -> Feign returns assessment
  -> Patient Service saves appointment and commits
  -> Gateway returns 201 response
```

Verify:

- The response appointment patient ID equals the JWT `sub`, not a client header.
- The appointment status is `SCHEDULED`.
- The response has all four triage outputs.
- `patient_db.appointments` has one new row.
- `triage_db.triages` has one row for that patient with the AI result.
- `notification_db.notifications` is unchanged; notification integration is not
  implemented.

Repeat appointment creation for the same patient with a different free slot. The
existing triage row is updated rather than a second triage row being inserted.

## Manual CRUD flow

Test each controller in this order to retain IDs:

1. Create, get, list, update a patient.
2. Create, get, filter-list, update an appointment.
3. Get the appointment-created triage by patient; update and list it.
4. Create, get, update, and list a notification manually.
5. Delete notification, appointment, triage, then patient.

Delete the appointment before deleting its patient because the database foreign key
does not cascade.

# 5. Integration Tests

## Gateway to Eureka and downstream services

- Caller: API Gateway
- Callee: Eureka, then Patient/Triage/Notification Service
- Paths: the four route patterns listed in section 2
- Request transformation: verified JWT claims overwrite `X-User-Id` and
  `X-User-Role`
- Response: downstream status/body passes back through the gateway
- Database: depends on endpoint
- Failure: no service instance/routing failure produces a gateway/server error;
  no custom gateway fallback is implemented
- Rollback: gateway has no database transaction

## Patient Service to Triage Service

- Caller: `TriageClient` in Patient Service
- Callee: Eureka service ID `triage-service`
- Endpoint: `POST /internal/v1/triages/assessments`
- Request: exact five-field `AppointmentTriageRequest` documented above
- Response: priority, estimated wait time, recommended department, queue position
- Database updates: Triage Service inserts or updates one `triages` row per patient;
  Patient Service subsequently inserts an `appointments` row
- Failure before appointment save: Patient transaction does not persist appointment
- Failure mapping: retryable Feign error -> `503`; other Feign/invalid response ->
  `502`
- Rollback: local Patient Service transaction rolls back its own database only.
  Triage Service's committed row cannot be rolled back by Patient Service.
- Retry/circuit breaker: no Resilience4j and Spring AI retry is explicitly set to
  one attempt

## Triage Service to Groq

- Caller: Spring AI `ChatClient`
- Provider adapter: Spring AI OpenAI abstraction
- Base URL: `https://api.groq.com/openai/v1`
- Model: `GROQ_MODEL` or `openai/gpt-oss-120b`
- Input: symptoms, appointment date/time, doctor ID plus the system prompt
- Expected structured response: `AiTriageAssessment`
- Database update occurs only after AI response validation
- Groq/parse failure: internal endpoint returns an unhandled server error and does
  not save that triage transaction

## Notification integrations

No service calls Notification Service. It has no Feign client, mail sender, Kafka
producer/consumer, SMS client, or push provider. Only direct CRUD and its own
PostgreSQL database are implemented.

There is also no Patient-to-Notification foreign key or patient lookup. A
notification can be created for a nonexistent patient ID.

# 6. Database Verification

Connect with:

```powershell
psql -h localhost -p 5432 -U mediqueue_app -d patient_db
```

## Patient database

```sql
SELECT id, patient_id, first_name, last_name, email, phone, gender,
       date_of_birth, blood_group, created_at, updated_at, version
FROM patients
ORDER BY id;

SELECT id, appointment_id, patient_id, doctor_id, appointment_date,
       appointment_time, appointment_status, created_at, updated_at, version
FROM appointments
ORDER BY id;

SELECT doctor_id, appointment_date, appointment_time, COUNT(*)
FROM appointments
GROUP BY doctor_id, appointment_date, appointment_time
HAVING COUNT(*) > 1;

SELECT a.*
FROM appointments a
LEFT JOIN patients p ON p.patient_id = a.patient_id
WHERE p.patient_id IS NULL;

SELECT installed_rank, version, description, type, script, checksum,
       installed_on, success
FROM flyway_schema_history
ORDER BY installed_rank;
```

Expected Flyway versions: `1` patient table and `2` appointment table.

## Triage database

```sql
SELECT id, triage_id, patient_id, severity, status, priority_score,
       estimated_wait_minutes, symptoms, assigned_doctor, department,
       created_at, updated_at, version
FROM triages
ORDER BY priority_score DESC, id;

SELECT patient_id, COUNT(*)
FROM triages
GROUP BY patient_id
HAVING COUNT(*) > 1;

SELECT installed_rank, version, description, script, checksum,
       installed_on, success
FROM flyway_schema_history
ORDER BY installed_rank;
```

Expected Flyway version: `1`.

## Notification database

```sql
SELECT id, notification_id, patient_id, recipient_email, subject, message,
       notification_type, notification_status, created_at, updated_at, version
FROM notifications
ORDER BY id;

SELECT notification_status, COUNT(*)
FROM notifications
GROUP BY notification_status;

SELECT installed_rank, version, description, script, checksum,
       installed_on, success
FROM flyway_schema_history
ORDER BY installed_rank;
```

Expected Flyway version: `1`.

# 7. Failure Tests

For every mutating failure, compare row counts before and after.

| Test | How to execute | Expected result |
|---|---|---|
| Missing JWT | Omit `Authorization` at gateway | `401` fixed gateway JSON |
| Invalid JWT | Send `Bearer not-a-jwt` | `401` |
| Expired JWT | Generate token with `exp` in the past | `401` |
| Wrong signature | Sign with a different 32+ byte secret | `401` |
| Missing `sub` | Validly sign a token without configured user claim | `401` |
| Missing `role` | Validly sign a token without configured role claim | `401` |
| Unknown patient appointment | Use valid JWT with `sub=PAT-999999` | `404`; no appointment or triage created |
| Past appointment date | Submit yesterday | `400`; bean validation |
| Today, past/equal time | Submit today with time not after server now | `400`, `Appointment date and time must be in the future.` |
| Duplicate appointment | Reuse doctor/date/time | `409`; triage is not called because slot validation occurs first |
| Invalid appointment transition | Move `SCHEDULED` directly to `COMPLETED` | `400` |
| Unknown appointment | GET/PUT/DELETE nonexistent ID | `404` |
| Duplicate patient email | Create second patient with same email | `409` |
| Duplicate patient phone | Create second patient with same phone | `409` |
| Delete referenced patient | Delete patient that has an appointment | database constraint failure; currently unhandled |
| Triage Service down | Stop port 8082/unregister service, then create appointment | normally `503` for retryable Feign failure; no appointment |
| Triage HTTP failure | Make internal endpoint return 4xx/5xx, e.g. invalid Groq configuration | Patient Service maps Feign error to `502`; no appointment |
| Groq invalid key | Set bad `GROQ_API_KEY` and restart Triage Service | internal call fails; appointment returns `502`; no new appointment/triage |
| Groq unavailable | Block network/DNS to Groq | Triage server error, then appointment `502` or `503` depending on resulting Feign exception; no appointment |
| Invalid AI structure | Stub provider to return unsupported priority, blank department, or wait outside 0-240 | internal `500`; no triage save; appointment `502` |
| Null/invalid Feign response | Stub internal endpoint to return null/missing fields/queue `<1` | `502`; no appointment |
| Patient DB down | Stop PostgreSQL or revoke access | Patient endpoint fails with unhandled server error |
| Triage DB down | Stop DB while assessing | internal server error, appointment `502`; no appointment |
| Notification DB down | Stop DB and call CRUD | unhandled server error |
| Validation errors | Omit each required field, send blanks, over-limit strings, bad email/enums/date/time | `400`; Patient error format may be default, Triage/Notification use custom handler |
| Duplicate manual triage | POST twice for same patient | second call `409` |
| Unknown triage/notification | GET/PUT/DELETE nonexistent ID | `404` |
| Malformed JSON | Send broken JSON | `400` default Spring error |
| Wrong content type | Send body without JSON content type | normally `415` |
| Wrong HTTP method | e.g. PATCH an endpoint | normally `405` |
| No gateway route | Call `/internal/v1/triages/assessments` on port 8080 | JWT required first; with JWT, no matching configured route/handler |

## Optimistic locking

All four entities use a JPA `@Version` column. Only `AppointmentResponse` exposes
the version, and no update request accepts a version or `If-Match`. Therefore an
API client cannot deliberately submit a stale version.

To test actual optimistic locking, run a repository/service integration test with
two concurrent transactions:

1. Load the same entity in transaction A and B.
2. Commit A.
3. Modify and commit B.
4. Expect an optimistic-lock exception from B.

There is no custom optimistic-lock handler, so a collision reaching an HTTP request
will currently be an unhandled server error, not a documented `409`.

## Partial-commit test

To demonstrate the absence of a distributed transaction:

1. Allow Triage Service and Groq to succeed.
2. Cause Patient Service persistence to fail after Feign returns (for example,
   temporarily make `patient_db` unavailable at that point in a controlled test).
3. Verify no appointment committed.
4. Verify the triage row may remain committed in `triage_db`.

# 8. Security Tests

## JWT matrix

Test missing, malformed, expired, wrong-signature, missing-claim, string-role, and
array-role tokens. All invalid cases must be `401`. Valid array roles should reach
the service as a comma-separated header.

## Spoofed identity headers

Send:

```http
Authorization: Bearer <token with sub PAT-000001 and role PATIENT>
X-User-Id: PAT-999999
X-User-Role: ADMIN
```

Create an appointment and verify its `patientId` is `PAT-000001`. This proves the
gateway wrapper replaces spoofed values. Repeat with different header casing.

## Direct-port bypass

Call a service directly without JWT:

```http
GET http://localhost:8081/api/v1/patients
```

The current architecture accepts this call because downstream services do not
validate JWT. Production network policy must prevent untrusted clients from
reaching service ports; that network policy is outside this repository.

Direct appointment creation still requires an `X-User-Id` header because the
controller declares it. Directly supplied values are not trustworthy.

## Authorization expectations

- Unauthorized/missing JWT at gateway: `401`.
- Forbidden by role: not applicable; no endpoint checks `X-User-Role`.
- Cross-patient reads/updates: currently allowed for any valid JWT.
- Internal Triage endpoint: unauthenticated on direct service port.

# 9. Architecture Verification

| Concern | Verification |
|---|---|
| Gateway routing | Call every `/api/v1` group through 8080; correlate gateway and destination logs |
| Eureka discovery | Confirm four instances in dashboard; stop a service and observe its registration disappear after lease expiry |
| OpenFeign | Create appointment; Triage logs must show `/internal/v1/triages/assessments`; no direct hard-coded 8082 URL is used by the client |
| JWT validation | Run security matrix; verify invalid tokens never reach service logs |
| Trusted headers | Run spoof test and check persisted appointment patient ID |
| Flyway | Start against empty databases; inspect `flyway_schema_history`; restart and verify migrations are not rerun |
| JPA schema validation | Deliberately test only in a disposable DB by changing a required column; service should fail startup because `ddl-auto=validate` |
| Patient transaction | Cause triage failure and verify no appointment row |
| Transaction boundary | Run partial-commit test and confirm no cross-database rollback |
| Spring AI | Triage logs and successful structured assessment prove `ChatClient` path; code does not call Groq REST directly |
| Groq | Use real key and confirm model response; then bad key and confirm failure behavior |
| Queue logic | Seed waiting triages at priority scores 25/50/75/100 and assess another patient; verify only other WAITING rows with score >= new score are counted |
| Notification Service | CRUD changes `notifications`; confirm no message is delivered because delivery integration does not exist |

The Common module's `ApiResponse<T>` record exists, but current controllers return
their DTOs directly and do not wrap responses in it.

# 10. Final Checklist

## Build and startup

- [ ] Java 21 is active.
- [ ] `mvn clean verify` succeeds for the entire reactor.
- [ ] PostgreSQL role and all three databases exist.
- [ ] Flyway migrations succeed with no checksum errors.
- [ ] Eureka starts on 8761.
- [ ] Triage, Patient, Notification, and Gateway register as `UP`.
- [ ] Gateway starts with either a valid 32+ byte HS256 secret or a reachable JWKS.
- [ ] Triage starts with a valid Groq key and configured/default model.

## API and data

- [ ] All 22 controller endpoints have been exercised.
- [ ] Patient create/get/list/update/delete work.
- [ ] Appointment create/get/list/filter/update/delete work.
- [ ] Manual triage create/get/get-by-patient/list/update/delete work.
- [ ] Internal AI assessment works directly and through appointment creation.
- [ ] Notification create/get/list/update/delete work.
- [ ] Generated business ID formats are correct.
- [ ] Doctor slot uniqueness is enforced.
- [ ] One triage per patient is enforced.
- [ ] Flyway and application row SQL checks pass.

## End-to-end integrations

- [ ] Gateway routes each public API group through Eureka.
- [ ] Feign resolves `triage-service` and calls the exact internal endpoint.
- [ ] Spring AI receives appointment details and produces structured output.
- [ ] Groq returns a supported priority, 0-240 minute wait, and department.
- [ ] Queue position matches repository business logic.
- [ ] Appointment is persisted only after successful triage response.
- [ ] Triage failure leaves appointment count unchanged.
- [ ] Partial-commit behavior is understood and documented.
- [ ] Notification is confirmed as CRUD-only, with no delivery integration.

## Security and failures

- [ ] Missing, malformed, expired, and wrong-signature JWTs return `401`.
- [ ] Missing configured user/role claims return `401`.
- [ ] Spoofed identity headers are overwritten.
- [ ] Direct service ports are not exposed to untrusted networks.
- [ ] Validation, duplicates, unknown IDs, past times, invalid transitions, service
  outages, Groq failures, and DB failures have been exercised.
- [ ] Optimistic locking has been verified with a concurrent integration test.
- [ ] No 403 behavior is expected because role authorization is not implemented.

The application is fully working according to the current code when all applicable
items above pass. Notification delivery, role-based endpoint authorization,
issuer/audience JWT validation, gateway protection of direct service ports, and
distributed rollback are not implemented features and should not be marked as test
failures unless the project requirements are changed.
