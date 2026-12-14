package ru.evgeniy.multiki;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.bumptech.glide.load.Key;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class ImageLoaderCacheTest {
    @Test public void glideDiskCacheHasBoundedSixtyFourMebibytes() {
        assertEquals(64L * 1024 * 1024, MultikiGlideModule.DISK_CACHE_BYTES);
    }

    @Test public void headersAndGlideCacheKeysMatchTheirImageSource() {
        String url = "https://example.test/poster.jpg";
        Key first = ImageLoader.glideUrl(url);
        Key sameRequest = ImageLoader.glideUrl(url);
        assertEquals(diskKey(first), diskKey(sameRequest));
        assertNotEquals("header-aware key must differ from a bare URL key",
                diskKey(new com.bumptech.glide.load.model.GlideUrl(url)), diskKey(first));

        Map<String, String> rutube = ImageLoader.glideUrl("https://pic.rtbcdn.ru/poster.jpg").getHeaders();
        assertEquals(RutubeApi.UA, rutube.get("User-Agent"));
        assertEquals("https://rutube.ru/", rutube.get("Referer"));

        Map<String, String> external = ImageLoader.glideUrl("https://video.blender.org/poster.jpg").getHeaders();
        assertEquals(RutubeApi.UA, external.get("User-Agent"));
        assertFalse("external hosts must not receive RUTUBE's referer", external.containsKey("Referer"));
    }

    private static String diskKey(Key key) {
        java.security.MessageDigest digest;
        try {
            digest = java.security.MessageDigest.getInstance("SHA-256");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
        key.updateDiskCacheKey(digest);
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) result.append(String.format("%02x", value));
        return result.toString();
    }
}
