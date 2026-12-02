package ru.evgeniy.multiki.adlog;

import java.net.URI;
import java.util.Locale;

/**
 * Что можно запросить, чтобы сохранить описание рекламы, не скачивая HLS,
 * не вызывая пиксели показа и не проксируя поток плеера.
 */
public final class VastFetchPolicy {
    public static final int MAX_BYTES = 1_048_576;

    private VastFetchPolicy() {}

    public static boolean allows(String url) {
        return reasonDenied(url) == null;
    }

    public static String reasonDenied(String url) {
        if (url == null || url.trim().isEmpty()) return "пустой URL";
        String u = url.trim();
        if (u.contains("{{") && u.contains("}}")) {
            return "шаблон с неподставленными макросами ({{…}}), «сырой» GET даст не тот запрос, что у плеера";
        }
        URI uri;
        try {
            uri = URI.create(u);
        } catch (Exception e) {
            return "некорректный URL";
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme) && !"http".equals(scheme)) return "схема не http(s)";
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        String path = (uri.getPath() == null ? "" : uri.getPath()).toLowerCase(Locale.ROOT);
        String q = (uri.getRawQuery() == null ? "" : uri.getRawQuery()).toLowerCase(Locale.ROOT);
        String all = (path + "?" + q);
        if (path.endsWith(".m3u8") || path.endsWith(".mp4") || path.endsWith(".ts") || all.contains("m3u8")) {
            return "это похоже на видеопоток, а не на описание VAST";
        }
        if (all.contains("impression") || all.contains("clicktracking") || all.contains("/track")
                || host.contains("goya.rutube.ru") || all.contains("adonline")) {
            return "это похоже на пиксель показа или аналитику, а не на описание VAST";
        }
        // Известные описания рекламы RUTUBE / AdFox. Прочие хосты — только если в пути есть /ad или vast.
        if (host.equals("a.rutube.ru") || host.equals("playoptions.rutube.ru")
                || host.endsWith(".adfox.ru") || host.contains("adfox")
                || path.contains("/ad") || path.contains("vast") || all.contains("vast")) {
            return null;
        }
        return "хост не похож на известный источник VAST; чтобы не дергать чужие пиксели, запрос пропущен";
    }
}
