package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlayerStatusPolicyTest {
    @Test public void progressClearsStaleBufferingStatus() {
        assertTrue(PlayerStatusPolicy.clearBufferingOnProgress(false, true));
    }

    @Test public void advertisingAndMissingTimeDoNotClearStatus() {
        assertFalse(PlayerStatusPolicy.clearBufferingOnProgress(true, true));
        assertFalse(PlayerStatusPolicy.clearBufferingOnProgress(false, false));
    }
}
