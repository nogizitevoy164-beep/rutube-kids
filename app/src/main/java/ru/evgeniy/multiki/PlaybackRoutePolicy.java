package ru.evgeniy.multiki;

/** Chooses the documented RUTUBE player for platform video IDs. */
final class PlaybackRoutePolicy {
    private PlaybackRoutePolicy() {}

    static boolean shouldUseRutubeEmbed(Episode episode) {
        return episode != null
                && !episode.isLocal()
                && episode.id != null
                && episode.id.matches("(?i)[0-9a-f]{32}");
    }
}
