# Campus Lost & Found

Campus Lost & Found is rebuilt with Angular, Spring Boot, Gradle, and PostgreSQL.

## Technology

- Frontend: Angular 20
- Backend: Java 21, Spring Boot 3.5, Gradle
- Database: PostgreSQL (Docker)

## Database

The dedicated Docker PostgreSQL database is used with these defaults:

- Database: `lost_find_db`
- URL: `localhost:5432/lost_find_db`
- User: `user_1`
- Password: `user$1`

Start the shared PostgreSQL server:

```powershell
Set-Location C:\Sasha\vscode_workspace
docker compose -f docker-compose.database.yml up -d
```

Override with `DB_URL`, `DB_USER`, `DB_PASSWORD`, or `PORT`.

## Run

The Gradle wrapper and wrapper JAR remain in the repository. The Gradle cache and downloaded distributions are stored outside the project at `C:\Sasha\vscode_workspace\.gradle`.
Shared `.github` metadata is stored outside the project at `C:\Sasha\vscode_workspace\.github`.

Start the backend:

```powershell
Set-Location .\lost-find-api
.\gradlew.bat bootRun
```

In another terminal, start Angular:

```powershell
npm --prefix C:\Sasha\vscode_workspace\lost-find\lost-find-ui install
npm --prefix C:\Sasha\vscode_workspace\lost-find\lost-find-ui start
```

Open `http://localhost:4200`.

For complete Windows setup, database creation, architecture diagrams, API verification,
and troubleshooting, see [docs/IMPLEMENTATION_GUIDE.md](docs/IMPLEMENTATION_GUIDE.md).

For the detailed architecture document and sample Postman collection, see
[docs/ARCHITECTURE_DIAGRAM.md](docs/ARCHITECTURE_DIAGRAM.md) and
[docs/Campus-Lost-and-Found.postman_collection.json](docs/Campus-Lost-and-Found.postman_collection.json).

## Demo admin

- Username: `admin`
- Password: `admin123`

## Sample data

Run:

```powershell
.\scripts\seed-database.ps1
```

Sample students use password `student123`. The SQL seed is idempotent and can be run repeatedly.
