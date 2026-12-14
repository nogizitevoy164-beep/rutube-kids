package ru.evgeniy.multiki;

import android.content.Intent;
import android.widget.Button;

import androidx.recyclerview.widget.RecyclerView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class AllShowsActivityTest {
    @Before public void clearPreferences() {
        Prefs.get(org.robolectric.RuntimeEnvironment.getApplication()).edit().clear().commit();
    }

    @Test public void favoritesShortcutShowsOnlyCollectionItems() {
        AllShowsActivity activity = Robolectric.buildActivity(AllShowsActivity.class).setup().get();
        Catalog catalog = Catalog.load(activity);
        assertTrue(catalog.shows.size() > 1);
        ShowItem favorite = catalog.shows.get(0);
        Favorites.addByChild(activity, favorite.id, "show", favorite.title, favorite.poster, favorite.id);

        activity.findViewById(R.id.quick_favorites).performClick();

        RecyclerView grid = activity.findViewById(R.id.grid);
        assertEquals(1, grid.getAdapter().getItemCount());
        activity.finish();
    }

    @Test public void watchedShortcutShowsOnlyShowsWithACompletedEpisode() {
        AllShowsActivity activity = Robolectric.buildActivity(AllShowsActivity.class).setup().get();
        Catalog catalog = Catalog.load(activity);
        ShowItem watched = catalog.shows.get(0);
        Episode episode = new Episode("watched-episode", "Episode", "", 100, 0, 0, 1, watched.id);
        Recommend.Library.put(activity, watched.id, Collections.singletonList(episode));
        Prefs.markWatched(activity, episode.id);

        Button sort = activity.findViewById(R.id.sort_shows);
        sort.performClick();
        sort.performClick();
        sort.performClick();

        RecyclerView grid = activity.findViewById(R.id.grid);
        assertEquals(1, grid.getAdapter().getItemCount());
        assertEquals("Просмотренные", sort.getText().toString());
        activity.finish();
    }

    @Test public void continueShortcutOpensLatestSavedEpisodeInPlayer() {
        AllShowsActivity activity = Robolectric.buildActivity(AllShowsActivity.class).setup().get();
        Prefs.saveProgress(activity, "episode-id", 45, 100, "show-id", "Series 1", "", true, 0);

        activity.findViewById(R.id.quick_continue).performClick();

        Intent started = Shadows.shadowOf(activity).getNextStartedActivity();
        assertNotNull(started);
        assertEquals(PlayerActivity.class.getName(), started.getComponent().getClassName());
        assertEquals(0, started.getIntExtra("index", -1));
        activity.finish();
    }
}
