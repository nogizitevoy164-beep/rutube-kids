package ru.evgeniy.multiki;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class RecommendRankingTest {
    private android.content.Context context;

    @Before public void clearPreferences() {
        context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit().clear().commit();
    }

    @Test public void recalculationIsStableUntilAReactionChanges() {
        List<ShowItem> shows = new ArrayList<>();
        for (String id : Arrays.asList("one", "two", "three", "four", "five", "six")) {
            shows.add(new ShowItem(id, id, "channel", id, id, "", 0, true, "", "", AgeBand.A34));
        }
        List<String> first = ids(Recommend.sortForYou(context, shows));
        assertEquals(first, ids(Recommend.sortForYou(context, shows)));

        for (int i = 0; i < 30; i++) Recommend.like(context, "six");
        List<String> afterLike = ids(Recommend.sortForYou(context, shows));
        assertTrue("strong positive feedback should affect ranking", afterLike.indexOf("six") < first.indexOf("six"));
        assertEquals(afterLike, ids(Recommend.sortForYou(context, shows)));
    }

    private static List<String> ids(List<ShowItem> shows) {
        List<String> ids = new ArrayList<>();
        for (ShowItem show : shows) ids.add(show.id);
        return ids;
    }
}
