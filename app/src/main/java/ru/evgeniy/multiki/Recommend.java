package ru.evgeniy.multiki;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Локальный подбор «Для тебя»: бета-бернулли / сэмплирование Томпсона
 * по лайкам, дизлайкам и досмотрам, плюс немного разнообразия.
 * На сервер ничего не уходит.
 */
public class Recommend {
    public static final String TAG = "Multiki";
    private static final double PRIOR_A = 1.0;
    private static final double PRIOR_B = 1.0;
    private static final double LIKE = 1.0;
    private static final double DISLIKE = 1.0;
    private static final double COMPLETE = 0.5;
    private static final double DIVERSITY = 0.12;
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

    /** Сэмплирование Томпсона + небольшой случайный шум для разнообразия. */
    public static double sample(Context c, String showId, Random rng) {
        Stats s = statsOf(c, showId);
        return sampleBeta(Math.max(0.05, s.alpha), Math.max(0.05, s.beta), rng)
                + DIVERSITY * rng.nextDouble();
    }

    public static List<ShowItem> sortForYou(Context c, List<ShowItem> shows) {
        Random rng = new Random();
        final Map<String, Double> score = new HashMap<>();
        List<ShowItem> out = new ArrayList<>(shows);
        String band = Prefs.childAgeBand(c);
        boolean young = AgeBand.A02.equals(band) || AgeBand.A34.equals(band);
        for (ShowItem s : out) {
            double sc = sample(c, s.id, rng);
            if (young && !s.calm) sc -= 0.40; // быстрые/шумные ниже для 0–4
            if (young && s.calm) sc += 0.12;
            if (young && AgeBand.A56.equals(s.ageBand)) sc -= 0.20;
            score.put(s.id, sc);
        }
        Collections.sort(out, new Comparator<ShowItem>() {
            @Override public int compare(ShowItem a, ShowItem b) {
                Double sa = score.get(a.id);
                Double sb = score.get(b.id);
                int cmp = Double.compare(sb == null ? 0 : sb, sa == null ? 0 : sa);
                if (cmp != 0) return cmp;
                return a.title.compareToIgnoreCase(b.title);
            }
        });
        // ε-разнообразие: один случайный сериал поднимаем в первую пятёрку
        if (out.size() > 3 && rng.nextDouble() < 0.18) {
            int from = 3 + rng.nextInt(out.size() - 3);
            int to = rng.nextInt(Math.min(3, out.size()));
            ShowItem moved = out.remove(from);
            out.add(to, moved);
        }
        return out;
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
