# Deployment

The app runs from the `Dockerfile` on any host that runs containers. It reads its port from `PORT`, which both hosts below set for you.

**Required environment variables on the host:** `JWT_SECRET`, `DB_URL` (must be a **JDBC** URL: `jdbc:postgresql://HOST:PORT/DB`), `DB_USERNAME`, `DB_PASSWORD`.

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
