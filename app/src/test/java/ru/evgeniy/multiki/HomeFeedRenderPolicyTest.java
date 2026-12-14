package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.*;

public class HomeFeedRenderPolicyTest {
    private Episode episode(String id, String title, String thumbnail) {
        return new Episode(id, title, thumbnail, 60, 0, 1, 1, "show");
    }

    private ShowItem show(String id, String title, String poster) {
        return new ShowItem(id, title, "channel", "", "", "", 0, true, "", poster);
    }

    private HomeFeedRenderPolicy.Snapshot snapshot(Episode hero, List<ShowItem> tiles,
                                                    boolean more, boolean continueWatching,
                                                    String... hidden) {
        return HomeFeedRenderPolicy.snapshot(hero, tiles, new HashSet<>(Arrays.asList(hidden)),
                more, continueWatching);
    }

    @Test public void identicalCatalogRefreshDoesNotChangeRenderSnapshot() {
        List<ShowItem> tiles = Collections.singletonList(show("a", "A", "poster-a"));
        HomeFeedRenderPolicy.Snapshot first = snapshot(episode("e", "Episode", "thumb"), tiles,
                true, false, "hidden-a", "hidden-b");
        HomeFeedRenderPolicy.Snapshot repeated = snapshot(episode("e", "Episode", "thumb"), tiles,
                true, false, "hidden-b", "hidden-a");

        assertEquals(first, repeated);
        assertTrue(first.sameHero(repeated));
        assertTrue(first.sameTiles(repeated));
    }

    @Test public void realHeroMetadataAndContinueStateAreDetected() {
        HomeFeedRenderPolicy.Snapshot original = snapshot(episode("e", "Episode", "thumb"),
                Collections.emptyList(), false, false);
        HomeFeedRenderPolicy.Snapshot changedPoster = snapshot(episode("e", "Episode", "thumb-2"),
                Collections.emptyList(), false, false);
        HomeFeedRenderPolicy.Snapshot changedProgress = snapshot(episode("e", "Episode", "thumb"),
                Collections.emptyList(), false, true);

        assertFalse(original.equals(changedPoster));
        assertFalse(original.sameHero(changedPoster));
        assertFalse(original.equals(changedProgress));
        assertFalse(original.sameHero(changedProgress));
    }

    @Test public void tileInsertRemoveAndPosterChangeAreDetectedWithoutChangingHero() {
        Episode hero = episode("e", "Episode", "thumb");
        HomeFeedRenderPolicy.Snapshot original = snapshot(hero,
                Collections.singletonList(show("a", "A", "poster-a")), true, false);
        HomeFeedRenderPolicy.Snapshot posterChanged = snapshot(hero,
                Collections.singletonList(show("a", "A", "poster-b")), true, false);
        HomeFeedRenderPolicy.Snapshot inserted = snapshot(hero,
                Arrays.asList(show("a", "A", "poster-a"), show("b", "B", "poster-b")), true, false);

        assertFalse(original.sameTiles(posterChanged));
        assertTrue(original.sameHero(posterChanged));
        assertFalse(original.sameTiles(inserted));
        assertTrue(original.sameHero(inserted));
    }

    @Test public void moreVisibilityAndHiddenSetChangesRemainRepresented() {
        List<ShowItem> tiles = Collections.singletonList(show("a", "A", "poster-a"));
        HomeFeedRenderPolicy.Snapshot original = snapshot(null, tiles, true, false, "hidden-a");
        HomeFeedRenderPolicy.Snapshot moreChanged = snapshot(null, tiles, false, false, "hidden-a");
        HomeFeedRenderPolicy.Snapshot hiddenChanged = snapshot(null, tiles, true, false, "hidden-b");

        assertNotEquals(original, moreChanged);
        assertNotEquals(original, hiddenChanged);
        assertTrue(original.sameTiles(hiddenChanged));
    }
}
