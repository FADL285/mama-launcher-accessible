# Releases and the Google Play path

Current source: `main` after PR #24 (2026-12-13). What changes for users in each release is in the [release notes](release-notes.md). How to build, sign and verify an APK is in [build and test](build-and-test.md#release-continuity). This page covers what each build is and what is still missing for Google Play.

## Builds

| Flavor | versionCode | versionName | Difference |
| --- | --- | --- | --- |
| `full` | 16 | `0.14-pilot-candidate` | Includes `LauncherNotificationListener` (notification dots on app tiles) |
| `noNotif` | 21 | `0.16-no-notif-candidate` | Listener removed from the merged manifest; everything else is the same |

| Build type | Signing | Use |
| --- | --- | --- |
| `debug` | Local debug key | Development and CI packaging |
| `release` | Unsigned; the owner signs out of band with the dedicated release key | Handoff APKs |
| `profileable` | Local debug key, release settings | Performance measurement only ([performance baseline](performance-baseline.md)); never distributed |

The release key is not in the repository and must never be committed, pasted or logged.

## Distribution today

Pilot APKs are installed directly on family phones. An update must keep the same application ID (`info.fadl.mamalauncher`), the same signing key and a higher versionCode. `full` cannot update an installed `noNotif` build (see [decision D-04](decisions.md#d-04-upgrade-direction-between-flavors)).

## What Google Play needs

| Item | State on `main` | Where it is handled |
| --- | --- | --- |
| Target API 36 (required for new apps and updates since 2026-08-31) | API 33 | Draft PR #29: `:app` compile/target 36, AGP 8.10.1, Gradle 8.14.9, Robolectric 4.16.1, JDK 21 (`:ui` stays on compile 35 for Paparazzi) |
| Predictive Back on Android 13+ | Not opted in | Draft PR #28 (`enableOnBackInvokedCallback`, `SystemUi.interceptBack`) |
| Edge-to-edge on Android 15 | Not handled | Draft PR #28 (`SystemUi.keepContentClearOfBars`) |
| Licence and notices inside the APK | Only in the repository | Draft PR #28 (`assets/legal/LICENSE`, `NOTICE.md`) |
| `READ_CALL_LOG` declaration | Not needed: no build requests the permission | [D-07](decisions.md#d-07-no-call-log-in-any-build); what users lose is in the [release notes](release-notes.md#100-call-log-removed) |
| Notification-access declaration (`full`) | Not filed | Needed only if `full` goes to Play |
| App signing key, store listing, privacy policy, data-safety form | Not started | Owner |

PR #29 also needs three steps that cannot be done from an automated session: regenerate `gradle/verification-metadata.xml`, apply the `ci.yml` change (JDK 21, platforms 36 and 35, Build Tools 35.0.0), and re-record the Paparazzi goldens. The PR description lists them.

Requirement source: [Target API level requirements for Google Play](https://developer.android.com/google/play/requirements/target-sdk) (retrieved 2026-12-13).

## Before any release

1. #27, #28 and #30 are merged (2026-12-13). #29 lands after the owner's `ci.yml` bridge, metadata and goldens; it and the version-scheme PR are not merged back to back.
2. Run the full CI set and the device checks in [build and test](build-and-test.md#device-validation-that-local-tests-cannot-replace), on an Android 13 and an Android 16 phone at least.
3. Decide the `full` versionCode if `full` will ship again.
4. Verify the APK hash and signing certificate before installing over a family phone.
