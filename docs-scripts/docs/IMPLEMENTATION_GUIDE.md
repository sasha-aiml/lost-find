# Campus Lost and Found End-to-End Implementation Guide

## 1. Project Summary

Campus Lost and Found is a full-stack application for student lost-item reports, found-item reports, item claims, and administrator review. The Angular browser application calls a Spring Boot REST API, and Spring JDBC persists data in PostgreSQL.

The implementation defaults are:

| Component | Default |
|---|---|
| Frontend | http://localhost:4200 |
| Backend | http://localhost:8081 |
| API health | http://localhost:8081/api/health |
| PostgreSQL | localhost:5432 |
| Database | lost_find_db |
| Database user | user_1 |
| Database password | user$1 |
| Demo administrator | admin / admin123 |

For detailed design and deployment explanations, see [Architecture and Implementation](ARCHITECTURE_DIAGRAM.md).
For API testing, import [Campus Lost and Found Postman Collection](Campus-Lost-and-Found.postman_collection.json).

## 2. Deployment Architecture

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart TD
    subgraph Browser["Windows Browser"]
        UI["Angular 20 UI"]
    end
    subgraph Host["Windows Host"]
        Angular["Angular Dev Server 4200"]
        Spring["Spring Boot 8081"]
    end
    subgraph Docker["Docker Desktop"]
        Postgres[("PostgreSQL 5432")]
    end

    UI -->|"localhost:4200"| Angular
    Angular -->|"proxy /api"| Spring
    Spring -->|"JDBC"| Postgres
```

The development frontend proxies `/api` requests to Spring Boot. In production, deploy the Angular build and Spring Boot JAR behind an HTTPS reverse proxy or configure matching browser and API origins.

## 3. Required Libraries and Tools

### Windows prerequisites

Install the following on the target Windows PC:

1. Docker Desktop
2. Git for Windows
3. Microsoft Visual C++ Build Tools, if required by native npm dependencies
4. Node.js 20 or newer
5. npm 10 or newer
6. Java 21 JDK
7. Visual Studio Code

Recommended VS Code extensions:

- Angular Language Service
- Extension Pack for Java
- Spring Boot Extension Pack
- Gradle for Java
- Docker

Verify tools in PowerShell:

```powershell
docker --version
docker compose version
node --version
npm --version
java -version
```

Do not require a global Gradle installation. The repository wrapper downloads the pinned Gradle distribution.

## 4. Source Layout

```text
lost-find/
├── lost-find-api/
├── lost-find-ui/
  build.gradle
  settings.gradle
  gradlew.bat
  gradle/wrapper/
  docker-compose.yml
  scripts/
  src/main/java/com/lostfind/
  src/main/resources/
  lost-find-ui/
    src/app/
    src/styles.scss
    proxy.conf.json
  docs/
```

Project-local `.gradle` and `.github` directories are not stored inside the repository. Gradle cache data is resolved from `C:\Sasha\vscode_workspace\.gradle`, and shared VS Code modernization metadata is resolved from `C:\Sasha\vscode_workspace\.github`.

Generated directories such as `build`, `.gradle`, `lost-find-ui/node_modules`, `lost-find-ui/dist`, and `lost-find-ui/.angular` are excluded from source control.

Keep `gradlew.bat`, `gradlew`, `gradle/wrapper/gradle-wrapper.jar`, and `gradle/wrapper/gradle-wrapper.properties` in the repository. They allow a new Windows PC to download and use the pinned Gradle 8.14.3 version without a global Gradle installation.

Use `C:\Sasha\vscode_workspace\.gradle` as the shared Gradle cache. Set `GRADLE_USER_HOME` before running Gradle:

```powershell
$env:GRADLE_USER_HOME="C:\Sasha\vscode_workspace\.gradle"
.\gradlew.bat clean build
```

## 5. Database Setup

### Option A - Docker Compose on a new PC

From the repository root:

```powershell
docker compose up -d postgres
docker compose ps
```

This creates `lost_find_db`, runs the SQL schema, and creates a persistent Docker volume named `lost_find_data`. Spring Boot then starts as normal.

To stop the database:

```powershell
docker compose stop postgres
```

To remove both the container and database volume:

```powershell
docker compose down -v
```

Only use `down -v` when all database data is intentionally disposable.

### Option B - Existing PostgreSQL container

For the project container named `postgres_db_server`, run:

```powershell
.\scripts\setup-database.ps1
```

The shared PostgreSQL Compose creates `lost_find_db` and the `user_1` user, then applies `lost-find-api/src/main/resources/schema.sql`.

Override defaults when needed:

```powershell
$env:POSTGRES_CONTAINER="postgres_db_server"
$env:POSTGRES_DB="lost_find_db"
$env:LOST_FIND_DB_USER="user_1"
.\scripts\setup-database.ps1
```

### Database Tables

| Table | Purpose |
|---|---|
| student | Student accounts and profile values |
| item | Shared item name, category, description, and image |
| admin | Administrator credentials |
| lost_report | Lost-item report and workflow status |
| found_report | Found-item report and workflow status |
| claim | Student claim and claim approval status |

## 5A. Sample Data

Apply sample users, items, reports, and claims:

```powershell
.\scripts\seed-database.ps1
```

All sample student accounts use:

- Password: `student123`
- Email examples: `aarav@campus.edu`, `diya@campus.edu`, `kabir@campus.edu`, `meera@campus.edu`

The demo administrator uses `admin` / `admin123`.

## 6. Application Configuration

Backend defaults are in `src/main/resources/application.yml`:

| Setting | Environment variable | Default |
|---|---|---|
| Backend port | PORT | 8081 |
| JDBC URL | DB_URL | jdbc:postgresql://localhost:5432/lost_find_db |
| Database user | DB_USER | user_1 |
| Database password | DB_PASSWORD | set in workspace `.env` |

PowerShell overrides:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/lost_find_db"
$env:DB_USER="user_1"
$env:DB_PASSWORD="user$1"
$env:PORT="8081"
.\gradlew.bat bootRun
```

The Angular proxy is configured in `lost-find-ui/proxy.conf.json` and forwards `/api` to `http://localhost:8081`.

## 7. Install and Run

### Restore dependencies

From the repository root:

```powershell
npm --prefix lost-find-ui install
```

### Start services

Start the database:

```powershell
docker compose up -d postgres
```

Start the backend:

```powershell
.\gradlew.bat bootRun
```

Start the frontend in a second terminal:

```powershell
npm --prefix lost-find-ui start
npm start
```

Or open two terminals and run:

```powershell
.\scripts\start.ps1
```

Open:

- Frontend: http://localhost:4200
- API status: http://localhost:8081
- API health: http://localhost:8081/api/health

## 8. Build and Test

Backend build:

```powershell
.\gradlew.bat clean build
```

Frontend build:

```powershell
npm --prefix lost-find-ui run build
```

Frontend test runner:

```powershell
npm --prefix lost-find-ui test
```

Backend executable JAR:

```powershell
.\gradlew.bat bootJar
```

The JAR is written to `build/libs/campus-lost-and-found-2.0.0.jar`.

## 9. End-to-End Workflow

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    subgraph Student["Student"]
        Register["Register"]
        Login["Sign in"]
        Report["Create report"]
        Claim["Submit claim"]
    end
    subgraph Admin["Administrator"]
        AdminLogin["Sign in"]
        Review["Review reports"]
        Decide["Approve or reject"]
    end
    subgraph Database["PostgreSQL"]
        Records[("lost_find_db")]
    end

    Register -->|"student API"| Login
    Login -->|"bearer token"| Report
    Report -->|"persist"| Records
    Report -->|"browse found items"| Claim
    Claim -->|"claim record"| Records
    AdminLogin -->|"admin API"| Review
    Review -->|"claim decision"| Decide
    Decide -->|"update status"| Records
```

1. Register a student account.
2. Sign in with the student email and password.
3. Create a lost or found report.
4. Browse available found items.
5. Submit a claim for an item.
6. Sign in as `admin` / `admin123`.
7. Review student records and report statuses.
8. Approve or reject the claim.

## 10. API Verification

Admin login:

```powershell
$body = @{ username = "admin"; password = "admin123" } | ConvertTo-Json
$response = Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8081/api/auth/admin-login" `
  -ContentType "application/json" -Body $body
$response
```

Health check:

```powershell
Invoke-RestMethod "http://localhost:8081/api/health"
```

Database verification:

```powershell
docker exec postgres_db_server psql -U user_1 -d lost_find_db -c "SELECT table_name FROM information_schema.tables WHERE table_schema='public' ORDER BY table_name;"
```

## 11. Troubleshooting

### Port 8081 is already in use

Stop the process using port 8081 or set another backend port:

```powershell
$env:PORT="8082"
.\gradlew.bat bootRun
```

Update `lost-find-ui/proxy.conf.json` to use the same port.

### Port 5432 is already in use

The project is already configured for an existing PostgreSQL container. Do not run Docker Compose in parallel unless you stop the existing container or change the compose host port.

### Database login fails

Verify the container and credentials:

```powershell
docker ps
docker exec postgres_db_server psql -U user_1 -d lost_find_db -c "SELECT current_database(), current_user;"
```

### Angular cannot reach Spring Boot

Confirm both services are running and use `http://localhost:4200`, not a direct frontend file or `file://` URL.

### Angular dependency cache is corrupted

```powershell
npm --prefix C:\Sasha\vscode_workspace\lost-find\lost-find-ui start
Remove-Item -Recurse -Force node_modules,.angular,dist -ErrorAction SilentlyContinue
npm install
npm start
```

### Gradle cache or build is stale

```powershell
.\gradlew.bat clean build
```
