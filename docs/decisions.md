# Decisions

Owner decisions that shape the code. Each entry says what was decided, when, and what it means for anyone changing the code. Earlier reasoning is in the linked plans and audits.

## D-01: Short-number policy

Decided 2026-11-12 ([enhancement plan](plans/2026-11-11-enhancement-plan.md)).

- In the Dialpad only, Call and Save are enabled for 3 or more digits, or any input that contains `*` or `#`.
- One or two plain digits and a lone `+` keep both buttons disabled, visually and for TalkBack. Empty input is never callable.
- The rule lives in `DialpadActivity`, never in the shared `DirectCallAction`, because contact confirmation also uses it.
- Egyptian emergency numbers (122, 123, 180) have 3 digits and stay callable. If the app ever targets a country with 2-digit emergency numbers, add an explicit exception list first.

## D-02: The star belongs to the contact

Decided 2026-11-12 ([enhancement plan](plans/2026-11-11-enhancement-plan.md)).

- A favorite is a contact (a name), not a number. Starring or unstarring any number of a contact changes the whole contact.
- The system Contacts-app star is the default. A local mark overrides it; the launcher never writes the system star.
- Local marks are keyed by `CONTACT_ID`. Android can change that ID when contacts are joined or split, which can orphan a mark. Moving to `LOOKUP_KEY` is not done.

## D-03: Keep every feature in every build

Decided 2026-12-13 by the owner. The call-log part was replaced on 2026-12-14 by [D-07](#d-07-no-call-log-in-any-build).

- Both flavors keep every feature. Nothing is removed to make a Play build easier, except the call log, which D-07 removes from both builds.
- No `READ_CALL_LOG` declaration is filed, because no build requests the permission any more.

## D-04: Upgrade direction between flavors

From the 0.14 handoff (README "Current status").

- `noNotif` has a higher versionCode (21) than `full` (16), so `full` can never update an installed `noNotif` build. The supported direction is full16 to noNotif.
- Whether `full` gets its own version bump is still open for the owner.

## D-05: Framework Views and Java, no rewrite

From the 0.14 [architecture review](architecture.md#where-to-improve-later).

- The runtime stays Java with Android framework Views and no AndroidX. Improvements come as small seams (a contacts boundary, cancellable loaders, section controllers), not a Kotlin, Compose or single-activity migration.

## D-06: The PIN is a setup guard, not security

From the README "Privacy and limits" section and `PinGateActivity`.

- The PIN keeps the everyday user out of setup by accident. With no device lock there is no recovery except clearing app data; this is on purpose, so settings never open to whoever holds the phone.

## D-07: No call log in any build

Decided 2026-12-14 by the owner. The owner asked for this to be recorded as D-05; that number already belongs to "Framework Views and Java", so it is D-07.

- Reason: Google Play's SMS and Call Log policy lists "SMS or calls appearing in wallpaper, launcher, and other tools" among the uses it does not accept, and no exception covers a launcher. Policy text: [Use of SMS or Call Log permission groups](https://support.google.com/googleplay/android-developer/answer/10208820).
- Both flavors drop `READ_CALL_LOG`, the History tab and the missed-call count on the Phone tile. The noNotif sideload build loses them too, so the two builds stay the same apart from the notification listener.
- Calling from contacts and the dialpad stays. The Phone screen keeps one button, "سجل المكالمات", that opens the phone app's own call log (`ACTION_VIEW` on `CallLog.Calls.CONTENT_TYPE`, falling back to `ACTION_DIAL`). Neither needs a permission and the app reads nothing back.
- The missed-call count is not rebuilt from the phone app's notifications, a `NotificationListenerService` filter, or any other permission or API. In `full`, the Phone tile never shows a notification dot.
- Making the app the default Phone handler (a full dialer with its own in-call screen) is not on the table. If it is ever wanted, it is a separate app.
- Upgrades forget the old local missed-call review file (`missed_review_v1`) and the call-log denial flag (`LegacyCallLogData`).
- What users lose is listed in the [release notes](release-notes.md#100-call-log-removed).
