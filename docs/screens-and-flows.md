# Screens and user flows

Current source: `main` after the call log was removed ([D-07](decisions.md#d-07-no-call-log-in-any-build), 2026-12-14). This page describes what each screen does and how a person moves between them. For code ownership see [architecture](architecture.md); for setup protection see [settings and protection](settings-and-protection.md).

All screens are portrait, right-to-left Arabic, with a visible Back control. No flow depends on a gesture alone.

## Map

```
Home (MainActivity, HOME launcher)
 ├─ Phone tile ─────────► Phone (PhoneActivity)
 │                          ├─ Contacts ──────► Confirm call (ConfirmCallActivity) ──► system in-call screen
 │                          ├─ Dialpad ───────► Dialpad (DialpadActivity) ──► Confirm call or system call
 │                          └─ Call log ──────► phone app's own call log (outside the launcher)
 ├─ Apps tile ──────────► Apps page (AppsPageActivity) ──► chosen installed app
 ├─ App tiles ──────────► chosen installed app
 └─ Long-press clock ───► PIN gate (PinGateActivity) ──► Settings (SettingsActivity)
```

## Home

- Large 12-hour clock and date (`HomeClock`), then the tiles the family chose: the Phone tile (`@phone`), the Apps-page tile (`@apps`) and installed apps.
- Order and placement come from `AppSelection` (`home_item_order`, `apps_selected`, `apps_secondary`). A chosen app that is no longer installed is hidden when the screen renders; the stored choice is kept.
- In the `full` flavor only, an app tile can show a notification dot once notification access is enabled. The Phone tile shows no count and no dot ([D-07](decisions.md#d-07-no-call-log-in-any-build)).
- Long-pressing the clock is the only way into setup. It opens the PIN gate.
- Home is a `singleTask` HOME activity. Pressing the system Home button always returns here.

## Phone

`PhoneActivity` shows contacts, a Dialpad button and a "سجل المكالمات" button.

**Contacts**
- Reads contacts that have a phone number (`ContactsLoader`) on a background thread, bounded to 5 seconds. A read that times out or fails shows an error with Retry; it never shows an empty address book.
- Favorites come first. A favorite is the system star unless the family changed it locally (decision [D-02](decisions.md#d-02-the-star-belongs-to-the-contact)).
- Photos load in the background (`ContactPhotoLoader`). A contact without a photo gets a colored tile with the name.
- Without contacts permission the screen explains why and offers Retry, plus a separate optional Settings action.

**Call log button**
- Opens the phone app's own call log (`DialIntents.systemCallLog()`: `ACTION_VIEW` on `CallLog.Calls.CONTENT_TYPE`). If no app answers, it opens the dialer (`ACTION_DIAL`). If there is no dialer either, it shows "سجل المكالمات مش متاح على الموبايل ده" and stays on the Phone screen.
- The launcher needs no permission for this and reads nothing back. What the user sees and does there, including calling back, is the phone app's own behavior, without this app's Confirm call step.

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
