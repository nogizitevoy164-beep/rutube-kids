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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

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
        return pick(c, currentShowId, currentEpId, n, false);
    }

    public static List<Episode> pickForChild(Context c, String currentShowId, String currentEpId, int n) {
        return pick(c, currentShowId, currentEpId, n, true);
    }

    private static List<Episode> pick(Context c, String currentShowId, String currentEpId,
                                      int n, boolean childSafe) {
        List<Episode> all = Library.all(c);
        if (childSafe) all = ChildPlaybackPolicy.filterRecommendations(c, all);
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
        private static final long WRITE_COALESCE_MS = 250;
        private static final Object CACHE_LOCK = new Object();
        private static final ScheduledExecutorService CACHE_WRITER = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "episode-cache-writer");
            thread.setDaemon(true);
            return thread;
        });
        private static final Map<String, List<Episode>> CACHE_BY_SHOW = new HashMap<>();
        private static final Map<String, QueuedSnapshot> QUEUED_SNAPSHOTS = new HashMap<>();
        private static final Set<String> WRITE_TASKS = new HashSet<>();
        private static final Set<String> MIGRATIONS_QUEUED = new HashSet<>();
        private static JSONObject legacySnapshot;
        private static boolean legacySnapshotLoaded;
        private static boolean allCacheLoaded;

        private static final class QueuedSnapshot {
            final List<Episode> episodes;
            // Null means retain the timestamp already durable on disk.
            final Long syncedAt;

            QueuedSnapshot(List<Episode> episodes, Long syncedAt) {
                this.episodes = episodes;
                this.syncedAt = syncedAt;
            }
        }

        public static long fullSnapshotSyncedAt(Context c, String showId) {
            return EpisodeCacheStore.readSyncedAt(c, showId);
        }

        public static void put(Context c, String showId, List<Episode> items) {
            if (c == null || showId == null || items == null) return;
            List<Episode> snapshot = new ArrayList<>();
            for (Episode e : items) {
                if (e != null && e.id != null && !e.id.isEmpty()) snapshot.add(e);
            }
            Context app = c.getApplicationContext() == null ? c : c.getApplicationContext();
            synchronized (CACHE_LOCK) {
                List<Episode> immutable = immutableSnapshot(snapshot);
                CACHE_BY_SHOW.put(showId, immutable);
                QueuedSnapshot previous = QUEUED_SNAPSHOTS.get(showId);
                QUEUED_SNAPSHOTS.put(showId,
                        new QueuedSnapshot(immutable, previous == null ? null : previous.syncedAt));
                if (WRITE_TASKS.add(showId)) {
                    CACHE_WRITER.schedule(() -> writeLatest(app, showId),
                            WRITE_COALESCE_MS, TimeUnit.MILLISECONDS);
                }
            }
        }

        /** Replaces a show's cache only after every page of a valid full sync arrived. */
        public static void replaceFullSnapshot(Context c, String showId, List<Episode> items,
                                               long syncedAt) {
            if (c == null || showId == null || showId.isEmpty() || items == null) return;
            List<Episode> snapshot = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (Episode e : items) {
                if (e != null && e.id != null && !e.id.isEmpty() && seen.add(e.id)) snapshot.add(e);
            }
            Context app = c.getApplicationContext() == null ? c : c.getApplicationContext();
            synchronized (CACHE_LOCK) {
                List<Episode> immutable = immutableSnapshot(snapshot);
                CACHE_BY_SHOW.put(showId, immutable);
                QUEUED_SNAPSHOTS.put(showId,
                        new QueuedSnapshot(immutable, Math.max(1L, syncedAt)));
                if (WRITE_TASKS.add(showId)) {
                    CACHE_WRITER.schedule(() -> writeLatest(app, showId),
                            WRITE_COALESCE_MS, TimeUnit.MILLISECONDS);
                }
            }
        }

        /** Refreshes page one while retaining cached pages that the user has already opened. */
        public static void mergeFirstPage(Context c, String showId, List<Episode> firstPage) {
            if (c == null || showId == null || firstPage == null || firstPage.isEmpty()) return;
            synchronized (CACHE_LOCK) {
                Map<String, Episode> merged = new java.util.LinkedHashMap<>();
                for (Episode e : firstPage) {
                    if (e != null && e.id != null && !e.id.isEmpty()) merged.put(e.id, e);
                }
                if (merged.isEmpty()) return;
                for (Episode cached : of(c, showId)) {
                    if (cached != null && cached.id != null && !cached.id.isEmpty())
                        merged.putIfAbsent(cached.id, cached);
                }
                put(c, showId, new ArrayList<>(merged.values()));
            }
        }

        public static List<Episode> of(Context c, String showId) {
            if (c == null || showId == null || showId.isEmpty()) return new ArrayList<>();
            synchronized (CACHE_LOCK) {
                List<Episode> cached = CACHE_BY_SHOW.get(showId);
                if (cached != null) return new ArrayList<>(cached);

                JSONArray stored = EpisodeCacheStore.read(c, showId);
                if (stored != null) {
                    List<Episode> out = immutableSnapshot(fromJson(stored, showId));
                    CACHE_BY_SHOW.put(showId, out);
                    return new ArrayList<>(out);
                }

                JSONArray legacy = legacySnapshot(c).optJSONArray(showId);
                if (legacy == null) return new ArrayList<>();
                List<Episode> out = immutableSnapshot(fromJson(legacy, showId));
                CACHE_BY_SHOW.put(showId, out);
                if (!out.isEmpty()) queueLegacyMigration(c, showId, legacy);
                return new ArrayList<>(out);
            }
        }

        public static List<Episode> all(Context c) {
            List<Episode> out = new ArrayList<>();
            if (c == null) return out;
            synchronized (CACHE_LOCK) {
                if (!allCacheLoaded) {
                    JSONObject legacy = legacySnapshot(c);
                    java.util.Iterator<String> ids = legacy.keys();
                    while (ids.hasNext()) {
                        String showId = ids.next();
                        if (CACHE_BY_SHOW.containsKey(showId)) continue;
                        JSONArray old = legacy.optJSONArray(showId);
                        if (old == null) continue;
                        JSONArray stored = EpisodeCacheStore.read(c, showId);
                        if (stored != null) {
                            CACHE_BY_SHOW.put(showId, immutableSnapshot(fromJson(stored, showId)));
                        } else {
                            List<Episode> oldEpisodes = immutableSnapshot(fromJson(old, showId));
                            CACHE_BY_SHOW.put(showId, oldEpisodes);
                            if (!oldEpisodes.isEmpty()) queueLegacyMigration(c, showId, old);
                        }
                    }
                    for (Map.Entry<String, JSONArray> entry : EpisodeCacheStore.readAll(c).entrySet()) {
                        if (!CACHE_BY_SHOW.containsKey(entry.getKey())) {
                            CACHE_BY_SHOW.put(entry.getKey(), immutableSnapshot(
                                    fromJson(entry.getValue(), entry.getKey())));
                        }
                    }
                    allCacheLoaded = true;
                }
                for (List<Episode> episodes : CACHE_BY_SHOW.values()) out.addAll(episodes);
            }
            return out;
        }

        private static List<Episode> immutableSnapshot(List<Episode> episodes) {
            return java.util.Collections.unmodifiableList(new ArrayList<>(episodes));
        }

        private static void writeLatest(Context app, String showId) {
            QueuedSnapshot snapshot;
            synchronized (CACHE_LOCK) {
                snapshot = QUEUED_SNAPSHOTS.remove(showId);
                if (snapshot == null) {
                    WRITE_TASKS.remove(showId);
                    return;
                }
            }
            try {
                long syncedAt = snapshot.syncedAt == null
                        ? EpisodeCacheStore.readSyncedAt(app, showId) : snapshot.syncedAt;
                EpisodeCacheStore.write(app, showId, toJson(showId, snapshot.episodes), syncedAt);
            } catch (Exception ex) {
                Log.w(TAG, "cache episodes for " + showId, ex);
            } finally {
                synchronized (CACHE_LOCK) {
                    if (QUEUED_SNAPSHOTS.containsKey(showId)) {
                        // Keep a single scheduled task per show; arrivals during disk I/O
                        // replace the queued snapshot and are flushed together here.
                        CACHE_WRITER.schedule(() -> writeLatest(app, showId),
                                WRITE_COALESCE_MS, TimeUnit.MILLISECONDS);
                    } else {
                        WRITE_TASKS.remove(showId);
                    }
                }
            }
        }

        private static JSONObject legacySnapshot(Context c) {
            if (!legacySnapshotLoaded) {
                legacySnapshot = Prefs.episodeCacheForMigration(c);
                legacySnapshotLoaded = true;
            }
            return legacySnapshot == null ? new JSONObject() : legacySnapshot;
        }

        private static void queueLegacyMigration(Context c, String showId, JSONArray episodes) {
            if (!MIGRATIONS_QUEUED.add(showId)) return;
            Context app = c.getApplicationContext() == null ? c : c.getApplicationContext();
            CACHE_WRITER.execute(() -> {
                try {
                    // Copy one show at a time. The old SharedPreferences value is kept
                    // intact as a rollback/fallback until the app chooses to retire it.
                    EpisodeCacheStore.write(app, showId, episodes);
                } catch (Exception ex) {
                    Log.w(TAG, "migrate episode cache for " + showId, ex);
                } finally {
                    synchronized (CACHE_LOCK) { MIGRATIONS_QUEUED.remove(showId); }
                }
            });
        }

        private static JSONArray toJson(String showId, List<Episode> items) throws Exception {
            JSONArray arr = new JSONArray();
            for (Episode e : items) {
                JSONObject o = new JSONObject();
                o.put("id", e.id);
                o.put("title", e.title == null ? "" : e.title);
                o.put("thumb", e.thumbnail == null ? "" : e.thumbnail);
                o.put("duration", e.duration);
                o.put("age", e.age);
                o.put("season", e.season);
                o.put("episode", e.episode);
                o.put("showId", showId);
                o.put("parentNotice", e.parentNotice);
                arr.put(o);
            }
            return arr;
        }

        private static List<Episode> fromJson(JSONArray arr, String fallbackShow) {
            List<Episode> out = new ArrayList<>();
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "");
                if (id.isEmpty()) continue;
                String sid = o.optString("showId", fallbackShow);
                out.add(new Episode(id, o.optString("title", ""), o.optString("thumb", ""),
                        o.optInt("duration"), o.optInt("age", -1), o.optInt("season"),
                        o.optInt("episode"), sid, o.optString("parentNotice", "")));
            }
            return out;
        }

        static void awaitWritesForTests() {
            long deadline = System.currentTimeMillis() + 15000;
            while (System.currentTimeMillis() < deadline) {
                try {
                    CACHE_WRITER.submit(() -> {}).get(2, TimeUnit.SECONDS);
                } catch (Exception e) {
                    throw new AssertionError("Episode cache writer did not respond", e);
                }
                synchronized (CACHE_LOCK) {
                    if (WRITE_TASKS.isEmpty() && QUEUED_SNAPSHOTS.isEmpty()
                            && MIGRATIONS_QUEUED.isEmpty()) return;
                }
                try { Thread.sleep(25); }
                catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("Interrupted while waiting for episode cache", e);
                }
            }
            throw new AssertionError("Episode cache writer did not finish queued writes");
        }

        static void clearMemoryForTests() {
            awaitWritesForTests();
            synchronized (CACHE_LOCK) {
                CACHE_BY_SHOW.clear();
                QUEUED_SNAPSHOTS.clear();
                WRITE_TASKS.clear();
                MIGRATIONS_QUEUED.clear();
                legacySnapshot = null;
                legacySnapshotLoaded = false;
                allCacheLoaded = false;
            }
        }

        static void clearForTests(Context c) {
            clearMemoryForTests();
            EpisodeCacheStore.clearForTests(c);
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
