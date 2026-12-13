package ru.evgeniy.multiki;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Публичные эндпоинты RUTUBE:
 *  GET /api/metainfo/tv/{id}/video/?page=&limit=
 *  GET /api/video/person/{channelId}/?page=&format=json
 * Официальный плеер: https://rutube.ru/play/embed/{id}
 *
 * Важно: у официальных детских роликов RUTUBE часто стоит pg_rating.age=12,
 * хотя это те же мультфильмы 0+ / 6+. Жёсткий порог «старше 6 не показывать»
 * обнуляет целые каналы (Бурёнка Даша, Дуда и Дада, «Спокойной ночи, малыши!»).
 * Поэтому из белого списка убираем только 16+, 18+, 18+ is_adult, платное и эфиры.
 */
public class RutubeApi {
    public static final String TAG = "Multiki";
    public static final String UA =
            "Mozilla/5.0 (Linux; Android 15; RMX3830) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36";
    private static final int CONNECT_MS = 15000;
    private static final int READ_MS = 20000;
    /** Жёсткий порог: 16+ и старше скрываем. 12+ с официального канала оставляем. */
    public static final int HARD_MAX_AGE = 15;

    public static class Page {
        public final List<Episode> items;
        public final boolean hasNext;
        public final int page;
        public final int rawCount;
        public final int filteredOut;
        public final String source;
        /** True only when the API response contained the expected results array. */
        public final boolean responseValid;
        /** True when this response (or the complete fallback chain) proves the first page is complete. */
        public final boolean probeComplete;

        public Page(List<Episode> items, boolean hasNext, int page, int rawCount, int filteredOut, String source) {
            this(items, hasNext, page, rawCount, filteredOut, source, false, false);
        }

        public Page(List<Episode> items, boolean hasNext, int page, int rawCount, int filteredOut,
                    String source, boolean responseValid, boolean probeComplete) {
            this.items = items;
            this.hasNext = hasNext;
            this.page = page;
            this.rawCount = rawCount;
            this.filteredOut = filteredOut;
            this.source = source == null ? "" : source;
            this.responseValid = responseValid;
            this.probeComplete = probeComplete;
        }
    }

    public static JSONObject getJson(String url) throws Exception {
        Exception last = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            try {
                c.setConnectTimeout(CONNECT_MS);
                c.setReadTimeout(READ_MS);
                c.setInstanceFollowRedirects(true);
                c.setRequestMethod("GET");
                c.setRequestProperty("User-Agent", UA);
                c.setRequestProperty("Accept", "application/json");
                c.setRequestProperty("Referer", "https://rutube.ru/");
                c.setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9");
                int code = c.getResponseCode();
                InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                if (in == null) throw new RuntimeException("HTTP " + code + " пустой ответ");
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                String body = bos.toString(StandardCharsets.UTF_8.name());
                Log.i(TAG, "HTTP " + code + " " + body.length() + "b " + url);
                if (code >= 400) throw new RuntimeException("HTTP " + code + ": " + trim(body, 180));
                String t = body.trim();
                if (t.isEmpty() || t.startsWith("<")) {
                    throw new RuntimeException("Ответ не JSON: " + trim(t, 120));
                }
                return new JSONObject(body);
            } catch (Exception e) {
                last = e;
                Log.e(TAG, "getJson попытка " + attempt + " " + url + " : " + e);
            } finally {
                c.disconnect();
            }
        }
        throw last != null ? last : new RuntimeException("не удалось запросить " + url);
    }

    public static Page tvPage(String tvId, int page, Integer season) throws Exception {
        StringBuilder sb = new StringBuilder("https://rutube.ru/api/metainfo/tv/");
        sb.append(tvId).append("/video/?format=json&limit=40&page=").append(page);
        sb.append("&sort=series_a");
        if (season != null) sb.append("&season=").append(season);
        return parseVideoPage(getJson(sb.toString()), page, null, null, "tv:" + tvId);
    }

    public static Page channelPage(String channelId, int page, String titleFilter) throws Exception {
        String url = "https://rutube.ru/api/video/person/" + channelId
                + "/?format=json&limit=40&page=" + page;
        return parseVideoPage(getJson(url), page, titleFilter, null, "channel:" + channelId);
    }

    public static Page searchOfficial(String query, Collection<String> officialIds, String titleFilter, int page) throws Exception {
        String url = "https://rutube.ru/api/search/video/?query="
                + URLEncoder.encode(query, "UTF-8") + "&page=" + page + "&limit=30";
        return parseVideoPage(getJson(url), page, titleFilter, officialIds, "search:" + query);
    }

    public static Page loadShowPage(ShowItem show, int page, Integer season, Collection<String> officialIds) throws Exception {
        if (show == null || "local".equals(show.type)) {
            return new Page(new ArrayList<>(), false, page, 0, 0, "local");
        }
        if ("channel".equals(show.type)) {
            return channelPage(show.rutubeId, page, emptyToNull(show.titleFilter));
        }
        Page p = tvPage(show.rutubeId, page, season);
        if (p.rawCount > 0 || page != 1 || p.hasNext) return p;
        // A missing results array is an API/schema failure, never proof that
        // this show has no episodes. Fallback routes may still find episodes.
        boolean verifiedEmpty = p.responseValid && !p.hasNext;
        String filter = emptyToNull(show.titleFilter);
        if (show.channelId != null && !show.channelId.isEmpty()) {
            Log.i(TAG, "TV пустой для " + show.id + " (" + show.title + "), запасной путь — канал " + show.channelId
                    + " фильтр=" + filter);
            Page ch = channelPage(show.channelId, 1, filter);
            if (ch.rawCount > 0 || ch.hasNext) return ch;
            verifiedEmpty &= ch.responseValid && !ch.hasNext;
            Log.i(TAG, "канал тоже пуст по фильтру, пробуем поиск только по официальным каналам");
        }
        if (officialIds != null && !officialIds.isEmpty() && show.title != null && !show.title.isEmpty()) {
            Page s = searchOfficial(show.title, officialIds, filter, 1);
            if (s.rawCount > 0 || s.hasNext) return s;
            verifiedEmpty &= s.responseValid && !s.hasNext;
        }
        return new Page(new ArrayList<>(), false, 1, 0, 0, "empty-fallback:" + show.id,
                verifiedEmpty, verifiedEmpty);
    }

    /**
     * Белый список уже проверен. Скрываем только явно взрослое/платное/эфир
     * и рейтинг 16+. Рейтинг 12+ на детских каналах RUTUBE часто ошибочный.
     */
    public static boolean allowed(JSONObject v) {
        if (v.optBoolean("is_adult", false)) return false;
        if (v.optBoolean("is_paid", false)) return false;
        if (v.optBoolean("is_livestream", false) || v.optBoolean("is_on_air", false)) return false;
        JSONObject pg = v.optJSONObject("pg_rating");
        if (pg != null && pg.has("age")) {
            int age = pg.optInt("age", -1);
            if (age > HARD_MAX_AGE) return false;
        }
        return true;
    }

    static int ratingAge(JSONObject video) {
        if (video == null) return -1;
        JSONObject pg = video.optJSONObject("pg_rating");
        return pg == null || !pg.has("age") ? -1 : pg.optInt("age", -1);
    }

    private static String emptyToNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s;
    }

    private static boolean titleOk(String title, String filter) {
        if (filter == null || filter.isEmpty()) return true;
        if (title == null) return false;
        return title.toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT));
    }

    /** Трейлеры и тизеры не являются сериями мультфильма для детского каталога. */
    public static boolean isTrailerTitle(String title) {
        if (title == null) return false;
        String t = title.toLowerCase(Locale.ROOT);
        return t.contains("трейлер") || t.contains("тизер") || t.contains("teaser")
                || t.contains("trailer") || t.contains("анонс");
    }

    static Page parseVideoPage(JSONObject root, int page, String titleFilter, Collection<String> officialAuthors, String source) {
        List<Episode> items = new ArrayList<>();
        JSONArray arr = root.optJSONArray("results");
        int raw = arr == null ? 0 : arr.length();
        int filtered = 0;
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject v = arr.optJSONObject(i);
                if (v == null) { filtered++; continue; }
                if (!allowed(v)) { filtered++; continue; }
                String title = v.optString("title", "");
                if (isTrailerTitle(title)) { filtered++; continue; }
                if (!titleOk(title, titleFilter)) { filtered++; continue; }
                if (officialAuthors != null && !officialAuthors.isEmpty()) {
                    JSONObject a = v.optJSONObject("author");
                    String aid = a == null ? "" : String.valueOf(a.opt("id"));
                    if (!officialAuthors.contains(aid)) {
                        filtered++;
                        continue;
                    }
                }
                String id = v.optString("id", "");
                if (id.isEmpty()) { filtered++; continue; }
                String thumb = thumbnailUrl(v);
                int duration = v.optInt("duration", 0);
                int age = ratingAge(v);
                items.add(new Episode(id, title, thumb, duration, age, v.optInt("season", 0), v.optInt("episode", 0)));
            }
        }
        boolean hasNext = root.optBoolean("has_next", false);
        Log.i(TAG, "parse " + source + " page=" + page + " raw=" + raw + " kept=" + items.size()
                + " filtered=" + filtered + " has_next=" + hasNext
                + (titleFilter != null ? " title_filter=" + titleFilter : ""));
        boolean valid = arr != null;
        return new Page(items, hasNext, page, raw, filtered, source, valid, valid && !hasNext);
    }

    static String thumbnailUrl(JSONObject video) {
        if (video == null) return "";
        String thumb = imageUrl(video.opt("thumbnail_url"));
        return thumb.isEmpty() ? imageUrl(video.opt("picture_url")) : thumb;
    }

    private static String imageUrl(Object value) {
        if (value == null || value == JSONObject.NULL) return "";
        String url = String.valueOf(value).trim();
        return "null".equalsIgnoreCase(url) ? "" : url;
    }

    private static String trim(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n);
    }
}
