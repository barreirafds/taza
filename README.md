# TAZA

The future of loyalty.

TAZA is a multi-tenant loyalty platform. A business subscribes, issues a wallet card, and staff record visits in the TAZA Business app. Customers join from a link or QR code and do not install an app.

## Applications

| App | Path | Local URL |
| --- | --- | --- |
| API | `services/backend` | http://localhost:8080 |
| Business dashboard | `apps/business-dashboard` | http://localhost:5173 |
| Admin dashboard | `apps/admin-dashboard` | http://localhost:5174 |
| Marketing site | `apps/marketing-website` | http://localhost:5175 |
| Customer portal | `apps/customer-portal` | http://localhost:5176 |
| Staff mobile app | `apps/business-mobile` | Flutter, iOS and Android |

API reference while the server is running: http://localhost:8080/swagger-ui.html

## Run it locally

PostgreSQL 16 is required. Docker Compose can start it, or use a local cluster with user `taza`, password `taza`, and databases `taza` and `taza_test`.

```bash
docker compose up -d
cp .env.example .env
cd services/backend && mvn spring-boot:run
```

In other terminals:

```bash
npm install
npm run dev:business
npm run dev:admin
npm run dev:marketing
npm run dev:portal
```

The `dev` profile seeds a platform admin and the Crocante pilot when the database is empty:

- `admin@taza.dev` / `TazaDev123!`
- `owner@crocante.dev` / `TazaDev123!`
- `staff@crocante.dev` / `TazaDev123!`

Crocante is Europe/Berlin, minimum purchase EUR 5, one stamp per local day, ten stamps for a free lunch menu that includes a drink and dessert. The demo card code is `CROCANTEDEMOCARD01`. Enrollment: http://localhost:5176/enroll/crocante-lunch

With no Stripe secret, billing uses a labeled test provider. The success URL does not activate a plan. Confirm it on the test checkout screen. Production refuses that provider. See `docs/STRIPE_SETUP.md`.

Wallet buttons stay in the product, but no signed Apple pass or Google save link is produced until credentials are configured. See the wallet setup docs. Do not treat a mock as a real pass.

## iPhone

The staff app can be installed on a phone from a Mac with Xcode. This environment cannot sign an iOS build. Follow `apps/business-mobile/README.md`. Set the in-app server to your computer's LAN address. The app does not link to Stripe.

## Versions

Pinned and recorded in `services/backend/pom.xml`, the web `package.json` files, `package-lock.json`, and `apps/business-mobile/pubspec.yaml`.

- Java 21, Spring Boot 4.2.0, Flyway 12.11 (managed by Boot), PostgreSQL driver 42.7.14, stripe-java 34.2.0, jjwt 0.13.0, BouncyCastle 1.83, Testcontainers 2.0.5, springdoc 3.2.1
- Node 22, React 19.3.1, Vite 8.4.1, TypeScript 7.0.2, Tailwind CSS 4.3.5, React Router 7.18.7, Playwright 1.65.2
- Flutter 3.50.2 / Dart 3.14.2, mobile_scanner 7.5.0

## Status

`docs/IMPLEMENTATION_STATUS.md` says what is implemented, what is mocked, and what was not exercised against Apple, Google, or Stripe.
