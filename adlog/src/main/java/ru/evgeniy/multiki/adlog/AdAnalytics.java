package ru.evgeniy.multiki.adlog;

import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Детерминированная сводка журнала рекламы для UI и экспорта. */
public final class AdAnalytics {
    public static final class Summary {
        public int total;
        public int completed;
        public int skipped;
        public int errors;
        public int uniqueCreatives;
        public double durationSeconds;
        public final Map<String, Integer> platforms = new LinkedHashMap<>();
        public final Map<String, Integer> brands = new LinkedHashMap<>();

        public int completionPercent() {
            return total == 0 ? 0 : Math.round(completed * 100f / total);
        }
    }

    private AdAnalytics() {}

    public static Summary summarize(List<AdImpression> rows) {
        Summary s = new Summary();
        if (rows == null) return s;
        Set<String> creatives = new HashSet<>();
        for (AdImpression i : rows) {
            if (i == null) continue;
            s.total++;
            if (i.completed) s.completed++;
            if (i.skipped) s.skipped++;
            if (i.error) s.errors++;
            if (i.durationSeconds != null && i.durationSeconds > 0) s.durationSeconds += i.durationSeconds;
            String creative = key(i);
            if (creative != null) creatives.add(creative);
            add(s.platforms, value(i.platform, "Не определено"));
            add(s.brands, value(i.brand, value(i.advertiser, "Не определён")));
        }
        s.uniqueCreatives = creatives.size();
        return s;
    }

    private static String key(AdImpression i) {
        if (i.creativeId != null && !i.creativeId.trim().isEmpty()) return "creative:" + i.creativeId.trim();
        if (i.mediaUrl != null && !i.mediaUrl.trim().isEmpty()) return "media:" + i.mediaUrl.trim();
        return null;
    }

    private static void add(Map<String, Integer> map, String key) {
        map.put(key, map.containsKey(key) ? map.get(key) + 1 : 1);
    }

    private static String value(String first, String fallback) {
        return first == null || first.trim().isEmpty() ? fallback : first;
    }
}
