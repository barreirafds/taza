# Roadmap

The order below is the remaining product work. It is not a schedule.

1. Exercise Stripe test mode end to end with the CLI, including upgrade proration, a scheduled downgrade, and a failed renewal. Fix whatever the test clock shows.
2. Install a real pass on an iPhone and a Google loyalty object in a test issuer. Confirm the outbox updates the pass after a stamp and that a failed push leaves the ledger alone.
3. Filter PassKit serials by `passesUpdatedSince`. Replace generated pass icons with the approved artwork, still inside a genuinely signed pass.
4. Lock outbox rows so more than one API node is safe. Move rate limits and uploaded files to shared infrastructure.
5. Expand customer export to the ledger, consents, and redemptions. Add retention settings after a privacy review.
6. Build points and spending as separate program types, then birthday, referral, recovery, and VIP campaigns. Each one stays `COMING_SOON` until its tests pass. Promotional messages wait for a provider path and for consent.
7. List wallet sync logs in the admin app. Show revenue by plan from invoices rather than only from the local subscription row.
8. Sign the iOS and Android apps, then review store billing policy before any payment link is added.
