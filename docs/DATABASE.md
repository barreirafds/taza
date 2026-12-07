# Database

PostgreSQL 16. Identifiers are UUIDs. Timestamps are stored as `timestamp` without time zone and written in UTC. Money is an integer of minor units. `CHAR` is not used, because the PostgreSQL JDBC type does not match Hibernate's varchar mapping.

Migrations live in `services/backend/src/main/resources/db/migration`.

| Migration | Contents |
| --- | --- |
| V1 | Users, refresh tokens, password resets, businesses, locations, memberships, permissions, customers, marketing consent |
| V2 | Programs, cards, purchases, loyalty ledger, rewards, redemptions |
| V3 | Feature catalog, plans, plan features, limits, subscriptions, invoices, checkout sessions, billing events |
| V4 | Assets, wallet passes and device registrations, campaigns, referrals, notifications, audit, outbox, support cases |
| V5 | Essential, Pro, and Business, with feature and limit rows |

Plan ids are fixed: `10000000-0000-4000-8000-000000000001` Essential, `...0002` Pro, `...0003` Business.

Unique keys that protect money and loyalty:

- one membership per user and business
- one customer public code
- one card per customer and program
- one purchase and one ledger row per business idempotency key
- one redemption per reward
- one Stripe event id

`loyalty_cards.version` is incremented by the lock used during a stamp. Reward redemption locks the reward row.

Hibernate validates the schema. It does not alter it. Change the database only with a new Flyway version.
