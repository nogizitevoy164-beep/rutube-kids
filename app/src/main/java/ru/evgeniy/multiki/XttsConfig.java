package ru.evgeniy.multiki;

import java.net.URI;

/** Безопасная конфигурация локального/домашнего XTTS-сервиса. */
public final class XttsConfig {
    public static final String DEFAULT_ENDPOINT = "http://127.0.0.1:8020/tts";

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
}
