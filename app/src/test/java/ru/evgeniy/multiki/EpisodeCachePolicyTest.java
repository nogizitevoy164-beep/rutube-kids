package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EpisodeCachePolicyTest {
    @Test public void completeSnapshotStaysFreshForSixHours() {
        long checkedAt = 1_000_000L;
        assertTrue(EpisodeCachePolicy.isFresh(checkedAt, checkedAt));
        assertTrue(EpisodeCachePolicy.isFresh(checkedAt,
                checkedAt + EpisodeCachePolicy.FULL_SNAPSHOT_TTL_MS - 1));
        assertFalse(EpisodeCachePolicy.isFresh(checkedAt,
                checkedAt + EpisodeCachePolicy.FULL_SNAPSHOT_TTL_MS));
    }

    @Test public void missingOrFutureTimestampIsNotFresh() {
        assertFalse(EpisodeCachePolicy.isFresh(0L, 10_000L));
        assertFalse(EpisodeCachePolicy.isFresh(10_001L, 10_000L));
    }

    @Test public void onlyAValidatedLastPageCompletesTheSnapshot() {
        assertTrue(EpisodeCachePolicy.isCompleteSnapshot(false, true, true));
        assertFalse(EpisodeCachePolicy.isCompleteSnapshot(true, true, false));
        assertFalse(EpisodeCachePolicy.isCompleteSnapshot(false, false, false));
    }
}
