package ru.evgeniy.multiki;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class HlsDefaultPreferenceTest {
    @Test public void defaultsOffAndPersistsSelection() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit().remove("hls_by_default").commit();
        assertFalse(Prefs.hlsByDefault(context));

        Prefs.setHlsByDefault(context, true);
        assertTrue(Prefs.hlsByDefault(context));

        Prefs.setHlsByDefault(context, false);
        assertFalse(Prefs.hlsByDefault(context));
    }
}
