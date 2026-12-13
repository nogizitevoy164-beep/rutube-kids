package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EpisodeSafetyTest {
    @Test public void unknownAndTwelvePlusEpisodesRequireParentReview() {
        assertTrue(EpisodeSafety.requiresParentReview(episode(-1)));
        assertTrue(EpisodeSafety.requiresParentReview(episode(12)));
        assertTrue(EpisodeSafety.requiresParentReview(episode(18)));
    }

    @Test public void knownChildRatingsDoNotAskAgain() {
        assertFalse(EpisodeSafety.requiresParentReview(episode(0)));
        assertFalse(EpisodeSafety.requiresParentReview(episode(6)));
        assertFalse(EpisodeSafety.requiresParentReview(null));
    }

    private static Episode episode(int age) {
        return new Episode("video", "series", "", 0, age, 0, 0, "show");
    }
}
