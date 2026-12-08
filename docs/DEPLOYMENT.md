# Deployment

The app runs from the `Dockerfile` on any host that runs containers. It reads its port from `PORT`.

**Database settings:** set `DB_URL` (a **JDBC** URL: `jdbc:postgresql://HOST:PORT/DB`), `DB_USERNAME` and `DB_PASSWORD`. If those aren't set, the app reads the standard `PGHOST`, `PGPORT`, `PGDATABASE`, `PGUSER` and `PGPASSWORD` variables instead, which Vercel's Neon integration fills in for you.

**Always required:** `JWT_SECRET`, a base64 value of at least 32 bytes. Generate one in PowerShell with
`[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))`, or with `openssl rand -base64 32` on macOS/Linux.

## Vercel + Neon

Vercel builds the `Dockerfile` with its Container runtime (in beta as of Dec 2026, available on the free Hobby plan). Neon provides a free PostgreSQL database.

1. On vercel.com, click **Add New → Project** and import this GitHub repo. Vercel detects the Dockerfile and selects the **Container** preset.
2. Under **Environment Variables**, add:
   - `PORT` = `8080` (Vercel sends traffic to port 80 unless you set this, and the app runs as a non-root user that can't use port 80)
   - `JWT_SECRET` = your generated secret
3. Click **Deploy**. The first deploy fails because there's no database yet. That's expected.
4. In the project, open **Storage → Create Database → Neon**, pick a region near you, and connect it to the project. This adds the `PG*` variables automatically.
5. Open **Deployments**, click **⋯** on the latest one, then **Redeploy**.

Things to know about the free setup:
- Vercel scales the app to zero after about 5 minutes without visitors. The next visitor waits several seconds while Spring Boot starts up again.
- Neon's Free plan includes 1 GB of storage per project and suspends the database when the monthly compute allowance runs out. A demo stays far below both.

## Render

## Render

1. Create a **Postgres** database. Copy its host, port, database, user and password from the *Connections* section.
2. Create a **Web Service** from this GitHub repo. Render detects the Dockerfile.
3. Add the environment variables above, for example `DB_URL=jdbc:postgresql://<internal-host>:5432/<db>`.
4. Deploy, then open `https://<your-app>.onrender.com`.

Free tier limits, from Render's docs as of Dec 2026: a free web service sleeps after 15 minutes without traffic and takes about a minute to wake up. A free Postgres database is capped at 1 GB and **expires 30 days after creation**, with a 14-day grace period before deletion. That's fine for a demo. For a link that stays up on your CV, upgrade the database or use Railway.

## Railway

1. Create a new project from this GitHub repo, then add a **PostgreSQL** service.
2. In the app's *Variables*, use reference variables:
   - `DB_URL=jdbc:postgresql://${{Postgres.PGHOST}}:${{Postgres.PGPORT}}/${{Postgres.PGDATABASE}}`
   - `DB_USERNAME=${{Postgres.PGUSER}}`
   - `DB_PASSWORD=${{Postgres.PGPASSWORD}}`
   - `JWT_SECRET=<output of openssl rand -base64 32>`
3. Under *Settings → Networking*, generate a public domain.

Pricing, from Railway's docs as of Dec 2026: new accounts get a 30-day trial with a one-time $5 credit. After that, the Free plan gives $1 of usage a month with services that sleep when idle. Hobby costs $5 a month and includes $5 of usage, with always-on services.

Prices change, so check [render.com/pricing](https://render.com/pricing) and [railway.com/pricing](https://railway.com/pricing) before you deploy.
