package ru.evgeniy.multiki;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class FreeFilmLicensePolicyTest {
    @Test public void everyBundledDownloadHasAnExplicitSupportedLicenseAndSource() {
        for (FreeFilm film : FreeFilm.all(RuntimeEnvironment.getApplication())) {
            assertTrue("catalog entry must pass the runtime download gate: " + film.id,
                    FreeFilmLicensePolicy.canDownload(film));
        }
    }

    @Test public void rejectsUntrustedUrlsLicensesAndUnsafeFilenames() throws Exception {
        JSONObject json = fixture();
        json.put("download_url", "http://archive.org/download/sample/sample.mp4");
        assertFalse(FreeFilmLicensePolicy.canDownload(new FreeFilm(json)));

        json = fixture();
        json.put("download_url", "https://archive.org.evil.example/download/sample/sample.mp4");
        assertFalse(FreeFilmLicensePolicy.canDownload(new FreeFilm(json)));

        json = fixture();
        json.put("license", "Unknown license");
        assertFalse(FreeFilmLicensePolicy.canDownload(new FreeFilm(json)));

        json = fixture();
        json.put("filename", "../outside.mp4");
        assertFalse(FreeFilmLicensePolicy.canDownload(new FreeFilm(json)));

        json = fixture();
        json.put("attribution", "");
        assertFalse(FreeFilmLicensePolicy.canDownload(new FreeFilm(json)));
    }

    @Test public void downloadManagerIsNeverCalledForUnverifiedEntries() throws Exception {
        JSONObject json = fixture().put("download_url", "https://evil.example/movie.mp4");
        try {
            LegalDownloads.enqueue(RuntimeEnvironment.getApplication(), new FreeFilm(json));
            fail("Unverified entries must be rejected before DownloadManager is touched");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("Не подтверждены лицензия"));
        }
    }

    private static JSONObject fixture() throws Exception {
        return new JSONObject()
                .put("id", "sample")
                .put("title", "Sample")
                .put("year", 2020)
                .put("age_band", "3-4")
                .put("age_rating", 0)
                .put("language", "Русский")
                .put("duration_sec", 60)
                .put("license", "CC BY 4.0")
                .put("license_url", "https://creativecommons.org/licenses/by/4.0/")
                .put("licensor", "Example Studio")
                .put("source_name", "Internet Archive")
                .put("source_page", "https://archive.org/details/sample")
                .put("official_page", "https://example.org/sample")
                .put("download_url", "https://archive.org/download/sample/sample.mp4")
                .put("filename", "sample.mp4")
                .put("bytes", 5000)
                .put("attribution", "Example Studio, CC BY 4.0");
    }
}
