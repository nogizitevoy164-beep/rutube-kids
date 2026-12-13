package ru.evgeniy.multiki;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertFalse;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class LegacyHlsPreferenceTest {
    @Test public void oldDirectPlaybackPreferenceIsRemoved() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit().putBoolean("hls_by_default", true).commit();

        Prefs.clearLegacyHlsPlaybackDefault(context);

        assertFalse(Prefs.get(context).contains("hls_by_default"));
    }
}
