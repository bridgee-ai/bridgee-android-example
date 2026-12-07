# Repository guidance

This Java Android example demonstrates the published Maven Central dependency `ai.bridgee:bridgee-android-sdk:3.0.0` with `firstOpenWithConsent` and an empty `MatchBundle`.

Use JDK 17, Android SDK 34 / Build Tools 34.0.0 and the committed Gradle 8.7 wrapper. Run `./gradlew clean assembleDebug testDebugUnitTest lintDebug`. CI runs this with no client secrets, then checks the optional Google Services plugin using a synthetic Firebase configuration.

The default is offline `dryRun=true`. The actual SDK returns `dry_run` without matching or analytics delivery. Do not describe that as a successful attribution. Consent defaults to denied; native Google preservation returns a distinct state. Firebase collection defaults to disabled in the manifest. No manual `first_open` or PII fields are allowed in this example.

`MainActivity` owns consent and UI; `AnalyticsProvider` forwards authorized analytics to optional Firebase. `BridgeeSDK.create` prevents retaining an obsolete Activity provider across recreation. SDK installation identity and delivery dedupe remain persistent.

`bridgee.properties` and `app/google-services.json` are untracked local configurations. Never commit real customer credentials, Firebase configuration, or logs with payloads. `tools/write_test_firebase.py` writes a synthetic build-only config and refuses to overwrite existing files.

Tests exercise the actual public SDK through Robolectric: denied/revoked consent, dry run, native Google preservation, Activity recreation and the live configuration guard. Device/Play Store attribution and Firebase DebugView validation need separate authorized project credentials and a real install journey; a green build does not establish them.
