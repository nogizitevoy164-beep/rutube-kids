package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class HomePlayShapeTest {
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
}
