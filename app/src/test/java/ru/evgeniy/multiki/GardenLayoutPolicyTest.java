package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Pure geometry and ordering checks for the garden collection. */
public class GardenLayoutPolicyTest {
    @Test public void portraitAndNarrowLandscapeKeepOneReadableColumn() {
        assertEquals(1, GardenActivity.LayoutPolicy.columns(411, 1));
        assertEquals(1, GardenActivity.LayoutPolicy.columns(319, 2));
    }

    @Test public void wideLandscapeAddsColumnsOnlyWhenCardsStillFit() {
        assertEquals(1, GardenActivity.LayoutPolicy.columns(640, 2));
        assertEquals(2, GardenActivity.LayoutPolicy.columns(800, 2));
        assertEquals(2, GardenActivity.LayoutPolicy.columns(960, 2));
        assertEquals(3, GardenActivity.LayoutPolicy.columns(1008, 2));
        assertEquals(3, GardenActivity.LayoutPolicy.columns(1400, 2));
    }

    @Test public void storyPromptStaysVisibleInPortraitAndHidesInLandscape() {
        assertTrue(GardenActivity.LayoutPolicy.storyVisible(1));
        assertFalse(GardenActivity.LayoutPolicy.storyVisible(2));
    }

    @Test public void emptyStateUsesCompactInsetsOnShortScreens() {
        assertEquals(4, GardenActivity.LayoutPolicy.emptyInsetDp(480));
        assertEquals(10, GardenActivity.LayoutPolicy.emptyInsetDp(800));
        assertEquals(10, GardenActivity.LayoutPolicy.emptyInsetDp(0));
    }

    @Test public void orderingIsDeterministicWhenDatesMatch() {
        Favorites.Item grownB = item("b", "  Бета ", Favorites.GROWN, 10);
        Favorites.Item grownA = item("a", "Альфа", Favorites.GROWN, 10);
        Favorites.Item bud = item("c", "Сюжет", Favorites.BUD, 100);

        assertEquals(-1, Integer.signum(GardenActivity.LayoutPolicy.compareItems(grownA, grownB)));
        assertEquals(-1, Integer.signum(GardenActivity.LayoutPolicy.compareItems(grownB, bud)));
    }

    @Test public void titlesAreTrimmedBeforeTheyReachTheCard() {
        assertEquals("Малышарики", GardenActivity.LayoutPolicy.title("  Малышарики  "));
        assertEquals("", GardenActivity.LayoutPolicy.title(null));
    }

    private static Favorites.Item item(String id, String title, String status, long addedAt) {
        Favorites.Item item = new Favorites.Item();
        item.id = id;
        item.title = title;
        item.status = status;
        item.addedAt = addedAt;
        return item;
    }
}
