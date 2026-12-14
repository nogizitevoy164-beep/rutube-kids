package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChildAgePolicyTest {
    @Test public void olderAgeBandsAreHiddenFromYoungerProfiles() {
        ShowItem older = show(0, AgeBand.A712);
        assertFalse(ChildAgePolicy.showVisibleToChild(older, AgeBand.A34));
        assertFalse(ChildAgePolicy.showVisibleToChild(older, AgeBand.A56));
        assertTrue(ChildAgePolicy.showVisibleToChild(older, AgeBand.A712));
    }

    @Test public void numericShowRatingAlsoRespectsChildProfile() {
        ShowItem markedSixPlus = show(6, AgeBand.A34);
        assertFalse(ChildAgePolicy.showVisibleToChild(markedSixPlus, AgeBand.A34));
        assertTrue(ChildAgePolicy.showVisibleToChild(markedSixPlus, AgeBand.A56));
    }

    @Test public void ageFilterCannotSelectAnOlderBandThanTheChildProfile() {
        assertFalse(ChildAgePolicy.categoryAvailable(AgeBand.A712, AgeBand.A56));
        assertTrue(ChildAgePolicy.categoryAvailable(AgeBand.A34, AgeBand.A56));
    }

    private static ShowItem show(int rating, String band) {
        return new ShowItem("show", "Мультфильм", "tv", "rutube", "channel",
                "channel", rating, true, "", "", band);
    }
}
