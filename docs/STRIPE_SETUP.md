# Stripe setup

TAZA bills merchants with Stripe Billing. It does not use Stripe Connect and it does not charge a merchant's customers. Use test mode until you deliberately switch.

The API reads price IDs from the environment. It only starts Checkout for `ESSENTIAL`, `PRO`, or `BUSINESS` and for `MONTHLY` or `YEARLY`. A price ID that is not one of the six configured values is rejected.

Returning to the success URL does not activate a subscription. Activation happens when a verified webhook is applied, or when the API re-reads the subscription from Stripe after an immediate upgrade payment.

## 1. Create a Stripe test account

1. Go to https://dashboard.stripe.com/register and create an account.
2. Stay in **Test mode**. The dashboard shows a test-mode switch. Confirm it before creating anything.
3. Finish the account prompts. Test mode does not require a live business verification to create products and receive test webhooks.

## 2. Obtain test API keys

1. Open Developers → API keys: https://dashboard.stripe.com/test/apikeys
2. Copy the secret key. It starts with `sk_test_`.
3. Copy the publishable key. It starts with `pk_test_`.
4. Put them in the process environment as `STRIPE_SECRET_KEY` and `STRIPE_PUBLISHABLE_KEY`.
5. Do not put the secret in a Vite variable, a Flutter build, source code, or a commit. The publishable key is the only Stripe key a browser may see, and this release does not need it in the browser because Checkout is hosted by Stripe.

## 3. Create products and recurring prices

You can create them in the Dashboard or with the script.

Dashboard, for each of Essential, Pro, and Business:

1. Product catalog → Add product.
2. Name it `TAZA Essential`, `TAZA Pro`, or `TAZA Business`.
3. Add a recurring EUR price of 14.99, 29.99, or 59.99 per month.
4. Add a second recurring EUR price of 149.90, 299.90, or 599.90 per year. That is ten times the monthly price, which is two months free.

Or, with a test key exported:

```bash
export STRIPE_SECRET_KEY=sk_test_...
./infrastructure/scripts/stripe-setup.sh
```

The script refuses a key that does not start with `sk_test_`. It searches for an existing product with metadata `taza_plan` and for prices by lookup key (`taza_essential_monthly`, `taza_essential_yearly`, and the same pattern for `pro` and `business`). It creates only what is missing, then prints the six price IDs.

## 4. Where to configure price IDs

Set these on the API process. Empty values are allowed only while `STRIPE_SECRET_KEY` is blank, because that mode uses the labeled mock.

```env
STRIPE_PRICE_ESSENTIAL_MONTHLY=price_...
STRIPE_PRICE_ESSENTIAL_YEARLY=price_...
STRIPE_PRICE_PRO_MONTHLY=price_...
STRIPE_PRICE_PRO_YEARLY=price_...
STRIPE_PRICE_BUSINESS_MONTHLY=price_...
STRIPE_PRICE_BUSINESS_YEARLY=price_...
```

To use prices you already created, paste those Price IDs and do not run the script. The script is optional. Restart the API after changing them.

## 5. Configure Stripe Checkout

Checkout is a subscription-mode Session created by `POST /api/v1/billing/checkout`. The API sends the allowlisted price, the merchant's Stripe customer, the business id as `client_reference_id`, and `subscription_data.metadata`. Promotion codes are enabled unless the request also includes one code, in which case that code is applied and the open promotion field is not sent. Tax ID collection is requested on the Stripe page.

Set:

```env
STRIPE_SUCCESS_URL=http://localhost:5173/subscription?checkout=success
STRIPE_CANCEL_URL=http://localhost:5173/subscription?checkout=cancel
```

The dashboard tells the owner that the return does not itself change the plan.

## 6. Configure the Customer Portal

1. Open https://dashboard.stripe.com/test/settings/billing/portal
2. Enable invoice history, payment method updates, customer information, and cancellation at period end.
3. Enable plan switching only if you also want merchants to change plans inside the Portal. TAZA's own upgrade and downgrade buttons call the API, which uses proration or a subscription schedule. If both are enabled, keep the Portal prices limited to the same six TAZA prices so a merchant cannot pick an unknown price.
4. Set `STRIPE_PORTAL_RETURN_URL=http://localhost:5173/subscription`.
5. `POST /api/v1/billing/portal` creates a portal session for the signed-in owner.

## 7. Install the Stripe CLI

```bash
# macOS
brew install stripe/stripe-cli/stripe
# Debian or Ubuntu
curl -fsSL https://packages.stripe.dev/api/security/keypair/stripe-cli-gpg/public | sudo gpg --dearmor -o /usr/share/keyrings/stripe.gpg
echo "deb [signed-by=/usr/share/keyrings/stripe.gpg] https://packages.stripe.dev/stripe-cli-debian-local stable main" | sudo tee /etc/apt/sources.list.d/stripe.list
sudo apt update && sudo apt install stripe
stripe login
```

`stripe login` connects the CLI to the test account. The setup script does not need the CLI. The CLI is for forwarding webhooks and triggering events.

## 8. Forward webhook events locally

The endpoint is `POST /api/v1/webhooks/stripe`. It verifies the signature against the raw body using `STRIPE_WEBHOOK_SECRET`. If that secret is blank the endpoint returns 503 and does not trust the payload.

```bash
stripe listen --forward-to localhost:8080/api/v1/webhooks/stripe
```

The CLI prints a secret starting with `whsec_`. Export it as `STRIPE_WEBHOOK_SECRET` and restart the API.

In a deployed environment, add the same endpoint in Developers → Webhooks and subscribe to:

- `checkout.session.completed`
- `checkout.session.async_payment_succeeded`
- `checkout.session.async_payment_failed`
- `customer.subscription.created`
- `customer.subscription.updated`
- `customer.subscription.deleted`
- `customer.subscription.paused`
- `customer.subscription.resumed`
- `customer.subscription.trial_will_end`
- `invoice.paid`
- `invoice.payment_failed`
- `invoice.payment_action_required`

Events are stored in `billing_events`. A repeated Stripe event id is not applied twice. An older event does not overwrite a newer subscription snapshot.

## 9. Test successful and failed payments

1. Sign in as a business owner and choose a plan. Complete Checkout with card `4242 4242 4242 4242`, any future date, and any CVC.
2. Wait until `stripe listen` shows `invoice.paid` or `customer.subscription.updated`, then refresh the subscription page. Status should be active or trialing. Do not judge success from the browser URL alone.
3. Start another Checkout and use card `4000 0000 0000 0341` to attach a card that fails on charge. A failed renewal sets the local renewal flag and suspends loyalty operations. Card `4000 0000 0000 9995` is declined immediately at Checkout, which must leave the previous plan in place.
4. Card `4000 0000 0000 3220` requires authentication. The API records `invoice.payment_action_required` and does not treat that invoice as paid.

## 10. Test renewal and cancellation

Renewal in test mode can be moved forward with a test clock, or by waiting. Create a test clock in the Dashboard, attach a new customer, and advance it past the invoice date. A paid invoice clears the outstanding-renewal flag. A failed invoice suspends stamps, redemption, enrollment, and program edits. The owner can still open billing, settings, support, and export.

Cancel from the dashboard or the Customer Portal. Cancellation at period end keeps access until `current_period_end`. After that, loyalty operations stop and the data remains.

## 11. Test upgrades and downgrades

Upgrade from the subscription page. The API changes the subscription item with `always_invoice` proration and `pending_if_incomplete`. The new plan is stored only when Stripe reports the subscription active or trialing after that update.

Downgrade schedules the new price at the end of the current period and stores a pending plan locally. Programs, locations, and employees are not deleted. If the business is over the new limit, creating more is blocked and loyalty operations on the extra resources ask the owner to disable them.

The hourly job re-reads non-mock subscriptions from Stripe so a missed webhook can still converge.

## 12. Switch to live mode

1. Stop using test keys in the production process.
2. Complete Stripe account activation for live payments.
3. Recreate the three products and six prices in live mode, or run the setup steps manually in the live Dashboard. Do not point live at test price IDs. The setup script refuses live keys so a live catalog is a deliberate Dashboard action.
4. Create a live webhook endpoint and a new `whsec_` secret.
5. Set `SPRING_PROFILES_ACTIVE=prod`, a live `sk_live_` secret, live price IDs, a JWT secret of at least 32 bytes that is not the development placeholder, and `TAZA_DEV_SEED=false`.
6. Confirm one live subscription with a real card you control before inviting merchants.
7. Keep test and live databases separate.

The production profile will not boot with a blank Stripe key, a test key, the development JWT secret, or the dev seed. That check is not a substitute for reviewing the Stripe account itself.
