# CodeArena (Backend)

CodeArena is a full-stack online coding practice and automated judge platform. This repository contains the **Spring Boot REST API** backend responsible for user authentication, problem management, automatic boilerplate/driver code wrapping, and multi-language code execution against test cases via the **JDoodle Compiler API**.

- **Frontend Repository**: [AtharvaMa/codearena-frontend](https://github.com/AtharvaMa/codearena-frontend)

---

## Features

- **JWT Authentication & Security** — User registration and login with BCrypt password hashing and stateless JWT authentication (`Spring Security` + `jjwt`).
- **Problem Management & Seeding** — Store problems with difficulty levels (`EASY`, `MEDIUM`, `HARD`), time/space complexity metadata, visible/hidden test cases, and language-specific boilerplate & driver templates. Includes `ProblemDataSeeder` to populate defaults on startup.
- **Dynamic Code Wrapping** — `CodeWrapperService` wraps user-submitted `Solution` classes into runnable programs with problem-specific I/O drivers for **Java**, **Python**, and **C++**.
- **Automated Judge via JDoodle** — `ExecutionService` executes submissions against every test case using the JDoodle `/v1/execute` API and records verdicts (`PENDING`, `PASSED`, `FAILED`, `TLE`, `MLE`, `CE`) along with failed test case details (`failedTestCaseIndex`, `actualOutput`, `expectedOutput`, `errorMessage`).
- **React Frontend Integration** — Configured with CORS support for the Vite React client (`http://localhost:5173`).

---

## Tech Stack

| Layer | Technology |
|-------|------------|
| Language | Java 21 |
| Framework | Spring Boot 4.0.2 (WebMVC, Data JPA, Security, Validation, OAuth2 Client) |
| Database | MySQL (`mysql-connector-j`) |
| Authentication | JWT (`io.jsonwebtoken:jjwt-*` 0.11.5) + BCrypt |
| Code Execution | JDoodle Compiler API (`https://api.jdoodle.com/v1/execute`) |
| Build Tool | Maven (`mvnw` / `mvnw.cmd`) |
| Utilities | Lombok |

---

## Architecture & Execution Flow

```text
React + Monaco Editor (localhost:5173)
        │  REST / JSON (proxied /api -> localhost:8080)
        ▼
Spring Boot Controllers (/api/auth, /api/problems, /api/submissions)
        │
        ├──► ProblemService / ProblemDataSeeder ──► MySQL (codearena)
        │
        └──► SubmissionService ──► ExecutionService
                                        │
                                        ├──► CodeWrapperService (injects driver code)
                                        └──► JDoodle /v1/execute (runs each TestCase)
                                                  │
                                                  ▼
                                        Verdict + Failure Diagnostics ──► MySQL & Client
```

---

## Project Structure

```text
CodeArena/
├── src/
│   ├── main/
│   │   ├── java/com/example/codearena/
│   │   │   ├── CodeArenaApplication.java
│   │   │   ├── controller/
│   │   │   │   ├── AuthController.java          # /api/auth/register, /api/auth/login
│   │   │   │   ├── ProblemController.java       # /api/problems endpoints
│   │   │   │   └── SubmissionController.java    # /api/submissions endpoint
│   │   │   ├── dto/
│   │   │   │   ├── ProblemDto.java
│   │   │   │   ├── SubmissionRequestDto.java
│   │   │   │   └── TestCaseDto.java
│   │   │   ├── entity/
│   │   │   │   ├── Difficulty.java              # EASY, MEDIUM, HARD
│   │   │   │   ├── Problem.java
│   │   │   │   ├── Role.java
│   │   │   │   ├── Submission.java
│   │   │   │   ├── TestCase.java
│   │   │   │   ├── User.java
│   │   │   │   └── Verdict.java                 # PENDING, PASSED, FAILED, TLE, MLE, CE
│   │   │   ├── repository/                      # Spring Data JPA repositories
│   │   │   ├── security/                        # SecurityConfig, JwtFilter, JwtService
│   │   │   └── services/
│   │   │       ├── CodeWrapperService.java      # Language boilerplates & driver wrapping
│   │   │       ├── CustomUserDetailsService.java
│   │   │       ├── ExecutionService.java        # JDoodle integration & verdict evaluation
│   │   │       ├── JudgeService.java
│   │   │       ├── ProblemDataSeeder.java       # Startup problem & boilerplate seeder
│   │   │       ├── ProblemService.java
│   │   │       └── SubmissionService.java
│   │   └── resources/
│   │       └── application.properties
│   └── test/
├── pom.xml
├── mvnw
└── mvnw.cmd
```

---

## Supported Languages

| Language | API Value | JDoodle Language | Version Index |
|----------|-----------|------------------|---------------|
| Java | `JAVA` | `java` | `4` |
| Python | `PYTHON` | `python3` | `4` |
| C++ | `CPP` | `cpp17` | `0` |

---

## API Endpoints

### Authentication (`/api/auth`)
- `POST /api/auth/register` — Register a new user (`name`, `username`, `email`, `password`).
- `POST /api/auth/login` — Authenticate with `username` and `password`; returns a JWT token string.

### Problems (`/api/problems`)
- `GET /api/problems` — List all problems with visible test cases and language boilerplates (`boilerplateJava`, `boilerplatePython`, `boilerplateCpp`).
- `GET /api/problems/{id}` — Fetch a single problem by ID.
- `POST /api/problems` — Create a new problem with optional `testCases`, `boilerplate*`, and `driver*` fields.

### Submissions (`/api/submissions`)
- `POST /api/submissions` — Submit code for evaluation.
  - Request body (`SubmissionRequestDto`):
    ```json
    {
      "problemId": 1,
      "userId": 1,
      "language": "java",
      "code": "class Solution { ... }"
    }
    ```
  - Response: Persisted `Submission` with `verdict`, `actualOutput`, `expectedOutput`, `errorMessage`, and `failedTestCaseIndex`.

---

## Getting Started

### Prerequisites

- **Java 21** (JDK 21+)
- **MySQL 8+** running locally on port `3306`
- **JDoodle Account** (for `clientId` and `clientSecret` from [jdoodle.com](https://www.jdoodle.com))
- **Maven 3.8+** (or use the included Maven wrapper `mvnw` / `mvnw.cmd`)

### 1. Database Setup

Create the MySQL database:

```sql
CREATE DATABASE codearena;
```

Update `src/main/resources/application.properties` with your local MySQL credentials:

```properties
spring.application.name=CodeArena
spring.datasource.url=jdbc:mysql://localhost:3306/codearena
spring.datasource.username=YOUR_DB_USERNAME
spring.datasource.password=YOUR_DB_PASSWORD
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver
spring.jpa.hibernate.ddl-auto=update
```

> **Security Note:** Never commit real database passwords or JDoodle API keys to public repositories. Use environment variables or local profile overrides in production.

### 2. Configure JDoodle Credentials

In `src/main/java/com/example/codearena/services/ExecutionService.java`, ensure your JDoodle `CLIENT_ID` and `CLIENT_SECRET` are configured (or externalized to environment/properties).

### 3. Build & Run

On Linux / macOS:
```bash
git clone https://github.com/AtharvaMa/CodeArena.git
cd CodeArena
./mvnw clean install
./mvnw spring-boot:run
```

On Windows (PowerShell / CMD):
```powershell
git clone https://github.com/AtharvaMa/CodeArena.git
cd CodeArena
.\mvnw.cmd clean install
.\mvnw.cmd spring-boot:run
```

The backend API will start on:
```text
http://localhost:8080
```

### 4. Run with the Frontend

Clone and run the React client from [AtharvaMa/codearena-frontend](https://github.com/AtharvaMa/codearena-frontend) (`npm install && npm run dev`). Vite will start on `http://localhost:5173` and automatically proxy `/api` requests to `http://localhost:8080`.

---

## Author

**Atharva Ma** — [@AtharvaMa](https://github.com/AtharvaMa)
