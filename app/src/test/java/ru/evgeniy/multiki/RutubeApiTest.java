package ru.evgeniy.multiki;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RutubeApiTest {
    @Test public void excludesTrailerTitles() {
        assertTrue(RutubeApi.isTrailerTitle("Холодное сердце — официальный трейлер"));
        assertTrue(RutubeApi.isTrailerTitle("New cartoon teaser"));
        assertFalse(RutubeApi.isTrailerTitle("Смешарики, серия 120"));
    }

    @Test public void missingOrMalformedAgeRatingRemainsUnknown() throws Exception {
        assertEquals(-1, RutubeApi.ratingAge(new JSONObject()));
        assertEquals(-1, RutubeApi.ratingAge(new JSONObject().put("pg_rating", new JSONObject())));
        assertEquals(-1, RutubeApi.ratingAge(new JSONObject().put("pg_rating",
                new JSONObject().put("age", "unknown"))));
        assertEquals(6, RutubeApi.ratingAge(new JSONObject().put("pg_rating",
                new JSONObject().put("age", 6))));
    }
}
