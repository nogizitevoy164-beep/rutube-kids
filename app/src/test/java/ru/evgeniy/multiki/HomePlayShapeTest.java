package ru.evgeniy.multiki;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class HomePlayShapeTest {
    private android.content.Context context;

    @Before public void resetPreferences() {
        context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit().clear().commit();
    }

    @Test public void maxTilesConstant() {
        assertEquals(4, HomePlay.MAX_TILES);
        assertTrue(HomePlay.MAX_TILES >= 4 && HomePlay.MAX_TILES <= 6);
    }

    @Test public void playFallbackOpensFirstVisibleOnlineShow() {
        ShowItem local = new ShowItem("local", "На телефоне", "local", "", "", "", 0, true, "", "");
        ShowItem first = new ShowItem("first", "Первый", "tv", "123", "", "", 0, true, "", "");
        ShowItem second = new ShowItem("second", "Второй", "channel", "456", "", "", 0, true, "", "");

        assertEquals(first, HomePlay.firstBrowsableShow(Arrays.asList(local, first, second)));
    }

    @Test public void playFallbackSkipsActionsAndInvalidShows() {
        ShowItem garden = new ShowItem("garden", "Сад", "garden", "", "", "", 0, true, "", "");
        ShowItem noId = new ShowItem("no-id", "Нет ID", "tv", "", "", "", 0, true, "", "");
        assertEquals(null, HomePlay.firstBrowsableShow(Arrays.asList(garden, noId)));
        assertEquals(null, HomePlay.firstBrowsableShow(Collections.emptyList()));
        assertEquals(null, HomePlay.firstBrowsableShow(null));
    }

    @Test public void adFreeHomeOffersLocalAndLicensedCatalogOnly() {
        Prefs.setAdsFreeOnly(context, true);
        Catalog catalog = new Catalog(12, new ArrayList<>(Collections.singletonList(
                new ShowItem("rutube", "Сериал", "tv", "123", "", "", 0, true, "", ""))));

        java.util.List<ShowItem> tiles = HomePlay.tiles(context, catalog, new HashSet<>());

        assertEquals(2, tiles.size());
        assertEquals("local", tiles.get(0).type);
        assertEquals("free", tiles.get(1).type);
        assertFalse("RUTUBE must stay hidden in ad-free mode",
                tiles.stream().anyMatch(show -> "tv".equals(show.type)));
        assertFalse("the dedicated catalog tiles already provide the available choices",
                HomePlay.hasMore(context, catalog, Collections.emptySet(), tiles));
    }
}
