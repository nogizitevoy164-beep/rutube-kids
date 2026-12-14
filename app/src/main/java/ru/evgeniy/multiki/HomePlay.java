package ru.evgeniy.multiki;

import android.content.Context;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Главный экран ребёнка: большая карточка и до 4 героев. Полный список — «Ещё мультики». */
public final class HomePlay {
    public static final int MAX_TILES = 4;

    private HomePlay() {}

    public static List<ShowItem> tiles(Context c, Catalog catalog, Set<String> hidden) {
        List<ShowItem> out = new ArrayList<>();
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        boolean adsFree = Prefs.adsFreeOnly(c);
        if (!adsFree) {
            for (Favorites.Item it : Favorites.grown(c)) {
                ShowItem s = showOf(catalog, it);
                if (accept(c, s, hidden, seen, adsFree)) out.add(s);
                if (out.size() >= MAX_TILES) break;
            }
            if (out.size() < MAX_TILES) {
                for (Episode e : Prefs.continueWatching(c)) {
                    ShowItem s = e.showId == null ? null : catalog.byId(e.showId);
                    if (accept(c, s, hidden, seen, adsFree)) out.add(s);
                    if (out.size() >= MAX_TILES) break;
                }
            }
            if (out.size() < MAX_TILES) {
                for (ShowItem s : Recommend.sortForYou(c, catalog.shows)) {
                    if (accept(c, s, hidden, seen, adsFree)) out.add(s);
                    if (out.size() >= MAX_TILES) break;
                }
            }
        } else {
            out.add(Catalog.localTile());
            seen.add("local");
            out.add(Catalog.freeTile(c));
            seen.add("free");
        }
        return out;
    }

    public static boolean hasMore(Context c, Catalog catalog, Set<String> hidden, List<ShowItem> onHome) {
        if (Prefs.adsFreeOnly(c)) return false;
        int n = 0;
        for (ShowItem s : catalog.shows) {
            if (s == null || s.id == null) continue;
            if (hidden != null && hidden.contains(s.id)) continue;
            if (!Prefs.isShowAllowed(c, s.id)) continue;
            if (!ChildAgePolicy.showVisibleToChild(c, s)) continue;
            if ("local".equals(s.type) || "free".equals(s.type) || "garden".equals(s.type) || "collection".equals(s.type)) continue;
            n++;
            if (n > (onHome == null ? 0 : onHome.size())) return true;
        }
        return false;
    }

    public static Episode playTarget(Context c, Catalog catalog, Set<String> hidden) {
        boolean adsFree = Prefs.adsFreeOnly(c);
        for (Episode e : Prefs.continueWatching(c)) {
            if (adsFree && !(e.isLocal() || "local".equals(e.showId))) continue;
            if (!e.isLocal() && !"local".equals(e.showId) && !Prefs.isShowAllowed(c, e.showId)) continue;
            ShowItem show = catalog == null ? null : catalog.byId(e.showId);
            if (show != null && !ChildAgePolicy.showVisibleToChild(c, show)) continue;
            return e;
        }
        for (ShowItem s : tiles(c, catalog, hidden)) {
            if (s == null || "garden".equals(s.type)) continue;
            Episode e = nextEpisodeOf(c, s);
            if (e != null) return e;
        }
        return null;
    }

    /** First visible online show the child can open while its episode cache is still empty. */
    public static ShowItem firstBrowsableShow(List<ShowItem> tiles) {
        if (tiles == null) return null;
        for (ShowItem show : tiles) {
            if (show == null || show.id == null || show.id.trim().isEmpty()) continue;
            if (!"tv".equals(show.type) && !"channel".equals(show.type)) continue;
            if (show.rutubeId == null || show.rutubeId.trim().isEmpty()) continue;
            return show;
        }
        return null;
    }

    public static Episode nextEpisodeOf(Context c, ShowItem s) {
        if (s == null) return null;
        if ("local".equals(s.type) || "free".equals(s.type) || "garden".equals(s.type) || "collection".equals(s.type)) {
            return null;
        }
        if (!Prefs.isShowAllowed(c, s.id)) return null;
        if (!ChildAgePolicy.showVisibleToChild(c, s)) return null;
        for (Episode e : Prefs.continueWatching(c)) {
            if (s.id != null && s.id.equals(e.showId)) return e;
        }
        List<Episode> lib = Recommend.Library.of(c, s.id);
        for (Episode e : lib) if (!Prefs.isWatched(c, e.id)) return e;
        return lib.isEmpty() ? null : lib.get(0);
    }

    private static ShowItem showOf(Catalog catalog, Favorites.Item it) {
        if (it == null) return null;
        String sid = (it.showId != null && !it.showId.isEmpty()) ? it.showId : it.id;
        return catalog.byId(sid);
    }

    private static boolean accept(Context context, ShowItem s, Set<String> hidden,
                                  Set<String> seen, boolean adsFree) {
        if (s == null || s.id == null) return false;
        if (seen.contains(s.id)) return false;
        if (hidden != null && hidden.contains(s.id)) return false;
        if ("local".equals(s.type) || "free".equals(s.type) || "garden".equals(s.type) || "collection".equals(s.type)) {
            return false;
        }
        if (!ChildAgePolicy.showVisibleToChild(context, s)) return false;
        if (adsFree) return false;
        seen.add(s.id);
        return true;
    }
}
