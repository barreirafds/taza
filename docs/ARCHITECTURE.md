# Architecture

```text
apps/business-mobile        Flutter staff client
apps/business-dashboard     Owner and manager web app
apps/admin-dashboard        Platform admin
apps/marketing-website      Public site
apps/customer-portal        Enrollment and card page
services/backend            Spring Boot API
```

The API is the authority for tenants, entitlements, stamps, and billing. The clients hide controls, and the API rejects the same action if the plan or the subscription does not allow it.

## Tenancy

`TenantFilter` loads memberships for the authenticated user. A request may name `X-Business-Id` only when that user has an active membership there. One membership does not require the header. Platform admin routes do not take a tenant. Customer tokens carry the business id from the token, not from a client-supplied id.

## Loyalty

`StampEngine` locks the card, writes a purchase, and writes ledger rows for stamps and a reward in one transaction. An idempotency key is unique per business. A wallet outbox row is written in that same transaction. The worker sends it later. A failed wallet call does not roll back the stamp.

Daily limits use the business timezone. Crocante's rules are columns on its program: 500 minor units, one stamp per day, ten stamps, rollover, reward text that includes a drink and dessert.

## Billing

`SubscriptionAccessService` decides whether loyalty operations are allowed. `EntitlementService` decides features and limits. `StripeBillingGateway` talks to Stripe or, when the secret is blank, returns labeled mock URLs. `ProductionSafety` blocks the mock, test keys, the dev JWT secret, and the dev seed on the production profile.

## Wallets

`ApplePassBuilder` signs a pass only when the pass certificate and WWDR certificate are configured. `GoogleWalletClient` creates a class and object only when the issuer and service-account file are configured. Otherwise the API returns a clear not-configured response.

## Processes

`PlatformJobs` polls the outbox, expires trials, applies due downgrades, and reconciles Stripe subscriptions. One node is assumed. Run a single API instance until the outbox takes a row lock.
