# Using the API directly

The web app at `http://localhost:8080` is the easiest way to use Job Tracker. This guide is for calling the REST API yourself, with Swagger UI or curl.

## Swagger UI

![Swagger UI overview](swagger-overview.jpg)

With the app running, open **http://localhost:8080/swagger-ui.html**. Every endpoint works the same way: click its row, click **Try it out**, fill in the fields or JSON body, click **Execute**, then read the **Server response** (status code and JSON).

![Calling an endpoint in Swagger UI](swagger-try-it-out.jpg)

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

## curl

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
