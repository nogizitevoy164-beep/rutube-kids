package ru.evgeniy.multiki;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class FreeFilm {
    public final String id;
    public final String title;
    public final int year;
    public final String ageBand;
    public final String language;
    public final int durationSec;
    public final String license;
    public final String licenseUrl;
    public final String licensor;
    public final String sourceName;
    public final String sourcePage;
    public final String officialPage;
    public final String downloadUrl;
    public final String filename;
    public final long bytes;
    public final String poster;
    public final String attribution;
    public final String note;

    public FreeFilm(JSONObject o) {
        id = o.optString("id");
        title = o.optString("title");
        year = o.optInt("year");
        ageBand = AgeBand.normalize(o.optString("age_band"), 0);
        language = o.optString("language");
        durationSec = o.optInt("duration_sec");
        license = o.optString("license");
        licenseUrl = o.optString("license_url");
        licensor = o.optString("licensor");
        sourceName = o.optString("source_name");
        sourcePage = o.optString("source_page");
        officialPage = o.optString("official_page");
        downloadUrl = o.optString("download_url");
        filename = o.optString("filename");
        bytes = o.optLong("bytes");
        poster = o.optString("poster");
        attribution = o.optString("attribution");
        note = o.optString("note");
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
        if (band == null) return all;
        List<FreeFilm> out = new ArrayList<>();
        for (FreeFilm f : all) if (band.equals(f.ageBand)) out.add(f);
        return out;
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
