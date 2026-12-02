package ru.evgeniy.multiki;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Избранное одного детского профиля.
 * Ребёнок сам «сажает» мульт (grown). Автоподсказки из оценок и досмотров
 * живут как бутоны, пока ребёнок не подтвердит их тапом.
 */
public class Favorites {
    public static final String LEAF = "leaf";
    public static final String APPLE = "apple";
    public static final String WINDOW = "window";
    public static final String BUD = "bud";
    public static final String GROWN = "grown";
    public static final int MAX_GROWN = TreeLayout.MAX_GROWN;

    public static class Item {
        public String id;
        public String kind;   // show | episode
        public String title;
        public String thumb;
        public String showId;
        public String shape;  // leaf, apple, window
        public String status; // bud, grown
        public String source; // child, auto
        public long addedAt;

        public Episode asEpisode() {
            return new Episode(id, title == null ? "" : title, thumb == null ? "" : thumb,
                    0, 0, 0, 0, showId == null ? "" : showId);
        }
    }

    public static List<Item> all(Context c) {
        List<Item> out = new ArrayList<>();
        JSONObject root = Prefs.favoritesJson(c);
        JSONArray a = root.optJSONArray("items");
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Item it = fromJson(o);
            if (it.id != null && !it.id.isEmpty()) out.add(it);
        }
        return out;
    }

    public static List<Item> grown(Context c) {
        List<Item> out = new ArrayList<>();
        for (Item it : all(c)) if (GROWN.equals(it.status)) out.add(it);
        return out;
    }

    public static List<Item> buds(Context c) {
        List<Item> out = new ArrayList<>();
        for (Item it : all(c)) if (BUD.equals(it.status)) out.add(it);
        return out;
    }

    public static boolean contains(Context c, String id) {
        if (id == null) return false;
        for (Item it : all(c)) if (id.equals(it.id)) return true;
        return false;
    }

    public static boolean isGrown(Context c, String id) {
        if (id == null) return false;
        for (Item it : all(c)) if (id.equals(it.id) && GROWN.equals(it.status)) return true;
        return false;
    }

    public static Item addByChild(Context c, String id, String kind, String title, String thumb, String showId) {
        List<Item> list = all(c);
        Item it = addToList(list, id, kind, title, thumb, showId);
        if (it != null) save(c, list);
        return it;
    }

    /** Чистая логика посадки: без Context, для тестов. null если id пустой или сад полон. */
    public static Item addToList(List<Item> list, String id, String kind, String title, String thumb, String showId) {
        if (id == null || id.isEmpty() || list == null) return null;
        for (Item it : list) {
            if (id.equals(it.id)) {
                it.status = GROWN;
                it.source = "child";
                if (title != null && !title.isEmpty()) it.title = title;
                if (thumb != null && !thumb.isEmpty()) it.thumb = thumb;
                return it;
            }
        }
        if (grownCount(list) >= MAX_GROWN) return null;
        Item it = new Item();
        it.id = id;
        it.kind = kind == null ? "show" : kind;
        it.title = title == null ? "" : title;
        it.thumb = thumb == null ? "" : thumb;
        it.showId = showId == null ? "" : showId;
        it.shape = nextShape(list);
        it.status = GROWN;
        it.source = "child";
        it.addedAt = System.currentTimeMillis();
        list.add(it);
        return it;
    }

    public static boolean confirmBud(Context c, String id) {
        List<Item> list = all(c);
        boolean ok = confirmInList(list, id);
        if (ok) save(c, list);
        return ok;
    }

    public static boolean confirmInList(List<Item> list, String id) {
        if (id == null || list == null) return false;
        int grown = grownCount(list);
        for (Item it : list) {
            if (id.equals(it.id) && BUD.equals(it.status)) {
                if (grown >= MAX_GROWN) return false;
                it.status = GROWN;
                it.source = "child";
                it.addedAt = System.currentTimeMillis();
                return true;
            }
        }
        return false;
    }

    public static boolean remove(Context c, String id) {
        List<Item> list = all(c);
        boolean gone = removeFromList(list, id);
        if (gone) save(c, list);
        return gone;
    }

    public static boolean removeFromList(List<Item> list, String id) {
        if (id == null || list == null) return false;
        boolean gone = false;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (id.equals(list.get(i).id)) { list.remove(i); gone = true; }
        }
        return gone;
    }

    /**
     * Автобутоны: Томпсон по сериалу, досмотры от 90% (уже в completes),
     * повторные досмотры. Уже посаженные не дублируем.
     */
    public static List<Item> refreshBuds(Context c, Catalog catalog) {
        List<Item> list = all(c);
        java.util.Set<String> have = new java.util.HashSet<>();
        for (Item it : list) have.add(it.id);

        class Cand {
            ShowItem show;
            double score;
            int completes;
            int likes;
        }
        List<Cand> cands = new ArrayList<>();
        if (catalog != null) {
            for (ShowItem s : catalog.shows) {
                if (s == null || have.contains(s.id)) continue;
                if ("local".equals(s.type) || "free".equals(s.type) || "garden".equals(s.type)) continue;
                Recommend.Stats st = Recommend.statsOf(c, s.id);
                if (st.dislikes > 0 && st.dislikes >= st.likes && st.completes == 0) continue;
                // Повтор или хотя бы один досмотр / лайк — иначе не предлагаем.
                if (st.completes <= 0 && st.likes <= 0) continue;
                Cand cand = new Cand();
                cand.show = s;
                cand.completes = st.completes;
                cand.likes = st.likes;
                // Томпсон + бонус за повторы и досмотры.
                cand.score = Recommend.sample(c, s.id, new java.util.Random()) + 0.15 * st.completes + 0.1 * st.likes;
                cands.add(cand);
            }
        }
        Collections.sort(cands, new Comparator<Cand>() {
            @Override public int compare(Cand a, Cand b) {
                return Double.compare(b.score, a.score);
            }
        });
        // Уберём старые неподтверждённые авто-бутоны, которых больше нет в топе.
        java.util.Set<String> keep = new java.util.HashSet<>();
        int added = 0;
        for (Cand cand : cands) {
            if (added >= 5) break;
            keep.add(cand.show.id);
            if (have.contains(cand.show.id)) {
                added++;
                continue;
            }
            Item it = new Item();
            it.id = cand.show.id;
            it.kind = "show";
            it.title = cand.show.title;
            it.thumb = cand.show.poster;
            it.showId = cand.show.id;
            it.shape = nextShape(list);
            it.status = BUD;
            it.source = "auto";
            it.addedAt = System.currentTimeMillis();
            list.add(it);
            have.add(it.id);
            added++;
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            Item it = list.get(i);
            if (BUD.equals(it.status) && "auto".equals(it.source) && !keep.contains(it.id)) {
                list.remove(i);
            }
        }
        save(c, list);
        return budsFrom(list);
    }

    public static int grownCount(List<Item> list) {
        int n = 0;
        for (Item it : list) if (GROWN.equals(it.status)) n++;
        return n;
    }

    public static int grownCount(Context c) { return grownCount(all(c)); }

    private static List<Item> budsFrom(List<Item> list) {
        List<Item> out = new ArrayList<>();
        for (Item it : list) if (BUD.equals(it.status)) out.add(it);
        return out;
    }

    private static String nextShape(List<Item> list) {
        int n = 0;
        for (Item it : list) if (GROWN.equals(it.status) || BUD.equals(it.status)) n++;
        int m = n % 3;
        if (m == 0) return APPLE;
        if (m == 1) return WINDOW;
        return LEAF;
    }

    public static void recordCare(Context c) {
        try {
            org.json.JSONObject root = Prefs.favoritesJson(c);
            root.put("care", root.optInt("care", 0) + 1);
            Prefs.setFavoritesJson(c, root);
        } catch (Exception ignored) {}
    }

    /** Творение (фото поделки) и движение тоже растят дерево. */
    public static void recordCreation(Context c) { bump(c, "made"); recordCare(c); }
    public static void recordMove(Context c) { bump(c, "moved"); recordCare(c); }
    public static int creationCount(Context c) { return Prefs.favoritesJson(c).optInt("made", 0); }
    public static int moveCount(Context c) { return Prefs.favoritesJson(c).optInt("moved", 0); }

    private static void bump(Context c, String key) {
        try {
            org.json.JSONObject root = Prefs.favoritesJson(c);
            root.put(key, root.optInt(key, 0) + 1);
            String day = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date());
            String dk = key + "_" + day;
            root.put(dk, root.optInt(dk, 0) + 1);
            Prefs.setFavoritesJson(c, root);
        } catch (Exception ignored) {}
    }

    public static int todayCount(Context c, String key) {
        String day = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date());
        return Prefs.favoritesJson(c).optInt(key + "_" + day, 0);
    }

    public static int careCount(Context c) {
        return Prefs.favoritesJson(c).optInt("care", 0);
    }

    public static void setShape(Context c, String id, String shape) {
        List<Item> list = all(c);
        for (Item it : list) {
            if (id.equals(it.id)) {
                it.shape = shape;
                save(c, list);
                return;
            }
        }
    }

    private static void save(Context c, List<Item> list) {
        try {
            JSONArray a = new JSONArray();
            for (Item it : list) a.put(toJson(it));
            JSONObject root = Prefs.favoritesJson(c);
            root.put("items", a);
            Prefs.setFavoritesJson(c, root);
        } catch (Exception ignored) {}
    }

    private static Item fromJson(JSONObject o) {
        Item it = new Item();
        it.id = o.optString("id", "");
        it.kind = o.optString("kind", "show");
        it.title = o.optString("title", "");
        it.thumb = o.optString("thumb", "");
        it.showId = o.optString("showId", it.id);
        it.shape = o.optString("shape", APPLE);
        it.status = o.optString("status", GROWN);
        it.source = o.optString("source", "child");
        it.addedAt = o.optLong("at", 0);
        return it;
    }

    private static JSONObject toJson(Item it) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", it.id);
        o.put("kind", it.kind);
        o.put("title", it.title);
        o.put("thumb", it.thumb);
        o.put("showId", it.showId);
        o.put("shape", it.shape);
        o.put("status", it.status);
        o.put("source", it.source);
        o.put("at", it.addedAt);
        return o;
    }
}
