package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlaybackLifecyclePolicyTest {

    @Test public void rutubePlayerResumesOnlyIfItWasPlayingOnLifecycleReturn() {
        assertTrue(PlaybackLifecyclePolicy.shouldResume(true, true));
        assertFalse(PlaybackLifecyclePolicy.shouldResume(true, false));
    }

    @Test public void localPlayerResumesOnlyIfItWasPlayingOnLifecycleReturn() {
        assertTrue(PlaybackLifecyclePolicy.shouldResume(true, true));
        assertFalse(PlaybackLifecyclePolicy.shouldResume(true, false));
    }

    @Test public void initialStartKeepsExistingAutoplayBehavior() {
        assertTrue(PlaybackLifecyclePolicy.shouldResume(false, false));
    }

    @Test public void backClosesFullscreenLayerBeforeLeavingEpisode() {
        assertTrue(PlaybackLifecyclePolicy.shouldConsumeBack(true));
        assertFalse(PlaybackLifecyclePolicy.shouldConsumeBack(false));
    }
}
