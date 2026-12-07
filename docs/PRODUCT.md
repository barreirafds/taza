# Product

TAZA sells digital stamp cards to businesses. A customer adds the card to Apple Wallet or Google Wallet from a link. Staff scan the card in TAZA Business. The business owner uses the web dashboard. Platform staff use a separate admin app.

Customers are not asked to install an application.

## Plans

Prices are stored in the database, in euro minor units.

| Plan | Monthly | Annual |
| --- | ---: | ---: |
| Essential | 1499 | 14990 |
| Pro | 2999 | 29990 |
| Business | 5999 | 59990 |

Annual is ten months' price. The first Checkout can include a 14-day trial. Trial length is `TAZA_TRIAL_DAYS` or the plan row.

Essential is one location, one program, and two employee seats besides the owner. Pro is three programs and five employees, with branding and the implemented campaigns. Business is up to five locations, twenty employees, and a technical cap of 100 programs. Cross-location programs require the Business entitlement.

Employee seats exclude the owner. A downgrade never deletes programs, locations, employees, customers, stamps, or rewards. The owner disables the excess.

## What a customer can do

Open the enrollment URL, read the reward and the rules, optionally give marketing consent, and receive a card code. Marketing consent is stored separately from enrollment. The same browser can then see progress, rewards, history, consent, a data download, and anonymization.

## What staff can do

Sign in, pick a business when they belong to more than one, scan or type a code, enter an amount, and confirm. The server checks the employee, the membership, the subscription, the program rules, and the merchant's local day. The code alone is not a transaction.

## What is deliberately not available yet

Points, spending rewards, birthday and seasonal campaigns, referrals, recovery, VIP levels, automated campaigns, promotional pushes, and scheduled reports are listed on higher plans and rejected by the API until they are built. The marketing site marks them as coming soon.
