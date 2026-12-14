package ru.evgeniy.multiki;

import android.content.Context;
import android.content.Intent;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.RobolectricTestRunner;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class ParentCatalogTopicsTest {
    @Before public void clearState() {
        Prefs.get(RuntimeEnvironment.getApplication()).edit().clear().commit();
    }

    @Test public void parentOffersOnlyCatalogTopicsWithVerifiedVideos() {
        Context context = RuntimeEnvironment.getApplication();
        ShowItem colors = show("colors-show", "colors,count");
        ShowItem letters = show("letters-show", "letters");
        Catalog catalog = new Catalog(6, Arrays.asList(colors, letters));
        Prefs.setHasVideos(context, colors.id, 4);
        Prefs.setHasVideos(context, letters.id, 7);

        assertTrue("a raw API count alone is not a verified playable episode",
                ParentCatalogActivity.availableLearningTopics(
                        context, catalog, Collections.emptySet(), "3-4").isEmpty());
        Recommend.Library.put(context, colors.id, Collections.singletonList(
                new Episode("colors-episode", "Colors", "", 60, 0, 1, 1, colors.id)));

        List<ShowItem> topics = ParentCatalogActivity.availableLearningTopics(
                context, catalog, Collections.emptySet(), "3-4");

        assertEquals(Arrays.asList("col_colors", "col_count"), ids(topics));
        assertFalse("an empty or unconfigured traffic topic must not be offered",
                ids(topics).contains("col_pdd") || ids(topics).contains("col_traffic"));
    }

    @Test public void emptyPddCollectionKeepsItsAvailabilityExplanation() {
        Context context = RuntimeEnvironment.getApplication();
        Catalog catalog = Catalog.load(context);
        assertTrue("PDD should not be inferred without catalog-tagged videos",
                catalog.byTopic("pdd").isEmpty() && catalog.byTopic("traffic").isEmpty());

        Intent intent = new Intent(context, CollectionsActivity.class)
                .putExtra(CollectionsActivity.EXTRA_TOPIC, "pdd");
        CollectionsActivity activity = Robolectric.buildActivity(CollectionsActivity.class, intent)
                .setup().get();

        TextView empty = activity.findViewById(R.id.empty);
        assertEquals(android.view.View.VISIBLE, empty.getVisibility());
        assertEquals(activity.getString(R.string.collection_pdd_empty), empty.getText().toString());
        assertEquals(0, ((androidx.recyclerview.widget.RecyclerView)
                activity.findViewById(R.id.list)).getAdapter().getItemCount());
        activity.finish();
    }

    private static ShowItem show(String id, String topics) {
        return new ShowItem(id, id, "tv", id, id, "", 0, true, "", "", "3-4", false, topics);
    }

    private static List<String> ids(List<ShowItem> items) {
        java.util.ArrayList<String> ids = new java.util.ArrayList<>();
        for (ShowItem item : items) ids.add(item.id);
        return ids;
    }
}
