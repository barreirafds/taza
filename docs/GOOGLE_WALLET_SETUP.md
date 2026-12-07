# Google Wallet

TAZA uses the Loyalty Card API: one loyalty class per program and one loyalty object per card. The add link is a signed save JWT. Styling limits imposed by Google are separate from the card designer. The designer labels its preview as an approximation.

## Required environment

```env
GOOGLE_WALLET_ISSUER_ID=
GOOGLE_APPLICATION_CREDENTIALS=/secure/google-wallet-service-account.json
```

1. In Google Pay & Wallet Console, create an issuer account and note the issuer id.
2. Create a service account with the Wallet Objects scope and download its JSON key.
3. Keep the JSON outside the repository. `GOOGLE_APPLICATION_CREDENTIALS` is the file path.

The client requests an OAuth token for `https://www.googleapis.com/auth/wallet_object.issuer`, creates the class if needed, and inserts or updates the object. The save URL is `https://pay.google.com/gp/v/save/{jwt}`.

If the issuer id or the file is missing, the API reports that Google Wallet is not configured. It does not invent a save link.

Updates are queued on the outbox after a successful stamp or redemption. A failed Google call is retried. It does not create a second stamp.

## What was not verified

No issuer account was configured here. Class creation, object updates, and an Add to Google Wallet link were not executed against Google.
