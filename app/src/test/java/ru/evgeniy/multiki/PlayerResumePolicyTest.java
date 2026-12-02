package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlayerResumePolicyTest {

    @Test public void noSeekDuringAdOrBeforeContentOrWhenDone() {
        assertFalse(PlayerResumePolicy.shouldAttemptSeek(true, true, 120, false));
        assertFalse(PlayerResumePolicy.shouldAttemptSeek(false, false, 120, false));
        assertFalse(PlayerResumePolicy.shouldAttemptSeek(false, true, 120, true));
        assertFalse(PlayerResumePolicy.shouldAttemptSeek(false, true, 3, false));
        assertTrue(PlayerResumePolicy.shouldAttemptSeek(false, true, 120, false));
    }

    @Test public void seekConfirmedNearOrPastTarget() {
        assertTrue(PlayerResumePolicy.isSeekConfirmed(3, 0));
        assertFalse(PlayerResumePolicy.isSeekConfirmed(120, 0));
        assertFalse(PlayerResumePolicy.isSeekConfirmed(120, 100));
        assertTrue(PlayerResumePolicy.isSeekConfirmed(120, 118));
        assertTrue(PlayerResumePolicy.isSeekConfirmed(120, 130));
    }

    @Test public void rejectTimeUntilResumeLands() {
        // Преролл / старт с нуля при pendingSeek=180
        assertFalse(PlayerResumePolicy.shouldAcceptTime(true, true, 180, false, 0, 5));
        assertFalse(PlayerResumePolicy.shouldAcceptTime(false, false, 180, false, 0, 1));
        assertFalse(PlayerResumePolicy.shouldAcceptTime(false, true, 180, false, 0, 1));
        assertFalse(PlayerResumePolicy.shouldAcceptTime(false, true, 180, false, 0, 40));
        assertTrue(PlayerResumePolicy.shouldAcceptTime(false, true, 180, false, 0, 179));
        assertTrue(PlayerResumePolicy.shouldAcceptTime(false, true, 180, true, 180, 181));
    }

    @Test public void clockResetAfterBackgroundDoesNotAcceptZero() {
        assertTrue(PlayerResumePolicy.isClockReset(true, true, 95, 0));
        assertTrue(PlayerResumePolicy.isClockReset(true, true, 95, 3));
        assertFalse(PlayerResumePolicy.shouldAcceptTime(false, true, 95, true, 95, 0));
        assertEquals(95, PlayerResumePolicy.pendingAfterReset(40, 95));
        assertFalse(PlayerResumePolicy.isClockReset(true, true, 95, 96));
        assertFalse(PlayerResumePolicy.isClockReset(true, true, 95, 40));
        assertFalse(PlayerResumePolicy.isClockReset(false, false, 0, 0));
    }

    @Test public void doNotClobberSavedProgressWithZero() {
        assertFalse(PlayerResumePolicy.shouldWriteProgress(true, true, 10, 10, false));
        assertFalse(PlayerResumePolicy.shouldWriteProgress(false, false, 0, 140, false));
        assertFalse(PlayerResumePolicy.shouldWriteProgress(false, true, 1, 140, false));
        assertFalse(PlayerResumePolicy.shouldWriteProgress(false, true, 50, 140, true));
        assertTrue(PlayerResumePolicy.shouldWriteProgress(false, true, 150, 140, false));
        assertTrue(PlayerResumePolicy.shouldWriteProgress(false, true, 12, 0, false));
    }

    @Test public void rejectAdDurationAndSkipWatchedWhileSeeking() {
        assertFalse(PlayerResumePolicy.shouldAcceptDuration(true, 15, 300, 0));
        assertFalse(PlayerResumePolicy.shouldAcceptDuration(false, 15, 300, 180));
        assertFalse(PlayerResumePolicy.shouldAcceptDuration(false, 20, 400, 0));
        assertTrue(PlayerResumePolicy.shouldAcceptDuration(false, 300, 0, 180));
        assertTrue(PlayerResumePolicy.shouldAcceptDuration(false, 312, 300, 180));

        assertFalse(PlayerResumePolicy.shouldMarkWatched(false, true, 280, 300));
        assertFalse(PlayerResumePolicy.shouldMarkWatched(true, false, 280, 300));
        // Короткую длительность рекламы отсекает shouldAcceptDuration, иначе 14/15=90% помечало бы серию просмотренной.
        assertTrue(PlayerResumePolicy.shouldMarkWatched(false, false, 280, 300));
    }
}
