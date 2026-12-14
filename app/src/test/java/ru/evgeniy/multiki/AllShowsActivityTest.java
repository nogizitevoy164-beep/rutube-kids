package ru.evgeniy.multiki;

import android.content.Intent;
import android.widget.Button;
import android.widget.TextView;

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

    @Test public void frozenCardShowsAppAgeRecommendationAndNoUnverifiedZeroPlus() {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        Prefs.setChildAgeBand(context, AgeBand.A712);
        AllShowsActivity activity = Robolectric.buildActivity(AllShowsActivity.class).setup().get();
        activity.findViewById(R.id.category_family).performClick();
        ((android.widget.EditText) activity.findViewById(R.id.search_shows)).setText("Холодное сердце");

        RecyclerView grid = activity.findViewById(R.id.grid);
        RecyclerView.Adapter adapter = grid.getAdapter();
        assertEquals(1, adapter.getItemCount());
        RecyclerView.ViewHolder holder = adapter.onCreateViewHolder(grid, adapter.getItemViewType(0));
        adapter.onBindViewHolder(holder, 0);
        String label = ((TextView) holder.itemView.findViewById(R.id.name)).getText().toString();

        assertTrue(label.contains("Рекомендация: 7–12 лет"));
        assertTrue(!label.contains("0+"));
        assertTrue(activity.getString(R.string.frozen_external_notice).contains("не подтверждён"));
        activity.finish();
    }
}
