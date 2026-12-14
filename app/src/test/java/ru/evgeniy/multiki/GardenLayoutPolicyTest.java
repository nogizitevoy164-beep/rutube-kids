package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Geometry checks for the garden map and its secondary story list. */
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

    @Test public void storyStopsStayInsidePortraitAndLandscapeMap() {
        assertMapPositions(GardenSceneRenderer.positions(360, 390, 1f));
        assertMapPositions(GardenSceneRenderer.positions(470, 340, 1f));
    }

    private static void assertMapPositions(float[][] points) {
        assertEquals(GardenSceneRenderer.MAX_STOPS, points.length);
        for (float[] point : points) {
            assertTrue(point[0] > 0f && point[0] < 1f);
            assertTrue(point[1] > 0f && point[1] < 1f);
        }
        assertTrue(points[0][1] > points[1][1]);
        assertTrue(points[1][1] > points[2][1]);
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

    @Test public void bundledCoverWinsOverStaleNetworkThumbnail() {
        assertEquals("file:///android_asset/covers/leo_tig.jpg",
                GardenActivity.LayoutPolicy.poster("https://old-cdn.example/leo.jpg",
                        "file:///android_asset/covers/leo_tig.jpg"));
        assertEquals("https://saved.example/cover.jpg",
                GardenActivity.LayoutPolicy.poster("https://saved.example/cover.jpg", ""));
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
