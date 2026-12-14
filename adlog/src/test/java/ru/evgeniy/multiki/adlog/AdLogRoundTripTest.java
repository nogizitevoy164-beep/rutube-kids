package ru.evgeniy.multiki.adlog;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipFile;

import static org.junit.Assert.*;

public class AdLogRoundTripTest {

    @Test
    public void controllerSavesVastFromResolvedAxurlAndExports() throws Exception {
        Path root = Files.createTempDirectory("adlog-test");
        AdLogStore store = new AdLogStore(root);
        String xml = normalizeLineEndings(Files.readString(
                Path.of("src/test/resources/vast_stoloto_kroshki.xml"), StandardCharsets.UTF_8));
        AtomicInteger fetches = new AtomicInteger();
        VastDownloader dl = url -> {
            fetches.incrementAndGet();
            return xml;
        };
        AdLogController c = new AdLogController(store, dl, Runnable::run);
        c.setShow(new ShowContext("kroshki", "Крошки", "ep3", "Крошки. Серия 3. Зелёные половинки",
                "134e7a3b000000000000000000000000", 0));

        c.onPlayerEvent("player:adRequest",
                "{\"aformat\":\"preroll\",\"e\":\"a_request\",\"axurl\":\"https://a.rutube.ru/api/v1/ad?pub_id=Rutube&ac_request_id=abc\",\"videoId\":\"134e7a3b000000000000000000000000\"}");
        c.onPlayerEvent("player:adStart",
                "{\"aformat\":\"preroll\",\"e\":\"a_start\",\"axurl\":\"https://a.rutube.ru/api/v1/ad?pub_id=Rutube&ac_request_id=abc\",\"videoId\":\"134e7a3b000000000000000000000000\"}");
        c.onPlayerEvent("player:adEnd",
                "{\"aformat\":\"preroll\",\"e\":\"a_end\"}");

        List<AdImpression> all = store.readAll();
        assertEquals(1, all.size());
        AdImpression im = all.get(0);
        assertEquals(AdPosition.PREROLL, im.position);
        assertEquals("Крошки", im.show.showTitle);
        assertEquals("preroll", im.aformat);
        assertEquals("2SDnjdbdEXn", String.join(",", im.erids));
        assertEquals("Столото", im.brand);
        assertNull(im.advertiser);
        assertEquals("00:00:12", im.duration);
        assertEquals("Buzzoola", im.platform);
        assertTrue(im.landingUrls.isEmpty());
        assertEquals("f62d78aa43e414da9103285b8de40212e35b7f443dc1256a551d6d2303fff376", im.vastSha256);
        assertTrue(im.completed);
        assertEquals(1, fetches.get());
        assertTrue(Files.exists(store.resolveVast(im)));

        Path exp = root.resolve("exports");
        AdLogExporter ex = new AdLogExporter(store);
        Path zip = ex.writeZip(exp.resolve("adlog.zip"));
        Path json = ex.writeJson(exp.resolve("adlog.json"));
        Path csv = ex.writeCsv(exp.resolve("adlog.csv"));
        assertTrue(Files.size(json) > 0);
        assertTrue(Files.readString(csv).startsWith(AdImpression.CSV_HEADER));
        try (ZipFile z = new ZipFile(zip.toFile())) {
            assertNotNull(z.getEntry("impressions.json"));
            assertNotNull(z.getEntry("impressions.csv"));
            assertTrue(z.stream().anyMatch(e -> e.getName().startsWith("vast/") && e.getName().endsWith(".xml")));
        }

        FasReportBuilder fas = new FasReportBuilder();
        String md = fas.markdown(all);
        assertTrue(md.contains("ст. 27 ч. 1 п. 1"));
        assertTrue(md.contains("ст. 6"));
        assertTrue(md.contains("ст. 5"));
        assertTrue(md.contains("ст. 14 ч. 7"));
        assertTrue(md.contains("[ФИО]"));
        assertTrue(md.contains("ничего не отправлено") || md.contains("Никуда не отправляет")
                || md.contains("не отправлено"));
        assertTrue(md.contains("2SDnjdbdEXn"));
        Path docx = fas.writeDocx(exp.resolve("ЖАЛОБА_ФАС_черновик.docx"), all);
        assertTrue(Files.size(docx) > 100);
        // OOXML zip signature
        byte[] head = Files.readAllBytes(docx);
        assertEquals('P', head[0]);
        assertEquals('K', head[1]);
    }

    @Test
    public void unresolvedTemplateIsNotFetched() throws Exception {
        Path root = Files.createTempDirectory("adlog-nomacro");
        AdLogStore store = new AdLogStore(root);
        AtomicInteger fetches = new AtomicInteger();
        VastDownloader dl = url -> { fetches.incrementAndGet(); return "<VAST/>"; };
        AdLogController c = new AdLogController(store, dl, Runnable::run);
        c.onPlayerEvent("player:adStart",
                "{\"aformat\":\"preroll\",\"axurl\":\"https://a.rutube.ru/api/v1/ad?ac_request_id={{ac_request_id}}\"}");
        c.onPlayerEvent("player:adEnd", "{\"aformat\":\"preroll\"}");
        assertEquals(0, fetches.get());
        AdImpression im = store.readAll().get(0);
        assertNotNull(im.fetchError);
        assertTrue(im.fetchError.contains("макрос"));
        assertNull(im.vastFileName);
    }

    @Test
    public void playOptionsSlotsAreLoggedSeparately() throws Exception {
        Path root = Files.createTempDirectory("adlog-slots");
        AdLogStore store = new AdLogStore(root);
        AdLogController c = new AdLogController(store, url -> { fail("нельзя качать шаблоны play/options"); return null; }, Runnable::run);
        String json = Files.readString(Path.of("src/test/resources/play_options_advert_v1.json"), StandardCharsets.UTF_8);
        c.onPlayOptionsJson("134e7a3b", json);
        assertTrue(Files.exists(store.slotsFile()));
        String line = Files.readString(store.slotsFile());
        assertTrue(line.contains("midroll"));
        assertTrue(line.contains("preroll"));
        assertTrue(store.readAll().isEmpty());
    }

    private static String normalizeLineEndings(String value) {
        return value.replace("\r\n", "\n").replace('\r', '\n');
    }
}
