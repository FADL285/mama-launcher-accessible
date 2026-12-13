# Screens and user flows

Current source: `main` after PR #24 (2026-12-13). This page describes what each screen does and how a person moves between them. For code ownership see [architecture](architecture.md); for setup protection see [settings and protection](settings-and-protection.md).

All screens are portrait, right-to-left Arabic, with a visible Back control. No flow depends on a gesture alone.

## Map

```
Home (MainActivity, HOME launcher)
 ├─ Phone tile ─────────► Phone (PhoneActivity)
 │                          ├─ Contacts tab ──► Confirm call (ConfirmCallActivity) ──► system in-call screen
 │                          ├─ History tab ───► Confirm call (exact number of the row)
 │                          └─ Dialpad ───────► Dialpad (DialpadActivity) ──► Confirm call or system call
 ├─ Apps tile ──────────► Apps page (AppsPageActivity) ──► chosen installed app
 ├─ App tiles ──────────► chosen installed app
 └─ Long-press clock ───► PIN gate (PinGateActivity) ──► Settings (SettingsActivity)
```

## Home

- Large 12-hour clock and date (`HomeClock`), then the tiles the family chose: the Phone tile (`@phone`), the Apps-page tile (`@apps`) and installed apps.
- Order and placement come from `AppSelection` (`home_item_order`, `apps_selected`, `apps_secondary`). A chosen app that is no longer installed is hidden when the screen renders; the stored choice is kept.
- In the `full` flavor only, a tile can show a notification dot, and the Phone tile can show a missed-call count, once notification access is enabled. See [notification history validation](notification-history-validation.md).
- Long-pressing the clock is the only way into setup. It opens the PIN gate.
- Home is a `singleTask` HOME activity. Pressing the system Home button always returns here.

## Phone

`PhoneActivity` has two tabs and a Dialpad button.

**Contacts tab**
- Reads contacts that have a phone number (`ContactsLoader`) on a background thread, bounded to 5 seconds. A read that times out or fails shows an error with Retry; it never shows an empty address book.
- Favorites come first. A favorite is the system star unless the family changed it locally (decision [D-02](decisions.md#d-02-the-star-belongs-to-the-contact)).
- Photos load in the background (`ContactPhotoLoader`). A contact without a photo gets a colored tile with the name.
- Without contacts permission the tab explains why and offers Retry, plus a separate optional Settings action.

**History tab**
- Read-only call history from the system call log, in pages of 200 rows (`CallLogRepository`, `CallHistoryController`).
- Needs `READ_CALL_LOG`. Without it, the tab shows an explanation and an Allow button that asks Android for the permission. Nothing else in the app depends on it.
- Opening the tab with window focus acknowledges the missed calls it showed, which clears the missed-call count on Home. Pause, failure or denial do not acknowledge.
- Tapping a row opens Confirm call with that row's exact number.

## Dialpad

- Typed digits are matched against saved numbers in the background. A match offers the contact, which goes to Confirm call.
- Call is enabled for 3 or more digits, or any input with `*` or `#`. One or two plain digits, or a lone `+`, keep Call and Save disabled, visually and for TalkBack (decision [D-01](decisions.md#d-01-short-number-policy)).
- Save re-reads contacts first. If the number already exists it shows the match; otherwise it opens the system "new contact" form. The launcher never writes contacts itself.

## Confirm call

- Shows the photo, the name and the number. The name is spoken once through the installed offline Arabic TTS voice when auto-speak is on, and a speaker button repeats it.
- A contact with several numbers shows each number; nothing can be called until one is chosen.
- The green Call button is the only thing that places a call (`DirectCallAction`). Granting `CALL_PHONE`, a lookup finishing, speech finishing or tapping the star never starts a call.
- The star pins or unpins the whole contact.
- The system phone app owns the in-call screen and End Call.

## Apps page

A second page for installed apps that the family placed off Home. Same tile rules as Home.

## PIN gate and Settings

- First use: the gate asks the family to set a 4-digit PIN (entered twice).
- Later: enter the PIN, or use the device lock if that option is on. After a wrong attempt, the device lock is offered as recovery when the device has a secure lock.
- Settings opens on a menu of five sections: Apps, Sound, Accessibility, Permissions, Protection. One section is shown at a time, and Back returns to the menu.

Details of each section and the protection rules are in [settings and protection](settings-and-protection.md).

## Leaving and returning

- With "Home after lock" on (the default), turning the screen off on Phone, Apps page or Dialpad returns to Home. Confirm call is intentionally excluded.
- Protected screens (Settings and the change-PIN flow) lock on an ordinary departure or screen-off.
- With touch guard on, a tap must be held for 400 ms before it counts. Keyboard and accessibility clicks are not delayed.
