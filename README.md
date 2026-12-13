# موبايل ماما | Mama Launcher

لانشر أندرويد عربي بسيط لكبار السن وضعاف القراءة: صور كبيرة لجهات الاتصال، أزرار واضحة، وإعدادات يحميها رمز PIN لمن يجهز الهاتف.

An Arabic-first Android home screen for older adults and people who find reading difficult. It keeps daily actions small in number, uses large contact photos and text, and separates family setup from everyday use.

## Current status

One canonical version table - the same versions `app/build.gradle` declares:

| State | Flavor | versionCode | versionName | What it is |
| --- | --- | --- | --- | --- |
| Stable handset baseline (2026-11-11) | `full` | 16 | `0.14-pilot-candidate` | The installed stable handoff build. A dated project handoff decision, not a certification of every Android device or accessibility service, and not "latest source". |
| Listener-free candidate | `noNotif` | 21 | `0.16-no-notif-candidate` | Drops the notification listener entirely; history and the rest stay. See [candidate validation](docs/no-notification-candidate.md) and [feature validation and limits](docs/notification-history-validation.md). |
| Current source | both flavors | 30 (`full`, `1.0.0`) / 29 (`noNotif`, `1.0.0-nonotif`) | see the versionCode column | The `main` branch of this repository. `full` is the Google Play build; `noNotif` is sideload-only ([version scheme](docs/release-and-play.md#version-scheme)). Check the commit history for the exact head; do not treat any dated audit or validation count below as current. |

- **0.14 (full16) is the stable handset handoff baseline.** From 1.0.0, `full` (30) is the Google Play build and `noNotif` (29) is sideload-only and one below it, so the Play build can update over any pilot or sideloaded phone signed with the dedicated key ([version scheme](docs/release-and-play.md#version-scheme)).
- Test/lint counts live in the dated validation docs ([candidate validation](docs/no-notification-candidate.md), [feature validation and limits](docs/notification-history-validation.md)) and the dated audits under [docs/audits](docs/audits/), each tied to its own date and commit. They are JVM/static/layout checks: they do not measure handset frame times, memory, carrier calling, audible pronunciation, TalkBack or Switch Access.
- Keep the stable installation while considering improvements. See the [ranked audit and proposed next steps](docs/audit-014.md). Nothing there is an approved code change.

## What it does

| Daily use | Family setup |
| --- | --- |
| Large 12-hour clock, date and chosen installed apps | Long-press the clock, then enter the four-digit PIN |
| Phone tile with photo contacts and favorites first | Choose Home, Apps page or hidden placement; reorder items |
| Contact confirmation with spoken name and explicit Call | Text size, high contrast, touch guard, vibration and speech settings |
| Dialpad with local saved-number suggestions | Permission and installed TTS-engine setup |
| Visible Back actions and optional Home after screen lock | Device-credential entry/recovery when a secure device lock is available |

A contact with several numbers needs a visible number choice before calling. A direct dialpad call needs a deliberate green-button press. Granting call permission alone never places a call. Save Number opens the system contacts form or shows an existing match; the launcher does not silently write contacts.

In 0.14, Home centers the visible icon/name group inside equal-height cards. Long words fit down to a readable floor or are ellipsized, rather than split. Contacts permission has an explicit Retry and a separate optional Settings action; Android can still suppress its own prompt after repeated denial.

## Privacy and limits

- The manifest requests `READ_CONTACTS`, `CALL_PHONE` and optional `READ_CALL_LOG`. In the `full` flavor only, notification dots use separately enabled special notification access; `noNotif` has no notification listener at all. No internet permission, analytics SDK, accounts, SMS or call-log writes. Broad Android notification access is explained before setup; the feature uses existence metadata, not message text.
- Speech chooses Arabic voices the installed TTS engine reports as offline. The engine is a separate app; this is not an independent guarantee about its implementation. No Egyptian speech model is bundled.
- Favorite overrides and setup preferences are app-local. System-starred contacts are read from the contacts provider; clearing launcher data removes only the overrides, so system favorites remain and can reappear. Backup is disabled in the manifest and backup rules exclude app data. Uninstalling or clearing storage loses that configuration.
- The settings PIN discourages accidental or casual changes. It is not device security, kiosk enforcement or protection against a rooted/compromised device.
- The system phone app owns the in-call screen and End Call. This launcher does not replace it.
- Portrait phone layouts are the current baseline. Tablet, landscape, foldable and calling support need a separate evaluation.
- Real contacts, photos, credentials and signing keys do not belong in this repository. Test fixtures are synthetic.

## Get started

- **تجهيز الهاتف والاستخدام وحل المشاكل:** [دليل الأسرة بالعربي](docs/family-guide.ar.md)
- **Develop/build/test:** [Build and test guide](docs/build-and-test.md)
- **Understand the app:** [Screens and flows](docs/screens-and-flows.md), [settings and protection](docs/settings-and-protection.md), [permissions and privacy](docs/permissions-and-privacy.md)
- **Understand the code:** [Architecture and invariants](docs/architecture.md), [decisions](docs/decisions.md)
- **Release and Google Play:** [Releases and the Play path](docs/release-and-play.md)
- **Review improvements before changing anything:** [0.14 audit](docs/audit-014.md)
- **Everything else:** [Documentation index](docs/README.md)

```bash
# JDK 11, Android SDK platform 33 and Build Tools 30.0.3 installed
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleNoNotifDebug
./gradlew :app:testNoNotifDebugUnitTest :app:testFullDebugUnitTest
./gradlew :ui:verifyPaparazziDebug :app:lintNoNotifDebug :app:lintFullDebug
```

`verifyPaparazziDebug` checks committed golden images. Do not regenerate them just to hide a failure. `assembleNoNotifRelease` produces the listener-free **unsigned** APK at `app/build/outputs/apk/noNotif/release/app-noNotif-release-unsigned.apk`; `assembleFullRelease` produces the listener-including APK at `app/build/outputs/apk/full/release/app-full-release-unsigned.apk`. Debug output is likewise flavor-specific (`apk/noNotif/debug/app-noNotif-debug.apk` or `apk/full/debug/app-full-debug.apk`). Use full only when its capability and version are intended; a debug APK is not an update for the dedicated-key release installation. Read [release continuity](docs/build-and-test.md#release-continuity) before installing anything over a stable build.

## Project shape

- `app/`: activities, permissions, contacts/number logic, setup preferences, PIN/session gate and TTS coordination.
- `ui/`: shared layouts, rendering/binding, photo loading and Paparazzi tests.
- Runtime implementation: Java + Android framework Views. Test/build tools are not shipped as app runtime libraries.
- Configured minimum API 24; compile/target API 33. These settings are not a promise of validation on every supported OS/device.

## Accessibility

Built for TalkBack and low-vision use from the start, not retrofitted:

- Controls carry visible Arabic text labels; the few icon-only controls (repeat-name speaker, the favorite star) instead carry a spoken Arabic content description for TalkBack. Decorative images are not announced.
- Tap targets are large, and every screen has a visible Back action - no gesture-only navigation.
- Contacts show photos with a colored name-tile fallback, so a missing photo never means a missing person.
- A contact's name is spoken on the confirmation screen through the installed TTS engine's offline Arabic voice.
- Settings offer larger text, high contrast, a touch guard against accidental taps, and vibration feedback.

Current validation is JVM, static and golden-image based. A structured TalkBack / Switch Access / keyboard pass on a real device is tracked as plan task T-09 and has not certified every Android device or accessibility service.

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first: the short version is to keep changes small and reviewable, run the build/test gates before pushing, never commit real contacts or photos (fixtures are synthetic), and write code, commits and docs in English (user-facing strings stay Arabic).

## License and credits

The project code is licensed under the [Apache License 2.0](LICENSE) (Copyright 2026 Mohamed Fadl). Font/icon and test-tool notices are in [NOTICE.md](NOTICE.md).
