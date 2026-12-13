# Releases and the Google Play path

Current source: `main` after PR #30 (2026-12-13). How to build, sign and verify an APK is in [build and test](build-and-test.md#release-continuity). This page covers what each build is and what is still missing for Google Play.

## Builds

| Flavor | versionCode | versionName | Difference |
| --- | --- | --- | --- |
| `full` | 30 | `1.0.0` | The Google Play build. Includes `LauncherNotificationListener` (notification dots on app tiles) |
| `noNotif` | 29 | `1.0.0-nonotif` | Sideload only, never on Play. Listener removed from the merged manifest; everything else is the same |

| Build type | Signing | Use |
| --- | --- | --- |
| `debug` | Local debug key | Development and CI packaging |
| `release` | Unsigned; the owner signs out of band with the dedicated release key | Handoff APKs |
| `profileable` | Local debug key, release settings | Performance measurement only ([performance baseline](performance-baseline.md)); never distributed |

The release key is not in the repository and must never be committed, pasted or logged.

## Distribution

- **Google Play:** `full` only, as an app bundle from `:app:bundleFullRelease`.
- **Sideload:** `noNotif` only, as an APK from `:app:assembleNoNotifRelease`, signed with the dedicated release key.

An update on a phone needs the same application ID (`info.fadl.mamalauncher`), the same signing certificate and a higher versionCode. If the certificate differs, Android refuses the update and the only way forward is uninstalling, which deletes the PIN, settings and favorites.

### Version scheme

Decision [D-04](decisions.md#d-04-version-scheme-and-upgrade-direction), 2026-12-13.

- `full` (Play) is `N0`, `noNotif` (sideload) is `N0 - 1`: 30 and 29 now, then 40 and 39, 50 and 49, and so on. Add 10 to both each release.
- `noNotif` is always one below the `full` of the same release, so the Play build can update over a sideloaded phone, and a sideloaded APK never blocks a Play update.
- Both are above every pilot build (`full` 16, `noNotif` 19 and 21), so pilot phones can move to either.
- Play rejects a versionCode it has already seen, so never reuse one.

### noNotif never goes to Google Play

Both flavors share the application ID, so Play treats them as the same app. A `noNotif` upload would not be a second app: it would be a new release of this app and replace `full` for every Play user, as long as its versionCode is above the last one uploaded.

`app/build.gradle` refuses to build `:app:bundleNoNotifRelease`, the bundle format Play takes for new apps. Sideload APKs are not affected. Do not upload a `noNotif` APK by any other route.

### Signing for Play and for sideloading

Current installs, from 0.13 on, are signed with the dedicated release key (certificate SHA-256 in [audit 013](audit-013.md)). The key is kept outside the repository.

Play App Signing is on by default for a new app, and Google then generates the app signing key. A Google-generated key can never be downloaded, so a sideloaded APK could never match the Play build.

So before the first open-testing or production release, choose **Change key** in Play Console and give Play a copy of the dedicated release key as the app signing key. Then:

- Play signs `full` with the dedicated key, so it updates over every pilot and sideloaded phone.
- Sideloaded `noNotif` APKs keep being signed with the same dedicated key.
- A separate upload key signs what you send to Play. It never signs anything installed on a phone.

Sources: [Use Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756), [Sign your app](https://developer.android.com/studio/publish/app-signing), [Configure the app module](https://developer.android.com/build/configure-app-module) (all retrieved 2026-12-13).

## What Google Play needs

| Item | State on `main` | Where it is handled |
| --- | --- | --- |
| Target API 36 (required for new apps and updates since 2026-08-31) | API 33 | Draft PR #29: `:app` compile/target 36, AGP 8.10.1, Gradle 8.14.9, Robolectric 4.16.1, JDK 21 (`:ui` stays on compile 35 for Paparazzi) |
| Predictive Back on Android 13+ | Done | PR #28 (`enableOnBackInvokedCallback`, `SystemUi.interceptBack`) |
| Edge-to-edge on Android 15 | Done | PR #28 (`SystemUi.keepContentClearOfBars`) |
| Licence and notices inside the APK | Done | PR #28 (`assets/legal/LICENSE`, `NOTICE.md`) |
| `READ_CALL_LOG` declaration | Not filed | The owner files it ([D-03](decisions.md#d-03-keep-every-feature-in-every-build)); rejection is a known risk |
| Notification access (`full`) | Not checked against Play policy yet | `full` is the Play build, so the listener ships to Play |
| App signing key | Not set up | Owner: give Play the dedicated release key, see [signing](#signing-for-play-and-for-sideloading) |
| Store listing, privacy policy, data-safety form | Not started | Owner |

PR #29 also needs three steps that cannot be done from an automated session: regenerate `gradle/verification-metadata.xml`, apply the `ci.yml` change (JDK 21, platforms 36 and 35, Build Tools 35.0.0), and re-record the Paparazzi goldens. The PR description lists them.

Requirement source: [Target API level requirements for Google Play](https://developer.android.com/google/play/requirements/target-sdk) (retrieved 2026-12-13).

## Before any release

1. Merge #29 (target API 36). #27, #28 and #30 are merged.
2. Run the full CI set and the device checks in [build and test](build-and-test.md#device-validation-that-local-tests-cannot-replace), on an Android 13 and an Android 16 phone at least.
3. Set up Play App Signing with the dedicated release key before the first open-testing or production release.
4. Verify the APK hash and signing certificate before installing over a family phone.
