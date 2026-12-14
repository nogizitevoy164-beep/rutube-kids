package ru.evgeniy.multiki;

import java.util.List;

/** Restores the exact episode after Android recreates a player task. */
final class PlaybackStatePolicy {
    private PlaybackStatePolicy() {}

    static Episode episodeAt(List<Episode> episodes, int index) {
        return episodes == null || index < 0 || index >= episodes.size() ? null : episodes.get(index);
    }

    static boolean contains(List<Episode> episodes, String episodeId) {
        if (episodes == null || episodeId == null || episodeId.isEmpty()) return false;
        for (Episode episode : episodes) {
            if (episode != null && episodeId.equals(episode.id)) return true;
        }
        return false;
    }

    static int resolveIndex(List<Episode> episodes, Episode savedEpisode,
                            int savedIndex, int launchIndex) {
        if (episodes == null || episodes.isEmpty()) return 0;
        if (savedEpisode != null && savedEpisode.id != null) {
            for (int i = 0; i < episodes.size(); i++) {
                Episode episode = episodes.get(i);
                if (episode != null && savedEpisode.id.equals(episode.id)) return i;
            }
        }
        if (savedIndex >= 0 && savedIndex < episodes.size()) return savedIndex;
        if (launchIndex >= 0 && launchIndex < episodes.size()) return launchIndex;
        return 0;
    }
}
