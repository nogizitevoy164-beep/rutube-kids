package ru.evgeniy.multiki;

import android.view.WindowManager;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class NightModeTest {
    @Test public void enabledNightModeDimsMediaWindows() {
        assertEquals(0.18f, NightMode.targetBrightness(true, true), 0.001f);
    }

    @Test public void homeAndDaytimeRestoreSystemBrightness() {
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE,
                NightMode.targetBrightness(false, true), 0.001f);
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE,
                NightMode.targetBrightness(true, false), 0.001f);
    }

    @Test public void bedtimeWindowContinuesAcrossMidnightAndStopsAtWakeTime() {
        assertEquals(true, NightMode.isWithinWindow(20 * 60 + 30, 20 * 60 + 30, 7 * 60));
        assertEquals(true, NightMode.isWithinWindow(0, 20 * 60 + 30, 7 * 60));
        assertEquals(true, NightMode.isWithinWindow(6 * 60 + 59, 20 * 60 + 30, 7 * 60));
        assertEquals(false, NightMode.isWithinWindow(7 * 60, 20 * 60 + 30, 7 * 60));
        assertEquals(false, NightMode.isWithinWindow(12 * 60, 20 * 60 + 30, 7 * 60));
    }

}
