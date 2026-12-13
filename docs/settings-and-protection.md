# Settings and setup protection

Current source: `main` after the call log was removed ([D-07](decisions.md#d-07-no-call-log-in-any-build), 2026-12-14). Everyday users never need Settings. The family opens it once to set the phone up, and again when something changes.

## Getting in

1. Long-press the clock on Home.
2. `PinGateActivity` opens.
   - No PIN yet: set a 4-digit PIN and enter it a second time to confirm.
   - PIN set: enter it. If "use device lock" is on and the device has a secure lock, the device credential can be used instead.
3. A correct PIN or device credential calls `SessionGate.unlock()` and opens `SettingsActivity`.

## The five sections

`SettingsSections.PANELS` defines the order. Settings shows a menu first and one section at a time.

| Section | What the family can do |
| --- | --- |
| Apps | Choose installed apps and where each goes (Home, Apps page or hidden), and reorder Home |
| Sound | Turn auto-speak of the contact name on or off, test speech, mark "heard / not heard", retry, choose the TTS engine, open the engine's voice-data installer, see a hint when media volume is zero |
| Accessibility | Text size (normal, large, huge), high contrast, touch guard, vibration, return Home after screen lock |
| Permissions | See the state of contacts, call and (in `full`) notification access, open notification-access setup or the app's system settings |
| Protection | Change the PIN, turn "use device lock" on or off |

## Stored preferences

Everything is stored locally in the `SharedPreferences` file `pilot` unless the table says otherwise. Backup is off (`allowBackup="false"` and the backup rules exclude app data), so clearing app data or uninstalling loses this configuration. Contacts in the system provider are never touched.

| Key | Default | Meaning |
| --- | --- | --- |
| `auto_speak` | on | Speak the name on Confirm call |
| `font_scale` | `1` (large) | `0` = 1.0x, `1` = 1.25x, `2` = 1.5x |
| `high_contrast` | off | Use `MamaTheme.Contrast` |
| `touch_guard` | off | A tap must be held about 400 ms before it acts |
| `vibrate` | on | Vibration feedback |
| `home_after_lock` | on | Phone, Apps page and Dialpad return Home after the screen turns off |
| `use_device_lock` | off | Offer the device credential instead of the PIN |
| `pin_salt`, `pin_hash` | none | PBKDF2 hash of the PIN; the PIN itself is never stored |
| `pin_failures`, `pin_lockout_until`, `pin_lockout_armed_wall`, `pin_lockout_armed_elapsed` | none | Lockout state |
| `apps_selected`, `home_item_order`, `apps_secondary` | none | App choice, Home order (with the `@phone` and `@apps` tokens), Apps-page placement |
| `speech_engine`, `speech_engine_auto` | none | Manual and automatic TTS engine choice |
| `contact_star_schema` and per-contact star keys | schema 2 | Local favorite overrides on top of the system star |

Older versions also kept a `missed_review_v1` file (missed calls already acknowledged on the History tab) and a `call_log_denial_completed` key. `LegacyCallLogData` deletes both when Home starts ([D-07](decisions.md#d-07-no-call-log-in-any-build)).

## PIN rules (`PinLock`)

- 4 digits, hashed with PBKDF2 (HMAC-SHA256, or HMAC-SHA1 on devices without it), 12,000 iterations, random salt.
- After 5 wrong attempts the gate locks for 30 seconds. Each further lockout doubles, up to 10 minutes. The deadline is checked against a monotonic arming record, so moving the device clock back cannot stretch a lockout past its schedule. A corrupt deadline (for example after a reboot) is re-armed once to at most 10 minutes.
- After a wrong attempt, the device credential is offered as recovery when the device has a secure lock.
- With no device lock there is deliberately no recovery. The last resort is clearing the app's data, which loses the launcher's configuration but no contacts.

## The settings session (`SessionGate`)

- The session lives only in memory and has no time window. It is valid while Settings is in the foreground.
- Going Home, opening Recents, turning the screen off, or the process ending locks it at once.
- One exception: when the family taps an action that opens a system screen on purpose (app info, the TTS voice installer, the developer website), `SessionGate.expectExternal()` keeps the session through that one leave-and-return.
- The change-PIN flow requires an unlocked session. A stale change-PIN screen falls back to "enter PIN".

## What the PIN is not

The PIN stops accidental or casual changes by the everyday user. It is not device security, not kiosk mode, and not protection against someone with a rooted phone or developer access.

## Change PIN and PIN hashing

Since PR #27 (merged 2026-12-13, `523085f`):

- Settings hands its session to the change-PIN screen, so Back returns to unlocked Settings. Any ordinary leave from the change-PIN screen ends the session.
- The PIN gate runs the PBKDF2 hash and check on a background thread. Keys are ignored while a check runs, and a result that arrives after a leave or screen off is discarded: no saved PIN, no counted failure, no Settings.
