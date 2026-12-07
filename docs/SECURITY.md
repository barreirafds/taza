# Security

This is an engineering description, not a legal opinion and not a claim of GDPR compliance.

- Passwords are BCrypt with cost 12.
- Access tokens are short-lived JWTs. Refresh tokens are opaque, stored as a SHA-256 hash, rotated, and revoked as a family if an old token is presented again.
- Authorization is the membership role. Platform admins are separate from tenants.
- Tenant id comes from the membership or the customer token.
- Auth, public enrollment, and other API routes are rate limited in memory per IP.
- Requests are validated. CORS allows the configured web origins and does not use credentialed cookies.
- Uploaded images must be PNG or JPEG, at most 2 MB, and between 64 and 4096 pixels on each side.
- Customer QR values are random public codes. They contain no name, email, or phone. A scan still requires a signed-in employee.
- Purchases and redemptions require idempotency keys. A reward can be redeemed once.
- Stripe webhooks are verified on the raw body. The secret is never logged on purpose. Stripe error text is not returned to the client.
- Audit rows record employee changes, anonymization, overrides, and downgrade scheduling.
- Customers can download the stored profile and can anonymize the card. Anonymization clears name, email, and phone, rotates the public code, and blocks the card.
- Marketing consent is its own row and can be withdrawn.
- Secrets belong in the environment. The production profile refuses the development JWT secret, a missing or non-live Stripe key, and the demo seed.
- File storage is the local disk path in `STORAGE_DIRECTORY`. Swap that for private object storage before more than one server needs the files.

Retention periods and a data-processing agreement are not in this repository. Add them with counsel before production processing of customer data.

Known limits: the rate limiter and the outbox are single-node, billing event insert races rely on the unique Stripe event id, and the portal export is not a full ledger dump.
