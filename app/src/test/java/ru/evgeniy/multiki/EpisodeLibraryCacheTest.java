package ru.evgeniy.multiki;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class EpisodeLibraryCacheTest {
    private Context context;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        Recommend.Library.clearForTests(context);
        Prefs.get(context).edit().clear().commit();
    }

    @After public void tearDown() {
        Recommend.Library.clearForTests(context);
    }

    @Test public void longSeriesPersistsAllEpisodesAndKeepsAgeAndProgress() {
        List<Episode> episodes = new ArrayList<>();
        for (int i = 1; i <= 125; i++) {
            episodes.add(new Episode("episode-" + i, "Серия " + i, "poster-" + i,
                    600, i == 73 ? 12 : 6, 2, i, "long-show", i == 73 ? "Поговорите с родителем" : ""));
        }

        Prefs.saveProgress(context, "episode-73", 125, 600, "long-show", "Серия 73", "poster-73", false, 12);
        Recommend.Library.put(context, "long-show", episodes);
        assertEquals(125, Recommend.Library.of(context, "long-show").size());
        assertEquals(0L, Recommend.Library.fullSnapshotSyncedAt(context, "long-show"));

        Recommend.Library.awaitWritesForTests();
        Recommend.Library.clearMemoryForTests(); // simulate a new process reading the durable store

        List<Episode> reloaded = Recommend.Library.of(context, "long-show");
        assertEquals(125, reloaded.size());
        assertEquals("episode-125", reloaded.get(124).id);
        assertEquals(12, reloaded.get(72).age);
        assertEquals("Поговорите с родителем", reloaded.get(72).parentNotice);
        assertEquals(125, Prefs.resumeSeconds(context, "episode-73"));
        assertEquals(12, Prefs.continueWatching(context).get(0).age);
        assertEquals(125, Recommend.Library.all(context).size());
    }

    @Test public void refreshingFirstPageKeepsCachedLaterPagesAndPrefersFreshMetadata() {
        List<Episode> cached = new ArrayList<>();
        for (int i = 1; i <= 125; i++) {
            cached.add(new Episode("episode-" + i, "Серия " + i, "old-poster", 600,
                    0, 1, i, "long-show"));
        }
        Recommend.Library.put(context, "long-show", cached);

        List<Episode> freshPage = new ArrayList<>();
        freshPage.add(new Episode("episode-1", "Обновлённая серия 1", "new-poster", 600,
                0, 1, 1, "long-show"));
        freshPage.add(new Episode("episode-new", "Новая серия", "new-poster", 600,
                0, 1, 2, "long-show"));
        Recommend.Library.mergeFirstPage(context, "long-show", freshPage);

        List<Episode> merged = Recommend.Library.of(context, "long-show");
        assertEquals(126, merged.size());
        assertEquals("Обновлённая серия 1", merged.get(0).title);
        assertEquals("new-poster", merged.get(0).thumbnail);
        assertEquals("episode-125", merged.get(125).id);
    }

    @Test public void fullRefreshReplacesRemovedEpisodesAndCommitsFreshnessWithSnapshot() {
        Recommend.Library.put(context, "refresh-show", List.of(
                new Episode("keep", "Old title", "old", 60, 0, 1, 1, "refresh-show"),
                new Episode("removed", "Removed episode", "old", 60, 0, 1, 2, "refresh-show")));
        Recommend.Library.awaitWritesForTests();

        long syncedAt = System.currentTimeMillis();
        Recommend.Library.replaceFullSnapshot(context, "refresh-show", List.of(
                new Episode("keep", "Updated title", "new", 60, 0, 1, 1, "refresh-show"),
                new Episode("new", "New episode", "new", 60, 0, 1, 2, "refresh-show")), syncedAt);
        assertEquals(2, Recommend.Library.of(context, "refresh-show").size());
        assertEquals("Updated title", Recommend.Library.of(context, "refresh-show").get(0).title);

        Recommend.Library.awaitWritesForTests();
        assertEquals(syncedAt, Recommend.Library.fullSnapshotSyncedAt(context, "refresh-show"));
        Recommend.Library.clearMemoryForTests();
        List<Episode> reloaded = Recommend.Library.of(context, "refresh-show");
        assertEquals(2, reloaded.size());
        assertEquals("new", reloaded.get(1).id);
        assertEquals(syncedAt, Recommend.Library.fullSnapshotSyncedAt(context, "refresh-show"));

        // A later partial/cache write keeps the committed freshness marker.
        Recommend.Library.put(context, "refresh-show", reloaded);
        Recommend.Library.awaitWritesForTests();
        assertEquals(syncedAt, Recommend.Library.fullSnapshotSyncedAt(context, "refresh-show"));
    }

    @Test public void verifiedEmptySnapshotClearsRemovedLastEpisode() {
        Recommend.Library.put(context, "empty-show", List.of(
                new Episode("gone", "Removed episode", "old", 60, 0, 1, 1, "empty-show")));
        Recommend.Library.awaitWritesForTests();

        long syncedAt = System.currentTimeMillis();
        Recommend.Library.replaceFullSnapshot(context, "empty-show", List.of(), syncedAt);
        Recommend.Library.awaitWritesForTests();
        Recommend.Library.clearMemoryForTests();

        assertTrue(Recommend.Library.of(context, "empty-show").isEmpty());
        assertEquals(syncedAt, Recommend.Library.fullSnapshotSyncedAt(context, "empty-show"));
    }

    @Test public void emptyLocalScanClearsThePreviouslyCachedList() {
        Recommend.Library.put(context, "local", List.of(
                new Episode("file:///old.mp4", "Старое видео", "", 0, 0, 0, 0, "local")));
        Recommend.Library.awaitWritesForTests();

        Recommend.Library.put(context, "local", List.of());
        Recommend.Library.awaitWritesForTests();
        Recommend.Library.clearMemoryForTests();

        assertTrue(Recommend.Library.of(context, "local").isEmpty());
    }

    @Test public void interruptedReplacementRestoresCommittedBackup() throws Exception {
        String showId = "recovery-show";
        File base = EpisodeCacheStore.fileFor(context, showId);
        assertTrue(base.getParentFile().mkdirs() || base.getParentFile().isDirectory());
        File backup = new File(base.getPath() + ".bak");
        File temp = new File(base.getPath() + ".new");
        JSONArray oldEpisodes = new JSONArray().put(new JSONObject()
                .put("id", "old")
                .put("title", "Committed episode")
                .put("showId", showId));
        JSONObject oldSnapshot = new JSONObject()
                .put("schema", 1).put("showId", showId)
                .put("episodes", oldEpisodes).put("syncedAt", 1234L);
        JSONObject interruptedSnapshot = new JSONObject()
                .put("schema", 1).put("showId", showId)
                .put("episodes", new JSONArray().put(new JSONObject().put("id", "partial")))
                .put("syncedAt", 5678L);
        try (FileOutputStream output = new FileOutputStream(backup)) {
            output.write(oldSnapshot.toString().getBytes(StandardCharsets.UTF_8));
        }
        try (FileOutputStream output = new FileOutputStream(temp)) {
            output.write(interruptedSnapshot.toString().getBytes(StandardCharsets.UTF_8));
        }

        List<Episode> restored = Recommend.Library.of(context, showId);
        assertEquals(1, restored.size());
        assertEquals("Committed episode", restored.get(0).title);
        assertEquals(1234L, Recommend.Library.fullSnapshotSyncedAt(context, showId));
        assertTrue(base.exists());
        assertFalse(backup.exists());
        assertFalse(temp.exists());
    }

    @Test public void legacyCacheMigratesPerShowWithoutDroppingEpisodesAgeOrProgress() throws Exception {
        JSONArray legacyEpisodes = new JSONArray();
        for (int i = 1; i <= 67; i++) {
            legacyEpisodes.put(new JSONObject()
                    .put("id", "legacy-" + i)
                    .put("title", "Эпизод " + i)
                    .put("thumb", "legacy-poster-" + i)
                    .put("duration", 240)
                    .put("age", i == 2 ? 0 : (i == 67 ? 12 : 6))
                    .put("season", 1)
                    .put("episode", i)
                    .put("showId", "legacy-show"));
        }
        String oldValue = new JSONObject().put("legacy-show", legacyEpisodes).toString();
        Prefs.get(context).edit().putString("ep_cache", oldValue).putInt("ep_cache_schema", 1).commit();
        Prefs.saveProgress(context, "legacy-67", 91, 240, "legacy-show", "Эпизод 67", "legacy-poster-67", false, 12);

        List<Episode> migrated = Recommend.Library.of(context, "legacy-show");
        assertEquals(67, migrated.size());
        assertEquals(-1, migrated.get(1).age); // preserve the existing ambiguous-zero safety rule
        assertEquals(12, migrated.get(66).age);
        Recommend.Library.awaitWritesForTests();

        // Keep the original value untouched so migration can be retried or rolled back.
        assertEquals(oldValue, Prefs.get(context).getString("ep_cache", ""));
        Recommend.Library.clearMemoryForTests();
        List<Episode> fromNewStore = Recommend.Library.of(context, "legacy-show");
        assertEquals(67, fromNewStore.size());
        assertEquals(12, fromNewStore.get(66).age);
        assertEquals(91, Prefs.progressTime(context, "legacy-67"), 0.0);
        assertEquals(12, Prefs.continueWatching(context).get(0).age);
        assertEquals(67, Recommend.Library.all(context).size());
    }

    @Test public void absentOrDamagedLegacyCacheReturnsEmptyWithoutThrowing() {
        assertTrue(Recommend.Library.of(context, "missing-show").isEmpty());
        assertTrue(Recommend.Library.all(context).isEmpty());

        Recommend.Library.clearMemoryForTests();
        Prefs.get(context).edit().putString("ep_cache", "{broken-json").commit();
        assertTrue(Recommend.Library.of(context, "broken-show").isEmpty());
        assertTrue(Recommend.Library.all(context).isEmpty());
    }

    @Test public void damagedPerShowFileFallsBackToLegacySnapshot() throws Exception {
        JSONArray legacyEpisodes = new JSONArray()
                .put(new JSONObject().put("id", "fallback-1").put("title", "Серия 1").put("age", 6))
                .put(new JSONObject().put("id", "fallback-2").put("title", "Серия 2").put("age", 12));
        String oldValue = new JSONObject().put("fallback-show", legacyEpisodes).toString();
        Prefs.get(context).edit().putString("ep_cache", oldValue).putInt("ep_cache_schema", 2).commit();

        File file = EpisodeCacheStore.fileFor(context, "fallback-show");
        assertTrue(file.getParentFile().mkdirs() || file.getParentFile().isDirectory());
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write("{not-valid".getBytes(StandardCharsets.UTF_8));
        }

        List<Episode> fallback = Recommend.Library.of(context, "fallback-show");
        assertEquals(2, fallback.size());
        assertEquals(12, fallback.get(1).age);
        Recommend.Library.awaitWritesForTests();
        Recommend.Library.clearMemoryForTests();
        assertEquals(2, Recommend.Library.of(context, "fallback-show").size());
        assertEquals(oldValue, Prefs.get(context).getString("ep_cache", ""));
    }
}
