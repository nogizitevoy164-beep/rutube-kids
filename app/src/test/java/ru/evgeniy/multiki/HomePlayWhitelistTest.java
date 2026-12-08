package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Regression coverage for the policy used by every home playback path. */
public class HomePlayWhitelistTest {
    @Test public void remoteShowIsBlockedWhenNotSelected() {
        Set<String> selected = new HashSet<>(Collections.singleton("allowed"));
        assertFalse(WhitelistPolicy.allowed(selected, "blocked"));
        assertTrue(WhitelistPolicy.allowed(selected, "allowed"));
    }

    @Test public void localPlaybackRemainsAvailableOutsideShowList() {
        assertTrue(WhitelistPolicy.allowed(Collections.emptySet(), "local"));
    }
}
