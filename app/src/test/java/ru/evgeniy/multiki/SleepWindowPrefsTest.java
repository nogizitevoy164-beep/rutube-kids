package ru.evgeniy.multiki;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class SleepWindowPrefsTest {
    private Context context;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit()
                .remove("bed_hour").remove("bed_min")
                .remove("bed_end_hour").remove("bed_end_min")
                .remove("block_bed").commit();
    }

    @Test public void defaultsProvideOvernightWindowAndBlockingIsOptIn() {
        assertEquals(20, Prefs.bedtimeHour(context));
        assertEquals(30, Prefs.bedtimeMinute(context));
        assertEquals(7, Prefs.bedtimeEndHour(context));
        assertEquals(0, Prefs.bedtimeEndMinute(context));
        assertFalse(Prefs.blockAtBedtime(context));
    }

    @Test public void windowAndBlockSettingPersist() {
        Prefs.setBedtimeWindow(context, 21 * 60 + 15, 6 * 60 + 45);
        Prefs.setBlockAtBedtime(context, true);

        assertEquals(21, Prefs.bedtimeHour(context));
        assertEquals(15, Prefs.bedtimeMinute(context));
        assertEquals(6, Prefs.bedtimeEndHour(context));
        assertEquals(45, Prefs.bedtimeEndMinute(context));
        assertTrue(Prefs.blockAtBedtime(context));
    }

    @Test public void equalStartAndEndDoesNotReplaceValidWindow() {
        Prefs.setBedtimeWindow(context, 21 * 60, 7 * 60);
        Prefs.setBedtimeWindow(context, 8 * 60, 8 * 60);

        assertEquals(21, Prefs.bedtimeHour(context));
        assertEquals(7, Prefs.bedtimeEndHour(context));
    }
}
