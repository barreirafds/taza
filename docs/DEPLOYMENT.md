# Deployment

Do not deploy from this repository until the status notes in `IMPLEMENTATION_STATUS.md` are acceptable for that environment, and do not create live Stripe prices without an explicit decision to go live.

## API

Build with `mvn -f services/backend/pom.xml -DskipTests package` or `infrastructure/docker/Dockerfile`. Run one instance until the outbox locks rows. Set `SPRING_PROFILES_ACTIVE=prod` and the variables in `.env.example`. Put PostgreSQL on Neon or another Postgres 16 service and use a `jdbc:postgresql` URL. Flyway runs on startup.

Terminate TLS in front of the API. Set the public HTTPS URLs for the dashboards, the customer portal, and `APPLE_WALLET_WEB_SERVICE_URL`.

## Web

`npm run build` writes `apps/*/dist`. Serve each app on its own origin and set `VITE_API_URL` at build time. Point CORS at those origins.

## Mobile stores

The Flutter project includes iOS and Android targets. Signing, screenshots, and store listings are not in this repo. Read `apps/business-mobile/README.md` before installing on a phone.

Before a binary is distributed:

- Serve the API over HTTPS.
- Remove Android cleartext traffic.
- Confirm the camera purpose string and the privacy manifest with the current Apple requirements.
- Do not add an external payment link. Apple App Store and Google Play rules for digital subscriptions need a review for this app before any checkout URL is shown inside it. Merchants pay in the web dashboard.

## Backups and jobs

Back up PostgreSQL. The API process also expires trials, applies pending downgrades, retries the wallet outbox, and reconciles Stripe. Those loops stop if the process stops.
