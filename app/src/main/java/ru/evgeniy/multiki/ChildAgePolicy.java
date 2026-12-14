package ru.evgeniy.multiki;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/** One age ceiling shared by every child-facing catalog and playback entry point. */
final class ChildAgePolicy {
    private ChildAgePolicy() {}

    static int maximumRating(String band) {
        if (AgeBand.A02.equals(band)) return 2;
        if (AgeBand.A34.equals(band)) return 4;
        if (AgeBand.A56.equals(band)) return 6;
        if (AgeBand.A712.equals(band)) return 12;
        return 4;
    }

    static boolean showVisibleToChild(ShowItem show, String childBand) {
        if (show == null) return false;
        if (isLocalOnly(show)) return true;
        if (!AgeBand.isAtMost(show.ageBand, childBand)) return false;
        return show.age <= 0 || show.age <= maximumRating(childBand);
    }

    static boolean showVisibleToChild(Context context, ShowItem show) {
        return context != null && showVisibleToChild(show, Prefs.childAgeBand(context));
    }

    static boolean showNeedsParentReview(Context context, ShowItem show) {
        return show != null && !showVisibleToChild(context, show);
    }

    static List<ShowItem> visibleShows(Context context, List<ShowItem> shows) {
        List<ShowItem> result = new ArrayList<>();
        if (context == null || shows == null) return result;
        String childBand = Prefs.childAgeBand(context);
        for (ShowItem show : shows) if (showVisibleToChild(show, childBand)) result.add(show);
        return result;
    }

    static boolean categoryAvailable(String categoryBand, String childBand) {
        return AgeBand.isAtMost(categoryBand, childBand);
    }

    private static boolean isLocalOnly(ShowItem show) {
        return "local".equals(show.type) || "free".equals(show.type)
                || "garden".equals(show.type) || "collection".equals(show.type);
    }
}
