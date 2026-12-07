# Implementation status

Updated 7 December 2026, Europe/Berlin. Nothing here was deployed, and no live Stripe, Apple, or Google resource was created.

## Working in this repository

- Monorepo layout, brand tokens, and a temporary emblem. No approved logo file was in the repo. The placeholder is marked in `assets/branding`.
- PostgreSQL schema via Flyway, UUID keys, integer money, and a stamp ledger.
- Register, login, refresh-token rotation, password reset email when SMTP is set, tenant membership, and roles.
- Plan catalog, numeric limits, and feature decisions. A commercially included feature stays blocked while its catalog status is `COMING_SOON`.
- Subscription access rules, including past-due suspension even when a provider status would otherwise look active. Manual overrides are separate, expire within 30 days, and are audited.
- Stripe Checkout, Customer Portal, proration, scheduled downgrades, webhooks, and reconciliation code. Without a secret key the API uses a labeled mock and will not start that mock under the production profile.
- Stamp purchases, daily caps in the merchant timezone, welcome stamps, double-stamp and happy-hour campaigns, one-time redemption, and idempotency.
- Public enrollment and a customer page for progress, consent, export, and anonymization.
- PassKit web-service routes and Google Wallet client code. Both refuse to invent a signed pass when credentials are missing.
- Business dashboard, admin dashboard, marketing site, customer portal, and the Flutter staff app.
- Backend tests against local PostgreSQL: access policy, tenant isolation, stamp rules, redemption conflict, a coming-soon campaign, and a signed failed-invoice webhook. Testcontainers migration test is skipped when Docker is absent.
- A local dev API, with the mock billing provider, accepted an owner login and one qualifying stamp on the seeded Crocante card. That was not a Stripe call.
- The marketing site smoke test passed in Chromium: slogan, demo card, price, ROI calculator, and a coming-soon label.

## Not claimed as working

- No call was made to the Stripe API, so Checkout, Portal, proration, schedules, and live webhooks are untested against Stripe.
- No Apple certificate was present, so signed `.pkpass` files and APNs were not produced or delivered.
- No Google issuer account was present, so loyalty classes, objects, and save links were not created.
- The admin wallet page describes where logs live. It does not yet list every sync row across merchants.
- Customer export returns the profile JSON. It is not a complete ledger archive.
- Points, spending rewards, birthday, seasonal, referral, recovery, VIP, automated campaigns, promotional pushes, and scheduled reports are catalogued and blocked.
- The outbox worker assumes one API node. It does not use row locks across processes.
- Rate limiting is in memory.
- iOS was not compiled. Android was not installed on a device. Flutter tests and the analyzer passed on Linux.
- Web pages were built and the marketing smoke test covers the public site. A full signed-in click-through of every dashboard control was not automated.

## Configuration still required for a real merchant

Stripe test keys and price IDs, a webhook secret, Apple pass certificates and APNs, a Google Wallet issuer and service account, SMTP, and HTTPS URLs. Production must not use the development JWT secret or the dev seed.
