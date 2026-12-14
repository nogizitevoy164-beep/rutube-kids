package ru.evgeniy.multiki;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FreeCatalogAgeFilterTest {
    @Test public void ageBandsHaveExpectedOrderAndAllowYoungerContent() {
        assertTrue(AgeBand.isAtMost(AgeBand.A02, AgeBand.A02));
        assertTrue(AgeBand.isAtMost(AgeBand.A02, AgeBand.A34));
        assertTrue(AgeBand.isAtMost(AgeBand.A34, AgeBand.A34));
        assertTrue(AgeBand.isAtMost(AgeBand.A56, AgeBand.A712));
        assertFalse(AgeBand.isAtMost(AgeBand.A56, AgeBand.A34));
        assertFalse(AgeBand.isAtMost(AgeBand.A712, AgeBand.A56));
        assertEquals(-1, AgeBand.order(null));
        assertEquals(-1, AgeBand.order("13+"));
    }

    @Test public void missingAndUnknownFilmAgeMetadataStaysUnknownAndIsHidden() throws Exception {
        FreeFilm missing = film("missing", null, "Llama", "Internet Archive", "без слов", 150, 2013);
        FreeFilm blank = film("blank", "", "Llama", "Internet Archive", "без слов", 150, 2013);
        FreeFilm unknown = film("unknown", "0+", "Llama", "Internet Archive", "без слов", 150, 2013);

        assertEquals("", missing.ageBand);
        assertEquals("", blank.ageBand);
        assertEquals("", unknown.ageBand);
        assertFalse(AgeBand.isAtMost(missing.ageBand, AgeBand.A34));
        assertTrue(FreeFilm.filterForCatalog(Arrays.asList(missing, blank, unknown),
                AgeBand.A712, "", "", "").isEmpty());
        assertTrue(FreeFilm.filterForCatalog(Collections.singletonList(validFilm(AgeBand.A02)),
                "unrecognized-child-band", "", "", "").isEmpty());
    }

    @Test public void filteredListCombinesAgeSourceTitleAndFormatCriteria() throws Exception {
        FreeFilm younger = film("younger", AgeBand.A02, "Llama mini", "Internet Archive", "без слов", 150, 2013);
        FreeFilm sameAge = film("same", AgeBand.A34, "Llama family", "Internet Archive", "русский", 240, 2014);
        FreeFilm older = film("older", AgeBand.A56, "Llama older", "Internet Archive", "без слов", 150, 2013);
        FreeFilm sixMinuteShort = film("short-film", AgeBand.A02, "Llama film", "Internet Archive", "без слов", 391, 2026);
        FreeFilm wrongSource = film("source", AgeBand.A02, "Llama other", "Other source", "без слов", 150, 2013);
        FreeFilm wrongTitle = film("title", AgeBand.A02, "Forest", "Internet Archive", "без слов", 150, 2013);
        FreeFilm wrongFormat = film("format", AgeBand.A02, "Llama long", "Internet Archive", "без слов", 2500, 2013);

        List<FreeFilm> visible = FreeFilm.filterForCatalog(
                Arrays.asList(younger, sameAge, older, sixMinuteShort, wrongSource, wrongTitle, wrongFormat),
                AgeBand.A34, "Internet Archive", "Llama", "short");

        assertEquals(3, visible.size());
        assertTrue(visible.contains(younger));
        assertTrue(visible.contains(sameAge));
        assertTrue("a 6:31 short is not a feature-length film", visible.contains(sixMinuteShort));
        assertFalse(visible.contains(older));
        assertFalse(visible.contains(wrongFormat));
    }

    @Test public void existingClassicAndSilentFormatFiltersStillWork() throws Exception {
        FreeFilm classicSilent = film("classic", AgeBand.A02, "Old Llama", "Internet Archive", "без слов", 300, 1939);
        FreeFilm modernSpoken = film("modern", AgeBand.A02, "New Llama", "Internet Archive", "русский", 300, 2013);
        List<FreeFilm> films = Arrays.asList(classicSilent, modernSpoken);

        assertEquals(Collections.singletonList(classicSilent), FreeFilm.filterForCatalog(
                films, AgeBand.A34, "", "", "classic"));
        assertEquals(Collections.singletonList(classicSilent), FreeFilm.filterForCatalog(
                films, AgeBand.A34, "", "", "silent"));
    }

    private static FreeFilm validFilm(String band) throws Exception {
        return film("valid", band, "Llama", "Internet Archive", "без слов", 150, 2013);
    }

    private static FreeFilm film(String id, String band, String title, String source,
                                 String language, int duration, int year) throws Exception {
        JSONObject json = new JSONObject()
                .put("id", id)
                .put("title", title)
                .put("source_name", source)
                .put("language", language)
                .put("duration_sec", duration)
                .put("year", year);
        if (band != null) json.put("age_band", band);
        return new FreeFilm(json);
    }
}
