# Campus Lost and Found Architecture and Implementation

## Table of Contents

1. [Introduction](#1-introduction)
2. [Project Scope](#2-project-scope)
3. [Technology and Library Decisions](#3-technology-and-library-decisions)
4. [Application Architecture](#4-application-architecture)
5. [Component Relationships](#5-component-relationships)
6. [Data Model and ER Diagram](#6-data-model-and-er-diagram)
7. [Authentication and Security Flow](#7-authentication-and-security-flow)
8. [End-to-End Process Flows](#8-end-to-end-process-flows)
9. [API Interface](#9-api-interface)
10. [Deployment and Runtime](#10-deployment-and-runtime)
11. [Build and Verification](#11-build-and-verification)
12. [Error Handling and API Responses](#12-error-handling-and-api-responses)
13. [Testing Strategy](#13-testing-strategy)
14. [Logging, Monitoring, and Operations](#14-logging-monitoring-and-operations)
15. [Backup and Recovery](#15-backup-and-recovery)
16. [Scalability and Performance](#16-scalability-and-performance)
17. [Risks and Mitigations](#17-risks-and-mitigations)
18. [Requirements Traceability](#18-requirements-traceability)
19. [Glossary](#19-glossary)
20. [Suggested Future Enhancements](#20-suggested-future-enhancements)
12. [Error Handling and API Responses](#12-error-handling-and-api-responses)
13. [Testing Strategy](#13-testing-strategy)
14. [Logging, Monitoring, and Operations](#14-logging-monitoring-and-operations)
15. [Backup and Recovery](#15-backup-and-recovery)
16. [Scalability and Performance](#16-scalability-and-performance)
17. [Risks and Mitigations](#17-risks-and-mitigations)
18. [Requirements Traceability](#18-requirements-traceability)
19. [Glossary](#19-glossary)

## 1. Introduction

Campus Lost and Found is a full-stack web application for reporting lost belongings, publishing found items, submitting ownership claims, and managing records as an administrator. It replaces a single-process Java prototype with a maintainable three-tier architecture:

- Angular 20 provides the browser interface.
- Spring Boot 3.5 provides REST APIs and business rules.
- PostgreSQL provides persistent relational storage.

The application runs locally on Windows through Angular CLI, Gradle, and Docker Desktop. Browser requests use HTTP JSON, and database access uses parameterized Spring JDBC SQL.

## 2. Project Scope

### In scope

- Student registration and login
- Administrator login
- Student lost-item reports
- Student found-item reports
- Found-item browsing and filtering
- Student ownership claims
- Administrator claim approval or rejection
- Administrator lost/found report status updates
- Administrator student directory
- Dashboard counts
- PostgreSQL persistence
- Docker database setup
- Local Windows development and build instructions

### Functional Requirements

| ID | Requirement |
|---|---|
| FR-01 | Students can register with USN, name, email, phone, and password |
| FR-02 | Students and administrators can authenticate |
| FR-03 | Protected APIs accept a bearer token and reject missing or invalid sessions |
| FR-04 | Students can create, read, update, and delete their own lost reports |
| FR-05 | Students can create, read, update, and delete their own found reports |
| FR-06 | Students can search available found items by text and category |
| FR-07 | Students can submit only one pending claim for the same found item |
| FR-08 | Administrators can view all students and reports |
| FR-09 | Administrators can update lost/found report statuses |
| FR-10 | Administrators can approve or reject claims |
| FR-11 | The backend creates missing database tables at startup |
| FR-12 | The backend seeds or refreshes the demo administrator |

### Non-Functional Requirements

| Area | Requirement |
|---|---|
| Platform | Windows 10 or 11, Docker Desktop, Java 21, Node.js 20 or newer |
| Security | BCrypt passwords, bearer authorization, role checks, parameterized SQL |
| Reliability | Idempotent database schema and sample-data scripts |
| Usability | Responsive Angular interface with role-specific navigation |
| Maintainability | Controller, service, configuration, and Angular service separation |
| Portability | Gradle wrapper and Docker Compose for repeatable setup |
| Persistence | Dedicated `lost_find_db` PostgreSQL database |
| API format | JSON request and response bodies |

### Out of Scope

- External email or SMS notifications
- Production identity provider integration
- OAuth, JWT signing, or refresh tokens
- Public file/object storage
- Real-time WebSockets
- Kubernetes deployment
- Mobile applications

## 3. Technology and Library Decisions

| Layer | Technology | Version | Reason |
|---|---|---|---|
| UI | Angular | 20.3 | Standalone components, reactive browser interface, routing-ready structure |
| UI language | TypeScript | 5.9 | Typed frontend models and API integration |
| UI styling | SCSS/CSS | Native | Responsive custom interface without extra UI framework dependencies |
| Frontend HTTP | Angular HttpClient | Angular 20 | API calls and headers |
| Backend runtime | Java | 21 | Modern LTS runtime |
| Backend framework | Spring Boot | 3.5.7 | REST controllers, dependency injection, embedded Tomcat |
| Build tool | Gradle | 8.14.3 | Reproducible builds with wrapper |
| Password security | Spring Security Crypto | 6.5.6 | BCrypt password encoding and matching |
| Data access | Spring JDBC JdbcTemplate | Spring Boot managed | Parameterized SQL and PostgreSQL integration |
| Database | PostgreSQL | 16 | Relational integrity and Docker support |
| PostgreSQL driver | org.postgresql:postgresql | Spring-managed | JDBC connectivity |
| Container runtime | Docker Desktop | Current | PostgreSQL lifecycle and persistent data volume |

Gradle wrapper files are intentionally retained in the repository. The wrapper downloads the pinned distribution. `GRADLE_USER_HOME` can be moved outside the project to reuse caches.

## 4. Application Architecture

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart TD
    subgraph Browser["Browser Presentation"]
        Angular["Angular 20 SPA"]
        Local["Browser Local Storage"]
    end
    subgraph AppServer["Spring Boot API"]
        AuthAPI["Authentication Controllers"]
        ReportAPI["Lost Found and Claim APIs"]
        Error["Global Exception Handler"]
        AuthSvc["Authentication Service"]
        AppSvc["Application Service"]
    end
    subgraph Persistence["PostgreSQL Persistence"]
        Jdbc["JdbcTemplate"]
        Db[("lost_find_db")]
    end
    subgraph Infra["Docker Desktop"]
        Postgres["PostgreSQL 16 Container"]
    end

    Angular -->|"REST JSON"| AuthAPI
    Angular -->|"REST JSON"| ReportAPI
    Angular -->|"stores session data"| Local
    AuthAPI -->|"login register logout"| AuthSvc
    ReportAPI -->|"business operations"| AppSvc
    AuthAPI -.->|"maps API errors"| Error
    ReportAPI -.->|"maps API errors"| Error
    AuthSvc -->|"SQL"| Jdbc
    AppSvc -->|"SQL"| Jdbc
    Jdbc -->|"JDBC 5432"| Postgres
    Postgres -->|"hosts"| Db
```

### Data Storage and External Services

The dedicated `lost_find_db` contains six primary tables: `student`, `item`, `admin`, `lost_report`, `found_report`, and `claim`. No external APIs, message brokers, caches, object stores, or email providers are currently used.

### Key Architectural Decisions

- Angular communicates through a development proxy for `/api`.
- REST controllers perform HTTP mapping and delegate business operations.
- Services contain role checks, password handling, report workflows, and SQL behavior.
- `JdbcTemplate` keeps SQL explicit and uses parameter binding.
- Tokens are stored in a concurrent in-memory map; restarting the backend invalidates sessions.
- CORS is restricted to `http://localhost:4200` in the backend configuration.

## 5. Component Relationships

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    subgraph cPresentation["Angular Presentation"]
        cApp["App Component"]
        cApi["ApiService"]
    end
    subgraph cWeb["Spring REST Layer"]
        cAuthCtrl["AuthController"]
        cAppCtrl["AppController"]
        cStatusCtrl["StatusController"]
        cAdvice["ApiExceptionHandler"]
    end
    subgraph cLogic["Spring Business Layer"]
        cAuthSvc["AuthService"]
        cAppSvc["AppService"]
        cSeed["AdminSeed"]
    end
    subgraph cCross["Cross Cutting"]
        cCors["WebConfig CORS"]
        cWebErr["REST Exception Mapping"]
    end
    subgraph cData["Data and Infrastructure"]
        cJdbc["JdbcTemplate"]
        cSchema[("PostgreSQL")]
    end

    cApp -->|"calls"| cApi
    cApi -->|"Bearer and JSON"| cAuthCtrl
    cApi -->|"Bearer and JSON"| cAppCtrl
    cApi -->|"status"| cStatusCtrl
    cAuthCtrl -->|"delegates"| cAuthSvc
    cAppCtrl -->|"delegates"| cAppSvc
    cAuthSvc -->|"parameter SQL"| cJdbc
    cAppSvc -->|"parameter SQL"| cJdbc
    cJdbc -->|"JDBC"| cSchema
    cSeed -->|"seed admin"| cAuthSvc
    cCors -.->|"allows Angular origin"| cApi
    cAdvice -->|"maps HTTP errors"| cWebErr
```

### Component Inventory

| Component | Layer | Responsibility |
|---|---|---|
| App | Angular presentation | Authentication views, role navigation, dashboards, reports, and claims |
| ApiService | Angular integration | Configures bearer headers and sends HTTP requests |
| AuthController | REST API | Registration, login, logout, and current-user API |
| AppController | REST API | Dashboard, reports, claims, and administrator operations |
| StatusController | REST API | Root status and health endpoints |
| ApiExceptionHandler | REST cross-cutting | Maps API, duplicate-key, missing-resource, and unexpected errors |
| AuthService | Business logic | BCrypt hashing, login, token sessions, and role checks |
| AppService | Business logic | SQL workflows for dashboards, reports, claims, and administration |
| AdminSeed | Startup | Creates or refreshes the demo administrator |
| WebConfig | Cross-cutting | Angular CORS configuration |
| JdbcTemplate | Data access | Executes parameterized SQL statements |
| PostgreSQL | Persistence | Stores all application records |

## 6. Data Model and ER Diagram

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    subgraph Tables["lost_find_db"]
        Student[("STUDENT")]
        Item[("ITEM")]
        Admin[("ADMIN")]
        Lost[("LOST_REPORT")]
        Found[("FOUND_REPORT")]
        Claim[("CLAIM")]
    end

    Student -->|"owns"| Lost
    Student -->|"owns"| Found
    Student -->|"submits"| Claim
    Item -->|"described by"| Lost
    Item -->|"described by"| Found
    Found -->|"target of"| Claim
    Admin -.->|"reviews"| Lost
    Admin -.->|"reviews"| Found
    Admin -.->|"reviews"| Claim
```

| Table | Primary fields | Relationships |
|---|---|---|
| STUDENT | student_id, usn, name, email, phone, password_hash | Parent of lost reports, found reports, and claims |
| ITEM | item_id, item_name, category, description, photo_url | Referenced by lost and found reports |
| ADMIN | admin_id, username, password_hash | Optional reviewer for reports and claims |
| LOST_REPORT | lost_report_id, student_id, item_id, lost_date, location, status | Links a student and item |
| FOUND_REPORT | found_report_id, student_id, item_id, found_date, location, status | Links a student and item and receives claims |
| CLAIM | claim_id, found_report_id, student_id, claim_date, claim_status | Links a claim to a found report and student |

### Entity Relationship Diagram

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
erDiagram
    STUDENT {
        int student_id PK
        varchar usn UK
        varchar name
        varchar email UK
        varchar phone
        varchar password_hash
    }

    ITEM {
        int item_id PK
        varchar item_name
        varchar category
        text description
        text photo_url
    }

    ADMIN {
        int admin_id PK
        varchar username UK
        varchar password_hash
    }

    LOST_REPORT {
        int lost_report_id PK
        int student_id FK
        int item_id FK
        int admin_id FK
        date lost_date
        varchar location
        varchar status
    }

    FOUND_REPORT {
        int found_report_id PK
        int student_id FK
        int item_id FK
        int admin_id FK
        date found_date
        varchar location
        varchar status
    }

    CLAIM {
        int claim_id PK
        int found_report_id FK
        int student_id FK
        int admin_id FK
        date claim_date
        varchar claim_status
    }

    STUDENT ||--o{ LOST_REPORT : owns
    STUDENT ||--o{ FOUND_REPORT : owns
    STUDENT ||--o{ CLAIM : submits
    ITEM ||--o{ LOST_REPORT : describes
    ITEM ||--o{ FOUND_REPORT : describes
    FOUND_REPORT ||--o{ CLAIM : receives
    ADMIN o|--o{ LOST_REPORT : reviews
    ADMIN o|--o{ FOUND_REPORT : reviews
    ADMIN o|--o{ CLAIM : reviews
```

The relationship cardinality follows the foreign keys and delete rules:

- Deleting a student cascades deletion of the student's lost reports, found reports, and claims.
- Deleting an item cascades deletion of reports that reference that item.
- Deleting a found report cascades deletion of claims for that report.
- An administrator is optional on lost reports, found reports, and claims.

## 7. Authentication and Security Flow

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
sequenceDiagram
    participant Browser
    participant Angular
    participant API
    participant Auth
    participant DB

    Browser->>Angular: Enter login credentials
    Angular->>API: POST auth login
    API->>Auth: Validate credentials
    Auth->>DB: Load password hash
    DB-->>Auth: Student or admin record
    Auth-->>API: BCrypt match and role
    API-->>Angular: UUID bearer token
    Angular->>Angular: Store token role and profile
    Angular->>API: Protected request with Bearer header
    API->>Auth: Resolve token and role
    Auth-->>API: Session or authorization error
    API-->>Angular: JSON response or HTTP error
```

### Security mechanisms used

| Mechanism | Implementation | Purpose |
|---|---|---|
| BCrypt password storage | `BCryptPasswordEncoder` | Avoid plain-text password storage |
| Session bearer token | UUID stored in `ConcurrentHashMap` | Associate API requests with a student or administrator |
| Authorization header | `Authorization: Bearer <token>` | Transport the login session |
| Role checks | `AuthService.requireRole` | Restrict student and administrator operations |
| Input validation | Registration and report validation | Reject malformed credentials and required values |
| SQL parameter binding | `JdbcTemplate` positional arguments | Reduce SQL injection risk |
| CORS restrictions | `WebConfig` | Allow browser calls from localhost Angular |
| Duplicate-key handling | `DuplicateKeyException` mapping | Return conflict for duplicate USN or email |
| JSON error handling | `ApiExceptionHandler` | Return consistent HTTP status and error messages |

### Security limitations

- The bearer token is in memory, not signed, encrypted, or persistent across backend restarts.
- There is no token expiry or refresh mechanism.
- Browser local storage persists role and token metadata.
- There is no Spring Security filter chain or CSRF protection.
- HTTPS is not configured for local development.
- Database credentials are environment-overridable defaults and should be replaced in production.
- The application is suitable for local/demo use and requires hardening before internet deployment.

## 8. End-to-End Process Flows

### Student registration and login

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart TD
    Start["Open Angular"] --> Register["Register or sign in"]
    Register --> Validate["Validate form"]
    Validate -->|"valid"| RegisterApi["POST auth register"]
    Validate -->|"invalid"| FormError["Display validation error"]
    RegisterApi --> Login["POST auth login"]
    Login --> BCrypt["Verify BCrypt password"]
    BCrypt -->|"matched"| Token["Create UUID session"]
    BCrypt -->|"not matched"| LoginError["401 invalid credentials"]
    Token --> Dashboard["Load student dashboard"]
```

### Lost and found report flow

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart TD
    Student["Student"] -->|"create report"| Report["Enter item details"]
    Report --> Api["POST lost or found"]
    Api -->|"student role"| Item["Create shared item"]
    Item --> Save["Insert report"]
    Save --> Status["Set Pending or Available"]
    Status -->|"lost"| LostAdmin["Admin reviews lost report"]
    Status -->|"found"| FoundAdmin["Admin reviews found report"]
    LostAdmin --> LostStatus["Update searching matched or returned"]
    FoundAdmin --> FoundBrowse["Publish available item"]
```

### Claim approval flow

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
sequenceDiagram
    participant Student
    participant Angular
    participant API
    participant DB
    participant Admin

    Student->>Angular: Submit claim
    Angular->>API: POST claims
    API->>DB: Verify item is available
    API->>DB: Check duplicate pending claim
    DB-->>API: Validation result
    API->>DB: Insert pending claim
    Admin->>Angular: Open claims
    Angular->>API: PUT claim status
    API->>DB: Update claim status
    API->>DB: Update found report status
    DB-->>Angular: Approved or rejected result
```

## 9. API Interface

The complete API contract is also available in `docs/Campus-Lost-and-Found.postman_collection.json`.

| Group | Method | Endpoint | Role | Purpose |
|---|---|---|---|---|
| Status | GET | `/` | Public | API service status |
| Status | GET | `/api/health` | Public | Health response |
| Auth | POST | `/api/auth/register` | Public | Register student |
| Auth | POST | `/api/auth/login` | Public | Student login |
| Auth | POST | `/api/auth/admin-login` | Public | Administrator login |
| Auth | POST | `/api/auth/logout` | Authenticated | Remove in-memory session |
| Auth | GET | `/api/me` | Authenticated | Return current session |
| Dashboard | GET | `/api/dashboard` | Student or admin | Role-based counts |
| Items | GET | `/api/items?q=&category=` | Authenticated | Search available found items |
| Lost | GET | `/api/lost` | Student | Student lost reports |
| Lost | POST | `/api/lost` | Student | Create lost report |
| Lost | PUT | `/api/lost/{id}` | Student owner | Update lost report |
| Lost | DELETE | `/api/lost/{id}` | Student owner | Delete lost report |
| Found | GET | `/api/found` | Student | Student found reports |
| Found | POST | `/api/found` | Student | Create found report |
| Found | PUT | `/api/found/{id}` | Student owner | Update found report |
| Found | DELETE | `/api/found/{id}` | Student owner | Delete found report |
| Claims | GET | `/api/claims` | Student or admin | Claims by role |
| Claims | POST | `/api/claims` | Student | Submit claim |
| Claims | PUT | `/api/claims/{id}/status` | Admin | Approve/reject/pending |
| Admin | GET | `/api/admin/students` | Admin | Student directory |
| Admin | GET | `/api/admin/lost` | Admin | All lost reports |
| Admin | GET | `/api/admin/found` | Admin | All found reports |
| Admin | PUT | `/api/admin/{type}/{id}/status` | Admin | Update report status |
| Admin | DELETE | `/api/admin/{type}/{id}` | Admin | Delete report |

Typical bearer header:

```text
Authorization: Bearer {{student_token}}
```

## 10. Deployment and Runtime

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart TD
    subgraph Dev["Development on Windows"]
        Ng["npm Angular at 4200"]
        Boot["Gradle BootRun at 8081"]
        Docker["Docker Desktop"]
        Pg[("PostgreSQL at 5432")]
    end

    Ng -->|"proxy /api"| Boot
    Boot -->|"JDBC"| Docker
    Docker -->|"container port"| Pg
```

The Angular development server runs on port 4200. Spring Boot runs on port 8081. PostgreSQL is exposed on port 5432. Database environment variables are `DB_URL`, `DB_USER`, `DB_PASSWORD`, and `PORT`.

For production deployment, Angular should be built and served by a web server or reverse proxy, while Spring Boot should run behind HTTPS and a production PostgreSQL instance. Configuration and credentials should be supplied through a secret manager or environment variables.

## 11. Build and Verification

```powershell
.\gradlew.bat clean build
npm --prefix lost-find-ui install
npm --prefix lost-find-ui run build
```

Database setup:

```powershell
docker compose up -d postgres
.\scripts\setup-database.ps1
.\scripts\seed-database.ps1
```

Application startup:

```powershell
.\scripts\start.ps1
```

Health verification:

```powershell
Invoke-RestMethod http://localhost:8081/api/health
```

## 12. Error Handling and API Responses

The REST API uses HTTP status codes and JSON error bodies.

| Status | Meaning | Example |
|---|---|---|
| 200 | Request completed successfully | Login, dashboard, list, and update responses |
| 201 | Resource created | Lost report, found report, or claim created |
| 400 | Invalid request or missing required value | Invalid credentials or report date |
| 401 | Missing or invalid bearer session | Protected endpoint called without login |
| 403 | Valid session lacks the required role | Student calling an administrator endpoint |
| 404 | Endpoint or record does not exist | Unknown report or claim |
| 409 | Conflicting database or workflow state | Duplicate student or pending claim |
| 500 | Unexpected server failure | Unhandled application exception |

Error response format:

```json
{
  "error": "Descriptive error message"
}
```

`ApiExceptionHandler` handles application exceptions, duplicate-key violations, missing resources, and unexpected exceptions. The unexpected-exception handler should be hardened before production to avoid logging sensitive request or database details.

## 13. Testing Strategy

| Test layer | Current scope | Recommended command or tooling |
|---|---|---|
| Backend build | Java compilation and Spring Boot packaging | `.\gradlew.bat clean build` |
| Backend unit tests | Service and validation behavior | Gradle JUnit tests |
| API integration tests | Authentication, role checks, CRUD, and claim transitions | Spring MockMvc or RestTestClient |
| Database tests | Schema constraints and foreign keys | PostgreSQL test container or seeded local database |
| Frontend unit tests | Angular component creation and dependency wiring | `npm --prefix lost-find-ui test` |
| Frontend build tests | Angular template and TypeScript compilation | `npm --prefix lost-find-ui run build` |
| End-to-end tests | Registration, login, report, claim, and administrator flows | Playwright or Cypress |
| Manual API tests | Request and response behavior | Postman collection |

Priority test cases include:

- Duplicate USN and duplicate email registration
- Invalid student and administrator passwords
- Missing, expired, or invalid bearer tokens
- Student attempting an administrator endpoint
- Student editing or deleting another student's report
- Duplicate pending claim submission
- Claiming an item that is no longer available
- Approved claim changing the found report to `Claimed`
- Rejected claim changing the found report back to `Available`
- Cascade behavior for students and reports

## 14. Logging, Monitoring, and Operations

The application currently uses Spring Boot console logging and PostgreSQL Docker logs.

| Concern | Current implementation | Production recommendation |
|---|---|---|
| Application logs | Console logging at the configured Spring level | Centralized structured logs |
| Database logs | Docker container logs | PostgreSQL slow-query and error log collection |
| Health | `/api/health` returns status UP | Add database connectivity and startup health checks |
| Metrics | Not implemented | Micrometer and Prometheus or Azure Monitor |
| Tracing | Not implemented | Spring tracing and correlation IDs |
| Alerts | Not implemented | Alerts for health failures and database saturation |

Operational checks:

```powershell
docker ps
docker logs postgres_db_server
Invoke-RestMethod http://localhost:8081/api/health
```

Do not log password values, bearer tokens, database credentials, or complete SQL parameters. Store an explicit request correlation identifier on production requests to trace failures without exposing secrets.

## 15. Backup and Recovery

The Lost & Found Docker Compose setup stores PostgreSQL data in the `lost_find_data` named volume.

Create a logical backup:

```powershell
docker exec postgres_db_server pg_dump -U user_1 -d lost_find_db -F c -f /tmp/lost_find_db.dump
docker cp postgres_db_server:/tmp/lost_find_db.dump ./lost_find_db.dump
```

Restore a logical backup:

```powershell
docker cp ./lost_find_db.dump postgres_db_server:/tmp/lost_find_db.dump
docker exec postgres_db_server pg_restore -U user_1 -d lost_find_db --clean --if-exists /tmp/lost_find_db.dump
```

Recommended operating practices:

- Use volume snapshots or scheduled logical backups in production.
- Encrypt backups and restrict access.
- Test restores periodically.
- Keep database credentials in environment-specific configuration.
- Maintain separate development, test, and production databases.

## 16. Scalability and Performance

Current limitations:

- Bearer sessions are stored in process memory and will not be shared across multiple backend instances.
- Each REST operation opens a JDBC connection through the Hikari connection pool.
- Dashboard and report queries do not use application-level caching.
- PostgreSQL queries use primary-key and unique indexes through the current schema.
- Angular loads as a single development application and is not yet deployed with a static asset cache.

Recommended improvements:

- Replace in-memory sessions with signed, expiring JWTs or server-side Redis sessions.
- Add database indexes for frequently searched item category and status fields.
- Introduce pagination for large report, claim, and student lists.
- Add read-only database replicas only after request volume demonstrates need.
- Serve the Angular production build with a CDN or static web server.
- Use database migrations instead of startup SQL for production schema evolution.
- Add load tests for report browsing and claim approval before horizontal scaling.

## 17. Risks and Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| In-memory token loss | Logged-in users are disconnected after restart | Clearly define session lifetime or move to signed/JWT or Redis sessions |
| Unauthorized report changes | Cross-student modifications | Server owner and role checks on every update/delete |
| Claim race condition | Duplicate or conflicting claim approval | Add database constraints and transactional claim state changes |
| Demo credentials retained | Unauthorized administrator access | Change the demo password outside local development |
| Plain default database password | Unauthorized database access | Use environment secrets and a unique production password |
| Schema initialization misuse | Accidental production changes | Move to versioned migrations such as Flyway |
| Large image URL or data value | Performance or browser storage issues | Restrict image size or introduce object storage |
| No HTTPS | Credential and token interception | TLS reverse proxy and secure cookies if using browser cookies |

## 18. Requirements Traceability

| Requirement | Implementation area | Verification |
|---|---|---|
| FR-01 Student registration | `AuthController` and `AuthService.register` | Register Postman request and duplicate-key test |
| FR-02 Authentication | `AuthController` and `AuthService.login` | Student/admin login requests |
| FR-03 Protected bearer APIs | `AuthService.authenticate` | Protected endpoint test without Authorization |
| FR-04 Lost report CRUD | `AppController` lost routes and `AppService` | Postman lost report requests |
| FR-05 Found report CRUD | `AppController` found routes and `AppService` | Postman found report requests |
| FR-06 Found item search | `AppService.foundItems` | Search text/category API test |
| FR-07 Duplicate pending claims | `AppService.createClaim` | Repeated claim submission test |
| FR-08 Administrator student and report views | `/api/admin/*` routes | Administrator Postman requests |
| FR-09 Report status changes | `AppService.updateReportStatus` | Status update API test |
| FR-10 Claim approval/rejection | `AppService.updateClaim` | Approve and reject Postman requests |
| FR-11 Schema initialization | `lost-find-api/src/main/resources/schema.sql` | New database startup test |
| FR-12 Demo administrator | `AdminSeed` and sample SQL | Admin login test |

## 19. Glossary

| Term | Meaning |
|---|---|
| Angular SPA | The browser application built with Angular |
| API | HTTP interface exposed by Spring Boot |
| Bearer token | UUID authorization value sent in the Authorization header |
| BCrypt | Adaptive password hash algorithm |
| Claim | A student's request to prove ownership of a found item |
| Found report | A report created after a student finds an item |
| Hikari | Spring-managed JDBC connection pool |
| JdbcTemplate | Spring JDBC helper for parameterized SQL |
| Lost report | A report created after a student loses an item |
| REST | HTTP resource operations expressed through JSON |
| Role | Student or administrator authorization category |

## 20. Suggested Future Enhancements

The following sections or additions would further improve the document before a production readiness review:

- Deployment architecture for Docker, reverse proxy, TLS, and production PostgreSQL
- CI/CD pipeline and release strategy
- Threat model and security architecture
- Database migration strategy with Flyway or Liquibase
- Accessibility and browser compatibility requirements
- Localization and campus-specific configuration
- Image upload and storage design
- Audit history for report and claim status changes
- Background notifications and email/SMS integration
- Capacity model and formal performance targets
- OpenAPI specification and generated API documentation
- Disaster recovery objectives and backup retention policy
