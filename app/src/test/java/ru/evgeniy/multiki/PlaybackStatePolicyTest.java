package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PlaybackStatePolicyTest {
    private static Episode episode(String id) {
        return new Episode(id, id, "", 60, 0, 1, 1, "show");
    }

    @Test public void restoresByEpisodeIdentityWhenSavedIndexIsStale() {
        List<Episode> episodes = Arrays.asList(episode("one"), episode("two"), episode("three"));

        assertEquals(1, PlaybackStatePolicy.resolveIndex(episodes, episode("two"), 0, 0));
    }

    @Test public void fallsBackToSavedAndThenLaunchIndexWhenEpisodeIsUnavailable() {
        List<Episode> episodes = Arrays.asList(episode("one"), episode("two"));

        assertEquals(1, PlaybackStatePolicy.resolveIndex(episodes, null, 1, 0));
        assertEquals(0, PlaybackStatePolicy.resolveIndex(episodes, episode("missing"), 99, 0));
    }

    @Test public void emptyEpisodeListDoesNotProduceAnInvalidNegativeIndex() {
        assertEquals(0, PlaybackStatePolicy.resolveIndex(Collections.emptyList(), null, 7, 9));
    }

    @Test public void episodeSnapshotHelpersHandleNullAndMissingEntries() {
        List<Episode> episodes = Arrays.asList(episode("one"), null, episode("two"));

        assertTrue(PlaybackStatePolicy.contains(episodes, "two"));
        assertFalse(PlaybackStatePolicy.contains(episodes, "missing"));
        assertNull(PlaybackStatePolicy.episodeAt(episodes, -1));
        assertEquals("two", PlaybackStatePolicy.episodeAt(episodes, 2).id);
    }
}
