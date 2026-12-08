package ru.evgeniy.multiki;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RutubeApiTest {
    @Test public void excludesTrailerTitles() {
        assertTrue(RutubeApi.isTrailerTitle("Холодное сердце — официальный трейлер"));
        assertTrue(RutubeApi.isTrailerTitle("New cartoon teaser"));
        assertFalse(RutubeApi.isTrailerTitle("Смешарики, серия 120"));
    }
}
