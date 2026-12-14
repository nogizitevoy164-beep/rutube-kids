package ru.evgeniy.multiki;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class LegacyHlsPreferenceTest {
    private Context context;

    @Before public void resetPreferences() {
        context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit().remove("hls_by_default").remove("ads_free_only").commit();
    }

    @Test public void existingHlsChoiceRemainsEnabledAndIsNotReinterpreted() {
        Prefs.get(context).edit().putBoolean("hls_by_default", true).commit();

        assertTrue(Prefs.hlsByDefault(context));
        assertFalse("HLS selection must not silently change the catalog filter",
                Prefs.adsFreeOnly(context));
    }

    @Test public void hlsAndCatalogSourcePreferencesRemainIndependent() {
        Prefs.get(context).edit().putBoolean("ads_free_only", false)
                .putBoolean("hls_by_default", true).commit();

        assertTrue(Prefs.hlsByDefault(context));
        assertFalse(Prefs.adsFreeOnly(context));
    }

    @Test public void hlsPreferenceDefaultsOffAndCanBeDisabled() {
        assertFalse(Prefs.hlsByDefault(context));
        Prefs.setHlsByDefault(context, true);
        Prefs.get(context).edit().putBoolean("hls_by_default", false).commit();

        assertFalse(Prefs.hlsByDefault(context));
        assertFalse(Prefs.adsFreeOnly(context));
    }
}
