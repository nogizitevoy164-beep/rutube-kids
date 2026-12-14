package ru.evgeniy.multiki;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Set;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class CatalogProbePolicyTest {
    private RutubeApi.Page page(int raw, boolean next, boolean valid, boolean complete) {
        return new RutubeApi.Page(Collections.emptyList(), next, 1, raw, 0, "test", valid, complete);
    }

    @Test public void onlyConfidentResponsesUpdateAvailability() {
        assertNull(CatalogProbePolicy.cacheVideoCount(page(0, false, false, false)));
        assertNull(CatalogProbePolicy.cacheVideoCount(page(0, true, true, false)));
        assertNull(CatalogProbePolicy.cacheVideoCount(page(0, false, true, false)));
        assertEquals(Integer.valueOf(0), CatalogProbePolicy.cacheVideoCount(page(0, false, true, true)));
        assertEquals(Integer.valueOf(4), CatalogProbePolicy.cacheVideoCount(page(4, true, true, false)));
        assertNull(CatalogProbePolicy.cacheVideoCount(page(4, false, false, true)));
    }

    @Test public void parserDistinguishesEmptyResultsFromChangedApiSchema() throws Exception {
        RutubeApi.Page missingResults = RutubeApi.parseVideoPage(new JSONObject().put("count", 0),
                1, null, null, "test");
        RutubeApi.Page malformedResults = RutubeApi.parseVideoPage(new JSONObject().put("results", "[]"),
                1, null, null, "test");
        RutubeApi.Page emptyWithMore = RutubeApi.parseVideoPage(new JSONObject()
                        .put("results", new org.json.JSONArray()).put("has_next", true),
                1, null, null, "test");
        RutubeApi.Page completedEmpty = RutubeApi.parseVideoPage(new JSONObject()
                        .put("results", new org.json.JSONArray()).put("has_next", false),
                1, null, null, "test");

        assertNull(CatalogProbePolicy.cacheVideoCount(missingResults));
        assertNull(CatalogProbePolicy.cacheVideoCount(malformedResults));
        assertNull(CatalogProbePolicy.cacheVideoCount(emptyWithMore));
        assertEquals(Integer.valueOf(0), CatalogProbePolicy.cacheVideoCount(completedEmpty));
    }

    @Test public void priorUnverifiedNegativeProbesAreIgnored() throws Exception {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit().clear().putString("empty_probe",
                new JSONObject().put("bad-old-channel", new JSONObject()
                        .put("n", 0).put("t", System.currentTimeMillis())).toString()).commit();

        assertFalse(Prefs.knownEmptyShows(context).contains("bad-old-channel"));
        assertNull(Prefs.cachedHasVideos(context, "bad-old-channel"));

        Prefs.setHasVideos(context, "verified-empty", 0);
        Set<String> empty = Prefs.knownEmptyShows(context);
        assertTrue(empty.contains("verified-empty"));
        assertFalse(empty.contains("bad-old-channel"));
    }

    @Test public void catalogProbeFreshRequiresEveryShowToHaveFreshAvailability() throws Exception {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit().clear().commit();
        ShowItem first = new ShowItem("first", "Первый", "channel", "", "", "", 0,
                true, "", "");
        ShowItem second = new ShowItem("second", "Второй", "channel", "", "", "", 0,
                true, "", "");
        java.util.List<ShowItem> catalog = Arrays.asList(first, second);

        assertFalse(Prefs.catalogProbeFresh(context, catalog));
        Prefs.setHasVideos(context, first.id, 3);
        assertFalse(Prefs.catalogProbeFresh(context, catalog));
        assertEquals(Collections.singletonList(second),
                Prefs.catalogShowsNeedingProbe(context, catalog, false));
        Prefs.setHasVideos(context, second.id, 0);
        assertTrue(Prefs.catalogProbeFresh(context, catalog));
        assertTrue(Prefs.catalogShowsNeedingProbe(context, catalog, false).isEmpty());
        assertEquals(2, Prefs.catalogShowsNeedingProbe(context, catalog, true).size());

        Prefs.get(context).edit().putString("empty_probe_v2", new JSONObject()
                .put(first.id, new JSONObject().put("n", 3)
                        .put("t", System.currentTimeMillis() - 7L * 60 * 60 * 1000))
                .put(second.id, new JSONObject().put("n", 0)
                        .put("t", System.currentTimeMillis())).toString()).commit();
        assertFalse(Prefs.catalogProbeFresh(context, catalog));
        assertEquals(Collections.singletonList(first),
                Prefs.catalogShowsNeedingProbe(context, catalog, false));
    }
}
