package ru.evgeniy.multiki;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Shared final gate for child-facing playback shortcuts and player recommendations. */
final class ChildPlaybackPolicy {
    private ChildPlaybackPolicy() {}

    static boolean allows(boolean parentBrowse, boolean local, boolean adsFreeOnly,
                          boolean whitelistConfigured, Set<String> allowedShows, String showId) {
        if (parentBrowse) return true;
        if (adsFreeOnly && !local) return false;
        return local || WhitelistPolicy.allowed(allowedShows, showId, whitelistConfigured);
    }

    static boolean canOpen(Context context, Episode episode, boolean parentBrowse) {
        if (context == null || episode == null) return false;
        boolean local = episode.isLocal() || "local".equals(episode.showId);
        return allows(parentBrowse, local, Prefs.adsFreeOnly(context),
                Prefs.whitelistConfigured(context), Prefs.allowedShows(context), episode.showId);
    }

    static List<Episode> filterRecommendations(Context context, List<Episode> episodes) {
        List<Episode> result = new ArrayList<>();
        if (context == null || episodes == null) return result;
        Catalog catalog = Catalog.load(context);
        for (Episode episode : episodes) {
            if (episode == null || !canOpen(context, episode, false)) continue;
            if (!episode.isLocal() && !"local".equals(episode.showId)) {
                ShowItem show = catalog.byId(episode.showId);
                if (show != null && !ChildAgePolicy.showVisibleToChild(context, show)) continue;
            }
            result.add(episode);
        }
        return result;
    }

    static int blockMessage(Context context, Episode episode) {
        if (context == null || episode == null) return 0;
        boolean local = episode.isLocal() || "local".equals(episode.showId);
        if (Prefs.adsFreeOnly(context) && !local) return R.string.ads_free_blocked;
        if (!local && !Prefs.isShowAllowed(context, episode.showId)) return R.string.whitelist_blocked;
        return 0;
    }
}
