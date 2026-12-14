package ru.evgeniy.multiki;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public class Prefs {
    private static final String FILE = "multiki";
    // v2 deliberately ignores old negative probes, which could cache transient API failures as empty channels.
    private static final String EMPTY_PROBE_KEY = "empty_probe_v2";
    private static final int EPISODE_CACHE_SCHEMA = 2;
    public static final int DEFAULT_MINUTES = 20;
    private static final long EMPTY_TTL_MS = 6L * 60 * 60 * 1000;

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static int timerMinutes(Context c) {
        return get(c).getInt("timer_min", DEFAULT_MINUTES);
    }

    public static void setTimerMinutes(Context c, int minutes) {
        get(c).edit().putInt("timer_min", minutes).apply();
    }

    public static boolean hideWatched(Context c) {
        return get(c).getBoolean("hide_watched", false);
    }

    public static void setHideWatched(Context c, boolean v) {
        get(c).edit().putBoolean("hide_watched", v).apply();
    }

    public static String folderUri(Context c) {
        return get(c).getString("folder_uri", "");
    }

    public static void setFolderUri(Context c, String uri) {
        get(c).edit().putString("folder_uri", uri == null ? "" : uri).apply();
    }

    public static Set<String> watchedIds(Context c) {
        return new HashSet<>(get(c).getStringSet("watched", new HashSet<>()));
    }

    public static boolean isWatched(Context c, String id) {
        if (id == null || id.isEmpty()) return false;
        Set<String> s = get(c).getStringSet("watched", new HashSet<>());
        return s != null && s.contains(id);
    }

    public static void markWatched(Context c, String id) {
        if (id == null || id.isEmpty()) return;
        Set<String> s = watchedIds(c);
        if (s.add(id)) get(c).edit().putStringSet("watched", s).apply();
    }

    public static void clearWatched(Context c) {
        get(c).edit().remove("watched").remove("progress").apply();
    }

    /** Белый список родителя. Отдельный флаг отличает «всё запрещено» от «фильтр сброшен». */
    public static Set<String> allowedShows(Context c) {
        return new HashSet<>(get(c).getStringSet("allowed_shows", new HashSet<>()));
    }

    public static boolean whitelistConfigured(Context c) {
        SharedPreferences prefs = get(c);
        return WhitelistPolicy.configured(allowedShows(c),
                prefs.getBoolean("allowed_shows_configured", false));
    }

    public static boolean isShowAllowed(Context c, String id) {
        return WhitelistPolicy.allowed(allowedShows(c), id, whitelistConfigured(c));
    }

    public static void setShowAllowed(Context c, String id, boolean allowed) {
        if (id == null || id.isEmpty()) return;
        Set<String> ids = allowedShows(c);
        if (allowed) ids.add(id); else ids.remove(id);
        get(c).edit().putStringSet("allowed_shows", ids)
                .putBoolean("allowed_shows_configured", true).commit();
    }

    public static void setAllowedShows(Context c, Set<String> ids) {
        Set<String> safe = new HashSet<>();
        if (ids != null) for (String id : ids) if (id != null && !id.isEmpty()) safe.add(id);
        get(c).edit().putStringSet("allowed_shows", safe)
                .putBoolean("allowed_shows_configured", true).commit();
    }

    /** Explicit parent action that removes the allow-list restriction entirely. */
    public static void clearAllowedShows(Context c) {
        get(c).edit().remove("allowed_shows").remove("allowed_shows_configured").commit();
    }

    public static JSONObject progress(Context c) {
        try {
            return new JSONObject(get(c).getString("progress", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static void saveProgress(Context c, String id, double time, double duration) {
        saveProgress(c, id, time, duration, "", "", "");
    }

    public static void saveProgress(Context c, String id, double time, double duration,
                                    String showId, String title, String thumb) {
        saveProgress(c, id, time, duration, showId, title, thumb, false);
    }

    /**
     * {@code sync=true} — {@code commit()} на паузе/выходе, чтобы прогресс не потерялся
     * при убийстве процесса до конца {@code apply()}.
     */
    public static void saveProgress(Context c, String id, double time, double duration,
                                    String showId, String title, String thumb, boolean sync) {
        saveProgress(c, id, time, duration, showId, title, thumb, sync, null);
    }

    public static void saveProgress(Context c, String id, double time, double duration,
                                    String showId, String title, String thumb, boolean sync, int age) {
        saveProgress(c, id, time, duration, showId, title, thumb, sync, Integer.valueOf(age));
    }

    private static void saveProgress(Context c, String id, double time, double duration,
                                     String showId, String title, String thumb, boolean sync, Integer age) {
        if (id == null || id.isEmpty()) return;
        try {
            JSONObject all = progress(c);
            JSONObject o = all.optJSONObject(id);
            if (o == null) o = new JSONObject();
            o.put("t", time);
            o.put("d", duration);
            o.put("at", System.currentTimeMillis());
            if (showId != null && !showId.isEmpty()) o.put("showId", showId);
            if (title != null && !title.isEmpty()) o.put("title", title);
            if (thumb != null && !thumb.isEmpty()) o.put("thumb", thumb);
            if (age != null) o.put("age", age);
            all.put(id, o);
            android.content.SharedPreferences.Editor ed = get(c).edit().putString("progress", all.toString());
            if (sync) ed.commit();
            else ed.apply();
        } catch (Exception ignored) {}
    }

    public static double progressTime(Context c, String id) {
        if (id == null) return 0;
        JSONObject o = progress(c).optJSONObject(id);
        return o == null ? 0 : o.optDouble("t", 0);
    }

    public static double progressDuration(Context c, String id) {
        if (id == null) return 0;
        JSONObject o = progress(c).optJSONObject(id);
        return o == null ? 0 : o.optDouble("d", 0);
    }

    /** Секунда, с которой продолжать: 0, если смотрели меньше 5 с или уже досмотрели. */
    public static int resumeSeconds(Context c, String id) {
        if (isWatched(c, id)) return 0;
        double t = progressTime(c, id);
        double d = progressDuration(c, id);
        if (t < 5) return 0;
        if (d > 1 && t / d >= 0.90) return 0;
        return (int) Math.floor(t);
    }

    public static int progressPercent(Context c, String id) {
        double t = progressTime(c, id);
        double d = progressDuration(c, id);
        if (isWatched(c, id)) return 100;
        if (d <= 1) return 0;
        int p = (int) Math.round(100.0 * t / d);
        if (p < 0) return 0;
        if (p > 99) return 99;
        return p;
    }

    public static java.util.List<Episode> continueWatching(Context c) {
        java.util.List<Episode> out = new java.util.ArrayList<>();
        java.util.List<String> keys = new java.util.ArrayList<>();
        JSONObject all = progress(c);
        java.util.Iterator<String> it = all.keys();
        while (it.hasNext()) keys.add(it.next());
        java.util.Collections.sort(keys, (a, b) -> {
            long ta = all.optJSONObject(a) == null ? 0 : all.optJSONObject(a).optLong("at", 0);
            long tb = all.optJSONObject(b) == null ? 0 : all.optJSONObject(b).optLong("at", 0);
            return Long.compare(tb, ta);
        });
        for (String id : keys) {
            if (isWatched(c, id)) continue;
            int p = progressPercent(c, id);
            if (p < 3 || p >= 90) continue;
            JSONObject o = all.optJSONObject(id);
            if (o == null) continue;
            String showId = o.optString("showId", "");
            String title = o.optString("title", "Продолжить");
            if ("local".equals(showId) || id.startsWith("content:") || id.startsWith("file:")
                    || LocalFiles.isVideoName(title)) {
                title = LocalFiles.titleOf(title);
            }
            boolean local = "local".equals(showId) || id.startsWith("content:") || id.startsWith("file:");
            int age = o.has("age") ? o.optInt("age", -1) : (local ? 0 : -1);
            out.add(new Episode(
                    id,
                    title,
                    o.optString("thumb", ""),
                    (int) o.optDouble("d", 0),
                    age, 0, 0,
                    showId));
        }
        return Dedup.unique(out);
    }

    public static String childAgeBand(Context c) {
        return AgeBand.normalize(get(c).getString("age_band", AgeBand.A34), 0);
    }

    public static void setChildAgeBand(Context c, String band) {
        get(c).edit().putString("age_band", AgeBand.normalize(band, 0)).apply();
    }

    public static boolean adsFreeOnly(Context c) {
        return get(c).getBoolean("ads_free_only", false);
    }

    public static void setAdsFreeOnly(Context c, boolean v) {
        get(c).edit().putBoolean("ads_free_only", v).apply();
    }

    /** Parent-only preference for the experimental Media3 HLS route for RUTUBE IDs. */
    public static boolean hlsByDefault(Context c) {
        return get(c).getBoolean("hls_by_default", false);
    }

    public static void setHlsByDefault(Context c, boolean enabled) {
        get(c).edit().putBoolean("hls_by_default", enabled).apply();
    }

    public static JSONObject stats(Context c) {
        try {
            return new JSONObject(get(c).getString("stats", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static void setStats(Context c, JSONObject o) {
        get(c).edit().putString("stats", o == null ? "{}" : o.toString()).apply();
    }

    public static JSONObject episodeCache(Context c) {
        android.content.SharedPreferences prefs = get(c);
        try {
            JSONObject cache = new JSONObject(prefs.getString("ep_cache", "{}"));
            if (prefs.getInt("ep_cache_schema", 0) < EPISODE_CACHE_SCHEMA) {
                normalizeLegacyEpisodeAges(cache);
                prefs.edit().putString("ep_cache", cache.toString())
                        .putInt("ep_cache_schema", EPISODE_CACHE_SCHEMA).commit();
            }
            return cache;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    /** Read and normalize the legacy episode cache without rewriting its monolithic preference. */
    static JSONObject episodeCacheForMigration(Context c) {
        try {
            JSONObject cache = new JSONObject(get(c).getString("ep_cache", "{}"));
            if (get(c).getInt("ep_cache_schema", 0) < EPISODE_CACHE_SCHEMA) {
                normalizeLegacyEpisodeAges(cache);
            }
            return cache;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static void normalizeLegacyEpisodeAges(JSONObject cache) throws org.json.JSONException {
        // Old cache entries used age 0 both for an explicit 0+ label and for
        // missing API metadata. Keep the existing safety rule during migration.
        java.util.Iterator<String> shows = cache.keys();
        while (shows.hasNext()) {
            org.json.JSONArray episodes = cache.optJSONArray(shows.next());
            if (episodes == null) continue;
            for (int i = 0; i < episodes.length(); i++) {
                JSONObject episode = episodes.optJSONObject(i);
                if (episode != null && (!episode.has("age") || episode.optInt("age", -1) == 0)) {
                    episode.put("age", -1);
                }
            }
        }
    }

    public static void setEpisodeCache(Context c, JSONObject o) {
        // Результаты фонового каталога нельзя потерять при мгновенном
        // завершении процесса: это кэш офлайн-доступности серий.
        get(c).edit().putString("ep_cache", o == null ? "{}" : o.toString())
                .putInt("ep_cache_schema", EPISODE_CACHE_SCHEMA).commit();
    }

    /** Time when a complete episode catalog was checked, separate from partial home previews. */
    public static long episodeCatalogSyncedAt(Context c, String showId) {
        if (showId == null || showId.isEmpty()) return 0L;
        return get(c).getLong("episode_catalog_sync_" + showId, 0L);
    }

    public static void setEpisodeCatalogSyncedAt(Context c, String showId, long timestamp) {
        if (showId == null || showId.isEmpty()) return;
        SharedPreferences.Editor editor = get(c).edit();
        String key = "episode_catalog_sync_" + showId;
        if (timestamp <= 0L) editor.remove(key);
        else editor.putLong(key, timestamp);
        editor.apply();
    }

    /** n > 0 — есть серии; n == 0 — пусто. Устаревшие записи игнорируем. */
    public static Boolean cachedHasVideos(Context c, String showId) {
        if (showId == null) return null;
        try {
            JSONObject all = new JSONObject(get(c).getString(EMPTY_PROBE_KEY, "{}"));
            if (!all.has(showId)) return null;
            JSONObject o = all.getJSONObject(showId);
            long t = o.optLong("t", 0);
            if (System.currentTimeMillis() - t > EMPTY_TTL_MS) return null;
            return o.optInt("n", 0) > 0;
        } catch (Exception e) {
            return null;
        }
    }

    public static void setHasVideos(Context c, String showId, int count) {
        if (showId == null || showId.isEmpty()) return;
        try {
            JSONObject all = new JSONObject(get(c).getString(EMPTY_PROBE_KEY, "{}"));
            JSONObject o = new JSONObject();
            o.put("n", Math.max(0, count));
            o.put("t", System.currentTimeMillis());
            all.put(showId, o);
            get(c).edit().putString(EMPTY_PROBE_KEY, all.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static Set<String> knownEmptyShows(Context c) {
        Set<String> out = new HashSet<>();
        try {
            JSONObject all = new JSONObject(get(c).getString(EMPTY_PROBE_KEY, "{}"));
            long now = System.currentTimeMillis();
            Iterator<String> it = all.keys();
            while (it.hasNext()) {
                String id = it.next();
                JSONObject o = all.optJSONObject(id);
                if (o == null) continue;
                if (now - o.optLong("t", 0) > EMPTY_TTL_MS) continue;
                if (o.optInt("n", 0) <= 0) out.add(id);
            }
        } catch (Exception ignored) {}
        return out;
    }

    /** Все записи каталога ещё свежие; ручное обновление в любом случае может быть принудительным. */
    public static boolean catalogProbeFresh(Context c, List<ShowItem> shows) {
        if (shows == null || shows.isEmpty()) return true;
        for (ShowItem show : shows) {
            if (show == null || cachedHasVideos(c, show.id) == null) return false;
        }
        return true;
    }

    /** Возвращает только отсутствующие/устаревшие записи; force нужен для ручного обновления. */
    public static List<ShowItem> catalogShowsNeedingProbe(Context c, List<ShowItem> shows,
                                                           boolean force) {
        List<ShowItem> result = new ArrayList<>();
        if (shows == null) return result;
        for (ShowItem show : shows) {
            if (show == null) continue;
            if (force || cachedHasVideos(c, show.id) == null) result.add(show);
        }
        return result;
    }


    public static boolean ttsEnabled(Context c) {
        return get(c).getBoolean("tts", true);
    }

    public static void setTtsEnabled(Context c, boolean v) {
        get(c).edit().putBoolean("tts", v).apply();
    }

    public static boolean xttsEnabled(Context c) {
        return get(c).getBoolean("xtts_enabled", false);
    }

    public static void setXttsEnabled(Context c, boolean v) {
        get(c).edit().putBoolean("xtts_enabled", v).apply();
    }

    public static String xttsEndpoint(Context c) {
        String old = get(c).getString("xtts_endpoint", XttsConfig.DEFAULT_ENDPOINT);
        String endpoint = XttsConfig.migrateLegacyEndpoint(old);
        if (!endpoint.equals(old)) get(c).edit().putString("xtts_endpoint", endpoint).apply();
        return endpoint;
    }

    public static void setXttsEndpoint(Context c, String endpoint) {
        String normalized = XttsConfig.normalize(endpoint);
        if (normalized.isEmpty()) normalized = XttsConfig.DEFAULT_ENDPOINT;
        get(c).edit().putString("xtts_endpoint", XttsConfig.migrateLegacyEndpoint(normalized)).apply();
    }

    public static String xttsSpeaker(Context c) {
        return get(c).getString("xtts_speaker", "");
    }

    public static void setXttsSpeaker(Context c, String speaker) {
        get(c).edit().putString("xtts_speaker", speaker == null ? "" : speaker.trim()).apply();
    }

    public static boolean nightPalette(Context c) {
        return get(c).getBoolean("night_palette", false);
    }

    public static void setNightPalette(Context c, boolean v) {
        get(c).edit().putBoolean("night_palette", v).commit();
    }

    public static int bedtimeHour(Context c) {
        return get(c).getInt("bed_hour", 20);
    }

    public static int bedtimeMinute(Context c) {
        return get(c).getInt("bed_min", 30);
    }

    public static int bedtimeEndHour(Context c) {
        return get(c).getInt("bed_end_hour", 7);
    }

    public static int bedtimeEndMinute(Context c) {
        return get(c).getInt("bed_end_min", 0);
    }

    public static void setBedtimeWindow(Context c, int startMinute, int endMinute) {
        int start = Math.max(0, Math.min(1439, startMinute));
        int end = Math.max(0, Math.min(1439, endMinute));
        if (start == end) return;
        get(c).edit()
                .putInt("bed_hour", start / 60)
                .putInt("bed_min", start % 60)
                .putInt("bed_end_hour", end / 60)
                .putInt("bed_end_min", end % 60)
                .apply();
    }

    public static boolean blockAtBedtime(Context c) {
        return get(c).getBoolean("block_bed", false);
    }

    public static void setBlockAtBedtime(Context c, boolean enabled) {
        get(c).edit().putBoolean("block_bed", enabled).apply();
    }

    public static boolean scheduleEnabled(Context c) {
        return get(c).getBoolean("sched_on", false);
    }

    public static void setScheduleEnabled(Context c, boolean v) {
        get(c).edit().putBoolean("sched_on", v).apply();
    }

    public static int scheduleStartMin(Context c) {
        return get(c).getInt("sched_start", 8 * 60);
    }

    public static int scheduleEndMin(Context c) {
        return get(c).getInt("sched_end", 20 * 60);
    }

    public static int dailyLimitMin(Context c) {
        return get(c).getInt("daily_limit", 0);
    }

    public static void setDailyLimitMin(Context c, int m) {
        get(c).edit().putInt("daily_limit", Math.max(0, m)).apply();
    }

    /** 0 — выкл.; иначе 15 или 20 минут непрерывного просмотра. */
    public static int eyeBreakMinutes(Context c) {
        return get(c).getInt("eye_break_min", 20);
    }

    public static void setEyeBreakMinutes(Context c, int m) {
        get(c).edit().putInt("eye_break_min", m).apply();
    }

    public static boolean eyeBreakBetween(Context c) {
        return get(c).getBoolean("eye_break_between", true);
    }

    public static void setEyeBreakBetween(Context c, boolean v) {
        get(c).edit().putBoolean("eye_break_between", v).apply();
    }

    /** 1.4: паузы-задания после серий — только если родитель включил. */
    public static boolean careBreaksEnabled(Context c) {
        return get(c).getBoolean("care_breaks", false);
    }

    public static void setCareBreaksEnabled(Context c, boolean v) {
        get(c).edit().putBoolean("care_breaks", v).apply();
    }

    /** Тестовый профиль сада: включить, запомнив прежний. */
    public static void debugEnter(Context c) {
        if (!"dbg".equals(profileId(c))) get(c).edit().putString("dbg_prev", profileId(c)).apply();
        setProfileId(c, "dbg");
    }

    /** Удалить тестовый профиль целиком и вернуть прежний. */
    public static void debugExit(Context c) {
        SharedPreferences sp = get(c);
        SharedPreferences.Editor e = sp.edit();
        for (String k : new java.util.ArrayList<>(sp.getAll().keySet())) if (k.startsWith("p_dbg_")) e.remove(k);
        String prev = sp.getString("dbg_prev", "1");
        e.remove("dbg_prev");
        e.putString("profile_id", prev == null || prev.isEmpty() || "dbg".equals(prev) ? "1" : prev);
        e.apply();
    }

    public static boolean tapLockEnabled(Context c) {
        return get(c).getBoolean("tap_lock", PlayerOverlayPolicy.TAP_LOCK_DEFAULT);
    }

    public static void setTapLockEnabled(Context c, boolean v) {
        get(c).edit().putBoolean("tap_lock", v).apply();
    }

    public static String profileId(Context c) {
        String id = get(c).getString("profile_id", "1");
        return (id == null || id.isEmpty()) ? "1" : id;
    }

    public static void setProfileId(Context c, String id) {
        if (id == null || id.isEmpty()) id = "1";
        get(c).edit().putString("profile_id", id).apply();
    }

    public static org.json.JSONArray profiles(Context c) {
        try {
            String raw = get(c).getString("profiles", "");
            if (raw == null || raw.isEmpty()) {
                org.json.JSONArray a = new org.json.JSONArray();
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("id", "1");
                o.put("name", "Я");
                o.put("color", 0xFFFF7A18);
                a.put(o);
                return a;
            }
            return new org.json.JSONArray(raw);
        } catch (Exception e) {
            return new org.json.JSONArray();
        }
    }

    public static void setProfiles(Context c, org.json.JSONArray a) {
        get(c).edit().putString("profiles", a == null ? "[]" : a.toString()).apply();
    }

    public static String addProfile(Context c, String name, int color) {
        try {
            org.json.JSONArray a = profiles(c);
            String id = String.valueOf(System.currentTimeMillis() % 10000000);
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("id", id);
            o.put("name", name == null || name.isEmpty() ? ("Ребёнок " + (a.length() + 1)) : name);
            o.put("color", color);
            a.put(o);
            setProfiles(c, a);
            return id;
        } catch (Exception e) {
            return "1";
        }
    }

    private static String pkey(Context c, String key) {
        return "p_" + profileId(c) + "_" + key;
    }

    public static JSONObject watchLog(Context c) {
        try {
            return new JSONObject(get(c).getString(pkey(c, "watch_log"), "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static void setWatchLog(Context c, JSONObject o) {
        get(c).edit().putString(pkey(c, "watch_log"), o == null ? "{}" : o.toString()).apply();
    }

    public static JSONObject favoritesJson(Context c) {
        try {
            return new JSONObject(get(c).getString(pkey(c, "favorites"), "{\"items\":[]}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static void setFavoritesJson(Context c, JSONObject o) {
        get(c).edit().putString(pkey(c, "favorites"), o == null ? "{\"items\":[]}" : o.toString()).apply();
    }

    /** Сколько серий подряд можно включить без паузы с выбором: 1, 2 или 3. */
    public static int autoplayMax(Context c) {
        return get(c).getInt("autoplay_max", 2);
    }

    public static void setAutoplayMax(Context c, int n) {
        if (n < 1) n = 1;
        if (n > 3) n = 3;
        get(c).edit().putInt("autoplay_max", n).apply();
    }

    /** Родитель: одна серия и мягкое окончание, без автоперехода. */
    public static boolean oneEpisode(Context c) {
        return get(c).getBoolean("one_episode", false);
    }

    public static void setOneEpisode(Context c, boolean on) {
        get(c).edit().putBoolean("one_episode", on).apply();
    }

    /** Расстояние: выключено по умолчанию, камера не запускается. */
    public static boolean distanceEnabled(Context c) {
        return get(c).getBoolean("distance_enabled", false);
    }

    public static void setDistanceEnabled(Context c, boolean on) {
        get(c).edit().putBoolean("distance_enabled", on).apply();
    }

    public static float distanceScale(Context c) {
        return get(c).getFloat("distance_scale", 1f);
    }

    public static void setDistanceScale(Context c, float scale) {
        if (scale < 0.4f) scale = 0.4f;
        if (scale > 2.5f) scale = 2.5f;
        get(c).edit().putFloat("distance_scale", scale).apply();
    }
}
