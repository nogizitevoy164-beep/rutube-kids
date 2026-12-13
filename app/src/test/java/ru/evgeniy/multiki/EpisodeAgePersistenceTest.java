package ru.evgeniy.multiki;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EpisodeAgePersistenceTest {
    private android.content.Context context;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit().clear().commit();
    }

    @Test public void oldOfflineCacheKeepsEpisodesButMarksAmbiguousZeroRatingsUnknown() throws Exception {
        JSONObject cache = new JSONObject();
        JSONArray episodes = new JSONArray()
                .put(new JSONObject().put("id", "old-zero").put("age", 0))
                .put(new JSONObject().put("id", "known-six").put("age", 6));
        cache.put("show", episodes);
        Prefs.get(context).edit().putString("ep_cache", cache.toString())
                .putInt("ep_cache_schema", 1).commit();

        JSONArray migrated = Prefs.episodeCache(context).optJSONArray("show");
        assertEquals(2, migrated.length());
        assertEquals(-1, migrated.getJSONObject(0).optInt("age"));
        assertEquals(6, migrated.getJSONObject(1).optInt("age"));
        assertEquals(2, Prefs.get(context).getInt("ep_cache_schema", 0));
    }

    @Test public void continueWatchingPreservesKnownAgeAndTreatsOldRemoteProgressAsUnknown() throws Exception {
        Prefs.get(context).edit().putString("progress", new JSONObject()
                .put("old-video", new JSONObject().put("t", 10).put("d", 100)
                        .put("showId", "show").put("title", "Old episode"))
                .toString()).commit();
        List<Episode> old = Prefs.continueWatching(context);
        assertEquals(1, old.size());
        assertEquals(-1, old.get(0).age);

        Prefs.get(context).edit().clear().commit();
        Prefs.saveProgress(context, "known-video", 10, 100, "show", "Episode", "", false, 6);
        List<Episode> known = Prefs.continueWatching(context);
        assertEquals(1, known.size());
        assertEquals(6, known.get(0).age);
    }
}
