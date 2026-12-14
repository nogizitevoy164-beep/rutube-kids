package ru.evgeniy.multiki;

import java.net.URI;

/** Безопасная конфигурация локального/домашнего XTTS-сервиса. */
public final class XttsConfig {
    public static final String DEFAULT_ENDPOINT = "http://127.0.0.1:8020/tts_to_audio/";

    private XttsConfig() {}

    public static String normalize(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) return DEFAULT_ENDPOINT;
        if (!s.startsWith("http://") && !s.startsWith("https://")) return "";
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    public static boolean isValid(String raw) {
        String s = normalize(raw);
        if (s.isEmpty()) return false;
        try {
            URI u = new URI(s);
            return ("http".equalsIgnoreCase(u.getScheme()) || "https".equalsIgnoreCase(u.getScheme()))
                    && u.getHost() != null;
        } catch (Exception ignored) {
            return false;
        }
    }

    /** The default route exposed by daswer123/xtts-api-server. */
    public static boolean isXttsApiServer(String raw) {
        try {
            String path = new URI(normalize(raw)).getPath();
            if (path == null) return false;
            while (path.endsWith("/")) path = path.substring(0, path.length() - 1);
            return path.toLowerCase(java.util.Locale.ROOT).endsWith("/tts_to_audio");
        } catch (Exception ignored) {
            return false;
        }
    }

    /** Older app versions pointed the common XTTS server at a nonexistent /tts route. */
    public static String migrateLegacyEndpoint(String raw) {
        String normalized = normalize(raw);
        try {
            URI u = new URI(normalized);
            String path = u.getPath();
            if (path != null && "/tts".equalsIgnoreCase(path) && u.getPort() == 8020) {
                return new URI(u.getScheme(), u.getUserInfo(), u.getHost(), u.getPort(),
                        "/tts_to_audio/", u.getQuery(), u.getFragment()).toString();
            }
        } catch (Exception ignored) {
        }
        return normalized;
    }

    public static String speakersEndpoint(String raw) throws Exception {
        URI u = new URI(normalize(raw));
        return new URI(u.getScheme(), u.getUserInfo(), u.getHost(), u.getPort(),
                "/speakers_list", null, null).toString();
    }
}
