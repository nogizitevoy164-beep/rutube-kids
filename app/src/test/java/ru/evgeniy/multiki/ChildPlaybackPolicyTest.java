package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChildPlaybackPolicyTest {
    @Test public void adFreeModeBlocksRemoteCatalogButAllowsLocalAndLicensedCopies() {
        assertFalse(ChildPlaybackPolicy.allows(false, false, true, false,
                Collections.emptySet(), "show-a"));
        assertTrue(ChildPlaybackPolicy.allows(false, true, true, true,
                Collections.emptySet(), "local"));
    }

    @Test public void configuredEmptyWhitelistBlocksEveryRemoteSeries() {
        assertFalse(ChildPlaybackPolicy.allows(false, false, false, true,
                Collections.emptySet(), "show-a"));
        assertTrue(ChildPlaybackPolicy.allows(false, false, false, true,
                new HashSet<>(Collections.singleton("show-a")), "show-a"));
    }

    @Test public void parentBrowseIsNotFilteredByChildSettings() {
        assertTrue(ChildPlaybackPolicy.allows(true, false, true, true,
                Collections.emptySet(), "show-a"));
    }
}
