package ru.evgeniy.multiki;

/** Limits the optional HLS route to RUTUBE episode IDs; local and arbitrary URLs stay separate. */
final class HlsPlaybackPolicy {
    private HlsPlaybackPolicy() {}

    static boolean supportsRutubeHls(Episode episode) {
        return episode != null
                && !episode.isLocal()
                && episode.id != null
                && episode.id.matches("(?i)[a-f0-9]{32}");
    }

    static boolean shouldAutoLaunch(boolean enabled, boolean skipDefault, Episode episode) {
        return enabled && !skipDefault && supportsRutubeHls(episode);
    }

    /** Child playback must never silently switch to a player that may show ads. */
    static boolean shouldFallbackToOfficial(boolean parentBrowse) {
        return parentBrowse;
    }
}
