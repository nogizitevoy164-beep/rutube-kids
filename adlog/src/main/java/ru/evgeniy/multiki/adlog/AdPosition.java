package ru.evgeniy.multiki.adlog;

/** Нормализованная позиция ролика. Сырое имя (preroll1, playPreroll) сохраняется отдельно. */
public enum AdPosition {
    PREROLL,
    MIDROLL,
    POSTROLL,
    MIDPOSTROLL,
    PAUSEROLL,
    OVERLAY,
    PAUSE_BANNER,
    UNKNOWN;

    public static AdPosition fromRaw(String raw) {
        if (raw == null) return UNKNOWN;
        String s = raw.toLowerCase().replace("-", "").replace(" ", "");
        if (s.contains("overlay")) return OVERLAY;
        if (s.contains("pausebanner") || s.contains("pause_banner")) return PAUSE_BANNER;
        if (s.contains("pauseroll")) return PAUSEROLL;
        if (s.contains("midpost")) return MIDPOSTROLL;
        if (s.contains("postroll")) return POSTROLL;
        if (s.contains("midroll")) return MIDROLL;
        if (s.contains("preroll")) return PREROLL;
        return UNKNOWN;
    }

    public String wireName() {
        switch (this) {
            case PREROLL: return "preroll";
            case MIDROLL: return "midroll";
            case POSTROLL: return "postroll";
            case MIDPOSTROLL: return "midpostroll";
            case PAUSEROLL: return "pauseroll";
            case OVERLAY: return "overlay";
            case PAUSE_BANNER: return "pause_banner";
            default: return "unknown";
        }
    }
}
