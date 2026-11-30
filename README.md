# SDT213 Group Project – Team 5: Student Registration & Records (SIS)

Student Information System module of the Modular University Management Platform:
course catalog, registration with add/drop, prerequisite and hold enforcement, waitlists with
automatic promotion, transcripts and degree audit, and an administrator console.

## Repository layout

| Folder | Contents |
|---|---|
| `sis/` | Spring Boot application (Java 17+, Maven). Backend in `src/main/java`, web UI in `src/main/resources/static/index.html` |
| `docs/` | Phase reports |
| `team-journal/` | Weekly team journal |
| `individual-logs/` | Individual weekly logs |
| `recordings/` | Weekly meeting recordings / links |

## Running the application

### Quick start (no database setup, in-memory H2)

```
cd sis
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

On Windows use `mvnw.cmd` instead of `./mvnw`. Open <http://localhost:8080>.
Data is reset every time the application restarts.

### With MySQL

1. Create the database: `CREATE DATABASE university_sis;`
2. Set credentials if they differ from `root` with an empty password:
   `SIS_DB_USER` and `SIS_DB_PASSWORD` environment variables.
3. `cd sis && ./mvnw spring-boot:run`

Tables are created automatically and demo data is loaded into an empty database.

### Demo accounts

| Role | ID | Password | Notes |
|---|---|---|---|
| Student | `10452` | `student123` | John Doe – 84 credits, GPA 3.62, #2 on SE-202 waitlist |
| Student | `55412` | `student123` | Dmitry Ilnytskiy – two active holds, enrolled in SE-202 |
| Student | `20001` | `student123` | Anna Koval – #1 on SE-202 waitlist |
| Admin | `admin` | `admin123` | Registrar console |

These are demo values only (seeded by `config/DataSeeder.java`); change them for any real deployment.

### Configuration

`sis/src/main/resources/application.properties`:

- `sis.term.current` – the term offered in the catalog (default `Fall 2026`)
- `sis.term.add-drop-deadline` – last day to register or drop (default `2026-12-15`)

## Running the tests

```
cd sis
./mvnw test
```

`FunctionalTestPlanTests` automates test cases TC-SIS-01 to TC-SIS-10 from the Phase II test plan
plus edge cases. `SecurityApiTests` covers login and role-based access. Tests use an in-memory
H2 database, so MySQL is not needed.

## Architecture

```
controller/  AuthController, CourseController, StudentController, AdminController  (REST, /api/**)
security/    AuthService (login, sessions), AuthInterceptor (role checks), PasswordHasher (PBKDF2)
service/     RegistrationService, TranscriptService, DegreeAuditEngine, AdminService,
             AuditService, NotificationService, LmsRosterPublisher, TermSettings
model/       Student, Admin, Course, Enrollment, Hold, Waiver, WaitlistEntry, Transcript,
             AuditLog, Notification
repository/  Spring Data JPA repositories
config/      DataSeeder (demo data)
```

### Main API endpoints

| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/api/auth/login` | anyone | Log in, returns a bearer token |
| GET | `/api/courses` | logged in | Search catalog (`search`, `department`, `openOnly`) |
| GET | `/api/student/me`, `/schedule`, `/transcript` | student | Own dashboard, schedule, transcript + degree audit |
| POST | `/api/student/register`, `/drop`, `/waitlist` | student | Add / drop / join waitlist |
| GET | `/api/student/transcript/document?official=true` | student | Official or unofficial transcript (printable HTML) |
| GET/PUT | `/api/admin/students/{id}` | admin | Student record and profile |
| POST | `/api/admin/students/{id}/holds`, `/api/admin/holds/{id}/lift` | admin | Place / lift holds |
| POST | `/api/admin/students/{id}/waivers` | admin | Approve prerequisite waiver |
| PUT | `/api/admin/enrollments/{id}/grade` | admin | Enter a final grade |
| GET/POST/PUT | `/api/admin/courses[/{code}]`, `POST .../archive` | admin | Catalog configuration |
| GET | `/api/admin/audit` | admin | Audit log |

### Known limitations

- Sessions are stored in memory: restarting the server logs everyone out.
- The LMS Core integration is a stub (`LmsRosterPublisher`) that logs roster changes and writes
  them to the audit log; it does not call the LMS yet.
- Official transcripts are generated as printable HTML ("Print / Save as PDF" in the browser)
  rather than a server-generated PDF file.
- Corequisites are not modelled; only prerequisites are enforced.
