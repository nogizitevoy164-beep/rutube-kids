package ru.evgeniy.multiki;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FreeFilm {
    public final String id;
    public final String title;
    public final int year;
    public final String ageBand;
    /** Verified age mark (0/6/12/16/18), or -1 when the source has none. */
    public final int ageRating;
    public final String language;
    public final int durationSec;
    public final String license;
    public final String licenseUrl;
    public final String licensor;
    public final String sourceName;
    public final String sourcePage;
    public final String officialPage;
    public final String downloadUrl;
    public final String streamUrl;
    public final String filename;
    public final long bytes;
    /** Cached poster URI for offline catalog display; remote poster stays as fallback. */
    public final String poster;
    public final String posterAttribution;
    public final String attribution;
    public final String licenseNote;
    public final String note;
    public final String parentNotice;

    public FreeFilm(JSONObject o) {
        id = o.optString("id");
        title = o.optString("title");
        year = o.optInt("year");
        String catalogAgeBand = o.optString("age_band", "");
        ageBand = AgeBand.isKnown(catalogAgeBand) ? catalogAgeBand : "";
        ageRating = parseAgeRating(o);
        language = o.optString("language");
        durationSec = o.optInt("duration_sec");
        license = o.optString("license");
        licenseUrl = o.optString("license_url");
        licensor = o.optString("licensor");
        sourceName = o.optString("source_name");
        sourcePage = o.optString("source_page");
        officialPage = o.optString("official_page");
        downloadUrl = o.optString("download_url");
        streamUrl = o.optString("stream_url").trim();
        filename = o.optString("filename");
        bytes = o.optLong("bytes");
        String remotePoster = o.optString("poster");
        String localPoster = o.optString("poster_local").trim();
        poster = localPoster.isEmpty() ? remotePoster
                : "file:///android_asset/" + localPoster.replaceFirst("^/+", "");
        posterAttribution = o.optString("poster_attribution");
        attribution = o.optString("attribution");
        licenseNote = o.optString("license_note");
        note = o.optString("note");
        parentNotice = o.optString("parent_notice");
    }

    /** Creates the episode metadata used by the shared parent-review gate. */
    public Episode toEpisode() {
        return new Episode("free:" + id, title, poster, durationSec, ageRating,
                0, 0, "local", parentNotice);
    }

    /** Keeps the source age mark when a downloaded copy is opened from its local file. */
    public Episode toPlaybackEpisode(String localUri) {
        return new Episode(localUri, title, poster, durationSec, ageRating,
                0, 0, "local", parentNotice);
    }

    /** Online playback is restricted to the official PeerTube video-object path. */
    public boolean hasOfficialOnlineStream() {
        Uri uri = Uri.parse(streamUrl);
        return "https".equalsIgnoreCase(uri.getScheme())
                && "video.blender.org".equalsIgnoreCase(uri.getHost())
                && uri.getPath() != null
                && uri.getPath().startsWith("/object-storage/web_videos/");
    }

    private static int parseAgeRating(JSONObject o) {
        Object raw = o.opt("age_rating");
        if (raw instanceof Number) {
            int rating = ((Number) raw).intValue();
            return isSupportedAgeRating(rating) ? rating : -1;
        }
        if (raw instanceof String) {
            String value = ((String) raw).trim().replace("+", "");
            try {
                int rating = Integer.parseInt(value);
                return isSupportedAgeRating(rating) ? rating : -1;
            } catch (NumberFormatException ignored) {
                return -1;
            }
        }
        return -1;
    }

    private static boolean isSupportedAgeRating(int rating) {
        return rating == 0 || rating == 6 || rating == 12 || rating == 16 || rating == 18;
    }

    public static String intro(Context ctx) {
        try {
            return root(ctx).optString("intro");
        } catch (Exception e) {
            return "";
        }
    }

    public static String honesty(Context ctx) {
        try {
            return root(ctx).optString("honesty");
        } catch (Exception e) {
            return "";
        }
    }

    public static List<FreeFilm> all(Context ctx) {
        List<FreeFilm> out = new ArrayList<>();
        try {
            JSONArray arr = root(ctx).optJSONArray("films");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(new FreeFilm(o));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static List<FreeFilm> forAge(Context ctx, String band) {
        List<FreeFilm> all = all(ctx);
        List<FreeFilm> out = new ArrayList<>();
        for (FreeFilm f : all) if (AgeBand.isAtMost(f.ageBand, band)) out.add(f);
        return out;
    }

    /** Applies the child age ceiling and the catalog's existing source/title/format filters. */
    public static List<FreeFilm> filterForCatalog(List<FreeFilm> films, String childBand,
                                                   String sourceFilter, String titleFilter,
                                                   String formatFilter) {
        List<FreeFilm> out = new ArrayList<>();
        if (films == null || !AgeBand.isKnown(childBand)) return out;
        String source = normalized(sourceFilter);
        String title = normalized(titleFilter);
        String format = formatFilter == null ? "" : formatFilter;
        for (FreeFilm film : films) {
            if (film == null || !AgeBand.isAtMost(film.ageBand, childBand)) continue;
            boolean sourceOk = source.isEmpty() || contains(film.sourceName, source);
            boolean titleOk = title.isEmpty() || contains(film.title, title);
            boolean formatOk = format.isEmpty()
                    || ("short".equals(format) && film.durationSec > 0 && film.durationSec < 2400)
                    || ("classic".equals(format) && film.year > 0 && film.year < 1950)
                    || ("silent".equals(format) && contains(film.language, "без"));
            if (sourceOk && titleOk && formatOk) out.add(film);
        }
        return out;
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private static String normalized(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static JSONObject root(Context ctx) throws Exception {
        try (InputStream in = ctx.getAssets().open("free_legal.json")) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new JSONObject(bos.toString(StandardCharsets.UTF_8.name()));
        }
    }
}
