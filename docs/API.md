# API

Base path `/api/v1`. Errors are `{ "error": { "code", "message", "details" } }`. Interactive docs: `/swagger-ui.html` when the API is running.

Authentication is `Authorization: Bearer`. Staff who belong to several businesses send `X-Business-Id`. Customer pages send the portal token from enrollment.

## Auth

`POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/forgot-password`, `/auth/reset-password`, `GET /auth/me`.

Passwords need 10 characters, a letter, and a number. Refresh tokens rotate. Reuse of an old refresh token revokes that token family.

## Billing, owner only for changes

`GET /billing/plans`, `/billing/subscription`, `/billing/entitlements`, `/billing/usage`, `/billing/invoices`

`POST /billing/checkout`, `/billing/portal`, `/billing/cancel`, `/billing/reactivate`

`PATCH /billing/profile`

`POST /billing/mock/confirm` and `/billing/mock/advance` exist only while the mock provider is active. They return 404 otherwise.

`POST /webhooks/stripe` is public and signature-checked.

## Loyalty and merchant

`POST /loyalty/resolve`, `/loyalty/purchases`, `/loyalty/redemptions`

`GET /loyalty/transactions`, `/rewards`, `/programs`, `/customers`, `/locations`, `/employees`, `/campaigns`, `/notifications`, `/analytics/overview`, `/analytics/export`

`POST /programs`, `/locations`, `/employees`, `/campaigns`, `/support/cases`, `/assets`

`PATCH /business`, `/programs/{id}`, `/campaigns/{id}`

`POST /customers/{id}/anonymize`, `/employees/{id}/disable`, `/locations/{id}/disable`

## Public and customer

`GET` and `POST /public/enroll/{slug}`

`GET /portal/card`, `/portal/transactions`, `/portal/export`, `/portal/wallet/apple`, `/portal/wallet/google`

`POST /portal/consent`

`DELETE /portal/account`

## Apple devices

`/wallet/apple/v1/devices/{device}/registrations/{passType}/{serial}`

`GET /wallet/apple/v1/passes/{passType}/{serial}` with `Authorization: ApplePass {token}`

## Admin

`/admin/overview`, `/admin/businesses`, `/admin/subscriptions`, `/admin/plans`, `/admin/billing-events`, `/admin/audit-logs`, `/admin/support-cases`, `/admin/wallet-logs`

`POST` and `DELETE /admin/businesses/{id}/override`
