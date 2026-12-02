package ru.evgeniy.multiki;

/**
 * Когда наши слои имеют право перехватывать касания и когда показывать «Следующую серию».
 * Во время рекламы и fullscreen-view официального плеера RUTUBE — никогда.
 */
public final class PlayerOverlayPolicy {
    private PlayerOverlayPolicy() {}

    /** Тап-лок по умолчанию выключен: включает только родитель. */
    public static final boolean TAP_LOCK_DEFAULT = false;

    public static boolean allowOurOverlays(boolean advertising, boolean customView) {
        return !advertising && !customView;
    }

    /**
     * Кнопка «Следующая» не висит поверх ролика и рекламы с начала серии.
     * Только после конца, на паузе контента или в самом конце (не во время рекламы).
     */
    public static boolean showNext(boolean advertising, boolean customView, boolean restVisible,
                                   boolean hasNext, boolean ended, boolean paused, boolean contentStarted,
                                   double progress) {
        if (!allowOurOverlays(advertising, customView)) return false;
        if (restVisible || !hasNext) return false;
        if (ended || paused) return true;
        return contentStarted && progress >= 0.90;
    }
}
