# Subscriptions and entitlements

Features and limits are rows, not scattered conditionals. `feature_catalog.implementation_status` is `AVAILABLE` or `COMING_SOON`. A plan can enable a feature commercially while the catalog still says coming soon. `EntitlementService` allows the feature only when both are true. The reason is `PLAN` or `NOT_IMPLEMENTED`, and the response names the smallest plan that includes it.

## Access

| State | Loyalty operations |
| --- | --- |
| Active, and no outstanding renewal | Allowed for the plan |
| Trialing, before trial end | Allowed for the trial plan |
| Active or trialing, renewal payment outstanding | Suspended |
| Past due, unpaid, paused, incomplete, incomplete expired | Suspended |
| Canceled, before period end | Allowed until period end |
| Canceled, after period end | Suspended |
| Manual override, before its expiry | Allowed for the override plan, without changing the Stripe status |

Owners keep billing, settings, support, and export. Employees see the inactive subscription screen. QR enrollment and stamps stop. Existing passes can still be on the phone. The server will not add a stamp.

## Limits

`loyalty.programs`, `staff.employees` (excluding the owner), `locations`, `marketing.messages`, `wallet.updates_per_month`. Business programs are capped at 100. Wallet updates beyond the monthly cap are deferred. The stamp remains.

Creating a resource over the limit returns `LIMIT_EXCEEDED`. Operating an extra program or location returns `LIMIT_RESOLUTION_REQUIRED`. Disabling is the owner's action. Nothing is deleted automatically.

## Overrides

`POST /api/v1/admin/businesses/{id}/override` requires a platform admin, a reason, and an end time within 30 days. It is written to `audit_logs`. MRR ignores a subscription while an override is set, so a complimentary plan is not counted as collected revenue. The Stripe status field is left as Stripe reported it.
