# Permissions and privacy

Current source: `main` after PR #24 (2026-12-13).

The app has no internet permission, no analytics, no accounts and no ads. It never sends SMS and never writes contacts or the call log.

## Runtime permissions

| Permission | Why | Where it is asked | If denied |
| --- | --- | --- | --- |
| `READ_CONTACTS` | Show contacts with photos, match typed numbers, label history rows | Phone, Contacts tab | The tab explains why and offers Retry and an optional Settings action. Dialpad still works; history shows numbers without names. |
| `CALL_PHONE` | Place a call only from the green Call button | At the moment of the first Call tap (`DirectCallAction`) | Confirm call shows "calling isn't available" with the path to grant it in Android settings. After a grant it says to press Call when ready: granting never places a call by itself. |
| `READ_CALL_LOG` | Read-only call history and the missed-call count | History tab, "Allow" button (`CallHistoryController`) | The History tab shows an explanation. Everything else works. |

## Special access (`full` flavor only)

`LauncherNotificationListener` needs notification access, which the family turns on in Android settings from the Permissions section. It reads only which configured apps have a notification (key, package, group, summary flags), never message text or extras, and never opens or dismisses notifications. The `noNotif` flavor removes the listener from the manifest entirely (`app/src/noNotif/AndroidManifest.xml`).

On Android 13 and later, Android may mark notification access as restricted for a sideloaded app. The Permissions section shows help for that case.

## Package visibility

The manifest's `<queries>` lets the app see installed TTS engines, WhatsApp, Messenger, YouTube and launchable apps. Without it, Android 11+ would hide them and speech or app tiles would look "not installed".

## Data kept on the phone

- Configuration lives in local `SharedPreferences` (see [settings and protection](settings-and-protection.md#stored-preferences)).
- Backup is disabled. Uninstalling or clearing storage removes the configuration only.
- Contact photos are decoded in memory with a 6 MB cache and never leave the device.
- Speech uses voices that the installed engine reports as offline Arabic. The engine is a separate app.

## Google Play status

The project currently ships as sideloaded pilot builds. Two Play policies matter:

1. **Call log.** Play treats `READ_CALL_LOG` as a restricted permission. Its SMS and Call Log policy lists "SMS or calls appearing in wallpaper, launcher, and other tools" among uses it does not accept, and no listed exception covers launchers or accessibility apps. The owner decided on 2026-12-13 to keep the History tab in every build and file the Permissions Declaration Form himself (see [decisions](decisions.md#d-03-keep-every-feature-in-every-build)). If Google rejects it, the realistic routes are removing the History tab from the Play build, or making the app the default Phone handler.
2. **Notification access.** Play allows it with a clear in-app explanation and a declared core purpose. The `noNotif` flavor exists as the build with no listener.

Policy text: [Use of SMS or Call Log permission groups](https://support.google.com/googleplay/android-developer/answer/10208820).
