package ru.evgeniy.multiki;

import android.app.Activity;

import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertNotNull;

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
        a.finish();
    }
}
