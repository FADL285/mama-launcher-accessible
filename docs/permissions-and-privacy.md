# Permissions and privacy

Current source: `main` after the call log was removed ([D-07](decisions.md#d-07-no-call-log-in-any-build), 2026-12-14).

The app has no internet permission, no analytics, no accounts and no ads. It never sends SMS, never writes contacts, and does not read or write the call log.

## Runtime permissions

| Permission | Why | Where it is asked | If denied |
| --- | --- | --- | --- |
| `READ_CONTACTS` | Show contacts with photos and match typed numbers | Phone screen | The screen explains why and offers Retry and an optional Settings action. The dialpad still works. |
| `CALL_PHONE` | Place a call only from the green Call button | At the moment of the first Call tap (`DirectCallAction`) | Confirm call shows "calling isn't available" with the path to grant it in Android settings. After a grant it says to press Call when ready: granting never places a call by itself. |

`READ_CALL_LOG` is not requested in any build ([D-07](decisions.md#d-07-no-call-log-in-any-build)). The Phone screen's "سجل المكالمات" button opens the phone app's own call log, which needs no permission here. Tests check that neither build declares it (`CallLogHandoffTest`, `NoNotificationBuildTest`).

## Special access (`full` flavor only)

`LauncherNotificationListener` needs notification access, which the family turns on in Android settings from the Permissions section. It reads only which configured apps have a notification (key, package, group, summary flags), never message text or extras, and never opens or dismisses notifications. The `noNotif` flavor removes the listener from the manifest entirely (`app/src/noNotif/AndroidManifest.xml`).

On Android 13 and later, Android may mark notification access as restricted for a sideloaded app. The Permissions section shows help for that case.

## Package visibility

The manifest's `<queries>` lets the app see installed TTS engines, WhatsApp, Messenger, YouTube and launchable apps. Without it, Android 11+ would hide them and speech or app tiles would look "not installed".

## Data kept on the phone

- Configuration lives in local `SharedPreferences` (see [settings and protection](settings-and-protection.md#stored-preferences)). The first start after the upgrade deletes what older versions kept about missed calls.
- Backup is disabled. Uninstalling or clearing storage removes the configuration only.
- Contact photos are decoded in memory with a 6 MB cache and never leave the device.
- Speech uses voices that the installed engine reports as offline Arabic. The engine is a separate app.

## Google Play status

The project currently ships as sideloaded pilot builds. Two Play policies matter:

1. **Call log.** Play treats `READ_CALL_LOG` as a restricted permission. Its SMS and Call Log policy lists "SMS or calls appearing in wallpaper, launcher, and other tools" among uses it does not accept, and no listed exception covers launchers or accessibility apps. On 2026-12-14 the owner removed the call log from both builds ([D-07](decisions.md#d-07-no-call-log-in-any-build)), so there is nothing to declare.
2. **Notification access.** Play allows it with a clear in-app explanation and a declared core purpose. The `noNotif` flavor exists as the build with no listener.

Policy text: [Use of SMS or Call Log permission groups](https://support.google.com/googleplay/android-developer/answer/10208820).
