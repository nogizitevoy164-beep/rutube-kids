package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HlsPlaybackPolicyTest {
    @Test public void acceptsRutubeVideoIds() {
        assertTrue(HlsPlaybackPolicy.supportsDirectRutubeHls(
                new Episode("0123456789abcdef0123456789abcdef", "Серия", "", 0, 0, 0, 0, "show")));
    }

    @Test public void rejectsLocalAndNonRutubeIds() {
        assertFalse(HlsPlaybackPolicy.supportsDirectRutubeHls(
                new Episode("content://local/video", "Локальное", "", 0, 0, 0, 0, "local")));
        assertFalse(HlsPlaybackPolicy.supportsDirectRutubeHls(
                new Episode("https://example.org/video.m3u8", "Ссылка", "", 0, 0, 0, 0, "show")));
        assertFalse(HlsPlaybackPolicy.supportsDirectRutubeHls(null));
    }

    @Test public void defaultModeOnlyRoutesSupportedEpisodesAndFallbackCanSkipIt() {
        Episode episode = new Episode("0123456789abcdef0123456789abcdef", "Серия", "", 0, 0, 0, 0, "show");
        assertTrue(HlsPlaybackPolicy.shouldAutoLaunch(true, false, episode));
        assertFalse(HlsPlaybackPolicy.shouldAutoLaunch(false, false, episode));
        assertFalse(HlsPlaybackPolicy.shouldAutoLaunch(true, true, episode));
        assertFalse(HlsPlaybackPolicy.shouldAutoLaunch(true, false,
                new Episode("content://local/video", "Локальное", "", 0, 0, 0, 0, "local")));
    }
}
