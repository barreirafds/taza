# Testing

## API

Requires PostgreSQL with database `taza_test`, user `taza`, password `taza`.

```bash
cd services/backend
mvn test
```

`SubscriptionAccessServiceTest` does not need a database. `ContextLoadsTest` migrates and validates the schema. `PlatformFlowTest` covers tenant isolation, the minimum purchase, the daily cap, idempotent replay, reward redemption, a coming-soon campaign, and a signed `invoice.payment_failed` webhook. `PostgresContainerMigrationTest` runs only when Docker is available.

The webhook fixture is signed with the test webhook secret in `application-test.yml`. It does not call Stripe.

## Web

```bash
npm run typecheck
npm run build
npx playwright install chromium
npm run test:web
```

The Playwright test opens the marketing site, checks the slogan, the unlabeled demo card, the absence of the word testimonial, the EUR 14.99 price, the ROI calculator, and a coming-soon feature.

## Mobile

```bash
cd apps/business-mobile
flutter analyze
flutter test
```

That does not install the app on a phone and does not open the camera.

## Not covered

Live Stripe, Apple pass installation, Google Wallet save links, and a device build. See `IMPLEMENTATION_STATUS.md`.
