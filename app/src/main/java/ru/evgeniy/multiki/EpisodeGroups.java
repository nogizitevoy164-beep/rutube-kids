package ru.evgeniy.multiki;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Сортировка и разбиение длинных списков серий на сезоны или блоки по 12. */
public class EpisodeGroups {
    public static final int BLOCK = 12;

    private static final Pattern SEASON_EP = Pattern.compile(
            "(?i)сезон\\s*(\\d{1,2})\\D{0,12}(?:серия|выпуск|эпизод)\\s*(\\d{1,3})");
    private static final Pattern SE_CODE = Pattern.compile("(?i)\\bs\\s*(\\d{1,2})\\s*e\\s*(\\d{1,3})\\b");
    private static final Pattern EP = Pattern.compile(
            "(?i)(?:серия|выпуск|эпизод|серии)\\s*№?\\s*(\\d{1,3})|№\\s*(\\d{1,3})|(?:^|\\s)(\\d{1,3})\\s*(?:серия|выпуск)");
    private static final Pattern LEAD = Pattern.compile("^\\s*(\\d{1,3})[\\.:)\\-–]\\s+");

    public static class Numbers {
        public final int season;
        public final int episode;
        public Numbers(int season, int episode) { this.season = season; this.episode = episode; }
    }

    public static class Block {
        public final String title;
        public final int season; // 0 если это просто диапазон
        public final int from;   // 1-based index in sorted list, inclusive
        public final int to;     // exclusive
        public final List<Episode> items;
        public Block(String title, int season, int from, int to, List<Episode> items) {
            this.title = title;
            this.season = season;
            this.from = from;
            this.to = to;
            this.items = items;
        }
    }

    public static Numbers numbers(Episode e) {
        if (e == null) return new Numbers(0, 0);
        int season = e.season;
        int episode = e.episode;
        if (season <= 0 || episode <= 0) {
            Numbers p = parse(e.title);
            if (season <= 0) season = p.season;
            if (episode <= 0) episode = p.episode;
        }
        return new Numbers(season, episode);
    }

    public static Numbers parse(String title) {
        if (title == null) return new Numbers(0, 0);
        Matcher m = SEASON_EP.matcher(title);
        if (m.find()) return new Numbers(n(m.group(1)), n(m.group(2)));
        m = SE_CODE.matcher(title);
        if (m.find()) return new Numbers(n(m.group(1)), n(m.group(2)));
        m = EP.matcher(title);
        if (m.find()) {
            int ep = first(m, 1, 3);
            return new Numbers(0, ep);
        }
        m = LEAD.matcher(title);
        if (m.find()) return new Numbers(0, n(m.group(1)));
        return new Numbers(0, 0);
    }

    private static int first(Matcher m, int from, int to) {
        for (int i = from; i <= to; i++) {
            if (m.group(i) != null) return n(m.group(i));
        }
        return 0;
    }

    private static int n(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    public static List<Episode> sort(List<Episode> src) {
        List<Episode> out = new ArrayList<>(src);
        Collections.sort(out, new Comparator<Episode>() {
            @Override public int compare(Episode a, Episode b) {
                Numbers na = numbers(a);
                Numbers nb = numbers(b);
                int sa = na.season > 0 ? na.season : 1;
                int sb = nb.season > 0 ? nb.season : 1;
                if (na.episode > 0 && nb.episode > 0) {
                    int c = Integer.compare(sa, sb);
                    if (c != 0) return c;
                    c = Integer.compare(na.episode, nb.episode);
                    if (c != 0) return c;
                } else if (na.episode > 0) return -1;
                else if (nb.episode > 0) return 1;
                return String.CASE_INSENSITIVE_ORDER.compare(
                        a.title == null ? "" : a.title, b.title == null ? "" : b.title);
            }
        });
        return out;
    }

    public static boolean useSeasons(List<Episode> sorted) {
        int seasons = 0;
        int last = -1;
        int numbered = 0;
        for (Episode e : sorted) {
            Numbers n = numbers(e);
            if (n.episode > 0) numbered++;
            int s = n.season;
            if (s > 0 && s != last) { seasons++; last = s; }
        }
        if (sorted.isEmpty()) return false;
        return seasons >= 2 && numbered * 2 >= sorted.size();
    }

    public static List<Block> blocks(List<Episode> sorted) {
        List<Block> out = new ArrayList<>();
        if (sorted == null || sorted.isEmpty()) return out;
        if (useSeasons(sorted)) {
            Map<Integer, List<Episode>> map = new LinkedHashMap<>();
            for (Episode e : sorted) {
                int s = numbers(e).season;
                if (s <= 0) s = 1;
                List<Episode> bucket = map.get(s);
                if (bucket == null) { bucket = new ArrayList<>(); map.put(s, bucket); }
                bucket.add(e);
            }
            int idx = 0;
            for (Map.Entry<Integer, List<Episode>> en : map.entrySet()) {
                List<Episode> list = en.getValue();
                for (int i = 0; i < list.size(); i += BLOCK) {
                    int end = Math.min(list.size(), i + BLOCK);
                    List<Episode> slice = new ArrayList<>(list.subList(i, end));
                    String title = "Сезон " + en.getKey();
                    if (list.size() > BLOCK) title += " · " + (i + 1) + "–" + end;
                    int from = idx;
                    int to = idx + slice.size();
                    out.add(new Block(title, en.getKey(), from, to, slice));
                    idx = to;
                }
            }
            return out;
        }
        int total = sorted.size();
        for (int i = 0; i < total; i += BLOCK) {
            int end = Math.min(total, i + BLOCK);
            List<Episode> slice = new ArrayList<>(sorted.subList(i, end));
            String title;
            if (total <= BLOCK) title = "Все серии";
            else title = "Серии " + (i + 1) + "–" + end;
            out.add(new Block(title, 0, i, end, slice));
        }
        return out;
    }

    /** Индекс блока с текущей недосмотренной / первой непросмотренной серией. */
    public static int startBlock(Context c, List<Block> blocks, List<Episode> sorted) {
        Episode cont = continueEpisode(c, sorted);
        if (cont == null || blocks == null) return 0;
        for (int i = 0; i < blocks.size(); i++) {
            for (Episode e : blocks.get(i).items) {
                if (cont.id.equals(e.id)) return i;
            }
        }
        return 0;
    }

    public static Episode continueEpisode(Context c, List<Episode> sorted) {
        if (sorted == null) return null;
        Episode bestProgress = null;
        int bestPct = 0;
        for (Episode e : sorted) {
            if (Prefs.isWatched(c, e.id)) continue;
            int p = Prefs.progressPercent(c, e.id);
            if (p >= 3 && p < 90 && p > bestPct) {
                bestPct = p;
                bestProgress = e;
            }
        }
        if (bestProgress != null) return bestProgress;
        for (Episode e : sorted) {
            if (!Prefs.isWatched(c, e.id)) return e;
        }
        return sorted.isEmpty() ? null : sorted.get(0);
    }

    public static String continueLabel(Context c, Episode e, List<Episode> sorted) {
        if (e == null) return "Продолжить";
        Numbers n = numbers(e);
        int ordinal = indexOf(sorted, e) + 1;
        int num = n.episode > 0 ? n.episode : ordinal;
        String label = "Продолжить: серия " + num;
        if (n.season > 1) label = "Продолжить: сезон " + n.season + ", серия " + num;
        return label;
    }

    public static int indexOf(List<Episode> list, Episode e) {
        if (list == null || e == null) return -1;
        for (int i = 0; i < list.size(); i++) if (e.id.equals(list.get(i).id)) return i;
        return -1;
    }

    public static String nextLabel(Episode e, List<Episode> list) {
        if (e == null) return "Следующая серия";
        Numbers n = numbers(e);
        if (n.episode > 0) return "Следующая: серия " + n.episode;
        int i = indexOf(list, e);
        if (i >= 0) return "Следующая: серия " + (i + 1);
        return "Следующая серия";
    }
}
