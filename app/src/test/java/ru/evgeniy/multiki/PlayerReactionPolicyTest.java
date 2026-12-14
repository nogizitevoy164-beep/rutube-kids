package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Regression contract for the four reaction entry points in both player screens. */
public class PlayerReactionPolicyTest {
    @Test public void secondReactionIsRejectedAfterFirstOne() {
        assertTrue(PlayerActivity.acceptsReaction(false, 0, true));
        assertFalse(PlayerActivity.acceptsReaction(true, 1, true));
        assertFalse(PlayerActivity.acceptsReaction(true, 1, false));
    }

    @Test public void currentReactionIsRejectedEvenWithoutTheActivityFlag() {
        assertFalse(PlayerActivity.acceptsReaction(false, 1, true));
        assertFalse(PlayerActivity.acceptsReaction(false, 2, false));
    }

    @Test public void newEpisodeCanAcceptAReactionAfterStateReset() {
        assertTrue(PlayerActivity.acceptsReaction(false, 0, false));
    }
}
