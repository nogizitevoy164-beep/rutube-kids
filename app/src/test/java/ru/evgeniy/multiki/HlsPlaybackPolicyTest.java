package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HlsPlaybackPolicyTest {
    @Test public void onlyRutubeEpisodeIdsCanUseTheOptionalRoute() {
        Episode episode = new Episode("0123456789abcdef0123456789abcdef", "Эпизод", "", 0, 0, 1, 1);
        assertTrue(HlsPlaybackPolicy.supportsRutubeHls(episode));
        assertFalse(HlsPlaybackPolicy.supportsRutubeHls(
                new Episode("https://example.com/video.m3u8", "", "", 0, 0, 0, 0)));
        assertFalse(HlsPlaybackPolicy.supportsRutubeHls(
                new Episode("0123456789abcdef0123456789abcdef", "", "", 0, 0, 0, 0, "local")));
    }

    @Test public void defaultCanBeSkippedForFallbackToOfficialPlayer() {
        Episode episode = new Episode("0123456789abcdef0123456789abcdef", "Эпизод", "", 0, 0, 1, 1);
        assertTrue(HlsPlaybackPolicy.shouldAutoLaunch(true, false, episode));
        assertFalse(HlsPlaybackPolicy.shouldAutoLaunch(false, false, episode));
        assertFalse(HlsPlaybackPolicy.shouldAutoLaunch(true, true, episode));
    }

    @Test public void officialFallbackIsAutomaticOnlyFromTheParentCatalog() {
        assertTrue(HlsPlaybackPolicy.shouldFallbackToOfficial(true));
        assertFalse(HlsPlaybackPolicy.shouldFallbackToOfficial(false));
    }
}
