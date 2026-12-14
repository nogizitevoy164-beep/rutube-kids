package ru.evgeniy.multiki.adlog;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.*;

public class VastParserTest {

    @Test
    public void stolotoLiveVast_fieldsThatReallyExist() throws Exception {
        String xml = resource("vast_stoloto_kroshki.xml");
        assertEquals("f62d78aa43e414da9103285b8de40212e35b7f443dc1256a551d6d2303fff376", Sha256.ofUtf8(xml));
        VastFields f = VastParser.parse(xml);
        assertTrue(f.vastPresent);
        assertNull(f.parseError);
        assertEquals("93803", f.adId);
        assertEquals("Buzzoola VAST 3.0", f.adSystem);
        assertEquals("Столото // НГМ // Ноябрь - Декабрь // Pre-roll // 1", f.adTitle);
        assertNull("Advertiser в этом живом файле отсутствует", f.advertiser);
        assertEquals("00:00:12", f.duration);
        assertEquals(12.0, f.durationSeconds, 0.01);
        assertTrue("ClickThrough в файле пустой", f.clickThrough == null || f.clickThrough.isEmpty());
        assertEquals("VPAID", f.mediaApiFramework);
        assertTrue(f.erids.contains("2SDnjdbdEXn"));
        assertEquals(1, f.erids.size());
        // URL-ы рекламной фикстуры обезличены до example.invalid, поэтому
        // landing не должен ошибочно появляться из tracking/pixel ссылок.
        assertTrue(f.landingUrls.isEmpty());
        assertEquals("Столото", f.brandGuess);
        assertNull(f.creativeId);
    }

    @Test
    public void getIntentFixture_isLabeledSynthetic() throws Exception {
        String xml = resource("vast_getintent_fixture.xml");
        VastFields f = VastParser.parse(xml);
        assertEquals("GetIntent", f.adSystem);
        assertEquals("Px9", f.advertiser);
        assertEquals("c1", f.creativeId);
        assertEquals("https://vast-example.adhigh.net/click", f.clickThrough);
        assertTrue("в синтетическом фикстуре нет erid — как в ранее виденных ответах GetIntent", f.erids.isEmpty());
        assertNull("бренд из кода Px9 не угадывается", f.brandGuess);
        assertEquals("15.0", String.valueOf(f.durationSeconds));
    }

    @Test
    public void emptyXml() {
        VastFields f = VastParser.parse("  ");
        assertFalse(f.vastPresent);
        assertNotNull(f.parseError);
    }

    private static String resource(String name) throws Exception {
        Path p = Path.of("src/test/resources", name);
        if (!Files.exists(p)) p = Path.of("adlog/src/test/resources", name);
        return Files.readString(p, StandardCharsets.UTF_8)
                .replace("\r\n", "\n").replace('\r', '\n');
    }
}
