package ru.evgeniy.multiki;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LocalFilesTest {
    @Test public void makesTechnicalFilenameReadable() {
        assertEquals("Смешарики серия 120", LocalFiles.titleOf("Smeshariki_2D_ep120_cinema.mxf"));
        assertEquals("Фиксики серия 5", LocalFiles.titleOf("fixiki_ep5.mp4"));
    }

    @Test public void keepsHumanTitleAndRemovesExtension() {
        assertEquals("Маша и Медведь серия 7", LocalFiles.titleOf("masha_episode7.web.mkv"));
    }
}
