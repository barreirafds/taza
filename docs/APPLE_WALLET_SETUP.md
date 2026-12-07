# Apple Wallet

TAZA follows PassKit: a signed `.pkpass`, a stable serial, an authentication token, and the web service Apple calls when a device registers.

## Required environment

```env
APPLE_TEAM_ID=
APPLE_PASS_TYPE_ID=
APPLE_PASS_CERTIFICATE_PATH=
APPLE_PASS_CERTIFICATE_PASSWORD=
APPLE_WWDR_CERTIFICATE_PATH=
APPLE_WALLET_WEB_SERVICE_URL=https://api.example.com/wallet/apple
```

The web service URL must be HTTPS in production and must be the origin Apple will call. The routes are under `/wallet/apple/v1/...`, so the configured URL should end at `/wallet/apple` and Apple appends `/v1/devices/...`.

## Certificates

1. In the Apple Developer account, create a Pass Type ID.
2. Create the pass type certificate and export it as a PKCS#12 file with the WWDR intermediate available to the signer.
3. Download the current Apple Worldwide Developer Relations certificate that matches the pass certificate.
4. Store both files outside the repository. Point `APPLE_PASS_CERTIFICATE_PATH` and `APPLE_WWDR_CERTIFICATE_PATH` at them. The password is `APPLE_PASS_CERTIFICATE_PASSWORD`.

If any of those values is missing, pass download returns `WALLET_NOT_CONFIGURED`. The API does not build an unsigned or falsely signed pass. Local icons inside a real pass are generated only as part of a package that is actually signed with the configured certificate. They are not the approved TAZA logo.

## Device updates

PassKit registration stores the device library id and push token. After a stamp, the outbox asks Apple Push Notification service to wake the device. This build authenticates to APNs with the pass certificate over HTTP/2. A separate `.p8` key is not read. A failed push does not reverse the stamp. The device then calls the web service for the serial list and the latest pass.

`GET` of updated serials currently returns the serials registered to that device. It does not yet filter by the `passesUpdatedSince` tag, so a device may re-download an unchanged pass.

## What was not verified

No pass certificate was available in this environment. Signing, installation on an iPhone, registration, and APNs delivery have not been executed.
