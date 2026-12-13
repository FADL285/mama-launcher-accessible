# Release notes

User-facing changes per release. Version numbers follow the scheme in [releases and the Google Play path](release-and-play.md).

## 1.0.0: call log removed

Applies to both builds: `full` (Google Play) and `noNotif` (sideload). Decision: [D-07](decisions.md#d-07-no-call-log-in-any-build). Reason: Google Play does not accept call-log access for a launcher ([policy](https://support.google.com/googleplay/android-developer/answer/10208820)).

### What users lose

1. **The call log inside the app.** The Phone screen no longer has a "السجل" (History) tab. Gone with it: the list of recent calls with words and arrows for incoming, outgoing, missed, rejected and blocked calls; the "الكل" and "الفائتة" filters; and "عرض مكالمات أقدم" for older calls.
2. **Calling back through this app's confirmation step.** A History row used to open Confirm call: big photo or name, spoken name, the exact number, and a deliberate green Call button. The phone app's own call log has none of that. On many phones, tapping an entry there calls straight away.
3. **The missed-call count on the Phone tile.** Home no longer shows a number for missed calls, and TalkBack no longer says how many there are. The app does not rebuild it from the phone app's notifications or any other source. The phone app's own missed-call notification still appears as usual.
4. **The call-log row in Settings > Permissions.** Nothing to grant any more.

### What stays

- Contacts with photos, favorites first, Confirm call with the spoken name.
- The dialpad, with saved-number suggestions and the short-number rule.
- Notification dots on app tiles (`full` only; the Phone tile never gets one).

### What is new

- A "سجل المكالمات" button on the Phone screen opens the phone app's own call log. If the phone has no such screen, it opens the dialer. If there is no dialer, it says "سجل المكالمات مش متاح على الموبايل ده". The app needs no permission for this and reads nothing from the call log.
- On the first start after the update, the app deletes what it kept about which missed calls were already reviewed.

### Text for Google Play "What's new" and for the family (Arabic, under 500 characters)

```
اتشال سجل المكالمات من جوه التطبيق، وكمان رقم المكالمات الفائتة على زر الهاتف. ده علشان سياسة جوجل بلاي مش بتسمح للانشر يقرأ سجل المكالمات.
بدل كده، في شاشة الهاتف زر «سجل المكالمات» بيفتح سجل تطبيق الهاتف الأصلي. خلي بالك: الضغط على رقم هناك ممكن يتصل على طول من غير شاشة التأكيد.
الأسماء والصور والمفضلة ولوحة الأرقام وشاشة تأكيد الاتصال زي ما هي.
```
