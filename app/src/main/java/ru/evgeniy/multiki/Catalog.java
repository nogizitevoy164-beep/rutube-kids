package ru.evgeniy.multiki;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Catalog {
    public final int maxAge;
    public final List<ShowItem> shows;

    public Catalog(int maxAge, List<ShowItem> shows) {
        this.maxAge = maxAge;
        this.shows = shows;
    }

    public static Catalog load(Context ctx) {
        try (InputStream in = ctx.getAssets().open("channels.json")) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            JSONObject root = new JSONObject(bos.toString(StandardCharsets.UTF_8.name()));
            int maxAge = root.optInt("max_age", 6);
            JSONArray arr = root.getJSONArray("shows");
            List<ShowItem> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String topics = "";
                if (o.has("topics")) {
                    org.json.JSONArray ta = o.optJSONArray("topics");
                    if (ta != null) {
                        StringBuilder sb = new StringBuilder();
                        for (int ti = 0; ti < ta.length(); ti++) {
                            if (sb.length() > 0) sb.append(",");
                            sb.append(ta.optString(ti));
                        }
                        topics = sb.toString();
                    } else {
                        topics = o.optString("topics", "");
                    }
                }
                String poster = o.optString("poster", "");
                // Локальные обложки — основной источник для детского каталога:
                // CDN Rutube может быть недоступен или вернуть устаревший URL.
                String localPoster = "file:///android_asset/covers/" + o.getString("id") + ".jpg";
                try (InputStream ignored = ctx.getAssets().open("covers/" + o.getString("id") + ".jpg")) {
                    poster = localPoster;
                } catch (Exception ignored) {
                    // Для остальных карточек оставляем удалённую обложку.
                }
                list.add(new ShowItem(
                        o.getString("id"),
                        o.getString("title"),
                        o.getString("type"),
                        o.getString("rutube_id"),
                        o.optString("channel_id", o.optString("rutube_id")),
                        o.optString("channel_name", ""),
                        o.optInt("age", 0),
                        o.optBoolean("official", true),
                        o.optString("title_filter", ""),
                        poster,
                        o.optString("age_band", ""),
                        o.optBoolean("calm", false),
                        topics
                ));
            }
            return new Catalog(maxAge, list);
        } catch (Exception e) {
            return new Catalog(6, new ArrayList<>());
        }
    }

    public Set<String> officialChannelIds() {
        Set<String> ids = new HashSet<>();
        for (ShowItem s : shows) {
            if (s.channelId != null && !s.channelId.isEmpty()) ids.add(s.channelId);
            if ("channel".equals(s.type) && s.rutubeId != null && !s.rutubeId.isEmpty()) ids.add(s.rutubeId);
        }
        return ids;
    }

    public static ShowItem localTile() {
        return new ShowItem("local", "На телефоне", "local", "", "", "", 0, true, "", "");
    }

    public static ShowItem freeTile(Context context) {
        return new ShowItem("free", context.getString(R.string.free_legal), "free", "", "", "", 0, true, "", "");
    }

    public ShowItem byId(String id) {
        if (id == null) return null;
        for (ShowItem s : shows) if (id.equals(s.id)) return s;
        return null;
    }

    public List<ShowItem> filtered(String query) {
        if (query == null || query.trim().isEmpty()) return shows;
        String q = query.trim().toLowerCase();
        List<ShowItem> out = new ArrayList<>();
        for (ShowItem s : shows) {
            if (s.title.toLowerCase().contains(q) || (s.channelName != null && s.channelName.toLowerCase().contains(q))) {
                out.add(s);
            }
        }
        return out;
    }

    public List<ShowItem> calmShows() {
        List<ShowItem> out = new ArrayList<>();
        for (ShowItem s : shows) if (s.calm) out.add(s);
        return out;
    }

    public List<ShowItem> byTopic(String topic) {
        List<ShowItem> out = new ArrayList<>();
        for (ShowItem s : shows) if (s.hasTopic(topic)) out.add(s);
        return out;
    }

    public List<ShowItem> byAgeBand(String band) {
        List<ShowItem> out = new ArrayList<>();
        if (band == null) return out;
        for (ShowItem s : shows) if (band.equals(s.ageBand)) out.add(s);
        return out;
    }
}
