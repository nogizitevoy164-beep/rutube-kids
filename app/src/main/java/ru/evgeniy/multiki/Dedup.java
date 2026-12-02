package ru.evgeniy.multiki;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Убирает повторы: тот же id или одно и то же нормализованное название + длительность (перезаливы). */
public class Dedup {
    private static final Pattern JUNK = Pattern.compile(
            "(?i)(\\b(1080p|720p|480p|360p|2160p|4k|hd|fullhd|remaster|ремастер|ремастерд)\\b|"
                    + "\\bсерия\\s*\\d+\\b|\\bs\\d+e\\d+\\b|\\be\\d+\\b|\\[[^\\]]*\\]|\\([^\\)]*\\))");
    private static final Pattern NON_LETTERS = Pattern.compile("[^a-zа-яё0-9]+");

    public static String normTitle(String title) {
        if (title == null) return "";
        String s = title.toLowerCase(new Locale("ru"));
        s = s.replace('ё', 'е');
        s = JUNK.matcher(s).replaceAll(" ");
        s = NON_LETTERS.matcher(s).replaceAll(" ");
        s = s.trim().replaceAll("\\s+", " ");
        return s;
    }

    public static String key(Episode e) {
        if (e == null) return "";
        if (e.id != null && !e.id.isEmpty()) return "id:" + e.id;
        return titleDurKey(e);
    }

    public static String titleDurKey(Episode e) {
        int dur = e.duration;
        // округляем до 5 секунд, чтобы чуть разные перезаливы совпали
        if (dur > 0) dur = (int) (Math.round(dur / 5.0) * 5);
        return "t:" + normTitle(e.title) + "|d:" + dur;
    }

    public static List<Episode> unique(List<Episode> src) {
        return unique(src, null);
    }

    public static List<Episode> unique(List<Episode> src, String excludeId) {
        List<Episode> out = new ArrayList<>();
        if (src == null) return out;
        Set<String> seenId = new HashSet<>();
        Set<String> seenTitle = new HashSet<>();
        if (excludeId != null && !excludeId.isEmpty()) seenId.add(excludeId);
        for (Episode e : src) {
            if (e == null || e.id == null || e.id.isEmpty()) continue;
            if (excludeId != null && excludeId.equals(e.id)) continue;
            if (!seenId.add(e.id)) continue;
            String td = titleDurKey(e);
            // если длительность неизвестна, дедуп только по id (название может совпасть у разных серий)
            if (e.duration > 0 && !seenTitle.add(td)) continue;
            out.add(e);
        }
        return out;
    }
}
