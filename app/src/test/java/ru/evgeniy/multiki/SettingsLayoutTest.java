package ru.evgeniy.multiki;

import android.app.Activity;

import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertEquals;

/** Проверяет, что важные родительские настройки реально присутствуют в UI. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class SettingsLayoutTest {
    public static class Host extends Activity {}

    @Test public void exposesXttsDiagnosticsAndFiveTapArea() {
        Host a = Robolectric.buildActivity(Host.class).setup().get();
        a.setContentView(R.layout.activity_settings);
        assertNotNull(a.findViewById(R.id.tts_enabled));
        assertNotNull(a.findViewById(R.id.xtts_enabled));
        assertNotNull(a.findViewById(R.id.xtts_endpoint));
        assertNotNull(a.findViewById(R.id.xtts_speaker));
        assertNotNull(a.findViewById(R.id.btn_xtts_speakers));
        assertNotNull(a.findViewById(R.id.btn_test_xtts));
        assertNotNull(a.findViewById(R.id.age_712));
        a.finish();
    }

    @Test public void olderChildBandCanBeSelectedAndPersists() {
        SettingsActivity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        Prefs.setChildAgeBand(a, AgeBand.A34);
        ((android.widget.RadioGroup) a.findViewById(R.id.age_group)).check(R.id.age_712);
        assertEquals(AgeBand.A712, Prefs.childAgeBand(a));
        Prefs.setChildAgeBand(a, AgeBand.A34);
        a.finish();
    }
}
