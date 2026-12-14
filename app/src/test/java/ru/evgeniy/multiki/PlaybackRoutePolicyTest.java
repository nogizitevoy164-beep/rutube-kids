package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlaybackRoutePolicyTest {
    @Test public void rutubeVideoIdsUseTheOfficialEmbedPlayer() {
        assertTrue(PlaybackRoutePolicy.shouldUseRutubeEmbed(new Episode(
                "0123456789abcdef0123456789abcdef", "Серия", "", 0, 0, 0, 0, "show")));
    }

    @Test public void localAndLicensedHttpVideosStayInMedia3() {
        assertFalse(PlaybackRoutePolicy.shouldUseRutubeEmbed(new Episode(
                "content://media/1", "Локальное", "", 0, 0, 0, 0, "local")));
        assertFalse(PlaybackRoutePolicy.shouldUseRutubeEmbed(new Episode(
                "https://video.blender.org/videos/watch/123", "Свободное видео", "", 0, 0, 0, 0, "local")));
        assertFalse(PlaybackRoutePolicy.shouldUseRutubeEmbed(null));
    }
}
