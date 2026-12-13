package info.fadl.mamalauncher;

import static org.junit.Assert.*;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.view.View;
import android.widget.TextView;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

/** D-07: the launcher never reads the call log. The Phone screen keeps one
 *  hand-off to the phone app's own log; no tab, no missed-call badge. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {24, 33})
public class CallLogHandoffTest {
  private android.app.Application app;

  @Before public void setup() {
    app = RuntimeEnvironment.getApplication();
    Prefs.get(app).edit().clear().apply();
    SessionGate.unlock();
    Shadows.shadowOf(app).denyPermissions(android.Manifest.permission.READ_CONTACTS);
  }

  @Test public void noBuildRequestsTheCallLog() throws Exception {
    String[] requested = app.getPackageManager().getPackageInfo(
        app.getPackageName(), PackageManager.GET_PERMISSIONS).requestedPermissions;
    assertFalse(java.util.Arrays.asList(requested).contains(android.Manifest.permission.READ_CALL_LOG));
    assertFalse(java.util.Arrays.asList(requested).contains(android.Manifest.permission.WRITE_CALL_LOG));
  }

  @Test public void phoneScreenHasOneCallLogButtonAndNoTabs() {
    PhoneActivity phone = Robolectric.buildActivity(PhoneActivity.class).setup().get();
    View button = phone.findViewById(R.id.btn_call_log);
    assertNotNull(button);
    assertEquals(View.VISIBLE, button.getVisibility());
    assertEquals(app.getString(R.string.call_log_open), ((TextView) button).getText().toString());
    assertEquals(View.VISIBLE, phone.findViewById(R.id.phone_contacts_panel).getVisibility());
    assertEquals(0, phone.getResources().getIdentifier("btn_tab_history", "id", app.getPackageName()));
    assertEquals(0, phone.getResources().getIdentifier("phone_history_panel", "id", app.getPackageName()));
  }

  @Test public void buttonOpensThePhoneAppsOwnLog() {
    PhoneActivity phone = Robolectric.buildActivity(PhoneActivity.class).setup().get();
    phone.findViewById(R.id.btn_call_log).performClick();
    Intent open = Shadows.shadowOf(phone).getNextStartedActivity();
    assertNotNull(open);
    assertEquals(Intent.ACTION_VIEW, open.getAction());
    assertEquals(android.provider.CallLog.Calls.CONTENT_TYPE, open.getType());
    assertNull("no data is read or passed back", open.getData());
  }

  public static class NoCallLogScreen extends PhoneActivity {
    @Override public void startActivity(Intent intent) {
      if (Intent.ACTION_VIEW.equals(intent.getAction())) throw new ActivityNotFoundException();
      super.startActivity(intent);
    }
  }

  @Test public void dialerWithoutALogScreenFallsBackToTheDialer() {
    NoCallLogScreen phone = Robolectric.buildActivity(NoCallLogScreen.class).setup().get();
    phone.findViewById(R.id.btn_call_log).performClick();
    Intent open = Shadows.shadowOf(phone).getNextStartedActivity();
    assertNotNull(open);
    assertEquals(Intent.ACTION_DIAL, open.getAction());
    assertNull(open.getData());
  }

  public static class NoDialerAtAll extends PhoneActivity {
    @Override public void startActivity(Intent intent) {
      if (Intent.ACTION_VIEW.equals(intent.getAction()) || Intent.ACTION_DIAL.equals(intent.getAction()))
        throw new ActivityNotFoundException();
      super.startActivity(intent);
    }
  }

  @Test public void noDialerShowsAMessageAndStaysPut() {
    NoDialerAtAll phone = Robolectric.buildActivity(NoDialerAtAll.class).setup().get();
    phone.findViewById(R.id.btn_call_log).performClick();
    assertFalse(phone.isFinishing());
    assertEquals(app.getString(R.string.call_log_unavailable),
        org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
  }

  @Test public void upgradeForgetsTheOldMissedCallReview() {
    app.getSharedPreferences(LegacyCallLogData.MISSED_REVIEW_FILE, Context.MODE_PRIVATE)
        .edit().putBoolean("initialized", true).commit();
    Prefs.get(app).edit().putBoolean(LegacyCallLogData.CALL_LOG_DENIED, true).commit();
    LegacyCallLogData.forget(app);
    assertTrue(app.getSharedPreferences(LegacyCallLogData.MISSED_REVIEW_FILE, Context.MODE_PRIVATE)
        .getAll().isEmpty());
    assertFalse(Prefs.get(app).contains(LegacyCallLogData.CALL_LOG_DENIED));
    LegacyCallLogData.forget(app); // idempotent
  }
}
