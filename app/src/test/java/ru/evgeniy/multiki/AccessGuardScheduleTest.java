package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AccessGuardScheduleTest {
    @Test public void daytimeWindowAllowsStartAndBlocksEndBoundary() {
        int start = 8 * 60;
        int end = 20 * 60;

        assertTrue(AccessGuard.scheduleBlocks(start - 1, start, end));
        assertFalse(AccessGuard.scheduleBlocks(start, start, end));
        assertFalse(AccessGuard.scheduleBlocks(12 * 60, start, end));
        assertTrue(AccessGuard.scheduleBlocks(end, start, end));
    }

    @Test public void overnightWindowAllowsBothSidesOfMidnight() {
        int start = 22 * 60;
        int end = 7 * 60;

        assertTrue(AccessGuard.scheduleBlocks(end, start, end));
        assertTrue(AccessGuard.scheduleBlocks(12 * 60, start, end));
        assertFalse(AccessGuard.scheduleBlocks(end - 1, start, end));
        assertFalse(AccessGuard.scheduleBlocks(start, start, end));
        assertFalse(AccessGuard.scheduleBlocks(23 * 60, start, end));
    }

    @Test public void equalStartAndEndMeansScheduleIsDisabled() {
        int time = 10 * 60;

        assertFalse(AccessGuard.scheduleBlocks(time, time, time));
        assertFalse(AccessGuard.scheduleBlocks(0, time, time));
        assertFalse(AccessGuard.scheduleBlocks(23 * 60 + 59, time, time));
    }
}
