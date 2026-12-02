package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class HomePlayShapeTest {
    @Test public void maxTilesConstant() {
        assertEquals(4, HomePlay.MAX_TILES);
        assertTrue(HomePlay.MAX_TILES >= 4 && HomePlay.MAX_TILES <= 6);
    }
}
