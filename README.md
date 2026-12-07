# Job Application Tracker API

![Build](https://github.com/hoangvanhuy24052002/Job-tracker/actions/workflows/build.yml/badge.svg)

A REST API for keeping track of job applications: which companies you applied to, where each application stands, and notes from every interview. Each user signs up, logs in with a JWT, and only ever sees their own data.

**Stack:** Java 21 · Spring Boot 3.5 · Spring Security + JWT · PostgreSQL · Spring Data JPA · Flyway · JUnit 5 · Mockito · Testcontainers · springdoc (Swagger) · Docker · GitHub Actions

![Swagger UI overview](docs/swagger-overview.jpg)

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

### Run everything in Docker

```bash
JWT_SECRET=$(openssl rand -base64 32) docker compose --profile app up --build
```

## How to use it (Swagger UI)

With the app running, open **http://localhost:8080/swagger-ui.html**. Every endpoint works the same way: click its row, click **Try it out**, fill in the fields or JSON body, click **Execute**, then read the **Server response** (status code and JSON).

![Calling an endpoint in Swagger UI](docs/swagger-try-it-out.jpg)

### 1. Create an account and log in
1. **POST /api/auth/register**, using this body:
   ```json
   { "email": "me@example.com", "password": "password123", "fullName": "Me" }
   ```
   This returns `201`, or `409` if the email is already taken.
2. **POST /api/auth/login** with the same email and password. It returns `200` and an `accessToken`.
3. Click **Authorize 🔓** at the top right and paste the token without the word `Bearer`. Click **Authorize**, then **Close**. The padlocks now show 🔒, and every request sends your token.

The token expires after 1 hour, and refreshing the page logs you out. Either way, log in and authorize again.

### 2. Manage job applications
| Endpoint | What to enter | Result |
|---|---|---|
| **POST /api/applications** | Body below | `201` + the new application |
| **GET /api/applications** | Optional `status`, `page` (starts at 0), `size`, `sort` (e.g. `company,asc`) | `200` + a page of *your* applications |
| **GET /api/applications/{id}** | `id` | `200`, or `404` if it isn't yours |
| **PUT /api/applications/{id}** | `id` + the **full** body. Missing fields are cleared. | `200` + updated application |
| **DELETE /api/applications/{id}** | `id` | `204`. Its notes are deleted too. |

```json
{
  "company": "Acme",
  "position": "Junior Java Developer",
  "status": "APPLIED",
  "jobUrl": "https://acme.com/careers/123",
  "location": "Vancouver",
  "salaryRange": "70k-85k",
  "appliedDate": "2026-12-01"
}
```
`company`, `position` and `status` are required. `status` must be one of `WISHLIST`, `APPLIED`, `INTERVIEW`, `OFFER`, `REJECTED` or `WITHDRAWN`. `appliedDate` must be a `YYYY-MM-DD` date that isn't in the future.

### 3. Add notes to an application
| Endpoint | What to enter | Result |
|---|---|---|
| **POST /api/applications/{applicationId}/notes** | `{ "content": "Phone screen on Dec 10" }` | `201` + the note |
| **GET /api/applications/{applicationId}/notes** | `applicationId` | `200` + notes, newest first |
| **DELETE /api/applications/{applicationId}/notes/{noteId}** | both ids | `204` |

### 4. See the error handling and security
- Send `"company": ""` or `"jobUrl": "abc"` and you get **400** with an error for each field.
- Click **Authorize → Logout** and call any endpoint. You get **401**.
- Register a second user, authorize as them, and request the first user's application. You get **404**, because users can never see or change each other's data.
- The **Schemas** section at the bottom shows every request and response shape.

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

## Deployment

The app runs from the `Dockerfile` on any host that runs containers. It reads its port from `PORT`, which both hosts below set for you.

**Required environment variables on the host:** `JWT_SECRET`, `DB_URL` (must be a **JDBC** URL: `jdbc:postgresql://HOST:PORT/DB`), `DB_USERNAME`, `DB_PASSWORD`.

### Render

1. Create a **Postgres** database. Copy its host, port, database, user and password from the *Connections* section.
2. Create a **Web Service** from this GitHub repo. Render detects the Dockerfile.
3. Add the environment variables above, for example `DB_URL=jdbc:postgresql://<internal-host>:5432/<db>`.
4. Deploy, then open `https://<your-app>.onrender.com/swagger-ui.html`.

Free tier limits, from Render's docs as of Dec 2026: a free web service sleeps after 15 minutes without traffic and takes about a minute to wake up. A free Postgres database is capped at 1 GB and **expires 30 days after creation**, with a 14-day grace period before deletion. That's fine for a demo. For a link that stays up on your CV, upgrade the database or use Railway.

### Railway

1. Create a new project from this GitHub repo, then add a **PostgreSQL** service.
2. In the app's *Variables*, use reference variables:
   - `DB_URL=jdbc:postgresql://${{Postgres.PGHOST}}:${{Postgres.PGPORT}}/${{Postgres.PGDATABASE}}`
   - `DB_USERNAME=${{Postgres.PGUSER}}`
   - `DB_PASSWORD=${{Postgres.PGPASSWORD}}`
   - `JWT_SECRET=<output of openssl rand -base64 32>`
3. Under *Settings → Networking*, generate a public domain.

Pricing, from Railway's docs as of Dec 2026: new accounts get a 30-day trial with a one-time $5 credit. After that, the Free plan gives $1 of usage a month with services that sleep when idle. Hobby costs $5 a month and includes $5 of usage, with always-on services.

Prices change, so check [render.com/pricing](https://render.com/pricing) and [railway.com/pricing](https://railway.com/pricing) before you deploy.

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
