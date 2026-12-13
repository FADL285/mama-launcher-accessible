# Architecture and behavior boundaries

Current source: `main` after PR #24 (`8575189`, 2026-12-13). The audit of the 0.14 baseline (`46c966d`, 2026-11-10) is in [audit-014](audit-014.md); sections below that still describe 0.14 say so.

## Shape

This is a small, framework-based, multi-activity Android application, not an MVVM implementation. Gradle module separation is useful, but it is not a full separation between UI and data: activities still read providers/preferences and manage background work.

| Area | Main types | Responsibility |
| --- | --- | --- |
| Daily navigation | `MainActivity`, `AppsPageActivity`, `BaseActivity` | Chosen apps, clock, touch guard, screen-lock return |
| Contacts | `PhoneActivity`, `ContactsLoader`, `ContactSorter`, `LocalFavorites` | Permission, provider reads, grouping, sorting and failure/retry |
| Dialpad | `DialpadActivity`, `DialContactMatcher`, `DialIntents` | Typed number, background matching, saved-number check and system handoff |
| Call boundary | `ConfirmCallActivity`, `DirectCallAction` | Visible target/number choice, deliberate action, permission and call intent |
| Setup protection | `PinGateActivity`, `ProtectedModeActivity`, `SessionGate`, `PinLock` | PIN/device credential, foreground-only session and lockout |
| Preferences | `Prefs`, `AppSelection`, `LocalFavorites`, `SpeechEngineChoice` | Local configuration, migration/order and user choices |
| Speech | `NameSpeaker`, `ArabicVoicePolicy`, `ArabicSpeechState` | Engine initialization, offline Arabic selection, state/retry and shutdown |
| Shared Views | `UiBinder`, `PageHeader`, `HomeClock`, `SettingsSections`, `SpeechStatusUi` | Layout binding, responsive headers, date/time and state presentation |
| Photos | `ContactGridAdapter`, `ContactPhotoLoader` | Reuse grid views, background decode/subsample, byte-capped bitmap cache |
| Call history | `CallHistoryController`, `CallLogRepository`, `CallLogWorker`, `CallLogWatcher`, `MissedCallState` | Read-only history, missed-call count and acknowledgement |
| Notification dots (`full`) | `LauncherNotificationListener`, `NotificationBadgeStore`, `BadgeCoordinator`, `BadgeView` | Existence-only notification marks on Home tiles |

The classes above live under `app/src/main/java/info/fadl/mamalauncher/` or `ui/src/main/java/info/fadl/mamalauncher/ui/`. Layouts, strings, fonts and themes live in `ui/src/main/res/`; app identity/manifest and backup rules live in `app/src/main/`.

## Data and effects

1. The contacts provider is the authority for contact names, numbers, photos and system favorites. `ContactsLoader` groups rows by contact ID and removes repeated number rows.
2. App-local favorites are an overlay, not an edit to system contacts. Home/Apps placement and ordering live in `SharedPreferences` (`pilot`). Missing packages are hidden at render time rather than removed from stored choices.
3. Phone performs the contacts query on a background thread with a `CancellationSignal` and a 5-second deadline (`ContactsLoader.MAX_READ_MS`, T-06). A timeout or cancellation fails the read; it never returns a partial or empty list. Generation/lifecycle/permission checks reject stale results.
4. Photos decode on a background thread (`ContactPhotoLoader`, T-07). A placeholder binds at once, and a decoded photo is delivered only if the view is still bound to the same contact id, URI, photo version and size. Pending work is capped at 64 requests, the cache at 6 MB, and a decode stuck past 10 seconds is abandoned.
5. Dialpad uses a single-thread executor for provider reads and matching. Generation counters discard obsolete queued/results work. Save re-reads contacts before treating a number as new; failure is not an empty address book. The executor is shut down on destruction.
6. A matching contact goes to confirmation, never directly to a call. A new Save action opens the system contact-insert form. Call intents are started only by the deliberate call action, with permission checked at tap time.
7. TTS is an external engine service. `NameSpeaker` uses generation guards, initialization timeouts and shutdown on leaving confirmation. App policy selects voices reported as installed/offline Arabic; readiness is not proof of audible speech or correct pronunciation.

## Invariants to preserve

- Permission grants, lookup completion, speech callbacks, Listen and Favorite must not start a call.
- A multi-number contact must have a visible chosen target before Call.
- Provider failure/null cursor or denied access must not claim a number is new or contacts are empty.
- A stale callback must not navigate or replace newer data. Recycled photo views must never receive another person's delayed image.
- A manual TTS-engine choice is binding on app-managed fallback. Do not silently install an engine/model or send names to a cloud voice.
- The settings session is memory-only; protected screens recheck it and lock on ordinary departure/screen-off. Sanctioned app-info/TTS-system-screen excursions preserve the session. Opening the developer website in a browser also sets this external-session exception: it remains until Settings resumes and clears the flag, screen-off locks protected mode, or the process ends. Returning to Settings clears only that exception, not the unlocked session; the next ordinary departure or screen-off locks it. Leaving that browser for another app can therefore leave the in-memory settings session unlocked. This is a current limitation, not a general guarantee that every departure locks immediately.
- Home-after-lock defaults ON for Phone/Apps/Dialpad. Confirmation is intentionally excluded. Protected settings have their own screen-off lock.
- Touch guard changes physical touch timing, not the availability of a keyboard/accessibility click action.
- Full app names remain available through accessibility/long press even when visible text is fitted or ellipsized.
- An update retains package identity, signing certificate and compatible preferences. Never treat uninstall/reinstall as an ordinary update.

## What is good already

Pure helpers make ordering, number matching, voice policy and PIN decisions testable. Data-provider failures, stale results, permission grants that must not auto-call, large text and RTL have targeted regressions. Framework-only runtime keeps the dependency surface small. This does not eliminate build/test dependencies or platform behavior differences.

## Where to improve later

Favor small seams over a rewrite. The contacts read and photo loader are now bounded and cancellable (T-06, T-07); next, introduce a contacts repository/provider boundary and move settings sections into focused controllers while retaining current activity navigation and preference keys. A ViewModel may help later if lifecycle/state work grows. A Compose/Kotlin/single-activity migration is not required to improve this app and would not be a low-risk stable-release cleanup.

See [audit A01-A08](audit-014.md) for priority, evidence and validation gates. Architecture guidance is a design aid, not a mandate to replace working code.


## Notification dots and read-only call history

`BadgeCoordinator` owns foreground source binding without rebuilding the app grid. `BadgeView` stays inside the existing icon child, preserving HomeTile's two-child measurement contract. App dots and the special Phone count have independent sources. A mark is decorative; the parent owns its click guard, label and accessibility description. No speech is started by this feature.

`LauncherNotificationListener` is system-bound and retains only key/package/group/summary metadata for configured Home/Apps packages in the current profile. It rebuilds a coalesced active snapshot on connection/post/remove/ranking events and Home resume. API26+ ranking must permit badges; missing ranking invalidates the result. Ongoing, service, media, navigation and progress records are excluded. A group summary alone can supply existence, but never an additional count. Disabled/connecting/ready/disconnected/unavailable remain separate states. No notification extras, PendingIntent execution or cancellation.

`CallLogRepository` reads current system-pending missed records using TYPE=MISSED, NEW=1, IS_READ IS NOT 1, separate from the 200-row display batches. Null/error/cancelled/resource-limited reads are not empty. `CallLogWorker` supplies one executor, cancellation, generation protection and a UI timeout per foreground owner; `CallLogWatcher` debounces provider invalidation. An uncooperative provider can outlive cancellation, but cannot publish stale results.

`MissedCallState` baselines the first complete pending snapshot and stores only _ID:DATE:TYPE suppression identities. Count is pending minus locally acknowledged, with obsolete identities pruned. A revision check prevents an older in-flight query from pruning newer acknowledgements. First baseline/pruning uses atomic preferences commit off the main thread; foreground acknowledgement updates preferences in memory with asynchronous atomic persistence. Process termination before that write reaches disk may resurface a badge, never silently write system flags. Confirmed/observed permission loss resets the baseline. Revocation and regrant entirely while the process is absent cannot be inferred from a later current grant; that unobserved interval does not trigger a reset. Backup excludes all preferences.

`CallHistoryController` owns history rendering/filter/pagination independently from Contacts. It queries pending BEFORE history and only acknowledges that exact completed snapshot after successful foreground display with window focus. Pause, stale callback, failure and denial do not acknowledge. Current Contacts permission is optional for labels; ambiguous matches fall back to the exact record number. Unknown contact IDs cannot use favorites. A row opens existing confirmation with its exact number; DirectCallAction, session/PIN, speech and dialpad call boundaries are unchanged.

`PhoneUi` shares control styling. `PhoneLayout` keeps the footer reachable on short, large-text windows by using an accessible icon-only Back control, rather than consuming a second full header row. Larger windows retain the normal back label.
