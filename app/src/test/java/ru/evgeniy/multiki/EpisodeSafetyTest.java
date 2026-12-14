package ru.evgeniy.multiki;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class EpisodeSafetyTest {
    private android.content.Context context;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
    }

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

    @Test public void sixPlusRatingIsCheckedAgainstEachChildAgeBand() {
        assertContextReview(AgeBand.A02, 6, true);
        assertContextReview(AgeBand.A34, 6, true);
        assertContextReview(AgeBand.A56, 6, false);
        assertContextReview(AgeBand.A712, 6, false);
    }

    @Test public void zeroPlusDoesNotAskAgainForAnyChildAgeBand() {
        assertContextReview(AgeBand.A02, 0, false);
        assertContextReview(AgeBand.A34, 0, false);
        assertContextReview(AgeBand.A56, 0, false);
        assertContextReview(AgeBand.A712, 0, false);
    }

    @Test public void unknownRatingAlwaysRequiresParentReview() {
        assertContextReview(AgeBand.A02, -1, true);
        assertContextReview(AgeBand.A34, -1, true);
        assertContextReview(AgeBand.A56, -1, true);
        assertContextReview(AgeBand.A712, -1, true);
    }

    @Test public void twelvePlusAlwaysRequiresParentReview() {
        assertContextReview(AgeBand.A02, 12, true);
        assertContextReview(AgeBand.A34, 12, true);
        assertContextReview(AgeBand.A56, 12, true);
        assertContextReview(AgeBand.A712, 12, true);
    }

    @Test public void zeroPlusEpisodeInOlderSeriesStillRequiresReview() {
        Prefs.setChildAgeBand(context, AgeBand.A34);
        ShowItem olderSeries = new ShowItem("show", "Сериал", "tv", "rutube", "channel",
                "channel", 0, true, "", "", AgeBand.A712);
        assertTrue(EpisodeSafety.requiresParentReview(context, olderSeries, episode(0)));

        Prefs.setChildAgeBand(context, AgeBand.A712);
        assertFalse(EpisodeSafety.requiresParentReview(context, olderSeries, episode(0)));
    }

    private void assertContextReview(String band, int age, boolean expected) {
        Prefs.setChildAgeBand(context, band);
        assertEquals("age=" + age + ", child band=" + band, expected,
                EpisodeSafety.requiresParentReview(context, episode(age)));
    }

    private static Episode episode(int age) {
        return new Episode("video", "series", "", 0, age, 0, 0, "show");
    }
}
