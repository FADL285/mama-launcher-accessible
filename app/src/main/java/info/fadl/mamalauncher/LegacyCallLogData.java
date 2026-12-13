package info.fadl.mamalauncher;

import android.content.Context;

/** D-07: versions before 1.0.0 kept which missed calls the user had already
 *  reviewed (call ids and times, in their own preferences file) and whether
 *  the call-log permission was denied. The app no longer reads the call log,
 *  so an upgrade forgets both. Idempotent and cheap: Home runs it each create. */
final class LegacyCallLogData {
  static final String MISSED_REVIEW_FILE = "missed_review_v1";
  static final String CALL_LOG_DENIED = "call_log_denial_completed";

  private LegacyCallLogData() {}

  static void forget(Context context) {
    context.deleteSharedPreferences(MISSED_REVIEW_FILE);
    if (Prefs.get(context).contains(CALL_LOG_DENIED)) {
      Prefs.get(context).edit().remove(CALL_LOG_DENIED).apply();
    }
  }
}
