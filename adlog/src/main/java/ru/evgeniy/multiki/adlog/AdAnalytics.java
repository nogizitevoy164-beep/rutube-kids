package ru.evgeniy.multiki.adlog;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Детерминированная сводка журнала рекламы для UI и экспорта. */
public final class AdAnalytics {
    public static final class Summary {
        public int total;
        public int completed;
        public int skipped;
        public int errors;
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
        for (AdImpression i : rows) {
            if (i == null) continue;
            s.total++;
            if (i.completed) s.completed++;
            if (i.skipped) s.skipped++;
            if (i.error) s.errors++;
            if (i.durationSeconds != null && i.durationSeconds > 0) s.durationSeconds += i.durationSeconds;
            add(s.platforms, value(i.platform, "Не определено"));
            add(s.brands, value(i.brand, value(i.advertiser, "Не определён")));
        }
        return s;
    }

    private static void add(Map<String, Integer> map, String key) {
        map.put(key, map.containsKey(key) ? map.get(key) + 1 : 1);
    }

    private static String value(String first, String fallback) {
        return first == null || first.trim().isEmpty() ? fallback : first;
    }
}
