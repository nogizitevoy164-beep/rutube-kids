package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AllShowsFilterPolicyTest {
    @Test public void favoritesAndWatchedShortcutsExcludeUnmatchingShows() {
        assertTrue(AllShowsFilterPolicy.includeByHistoryMode(0, false, false));
        assertTrue(AllShowsFilterPolicy.includeByHistoryMode(1, false, false));
        assertTrue(AllShowsFilterPolicy.includeByHistoryMode(AllShowsFilterPolicy.FAVORITES, true, false));
        assertFalse(AllShowsFilterPolicy.includeByHistoryMode(AllShowsFilterPolicy.FAVORITES, false, true));
        assertTrue(AllShowsFilterPolicy.includeByHistoryMode(AllShowsFilterPolicy.WATCHED, false, true));
        assertFalse(AllShowsFilterPolicy.includeByHistoryMode(AllShowsFilterPolicy.WATCHED, true, false));
    }

    @Test public void resumeChoosesNewestEpisodeAllowedByParentAndAdsFreeMode() {
        Episode blocked = new Episode("blocked", "Blocked", "", 100, 0, 0, 0, "blocked-show");
        Episode allowed = new Episode("allowed", "Allowed", "", 100, 0, 0, 0, "allowed-show");
        Episode local = new Episode("content://videos/1", "Offline", "", 100, 0, 0, 0, "local");
        HashSet<String> whitelist = new HashSet<>(Collections.singletonList("allowed-show"));

        assertEquals(allowed, AllShowsFilterPolicy.firstResumable(
                Arrays.asList(blocked, allowed, local), whitelist, false));
        assertEquals(local, AllShowsFilterPolicy.firstResumable(
                Arrays.asList(blocked, allowed, local), whitelist, true));
        assertNull(AllShowsFilterPolicy.firstResumable(Arrays.asList(blocked, allowed), whitelist, true));
    }

    @Test public void noConfiguredWhitelistKeepsResumableOnlineEpisodesAvailable() {
        Episode online = new Episode("rutube-id", "Episode", "", 100, 0, 0, 0, "show");
        assertEquals(online, AllShowsFilterPolicy.firstResumable(
                Collections.singletonList(online), Collections.emptySet(), false));
        assertNull(AllShowsFilterPolicy.firstResumable(null, null, false));
    }
}
