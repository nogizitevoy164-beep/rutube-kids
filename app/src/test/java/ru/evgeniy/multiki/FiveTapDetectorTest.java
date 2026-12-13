package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FiveTapDetectorTest {
    @Test public void opensOnFifthTapAndResetsAfterOpening() {
        FiveTapDetector detector = new FiveTapDetector(2500L);
        for (int i = 0; i < 4; i++) assertFalse(detector.tap(1000L + i * 500L));
        assertTrue(detector.tap(3000L));
        assertFalse(detector.tap(3500L));
    }

    @Test public void restartsSequenceAfterLongPause() {
        FiveTapDetector detector = new FiveTapDetector(2500L);
        for (int i = 0; i < 4; i++) assertFalse(detector.tap(1000L + i * 500L));
        assertFalse(detector.tap(6000L));
        for (int i = 1; i < 4; i++) assertFalse(detector.tap(6000L + i * 500L));
        assertTrue(detector.tap(8000L));
    }

    @Test public void countsTapsWhenMonotonicClockStartsAtZero() {
        FiveTapDetector detector = new FiveTapDetector(2500L);
        for (int i = 0; i < 4; i++) assertFalse(detector.tap(0L));
        assertTrue(detector.tap(0L));
    }
}
