package ru.evgeniy.multiki.adlog;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Одна запись журнала: один показ (или попытка) рекламы. */
public final class AdImpression {
    public String id = UUID.randomUUID().toString();
    public ZonedDateTime startedAt = MoscowTime.now();
    public ZonedDateTime endedAt;
    public ShowContext show;
    public AdPosition position = AdPosition.UNKNOWN;
    public String aformat;
    public String advertiser;
    public String brand;
    public final List<String> erids = new ArrayList<>();
    public String platform;
    public String duration;
    public Double durationSeconds;
    public String creativeId;
    public String mediaUrl;
    public String mediaType;
    public String clickThrough;
    public final List<String> landingUrls = new ArrayList<>();
    public String vastFileName;
    public String vastSha256;
    public int vastBytes;
    public String source;
    public String axurl;
    public String playerVideoId;
    public String did;
    public Integer pgRatingAge;
    public String fetchError;
    public String notes;
    public final List<String> eventLog = new ArrayList<>();
    public boolean completed;
    public boolean skipped;
    public boolean error;

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("timeMoscow", startedAt == null ? JSONObject.NULL : MoscowTime.format(startedAt));
        o.put("timeMoscowIso", startedAt == null ? JSONObject.NULL : startedAt.format(MoscowTime.ISO));
        o.put("timeUtc", startedAt == null ? JSONObject.NULL : startedAt.toInstant().toString());
        o.put("endedAtMoscow", endedAt == null ? JSONObject.NULL : MoscowTime.format(endedAt));
        if (show != null) {
            o.put("showId", nz(show.showId));
            o.put("showTitle", nz(show.showTitle));
            o.put("episodeId", nz(show.episodeId));
            o.put("episodeTitle", nz(show.episodeTitle));
            o.put("rutubeVideoId", nz(show.rutubeVideoId));
        } else {
            o.put("showId", JSONObject.NULL);
            o.put("showTitle", JSONObject.NULL);
            o.put("episodeId", JSONObject.NULL);
            o.put("episodeTitle", JSONObject.NULL);
            o.put("rutubeVideoId", JSONObject.NULL);
        }
        o.put("position", position.wireName());
        o.put("aformat", nz(aformat));
        o.put("advertiser", nz(advertiser));
        o.put("brand", nz(brand));
        o.put("erid", erids.isEmpty() ? JSONObject.NULL : String.join(",", erids));
        o.put("erids", new JSONArray(erids));
        o.put("platform", nz(platform));
        o.put("duration", nz(duration));
        if (durationSeconds != null) o.put("durationSeconds", durationSeconds); else o.put("durationSeconds", JSONObject.NULL);
        o.put("creativeId", nz(creativeId));
        o.put("mediaUrl", nz(mediaUrl));
        o.put("mediaType", nz(mediaType));
        o.put("clickThrough", nz(clickThrough));
        o.put("landingUrls", new JSONArray(landingUrls));
        o.put("vastFile", nz(vastFileName));
        o.put("vastSha256", nz(vastSha256));
        o.put("vastBytes", vastBytes);
        o.put("source", nz(source));
        o.put("axurl", nz(axurl));
        o.put("playerVideoId", nz(playerVideoId));
        o.put("did", nz(did));
        if (pgRatingAge != null) o.put("pgRatingAge", pgRatingAge); else o.put("pgRatingAge", JSONObject.NULL);
        o.put("fetchError", nz(fetchError));
        o.put("notes", nz(notes));
        o.put("completed", completed);
        o.put("skipped", skipped);
        o.put("error", error);
        o.put("events", new JSONArray(eventLog));
        return o;
    }

    public static AdImpression fromJson(JSONObject o) {
        AdImpression i = new AdImpression();
        i.id = o.optString("id", i.id);
        String iso = o.optString("timeMoscowIso", null);
        if (iso != null && !iso.isEmpty() && !"null".equals(iso)) {
            i.startedAt = ZonedDateTime.parse(iso);
        } else if (o.has("timeUtc") && !o.isNull("timeUtc")) {
            i.startedAt = MoscowTime.ofInstant(Instant.parse(o.getString("timeUtc")));
        }
        String endIso = o.optString("endedAtMoscow", null);
        i.show = new ShowContext(
                empty(o, "showId"), empty(o, "showTitle"), empty(o, "episodeId"),
                empty(o, "episodeTitle"), empty(o, "rutubeVideoId"),
                o.has("pgRatingAge") && !o.isNull("pgRatingAge") ? o.getInt("pgRatingAge") : null);
        i.position = AdPosition.fromRaw(o.optString("position", "unknown"));
        i.aformat = empty(o, "aformat");
        i.advertiser = empty(o, "advertiser");
        i.brand = empty(o, "brand");
        if (o.has("erids")) {
            JSONArray a = o.optJSONArray("erids");
            if (a != null) for (int k = 0; k < a.length(); k++) i.erids.add(a.getString(k));
        } else if (o.has("erid") && !o.isNull("erid")) {
            for (String p : o.getString("erid").split(",")) if (!p.isEmpty()) i.erids.add(p);
        }
        i.platform = empty(o, "platform");
        i.duration = empty(o, "duration");
        if (o.has("durationSeconds") && !o.isNull("durationSeconds")) i.durationSeconds = o.getDouble("durationSeconds");
        i.creativeId = empty(o, "creativeId");
        i.mediaUrl = empty(o, "mediaUrl");
        i.mediaType = empty(o, "mediaType");
        i.clickThrough = empty(o, "clickThrough");
        JSONArray lands = o.optJSONArray("landingUrls");
        if (lands != null) for (int k = 0; k < lands.length(); k++) i.landingUrls.add(lands.getString(k));
        i.vastFileName = empty(o, "vastFile");
        i.vastSha256 = empty(o, "vastSha256");
        i.vastBytes = o.optInt("vastBytes", 0);
        i.source = empty(o, "source");
        i.axurl = empty(o, "axurl");
        i.playerVideoId = empty(o, "playerVideoId");
        i.did = empty(o, "did");
        if (o.has("pgRatingAge") && !o.isNull("pgRatingAge")) i.pgRatingAge = o.getInt("pgRatingAge");
        i.fetchError = empty(o, "fetchError");
        i.notes = empty(o, "notes");
        i.completed = o.optBoolean("completed", false);
        i.skipped = o.optBoolean("skipped", false);
        i.error = o.optBoolean("error", false);
        JSONArray ev = o.optJSONArray("events");
        if (ev != null) for (int k = 0; k < ev.length(); k++) i.eventLog.add(ev.getString(k));
        return i;
    }

    public void applyVast(VastFields f) {
        if (f == null) return;
        if (advertiser == null || advertiser.isEmpty()) advertiser = f.advertiser;
        if (brand == null || brand.isEmpty()) brand = f.brandGuess;
        if (duration == null) duration = f.duration;
        if (durationSeconds == null) durationSeconds = f.durationSeconds;
        if (creativeId == null) creativeId = f.creativeId;
        if (mediaUrl == null) mediaUrl = f.mediaUrl;
        if (mediaType == null) mediaType = f.mediaType;
        if (clickThrough == null || clickThrough.isEmpty()) clickThrough = f.clickThrough;
        for (String e : f.erids) if (!erids.contains(e)) erids.add(e);
        for (String u : f.landingUrls) if (!landingUrls.contains(u)) landingUrls.add(u);
        if (platform == null) platform = guessPlatform(f.adSystem, f.hosts);
        if (f.parseError != null) {
            fetchError = (fetchError == null ? "" : fetchError + "; ") + "parse: " + f.parseError;
        }
    }

    public static String guessPlatform(String adSystem, List<String> hosts) {
        String sys = adSystem == null ? "" : adSystem.toLowerCase();
        if (sys.contains("buzzoola")) return "Buzzoola";
        if (sys.contains("getintent") || sys.contains("get intent")) return "GetIntent";
        if (sys.contains("adfox")) return "AdFox";
        if (hosts != null) {
            for (String h : hosts) {
                String x = h.toLowerCase();
                if (x.contains("buzzoola")) return "Buzzoola";
                if (x.contains("getintent") || x.contains("adhigh")) return "GetIntent";
                if (x.contains("adfox") || x.contains("playoptions.rutube.ru")) return "AdFox";
                if (x.equals("a.rutube.ru")) return "Rutube a.rutube.ru";
            }
        }
        return emptyToNull(adSystem);
    }

    public String csvRow() {
        return String.join(",",
                csv(id),
                csv(startedAt == null ? "" : MoscowTime.format(startedAt)),
                csv(show == null ? "" : show.showId),
                csv(show == null ? "" : show.showTitle),
                csv(show == null ? "" : show.episodeId),
                csv(show == null ? "" : show.episodeTitle),
                csv(show == null ? "" : show.rutubeVideoId),
                csv(position.wireName()),
                csv(aformat),
                csv(advertiser),
                csv(brand),
                csv(String.join(" ", erids)),
                csv(platform),
                csv(duration),
                csv(creativeId),
                csv(clickThrough),
                csv(vastFileName),
                csv(vastSha256),
                csv(source),
                csv(fetchError)
        );
    }

    public static final String CSV_HEADER =
            "id,time_moscow,show_id,show_title,episode_id,episode_title,rutube_video_id," +
            "position,aformat,advertiser,brand,erid,platform,duration,creative_id,click_through," +
            "vast_file,vast_sha256,source,fetch_error";

    private static Object nz(String s) {
        return s == null ? JSONObject.NULL : s;
    }

    private static String empty(JSONObject o, String k) {
        if (!o.has(k) || o.isNull(k)) return null;
        String s = o.optString(k, null);
        return (s == null || s.isEmpty() || "null".equals(s)) ? null : s;
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isEmpty()) ? null : s;
    }

    private static String csv(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
