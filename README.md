# Job Application Tracker API

![Build](https://github.com/YOUR_GITHUB_USERNAME/job-tracker/actions/workflows/build.yml/badge.svg)

A REST API for keeping track of job applications: which companies you applied to, where each application stands, and notes from every interview. Each user signs up, logs in with a JWT, and only ever sees their own data.

**Stack:** Java 21 · Spring Boot 3.5 · Spring Security + JWT · PostgreSQL · Spring Data JPA · Flyway · JUnit 5 · Mockito · Testcontainers · springdoc (Swagger) · Docker · GitHub Actions

## Features

- Register and log in. Passwords are hashed with BCrypt, and login returns a signed JWT that expires.
- Create, read, update and delete job applications. Each one has a company, position, status, URL, location, salary range and date applied.
- Filter by status (`WISHLIST`, `APPLIED`, `INTERVIEW`, `OFFER`, `REJECTED`, `WITHDRAWN`), with pagination and sorting.
- Add timestamped notes to each application.
- Every query is filtered by the user from the token. Another user's application returns `404`, so its existence is never revealed.
- Bad input gets a `400` with an error for each field, in RFC 9457 `ProblemDetail` format.
- Flyway manages the schema. Hibernate only validates it.
- Unit tests, plus integration tests that run against a real PostgreSQL in Docker.

## Architecture

```mermaid
flowchart LR
    Client["Client (Swagger UI / Postman / frontend)"] -->|"HTTP + Bearer JWT"| Filter["JwtAuthenticationFilter"]
    Filter --> Controllers["Controllers<br/>Auth · Applications · Notes"]
    Controllers -->|"request / response DTOs"| Services["Services<br/>AuthService · JobApplicationService · NoteService"]
    Services --> Repos["Spring Data JPA repositories"]
    Repos --> DB[("PostgreSQL<br/>schema managed by Flyway")]
    Services --> Jwt["JwtService<br/>sign / verify tokens"]
    Filter --> Jwt
```

## Data model

```mermaid
erDiagram
    USERS ||--o{ JOB_APPLICATIONS : owns
    JOB_APPLICATIONS ||--o{ NOTES : has

    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        timestamptz created_at
    }
    JOB_APPLICATIONS {
        bigint id PK
        bigint user_id FK
        varchar company
        varchar position
        varchar status
        varchar job_url
        varchar location
        varchar salary_range
        date applied_date
        timestamptz created_at
        timestamptz updated_at
    }
    NOTES {
        bigint id PK
        bigint application_id FK
        text content
        timestamptz created_at
    }
```

## Running locally

**Prerequisites:** JDK 21, Maven 3.9+, Docker.

```bash
# 1. Start PostgreSQL
docker compose up -d db

# 2. Set the JWT secret (any base64 value of 32+ bytes)
export JWT_SECRET=$(openssl rand -base64 32)        # macOS / Linux
# PowerShell: $env:JWT_SECRET = [Convert]::ToBase64String((1..32 | % { Get-Random -Max 256 }))

# 3. Run the app (Flyway creates the tables on startup)
mvn spring-boot:run
```

Then open **http://localhost:8080/swagger-ui.html**.

In IntelliJ, put `JWT_SECRET` under *Run configuration → Environment variables*. `.env.example` lists every variable you can set.

| Variable         | Default                                         | Purpose                      |
|------------------|-------------------------------------------------|------------------------------|
| `JWT_SECRET`     | *(required)*                                    | Base64 HMAC key, 32+ bytes   |
| `JWT_EXPIRATION` | `PT1H`                                          | Token lifetime (ISO-8601)    |
| `DB_URL`         | `jdbc:postgresql://localhost:5432/jobtracker`   | JDBC URL                     |
| `DB_USERNAME`    | `jobtracker`                                    | Database user                |
| `DB_PASSWORD`    | `jobtracker`                                    | Database password            |
| `PORT`           | `8080`                                          | HTTP port                    |

## Try it with curl

```bash
# Register
curl -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"email":"me@example.com","password":"password123","fullName":"Me"}'

# Log in and keep the token
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"me@example.com","password":"password123"}' | jq -r .accessToken)

# Create an application
curl -X POST localhost:8080/api/applications -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"company":"Acme","position":"Junior Java Developer","status":"APPLIED","appliedDate":"2026-12-01"}'

# List interviews, newest first
curl "localhost:8080/api/applications?status=INTERVIEW&page=0&size=10&sort=appliedDate,desc" \
  -H "Authorization: Bearer $TOKEN"
```

## API

| Method | Path                                         | Description                                 |
|--------|----------------------------------------------|---------------------------------------------|
| POST   | `/api/auth/register`                         | Create an account                           |
| POST   | `/api/auth/login`                            | Get a JWT                                   |
| GET    | `/api/applications`                          | List (filters: `status`, `page`, `size`, `sort`) |
| POST   | `/api/applications`                          | Create                                      |
| GET    | `/api/applications/{id}`                     | Get one                                     |
| PUT    | `/api/applications/{id}`                     | Update                                      |
| DELETE | `/api/applications/{id}`                     | Delete (its notes are deleted too)          |
| GET    | `/api/applications/{id}/notes`               | List notes                                  |
| POST   | `/api/applications/{id}/notes`               | Add a note                                  |
| DELETE | `/api/applications/{id}/notes/{noteId}`      | Delete a note                               |

## Tests

```bash
mvn verify      # Docker must be running for the integration tests
```

- **Unit tests** (JUnit 5 + Mockito): `AuthServiceTest`, `JobApplicationServiceTest`, `JwtServiceTest`
- **Integration tests** (MockMvc + Testcontainers PostgreSQL): `JobApplicationApiIntegrationTest`. These cover the full auth flow, CRUD, filtering and paging, validation, notes, and **access by the wrong user** (another user gets `404` on read, update, delete and notes, and the owner's data stays unchanged).

GitHub Actions runs the same `mvn verify` on every push and pull request.

## Project structure

```
src/main/java/com/jobtracker
├── application/   JobApplication entity, repository, service, controller, DTOs
├── auth/          register / login
├── common/        error handling, paging response, NotFoundException
├── config/        OpenAPI (Swagger) setup
├── note/          Note entity, repository, service, controller, DTOs
├── security/      SecurityConfig, JWT service and filter
└── user/          User entity and repository
src/main/resources/db/migration   Flyway SQL migrations
```
