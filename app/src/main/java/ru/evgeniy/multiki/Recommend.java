package ru.evgeniy.multiki;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;

/**
 * Локальный подбор «Для тебя» по лайкам, дизлайкам и досмотрам.
 * Рейтинг детерминирован между изменениями данных; разнообразие ограничено
 * отдельной ежедневной позицией открытия.
 * На сервер ничего не уходит.
 */
public class Recommend {
    public static final String TAG = "Multiki";
    private static final double PRIOR_A = 1.0;
    private static final double PRIOR_B = 1.0;
    private static final double LIKE = 1.0;
    private static final double DISLIKE = 1.0;
    private static final double COMPLETE = 0.5;
    private static final int CACHE_CAP = 40;

    public static final class Stats {
        public double alpha = PRIOR_A;
        public double beta = PRIOR_B;
        public int likes;
        public int dislikes;
        public int completes;
    }

    public static Stats statsOf(Context c, String showId) {
        Stats s = new Stats();
        if (showId == null || showId.isEmpty()) return s;
        JSONObject all = Prefs.stats(c);
        JSONObject o = all.optJSONObject(showId);
        if (o == null) return s;
        s.alpha = o.optDouble("a", PRIOR_A);
        s.beta = o.optDouble("b", PRIOR_B);
        s.likes = o.optInt("likes", 0);
        s.dislikes = o.optInt("dislikes", 0);
        s.completes = o.optInt("completes", 0);
        return s;
    }

    private static void save(Context c, String showId, Stats s) {
        try {
            JSONObject all = Prefs.stats(c);
            JSONObject o = new JSONObject();
            o.put("a", s.alpha);
            o.put("b", s.beta);
            o.put("likes", s.likes);
            o.put("dislikes", s.dislikes);
            o.put("completes", s.completes);
            all.put(showId, o);
            Prefs.setStats(c, all);
        } catch (Exception ignored) {}
    }

    public static void like(Context c, String showId) {
        if (showId == null || showId.isEmpty()) return;
        Stats s = statsOf(c, showId);
        s.alpha += LIKE;
        s.likes++;
        save(c, showId, s);
    }

    public static void dislike(Context c, String showId) {
        if (showId == null || showId.isEmpty()) return;
        Stats s = statsOf(c, showId);
        s.beta += DISLIKE;
        s.dislikes++;
        save(c, showId, s);
    }

    public static void completed(Context c, String showId, String episodeId) {
        if (episodeId != null) Prefs.markWatched(c, episodeId);
        if (showId == null || showId.isEmpty()) return;
        Stats s = statsOf(c, showId);
        s.alpha += COMPLETE;
        s.completes++;
        save(c, showId, s);
    }

    public static boolean maybeMarkWatched(Context c, String showId, String episodeId, double time, double duration) {
        if (episodeId == null || episodeId.isEmpty()) return false;
        Prefs.saveProgress(c, episodeId, time, duration);
        if (duration <= 1) return false;
        if (time / duration < 0.90) return false;
        if (Prefs.isWatched(c, episodeId)) return false;
        completed(c, showId, episodeId);
        return true;
    }

    /** Thompson sample retained for callers that explicitly request a one-off sample. */
    public static double sample(Context c, String showId, Random rng) {
        Stats s = statsOf(c, showId);
        return sampleBeta(Math.max(0.05, s.alpha), Math.max(0.05, s.beta), rng);
    }

    public static List<ShowItem> sortForYou(Context c, List<ShowItem> shows) {
        List<RecommendationPolicy.Candidate<ShowItem>> candidates = new ArrayList<>();
        String band = Prefs.childAgeBand(c);
        if (shows != null) for (ShowItem s : shows) {
            if (s == null) continue;
            Stats stats = statsOf(c, s.id);
            double sc = RecommendationPolicy.score(stats.alpha, stats.beta, band, s.ageBand, s.calm);
            candidates.add(new RecommendationPolicy.Candidate<>(s, s.id, s.title, sc));
        }
        return RecommendationPolicy.rank(candidates, discoveryCycleKey());
    }

    private static String discoveryCycleKey() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        format.setTimeZone(TimeZone.getDefault());
        return format.format(new Date());
    }

    public static List<Episode> pick(Context c, String currentShowId, String currentEpId, int n) {
        List<Episode> all = Library.all(c);
        if (all.isEmpty()) return new ArrayList<>();
        boolean hide = Prefs.hideWatched(c);
        Random rng = new Random();
        Map<String, Double> showScore = new HashMap<>();
        List<Scored> bag = new ArrayList<>();
        for (Episode e : all) {
            if (e == null || e.id == null || e.id.isEmpty()) continue;
            if (e.id.equals(currentEpId)) continue;
            if (hide && Prefs.isWatched(c, e.id)) continue;
            String sid = e.showId == null ? "" : e.showId;
            Double sc = showScore.get(sid);
            if (sc == null) {
                sc = sample(c, sid, rng);
                showScore.put(sid, sc);
            }
            double s = sc;
            if (sid.equals(currentShowId)) s += 0.08;
            s += 0.04 * rng.nextDouble();
            bag.add(new Scored(e, s));
        }
        Collections.sort(bag, new Comparator<Scored>() {
            @Override public int compare(Scored a, Scored b) {
                return Double.compare(b.s, a.s);
            }
        });
        List<Episode> out = new ArrayList<>();
        for (Scored it : bag) {
            if (out.size() >= n) break;
            out.add(it.e);
        }
        return Dedup.unique(out, currentEpId);
    }

    private static class Scored {
        final Episode e;
        final double s;
        Scored(Episode e, double s) { this.e = e; this.s = s; }
    }

    public static class Library {
        private static final Object CACHE_LOCK = new Object();

        public static void put(Context c, String showId, List<Episode> items) {
            if (c == null || showId == null || items == null || items.isEmpty()) return;
            synchronized (CACHE_LOCK) {
                try {
                    JSONObject all = Prefs.episodeCache(c);
                    JSONArray arr = new JSONArray();
                    int n = Math.min(CACHE_CAP, items.size());
                    for (int i = 0; i < n; i++) {
                        Episode e = items.get(i);
                        if (e == null || e.id == null || e.id.isEmpty()) continue;
                        JSONObject o = new JSONObject();
                        o.put("id", e.id);
                        o.put("title", e.title == null ? "" : e.title);
                        o.put("thumb", e.thumbnail == null ? "" : e.thumbnail);
                        o.put("duration", e.duration);
                        o.put("age", e.age);
                        o.put("season", e.season);
                        o.put("episode", e.episode);
                        o.put("showId", showId);
                        arr.put(o);
                    }
                    all.put(showId, arr);
                    Prefs.setEpisodeCache(c, all);
                } catch (Exception ex) {
                    Log.w(TAG, "cache episodes", ex);
                }
            }
        }

        public static List<Episode> of(Context c, String showId) {
            List<Episode> out = new ArrayList<>();
            if (c == null || showId == null) return out;
            JSONArray arr = Prefs.episodeCache(c).optJSONArray(showId);
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                out.add(fromJson(o, showId));
            }
            return out;
        }

        public static List<Episode> all(Context c) {
            List<Episode> out = new ArrayList<>();
            JSONObject all = Prefs.episodeCache(c);
            java.util.Iterator<String> it = all.keys();
            while (it.hasNext()) {
                String sid = it.next();
                JSONArray arr = all.optJSONArray(sid);
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    out.add(fromJson(o, sid));
                }
            }
            return out;
        }

        private static Episode fromJson(JSONObject o, String fallbackShow) {
            String sid = o.optString("showId", fallbackShow);
            return new Episode(
                    o.optString("id"),
                    o.optString("title"),
                    o.optString("thumb"),
                    o.optInt("duration"),
                    o.optInt("age", -1),
                    o.optInt("season"),
                    o.optInt("episode"),
                    sid);
        }
    }

    /** Gamma(shape, 1) → Beta(a,b) = G(a)/(G(a)+G(b)). Marsaglia–Tsang. */
    static double sampleBeta(double a, double b, Random rng) {
        double x = sampleGamma(a, rng);
        double y = sampleGamma(b, rng);
        double s = x + y;
        if (s <= 0) return 0.5;
        return x / s;
    }

    static double sampleGamma(double shape, Random rng) {
        if (shape < 1.0) {
            return sampleGamma(shape + 1.0, rng) * Math.pow(rng.nextDouble(), 1.0 / shape);
        }
        double d = shape - 1.0 / 3.0;
        double c = 1.0 / Math.sqrt(9.0 * d);
        while (true) {
            double x, v;
            do {
                x = rng.nextGaussian();
                v = 1.0 + c * x;
            } while (v <= 0);
            v = v * v * v;
            double u = rng.nextDouble();
            if (u < 1.0 - 0.0331 * x * x * x * x) return d * v;
            if (Math.log(u) < 0.5 * x * x + d * (1.0 - v + Math.log(v))) return d * v;
        }
    }
}
