package ru.evgeniy.multiki;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class RutubeHlsResolverTest {
    @Test public void acceptsSecureHlsCdnManifestFromPlaybackOptions() throws Exception {
        JSONObject options = new JSONObject("{\"video_balancer\":{\"m3u8\":\"https://bl.rutube.ru/playlist.m3u8?token=x\"}}");
        assertEquals("https://bl.rutube.ru/playlist.m3u8?token=x",
                RutubeHlsResolver.manifestUri(options).toString());
    }

    @Test public void rejectsHttpAndMissingManifests() throws Exception {
        assertInvalid("{\"video_balancer\":{\"m3u8\":\"http://cdn.example.net/playlist.m3u8\"}}");
        assertInvalid("{\"video_balancer\":{\"m3u8\":\"https://evil.example/playlist.m3u8\"}}");
        assertInvalid("{}");
    }

    private static void assertInvalid(String json) throws Exception {
        try {
            RutubeHlsResolver.manifestUri(new JSONObject(json));
            fail("Expected a missing or insecure HLS URL to be rejected");
        } catch (IllegalArgumentException expected) {
            // Expected: only HTTPS manifests are accepted.
        }
    }
}
