package info.fadl.mamalauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayDeque;
import java.util.concurrent.Executor;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/** Change PIN keeps the settings session only while its screen is in front,
 *  and the PIN hash/verify never runs inside the tap that completes the PIN. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class PinWorkAndChangePinTest {
    private Context app;
    private final ArrayDeque<Runnable> queued = new ArrayDeque<>();
    private final Executor deferred = queued::add;

    @Before public void reset() {
        app = RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear()
                .putString(Prefs.PIN_SALT, "synthetic-salt")
                .putString(Prefs.PIN_HASH, PinLock.hash("synthetic-salt", "2468"))
                .apply();
        SessionGate.lock();
        PinGateActivity.runPinWorkInline();
    }

    @After public void restore() {
        PinGateActivity.runPinWorkInline();
        SessionGate.lock();
    }

    private static View findTagged(ViewGroup g, String tag) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (tag.equals(c.getTag())) return c;
            if (c instanceof ViewGroup) {
                View f = findTagged((ViewGroup) c, tag);
                if (f != null) return f;
            }
        }
        return null;
    }

    private static void type(PinGateActivity a, String digits) {
        for (char d : digits.toCharArray()) {
            View key = findTagged(a.findViewById(R.id.pin_pad), String.valueOf(d));
            assertNotNull("pad key " + d, key);
            key.performClick();
        }
    }

    /** Opens Change PIN from an unlocked Settings; returns the started intent. */
    private Intent openChangePin(ActivityController<SettingsActivity> settings) {
        settings.get().findViewById(R.id.open_section_protection).performClick();
        settings.get().findViewById(R.id.btn_change_pin).performClick();
        Intent intent = Shadows.shadowOf(settings.get()).getNextStartedActivity();
        assertNotNull(intent);
        assertEquals(PinGateActivity.class.getName(), intent.getComponent().getClassName());
        settings.pause().stop(); // covered by the change-PIN screen
        return intent;
    }

    @Test public void backFromChangePinReturnsToUnlockedSettings() {
        SessionGate.unlock();
        ActivityController<SettingsActivity> settings =
                Robolectric.buildActivity(SettingsActivity.class).setup();
        Intent change = openChangePin(settings);
        assertTrue("opening Change PIN must not end the settings session", SessionGate.isValid());

        ActivityController<PinGateActivity> gate =
                Robolectric.buildActivity(PinGateActivity.class, change).setup();
        assertEquals(gate.get().getString(R.string.pingate_set_new),
                ((android.widget.TextView) gate.get().findViewById(R.id.pin_subtitle)).getText().toString());
        gate.get().findViewById(R.id.btn_pin_back).performClick();
        assertTrue(gate.get().isFinishing());
        gate.pause().stop().destroy();

        settings.restart().resume();
        assertFalse("Back from Change PIN must land on Settings, not the PIN gate",
                settings.get().isFinishing());
        assertNull(Shadows.shadowOf(settings.get()).getNextStartedActivity());
        assertTrue(SessionGate.isValid());
        assertFalse("the hand-off is used once", SessionGate.externalInFlight());
        settings.pause().stop().destroy();
    }

    @Test public void leavingChangePinEndsTheSession() {
        SessionGate.unlock();
        ActivityController<SettingsActivity> settings =
                Robolectric.buildActivity(SettingsActivity.class).setup();
        Intent change = openChangePin(settings);
        ActivityController<PinGateActivity> gate =
                Robolectric.buildActivity(PinGateActivity.class, change).setup();
        gate.pause().stop(); // Home or recents, not Back
        assertFalse("an ordinary leave from Change PIN locks settings", SessionGate.isValid());
        assertFalse(SessionGate.externalInFlight());
        assertTrue("the stored PIN is untouched", Prefs.hasPin(app));

        settings.restart().resume();
        assertTrue("locked Settings goes back through the gate", settings.get().isFinishing());
        gate.destroy();
        settings.pause().stop().destroy();
    }

    @Test public void unlockVerifiesOutsideTheTapAndIgnoresKeysMeanwhile() {
        PinGateActivity.usePinWork(deferred);
        PinGateActivity a = Robolectric.buildActivity(PinGateActivity.class,
                PinGateActivity.intentForEntry(app)).setup().get();
        type(a, "2468");
        assertEquals("the verify is handed to the background", 1, queued.size());
        assertNull("nothing opens before the verify finishes",
                Shadows.shadowOf(a).getNextStartedActivity());
        type(a, "1111");
        assertEquals("keys pressed during the verify are ignored", 1, queued.size());

        queued.poll().run();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(SettingsActivity.class.getName(), next.getComponent().getClassName());
        assertTrue(SessionGate.isValid());
    }

    @Test public void leavingDuringVerifyDiscardsTheResult() {
        PinGateActivity.usePinWork(deferred);
        ActivityController<PinGateActivity> c = Robolectric.buildActivity(PinGateActivity.class,
                PinGateActivity.intentForEntry(app)).setup();
        type(c.get(), "1357"); // wrong
        c.pause().stop();
        queued.poll().run();
        assertEquals("a discarded attempt neither counts nor opens anything",
                0, Prefs.get(app).getInt(Prefs.PIN_FAILURES, 0));
        assertNull(Shadows.shadowOf(c.get()).getNextStartedActivity());

        c.restart().resume();
        type(c.get(), "2468");
        assertEquals("the pad works again after the discarded attempt", 1, queued.size());
        c.pause().stop().destroy();
    }

    @Test public void newPinIsSavedOnlyWhenTheHashLands() {
        Prefs.get(app).edit().clear().apply(); // first setup
        PinGateActivity.usePinWork(deferred);
        PinGateActivity a = Robolectric.buildActivity(PinGateActivity.class,
                PinGateActivity.intentForEntry(app)).setup().get();
        type(a, "1357");
        type(a, "1357");
        assertFalse("not saved before the hash is computed", Prefs.hasPin(app));
        assertEquals(1, queued.size());
        queued.poll().run();
        assertTrue(Prefs.hasPin(app));
        assertTrue(PinLock.verify(Prefs.get(app).getString(Prefs.PIN_SALT, ""), "1357",
                Prefs.get(app).getString(Prefs.PIN_HASH, null)));
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(SettingsActivity.class.getName(), next.getComponent().getClassName());
    }
}
