package ru.evgeniy.multiki.adlog;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Разбор поля advert из /api/play/options/{id}/.
 * Поддерживает массив v1 (живой ответ 01.12.2026 из РФ) и объект v2 (advert.video.ad_breaks),
 * который читает официальный JS плеера.
 */
public final class PlayOptionsAdvert {
    public String title;
    public Integer pgRatingAge;
    public String advertRuleId; // часто отсутствует (null в живых ответах 01.12.2026)
    public String schema;
    public final List<AdBreakSlot> breaks = new ArrayList<>();
    public String error;
    public boolean blocked;
    public String blockingRule;

    public static PlayOptionsAdvert parse(String json) {
        PlayOptionsAdvert out = new PlayOptionsAdvert();
        if (json == null || json.trim().isEmpty()) {
            out.error = "пустой JSON";
            return out;
        }
        try {
            JSONObject root = new JSONObject(json);
            out.title = root.optString("title", null);
            if (root.has("pg_rating") && root.get("pg_rating") instanceof JSONObject) {
                JSONObject pg = root.getJSONObject("pg_rating");
                if (pg.has("age") && !pg.isNull("age")) out.pgRatingAge = pg.getInt("age");
            }
            if (root.has("advert_rule_id") && !root.isNull("advert_rule_id")) {
                out.advertRuleId = String.valueOf(root.get("advert_rule_id"));
            }
            if (root.optJSONObject("detail") != null) {
                JSONObject d = root.getJSONObject("detail");
                if ("blocking_rule".equals(d.optString("type"))) {
                    out.blocked = true;
                    out.blockingRule = d.optString("name", null);
                }
            }
            if (!root.has("advert") || root.isNull("advert")) {
                if (!out.blocked) out.schema = "missing";
                return out;
            }
            Object adv = root.get("advert");
            if (adv instanceof JSONArray) {
                out.schema = "array_v1";
                JSONArray arr = (JSONArray) adv;
                for (int i = 0; i < arr.length(); i++) {
                    if (arr.get(i) instanceof JSONObject) {
                        out.breaks.add(parseV1(arr.getJSONObject(i)));
                    }
                }
            } else if (adv instanceof JSONObject) {
                out.schema = "object_v2";
                JSONObject obj = (JSONObject) adv;
                JSONObject video = obj.optJSONObject("video");
                JSONArray br = video != null ? video.optJSONArray("ad_breaks") : obj.optJSONArray("ad_breaks");
                if (video != null && video.has("rule_id") && !video.isNull("rule_id") && out.advertRuleId == null) {
                    out.advertRuleId = String.valueOf(video.get("rule_id"));
                }
                if (br != null) {
                    for (int i = 0; i < br.length(); i++) {
                        if (br.get(i) instanceof JSONObject) {
                            out.breaks.add(parseV2(br.getJSONObject(i)));
                        }
                    }
                }
            } else {
                out.schema = "unknown:" + adv.getClass().getSimpleName();
            }
        } catch (Exception e) {
            out.error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        return out;
    }

    private static AdBreakSlot parseV1(JSONObject b) {
        AdBreakSlot s = new AdBreakSlot();
        s.schema = "array_v1";
        s.name = b.optString("name", null);
        s.position = AdPosition.fromRaw(s.name);
        if (b.has("start") && !b.isNull("start")) s.start = b.optDouble("start");
        if (b.has("delay") && !b.isNull("delay")) s.delay = b.optDouble("delay");
        if (b.has("count") && !b.isNull("count")) s.count = b.optInt("count");
        collectTemplates(s, b.optString("url_template", null));
        return s;
    }

    private static AdBreakSlot parseV2(JSONObject b) {
        AdBreakSlot s = new AdBreakSlot();
        s.schema = "object_v2";
        s.name = b.optString("name", b.optString("type", null));
        s.position = AdPosition.fromRaw(s.name);
        JSONArray tpls = b.optJSONArray("url_templates");
        if (tpls != null) {
            for (int i = 0; i < tpls.length(); i++) {
                if (tpls.get(i) instanceof JSONObject) {
                    collectTemplates(s, tpls.getJSONObject(i).optString("url_template", null));
                }
            }
        }
        return s;
    }

    private static void collectTemplates(AdBreakSlot s, String template) {
        if (template == null || template.isEmpty()) return;
        for (String part : template.split("#")) {
            if (part == null || part.isEmpty()) continue;
            s.urlTemplates.add(part);
            String host = VastParser.hostOf(part);
            if (host != null && !s.hosts.contains(host)) s.hosts.add(host);
        }
    }

    public Set<String> allHosts() {
        Set<String> h = new LinkedHashSet<>();
        for (AdBreakSlot s : breaks) h.addAll(s.hosts);
        return h;
    }
}
