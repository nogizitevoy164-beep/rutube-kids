package ru.evgeniy.multiki.adlog;

import org.json.JSONObject;

/**
 * Событие официального JS API плеера (postMessage → JsBridge).
 * Поля взяты из кода raichu-embed (handleAdvertStart/End/Load/Error) и документации embed.
 */
public final class PlayerAdEvent {
    public final String type;
    public final String rawData;
    public final String state;      // play / complete для rollState
    public final String aformat;    // preroll, midroll, postroll или preroll1 / playPreroll
    public final String axurl;      // urlTemplate, с которого плеер запрашивает рекламу
    public final String videoId;
    public final String did;
    public final String e;          // a_request / a_start / a_end / error
    public final String errorMessage;
    public final AdPosition position;
    public final boolean adPlaybackStart;
    public final boolean adPlaybackEnd;

    public PlayerAdEvent(String type, String rawData, String state, String aformat, String axurl,
                         String videoId, String did, String e, String errorMessage) {
        this.type = type;
        this.rawData = rawData;
        this.state = state;
        this.aformat = aformat;
        this.axurl = emptyToNull(axurl);
        this.videoId = emptyToNull(videoId);
        this.did = emptyToNull(did);
        this.e = emptyToNull(e);
        this.errorMessage = emptyToNull(errorMessage);
        this.position = AdPosition.fromRaw(firstNonEmpty(aformat, state));
        this.adPlaybackStart = isStart(type, state);
        this.adPlaybackEnd = isEnd(type, state);
    }

    public static PlayerAdEvent parse(String type, String dataJson) {
        JSONObject d = new JSONObject();
        if (dataJson != null && !dataJson.isEmpty() && !dataJson.equals("{}")) {
            try { d = new JSONObject(dataJson); } catch (Exception ignored) {}
        }
        String aformat = firstNonEmpty(d.optString("aformat", null), d.optString("type", null),
                d.optString("rollState", null), d.optString("name", null));
        String axurl = firstNonEmpty(d.optString("axurl", null), d.optString("urlTemplate", null),
                d.optString("url_template", null));
        if (axurl != null) axurl = axurl.trim();
        if (axurl != null && axurl.isEmpty()) axurl = null;
        return new PlayerAdEvent(
                type,
                dataJson,
                emptyToNull(d.optString("state", null)),
                emptyToNull(aformat),
                axurl,
                emptyToNull(d.optString("videoId", null)),
                emptyToNull(d.optString("did", null)),
                emptyToNull(d.optString("e", null)),
                emptyToNull(d.optString("errorMessage", null))
        );
    }

    public boolean isAdRelated() {
        if (type == null) return false;
        return type.startsWith("player:ad") || "player:rollState".equals(type)
                || "player:rollStateChange".equals(type) || "player:noad".equals(type);
    }

    private static boolean isStart(String type, String state) {
        if ("player:adStart".equals(type)) return true;
        return "player:rollState".equals(type) && "play".equals(state);
    }

    private static boolean isEnd(String type, String state) {
        if ("player:adEnd".equals(type) || "player:adError".equals(type)) return true;
        return "player:rollState".equals(type) && "complete".equals(state);
    }

    private static String firstNonEmpty(String... xs) {
        if (xs == null) return null;
        for (String x : xs) {
            if (x != null && !x.isEmpty() && !"null".equals(x)) return x;
        }
        return null;
    }

    private static String emptyToNull(String s) {
        if (s == null) return null;
        s = s.trim();
        return s.isEmpty() || "null".equals(s) ? null : s;
    }
}
