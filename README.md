# Job Tracker

![Build](https://github.com/hoangvanhuy24052002/Job-tracker/actions/workflows/build.yml/badge.svg)

**[▶ Try the live demo](https://jobtracker-free.vercel.app)**: create an account and click **Try it with sample jobs**. The first load can take a few seconds while the free server wakes up.

A web app for keeping your job hunt in one place. Add every job you apply to, drag it from **Applied** to **Interview** to **Offer**, and keep notes from each conversation. It runs on a secure Spring Boot REST API, and every user sees only their own data.

![Job Tracker board](docs/ui-board.png)

## What you can do

- **See your whole search at a glance.** The top bar shows how many jobs are at each stage and your interview rate.
- **Move a job by dragging it** to the next column. Moving a job out of Wishlist fills in today's date as the date applied, and every move can be undone.
- **Open a job** to see its details, change its stage, edit it, or delete it.
- **Keep notes** on each job, such as interview dates, contacts or questions to prepare, in a timeline.
- **Search** by company, role or city.
- **Try it in one click.** A new account can fill the board with sample jobs to see how it works.
- Works on phones too: the board stacks into one column.

| Job details and notes | On a phone |
|---|---|
| ![Job details panel with stage, facts and notes](docs/ui-details.png) | ![Mobile view](docs/ui-mobile.png) |

## How it's built

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Web, Spring Data JPA |
| Security | Spring Security, JWT (signed, expiring), BCrypt password hashing |
| Database | PostgreSQL, schema versioned with Flyway |
| Frontend | HTML, CSS and plain JavaScript served by Spring Boot, with no build step |
| Testing | JUnit 5, Mockito, MockMvc, Testcontainers (real PostgreSQL) |
| DevOps | Docker, Docker Compose, GitHub Actions CI |

Some details a reviewer might look for:

- **Users are fully isolated.** Every query is filtered by the user ID inside the verified token. Asking for another user's job returns `404`, so you can't even tell it exists. Integration tests check this for read, update, delete and notes.
- **Clear errors.** Bad input returns `400` with one message per field, in the standard RFC 9457 `ProblemDetail` format. The web app shows each message next to the right field.
- **The database is versioned.** Flyway owns the schema, and Hibernate only validates it.
- **Safe rendering.** The frontend builds every element with `textContent`, so nothing a user types is ever treated as HTML.

```mermaid
flowchart LR
    Browser["Web app (index.html, app.js)"] -->|"HTTP + Bearer JWT"| Filter["JwtAuthenticationFilter"]
    Filter --> Controllers["Controllers<br/>Auth · Me · Applications · Notes"]
    Controllers -->|"request / response DTOs"| Services["Services"]
    Services --> Repos["Spring Data JPA repositories"]
    Repos --> DB[("PostgreSQL<br/>schema managed by Flyway")]
```

<details>
<summary>Data model</summary>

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
</details>

## Run it on your computer

### Windows: the easy way

**You need:** [Docker Desktop](https://www.docker.com/products/docker-desktop/) and [Git](https://git-scm.com/download/win). You don't need to install Java or Maven, because Docker builds the app for you.

```powershell
cd $HOME\Downloads
git clone https://github.com/hoangvanhuy24052002/Job-tracker.git
cd Job-tracker
.\run.ps1
```

Or open the **Job-tracker** folder in File Explorer and **double-click `run.cmd`**.

The script starts Docker Desktop if it isn't running, creates a private login secret, builds the app, and opens **http://localhost:8080** in your browser. The first start takes a few minutes. After that it takes seconds.

![Sign-in page](docs/ui-signin.png)

Click **Create an account**, then **Try it with sample jobs** to fill your board.

| Command | What it does |
|---|---|
| `.\run.ps1` | Start the app and open it in your browser |
| `.\run.ps1 -Stop` | Stop the app. Your jobs stay saved. |
| `.\run.ps1 -Logs` | Show the app's live log (`Ctrl + C` to leave) |
| `.\run.ps1 -Reset` | Stop the app and delete all saved data |

If Windows says *running scripts is disabled*, use `run.cmd`, or run `powershell -ExecutionPolicy Bypass -File .\run.ps1`.

<details>
<summary>Troubleshooting</summary>

- **"failed to connect to the docker API"**: Docker Desktop isn't running. `run.ps1` starts it for you. If it still fails, open Docker Desktop and wait for **Engine running**.
- **Docker Desktop mentions WSL**: run `wsl --update`, restart your PC, and try again.
- **"port 5432 is already allocated"**: PostgreSQL is already installed and running on your PC. Stop its service in `services.msc` and run the script again.
</details>

### macOS / Linux, or running from your IDE

**You need:** JDK 21, Maven 3.9+ and Docker.

```bash
# 1. Start PostgreSQL
docker compose up -d db

# 2. Set a secret for signing login tokens (any base64 value of 32+ bytes)
export JWT_SECRET=$(openssl rand -base64 32)        # macOS / Linux
# PowerShell: $env:JWT_SECRET = [Convert]::ToBase64String((1..32 | % { Get-Random -Max 256 }))

# 3. Start the app (Flyway creates the tables on startup)
mvn spring-boot:run
```

Open **http://localhost:8080**, click **Create an account**, then **Try it with sample jobs**.

Or run the whole thing in Docker with one command:

```bash
JWT_SECRET=$(openssl rand -base64 32) docker compose --profile app up --build
```

In IntelliJ, put `JWT_SECRET` under *Run configuration → Environment variables*. `.env.example` lists every setting:

| Variable         | Default                                         | Purpose                      |
|------------------|-------------------------------------------------|------------------------------|
| `JWT_SECRET`     | *(required)*                                    | Base64 HMAC key, 32+ bytes   |
| `JWT_EXPIRATION` | `PT1H`                                          | How long a login lasts (ISO-8601) |
| `DB_URL`         | `jdbc:postgresql://localhost:5432/jobtracker`   | JDBC URL                     |
| `DB_USERNAME`    | `jobtracker`                                    | Database user                |
| `DB_PASSWORD`    | `jobtracker`                                    | Database password            |
| `PORT`           | `8080`                                          | HTTP port                    |

## API

The web app uses the same REST API that you can call yourself. Interactive docs are at **http://localhost:8080/swagger-ui.html**, and [docs/API-GUIDE.md](docs/API-GUIDE.md) walks through every endpoint with Swagger and curl.

| Method | Path                                         | Description                                 |
|--------|----------------------------------------------|---------------------------------------------|
| POST   | `/api/auth/register`                         | Create an account                           |
| POST   | `/api/auth/login`                            | Get a JWT                                   |
| GET    | `/api/me`                                    | The signed-in user's profile                |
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
- **Integration tests** (MockMvc + Testcontainers PostgreSQL): the full sign-in flow, CRUD, filtering and paging, validation, notes, the web app being reachable without a token, and **access by the wrong user**.

GitHub Actions runs `mvn verify` on every push and pull request.

## Deploy it

The live demo runs on Vercel with a Neon PostgreSQL database. The app ships as one Docker container that serves both the web app and the API. [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) has step-by-step guides for Vercel + Neon, Render and Railway.

## Project structure

```
src/main/java/com/jobtracker
├── application/   JobApplication entity, repository, service, controller, DTOs
├── auth/          register / login
├── common/        error handling, paging response, NotFoundException
├── config/        OpenAPI (Swagger) setup
├── note/          Note entity, repository, service, controller, DTOs
├── security/      SecurityConfig, JWT service and filter
└── user/          User entity, repository, /api/me
src/main/resources
├── static/        Web app: index.html, app.css, app.js
└── db/migration/  Flyway SQL migrations
docs/              Screenshots, API guide, deployment guide
run.ps1, run.cmd   One-command start on Windows
```
