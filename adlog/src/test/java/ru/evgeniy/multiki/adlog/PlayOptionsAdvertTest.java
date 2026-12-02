package ru.evgeniy.multiki.adlog;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.*;

public class PlayOptionsAdvertTest {

    @Test
    public void v1LiveShape_prerollAndMidroll() throws Exception {
        PlayOptionsAdvert a = PlayOptionsAdvert.parse(resource("play_options_advert_v1.json"));
        assertEquals("array_v1", a.schema);
        assertEquals("Крошки. Серия 3. Зелёные половинки", a.title);
        assertEquals(Integer.valueOf(0), a.pgRatingAge);
        assertNull(a.advertRuleId);
        assertEquals(2, a.breaks.size());
        AdBreakSlot pre = a.breaks.get(0);
        assertEquals("preroll1", pre.name);
        assertEquals(AdPosition.PREROLL, pre.position);
        assertEquals(0.0, pre.start, 0.01);
        assertTrue(pre.hosts.contains("playoptions.rutube.ru"));
        assertTrue(pre.hosts.contains("a.rutube.ru"));
        assertEquals(2, pre.urlTemplates.size());
        AdBreakSlot mid = a.breaks.get(1);
        assertEquals("midroll101", mid.name);
        assertEquals(AdPosition.MIDROLL, mid.position);
        assertEquals(160.0, mid.start, 0.01);
    }

    @Test
    public void v2ObjectShape() throws Exception {
        PlayOptionsAdvert a = PlayOptionsAdvert.parse(resource("play_options_advert_v2.json"));
        assertEquals("object_v2", a.schema);
        assertEquals("3057", a.advertRuleId);
        assertEquals(1, a.breaks.size());
        assertEquals(AdPosition.PREROLL, a.breaks.get(0).position);
        assertEquals(2, a.breaks.get(0).urlTemplates.size());
    }

    @Test
    public void emptyArrayFromEmbedLikeResponse() {
        PlayOptionsAdvert a = PlayOptionsAdvert.parse("{\"advert\":[]}");
        assertEquals("array_v1", a.schema);
        assertTrue(a.breaks.isEmpty());
    }

    @Test
    public void blockingRule() {
        PlayOptionsAdvert a = PlayOptionsAdvert.parse(
                "{\"detail\":{\"type\":\"blocking_rule\",\"name\":\"blocking_rule_15147119\"}}");
        assertTrue(a.blocked);
        assertEquals("blocking_rule_15147119", a.blockingRule);
    }

    private static String resource(String name) throws Exception {
        Path p = Path.of("src/test/resources", name);
        if (!Files.exists(p)) p = Path.of("adlog/src/test/resources", name);
        return Files.readString(p, StandardCharsets.UTF_8);
    }
}
