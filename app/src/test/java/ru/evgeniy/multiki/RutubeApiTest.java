package ru.evgeniy.multiki;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.json.JSONArray;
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

    @Test public void blankThumbnailFallsBackToPictureUrl() throws Exception {
        JSONObject video = new JSONObject().put("id", "episode-1").put("title", "Серия")
                .put("thumbnail_url", "  ").put("picture_url", "https://img.example/episode.jpg");
        RutubeApi.Page page = RutubeApi.parseVideoPage(new JSONObject()
                .put("results", new JSONArray().put(video)), 1, null, null, "test");
        assertEquals("https://img.example/episode.jpg", page.items.get(0).thumbnail);
    }

    @Test public void validThumbnailHasPriorityAndNullIsIgnored() throws Exception {
        assertEquals("https://img.example/thumb.jpg", RutubeApi.thumbnailUrl(new JSONObject()
                .put("thumbnail_url", " https://img.example/thumb.jpg ")
                .put("picture_url", "https://img.example/picture.jpg")));
        assertEquals("https://img.example/picture.jpg", RutubeApi.thumbnailUrl(new JSONObject()
                .put("thumbnail_url", JSONObject.NULL)
                .put("picture_url", "https://img.example/picture.jpg")));
        assertEquals("", RutubeApi.thumbnailUrl(new JSONObject().put("thumbnail_url", JSONObject.NULL)));
    }
}
