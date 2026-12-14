package ru.evgeniy.multiki;

import android.app.Activity;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Контракт экрана бесплатного каталога: фильтры и легальные карточки не исчезают при рефакторинге. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class FreeCatalogLayoutTest {
    @Test public void exposesCompactFormatFilters() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        a.setContentView(R.layout.activity_free);
        assertNotNull(a.findViewById(R.id.format_group));
        assertNotNull(a.findViewById(R.id.format_all));
        assertNotNull(a.findViewById(R.id.format_short));
        assertNotNull(a.findViewById(R.id.format_classic));
        assertNotNull(a.findViewById(R.id.format_silent));
        assertNotNull(a.findViewById(R.id.free_search));
        assertTrue(a.findViewById(R.id.format_all).getMinimumWidth() == 0);
        a.finish();
    }

    @Test public void legalCatalogHasPlayableAttributedEntries() {
        java.util.List<FreeFilm> films = FreeFilm.all(RuntimeEnvironment.getApplication());
        assertFalse(films.isEmpty());
        for (FreeFilm f : films) {
            assertFalse(f.id.trim().isEmpty());
            assertFalse(f.title.trim().isEmpty());
            assertFalse(f.license.trim().isEmpty());
            assertFalse(f.sourcePage.trim().isEmpty());
            assertFalse(f.downloadUrl.trim().isEmpty());
            assertTrue(f.durationSec > 0);
            assertTrue("every free film poster should load from the offline asset bundle: " + f.id,
                    f.poster.startsWith("file:///android_asset/covers/free/"));
            assertFalse("poster attribution should remain available in the details panel: " + f.id,
                    f.posterAttribution.trim().isEmpty());
            String assetPath = f.poster.substring("file:///android_asset/".length());
            try (java.io.InputStream in = RuntimeEnvironment.getApplication().getAssets().open(assetPath)) {
                assertTrue("poster asset should not be empty: " + f.id, in.read() >= 0);
            } catch (java.io.IOException e) {
                throw new AssertionError("missing offline poster for " + f.id + ": " + assetPath, e);
            }
        }
    }

    @Test public void freeCardKeepsActionBesidePoster() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        a.setContentView(R.layout.item_free);
        LinearLayout row = (LinearLayout) a.findViewById(R.id.poster).getParent();
        assertEquals(LinearLayout.HORIZONTAL, row.getOrientation());
        assertNotNull(a.findViewById(R.id.btn_download));
        assertNotNull(a.findViewById(R.id.age_rating));
        assertTrue("poster should use a wide landscape thumbnail", a.findViewById(R.id.poster)
                .getLayoutParams().width > a.findViewById(R.id.poster).getLayoutParams().height);
        assertTrue(a.findViewById(R.id.btn_download).getLayoutParams().height > 0);
        assertNotNull(a.findViewById(R.id.download_status));
        assertNotNull(a.findViewById(R.id.download_progress));
        assertEquals("О фильме и лицензии →", ((android.widget.TextView)
                a.findViewById(R.id.details)).getText().toString());
        assertTrue(a.findViewById(R.id.download_status).getVisibility() == android.view.View.GONE);
        assertTrue(a.findViewById(R.id.download_progress).getVisibility() == android.view.View.GONE);
        a.finish();
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    public void landscapeKeepsSameWikimediaFilterLabelAndDetailsAction() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        a.setContentView(R.layout.activity_free);
        assertEquals(a.getString(R.string.free_source_wikimedia),
                ((com.google.android.material.button.MaterialButton)
                        a.findViewById(R.id.source_commons)).getText().toString());
        a.setContentView(R.layout.item_free);
        assertEquals("О фильме и лицензии →", ((android.widget.TextView)
                a.findViewById(R.id.details)).getText().toString());
        a.finish();
    }

    @Test public void downloadScreenKeepsSearchAndClearRecoveryPath() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        a.setContentView(R.layout.activity_free);
        assertNotNull(a.findViewById(R.id.free_search));
        assertNotNull(a.findViewById(R.id.empty_sources));
        assertNotNull(a.findViewById(R.id.btn_show_all_sources));
        assertNotNull(a.findViewById(R.id.empty_message));
        assertEquals("Сбросить фильтры", ((android.widget.Button)
                a.findViewById(R.id.btn_show_all_sources)).getText().toString());
        assertNotNull(a.findViewById(R.id.source_blender));
        assertEquals("Все", ((com.google.android.material.button.MaterialButton)
                a.findViewById(R.id.source_all)).getText().toString());
        assertEquals("Викимедиа", ((com.google.android.material.button.MaterialButton)
                a.findViewById(R.id.source_commons)).getText().toString());
        assertTrue("intro should be a concise summary; details belong in the explanation dialog",
                FreeFilm.intro(RuntimeEnvironment.getApplication()).length() < 100);
        a.finish();
    }

    @Test public void exactAgeRatingsHaveUnambiguousLabels() {
        assertEquals("0+", FreeCatalogActivity.ratingLabel(0));
        assertEquals("6+", FreeCatalogActivity.ratingLabel(6));
        assertEquals("12+", FreeCatalogActivity.ratingLabel(12));
        assertEquals("не подтверждена", FreeCatalogActivity.ratingLabel(-1));
        assertEquals("16+", FreeCatalogActivity.ratingLabel(16));
        assertEquals("18+", FreeCatalogActivity.ratingLabel(18));
    }

    @Test public void wingItIsAFullLicensedFilmForOlderChildrenAndNeedsParentReview() {
        FreeFilm wing = null;
        for (FreeFilm film : FreeFilm.all(RuntimeEnvironment.getApplication())) {
            if ("wing_it".equals(film.id)) wing = film;
        }
        assertNotNull("catalog should include the complete WING IT! short", wing);
        assertEquals("7-12", wing.ageBand);
        assertEquals(238, wing.durationSec);
        assertEquals(23049214L, wing.bytes);
        assertEquals("CC BY 4.0", wing.license);
        assertTrue(wing.sourcePage.contains("video.blender.org/w/"));
        assertTrue(wing.downloadUrl.endsWith("-480.mp4"));
        assertEquals(-1, wing.ageRating);
        assertTrue(EpisodeSafety.requiresParentReview(wing.toEpisode()));
        Episode localCopy = wing.toPlaybackEpisode("file:///movies/wing-it.mp4");
        assertEquals(-1, localCopy.age);
        assertTrue(EpisodeSafety.requiresParentReview(localCopy));

        java.util.List<FreeFilm> older = FreeFilm.filterForCatalog(
                FreeFilm.all(RuntimeEnvironment.getApplication()), "7-12", "Blender Video", "wing", "short");
        assertEquals(1, older.size());
        assertEquals("wing_it", older.get(0).id);
    }

    @Test public void blenderVideoAddsOnlyFullLicensedShortsWithHonestAgeNotices() {
        java.util.List<FreeFilm> films = FreeFilm.all(RuntimeEnvironment.getApplication());
        FreeFilm dailyDweebs = findFilm(films, "daily_dweebs");
        FreeFilm glassHalf = findFilm(films, "glass_half");

        assertNotNull("the complete Daily Dweebs short should be listed", dailyDweebs);
        assertNotNull("the complete Glass Half short should be listed", glassHalf);
        assertEquals(60, dailyDweebs.durationSec);
        assertEquals(193, glassHalf.durationSec);
        assertTrue(dailyDweebs.sourcePage.contains("video.blender.org/w/"));
        assertTrue(glassHalf.sourcePage.contains("video.blender.org/w/"));
        assertTrue(dailyDweebs.hasOfficialOnlineStream());
        assertTrue(glassHalf.hasOfficialOnlineStream());
        assertTrue(dailyDweebs.downloadUrl.endsWith("-480.mp4"));
        assertTrue(glassHalf.downloadUrl.endsWith("-480.mp4"));
        assertEquals("CC BY 3.0", glassHalf.license);
        assertEquals(-1, dailyDweebs.ageRating);
        assertEquals(-1, glassHalf.ageRating);
        assertTrue(EpisodeSafety.requiresParentReview(dailyDweebs.toEpisode()));
        assertTrue(EpisodeSafety.requiresParentReview(glassHalf.toEpisode()));

        java.util.List<FreeFilm> young = FreeFilm.filterForCatalog(films,
                "3-4", "Blender Video", "daily dweebs", "short");
        assertEquals(1, young.size());
        assertEquals("daily_dweebs", young.get(0).id);
        java.util.List<FreeFilm> older = FreeFilm.filterForCatalog(films,
                "5-6", "Blender Video", "glass half", "short");
        assertEquals(1, older.size());
        assertEquals("glass_half", older.get(0).id);
    }

    private static FreeFilm findFilm(java.util.List<FreeFilm> films, String id) {
        for (FreeFilm film : films) if (id.equals(film.id)) return film;
        return null;
    }
}
