# TAZA Business

Staff application for Android and iOS. Employees sign in, scan a customer code, enter the purchase amount, and confirm. The phone does not award a stamp while offline, and it does not open a payment page.

## Try it on an iPhone

This repository was prepared on Linux, so it cannot compile or sign an iOS build. A Mac with Xcode is required.

1. Install Flutter 3.50 or newer and Xcode.
2. Open `apps/business-mobile` and run `flutter pub get`.
3. Start the TAZA API on your Mac so it listens on the local network, not only inside a container that the phone cannot reach. Spring Boot listens on all interfaces by default. Port 8080 must be reachable from the phone.
4. Connect the iPhone, select your development team, and run:

```bash
cd apps/business-mobile
flutter run -d <iphone>
```

5. On the sign-in screen, set Server to the Mac's address, for example `http://192.168.1.20:8080`. `localhost` means the phone itself.
6. Local development accounts, after the API starts with the `dev` profile: `owner@crocante.dev` / `TazaDev123!` and `staff@crocante.dev` with the same password.
7. The seeded customer code is `CROCANTEDEMOCARD01`.

iOS allows HTTP to the local network (`NSAllowsLocalNetworking`). A public server must use HTTPS. Android currently allows cleartext HTTP so a local server can be used. Turn `android:usesCleartextTraffic` off before a production store build that talks only to HTTPS.

The camera purpose string is in `ios/Runner/Info.plist`. Add `ios/Runner/PrivacyInfo.xcprivacy` to the Runner target in Xcode if the archive asks for an app privacy manifest. `shared_preferences` uses user defaults to remember the server address and session.

## Store billing

Do not add a Stripe Checkout link, or any other external payment link, to a distributed iOS or Android build until Apple's and Google's billing policies for your account have been reviewed. Owners manage the subscription in the web dashboard.

## Versions

Pinned in `pubspec.yaml` and locked in `pubspec.lock`:

- Flutter SDK constraint `^3.14.2` (developed against Flutter 3.50.2)
- material_ui 1.12.0
- http 1.6.0
- mobile_scanner 7.5.0
- shared_preferences 2.5.6
- flutter_lints 6.0.0

The temporary emblem is not bundled as a logo. The wordmark is text.
