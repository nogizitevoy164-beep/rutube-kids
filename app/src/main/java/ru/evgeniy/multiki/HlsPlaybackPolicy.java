package ru.evgeniy.multiki;

/** Validates the Rutube episode IDs accepted by the experimental direct HLS route. */
final class HlsPlaybackPolicy {
    private HlsPlaybackPolicy() {}

    static boolean supportsDirectRutubeHls(Episode episode) {
        return episode != null
                && !episode.isLocal()
                && episode.id != null
                && episode.id.matches("(?i)[a-f0-9]{32}");
    }

    static boolean shouldAutoLaunch(boolean enabled, boolean skipDefault, Episode episode) {
        return enabled && !skipDefault && supportsDirectRutubeHls(episode);
    }
}
