package ru.evgeniy.multiki;

import java.util.List;
import java.util.Set;

/** Behaviour for the two history shortcuts in the child catalogue. */
final class AllShowsFilterPolicy {
    static final int FAVORITES = 2;
    static final int WATCHED = 3;

    private AllShowsFilterPolicy() {}

    static boolean includeByHistoryMode(int mode, boolean favorite, boolean watched) {
        if (mode == FAVORITES) return favorite;
        if (mode == WATCHED) return watched;
        return true;
    }

    /** Input is ordered newest progress first; return the first episode this child may resume. */
    static Episode firstResumable(List<Episode> episodes, Set<String> allowedShows, boolean adsFreeOnly) {
        return firstResumable(episodes, allowedShows, WhitelistPolicy.configured(allowedShows), adsFreeOnly);
    }

    static Episode firstResumable(List<Episode> episodes, Set<String> allowedShows,
                                  boolean whitelistConfigured, boolean adsFreeOnly) {
        if (episodes == null) return null;
        for (Episode episode : episodes) {
            if (episode == null || episode.id == null || episode.id.isEmpty()) continue;
            boolean local = episode.isLocal() || "local".equals(episode.showId);
            if (adsFreeOnly && !local) continue;
            if (!local && whitelistConfigured
                    && (allowedShows == null || episode.showId == null
                    || !allowedShows.contains(episode.showId))) continue;
            return episode;
        }
        return null;
    }
}
