# Decisions

Owner decisions that shape the code. Each entry says what was decided, when, and what it means for anyone changing the code. Earlier reasoning is in the linked plans and audits.

## D-01: Short-number policy

Decided 2026-11-12 ([enhancement plan](plans/2026-11-11-enhancement-plan.md)).

- In the Dialpad only, Call and Save are enabled for 3 or more digits, or any input that contains `*` or `#`.
- One or two plain digits and a lone `+` keep both buttons disabled, visually and for TalkBack. Empty input is never callable.
- The rule lives in `DialpadActivity`, never in the shared `DirectCallAction`, because history and contact confirmation also use it.
- Egyptian emergency numbers (122, 123, 180) have 3 digits and stay callable. If the app ever targets a country with 2-digit emergency numbers, add an explicit exception list first.

## D-02: The star belongs to the contact

Decided 2026-11-12 ([enhancement plan](plans/2026-11-11-enhancement-plan.md)).

- A favorite is a contact (a name), not a number. Starring or unstarring any number of a contact changes the whole contact.
- The system Contacts-app star is the default. A local mark overrides it; the launcher never writes the system star.
- Local marks are keyed by `CONTACT_ID`. Android can change that ID when contacts are joined or split, which can orphan a mark. Moving to `LOOKUP_KEY` is not done.

## D-03: Keep every feature in every build

Decided 2026-12-13 by the owner.

- Both flavors keep every feature, including the read-only call history that needs `READ_CALL_LOG`. Nothing is removed to make a Play build easier.
- The owner files Google Play's Permissions Declaration Form for `READ_CALL_LOG` himself. Play's policy lists launcher call display as a use it does not accept, so rejection is a known risk. See [permissions and privacy](permissions-and-privacy.md#google-play-status).

## D-04: Version scheme and upgrade direction

Owner decision, 2026-12-13. Replaces the 0.14 rule that `noNotif` (21) sat above `full` (16).

- `full` is the Google Play build: versionCode 30, versionName `1.0.0`.
- `noNotif` is sideload-only: versionCode 29, versionName `1.0.0-nonotif`. It must never be uploaded to Play.
- Each release adds 10 to both, so `noNotif` stays one below `full` and the Play build can update over a sideloaded phone.
- Both flavors are signed with the dedicated release key, which is also given to Play as the app signing key. See [release and Play](release-and-play.md#signing-for-play-and-for-sideloading).

## D-05: Framework Views and Java, no rewrite

From the 0.14 [architecture review](architecture.md#where-to-improve-later).

- The runtime stays Java with Android framework Views and no AndroidX. Improvements come as small seams (a contacts boundary, cancellable loaders, section controllers), not a Kotlin, Compose or single-activity migration.

## D-06: The PIN is a setup guard, not security

From the README "Privacy and limits" section and `PinGateActivity`.

- The PIN keeps the everyday user out of setup by accident. With no device lock there is no recovery except clearing app data; this is on purpose, so settings never open to whoever holds the phone.
