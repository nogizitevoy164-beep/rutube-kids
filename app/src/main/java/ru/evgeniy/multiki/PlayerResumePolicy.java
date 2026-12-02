package ru.evgeniy.multiki;

/**
 * Продолжение серии с места остановки: когда сикать, когда писать прогресс,
 * что не принимать за время контента.
 *
 * RUTUBE шлёт {@code player:ready} ещё до/во время преролла, а {@code currentTime}
 * после сброса WebView часто прыгает в 0. Если записать этот ноль или сикнуть
 * только один раз «на всякий случай», сохранённая позиция теряется и ролик
 * начинается сначала. Рекламу не трогаем: во время advertising ни seek, ни запись.
 */
public final class PlayerResumePolicy {
    public static final int MIN_RESUME_SEC = 5;
    public static final int SEEK_SLACK_SEC = 2;
    public static final int MAX_SEEK_ATTEMPTS = 8;

    private PlayerResumePolicy() {}

    /** Сикать только когда контент уже играет и рекламы нет. Пока позиция не подтверждена. */
    public static boolean shouldAttemptSeek(boolean advertising, boolean contentStarted,
                                            int pendingSeek, boolean seekConfirmed) {
        if (advertising || !contentStarted || seekConfirmed) return false;
        return pendingSeek >= MIN_RESUME_SEC;
    }

    /** Часы плеера дошли до сохранённого места (или уже дальше по контенту). */
    public static boolean isSeekConfirmed(int pendingSeek, double time) {
        if (pendingSeek < MIN_RESUME_SEC) return true;
        return time >= pendingSeek - SEEK_SLACK_SEC;
    }

    /**
     * Принять новое время контента. Отбрасываем часы рекламы, ноль до старта
     * и срыв к началу, пока должны вернуть сохранённую позицию.
     */
    public static boolean shouldAcceptTime(boolean advertising, boolean contentStarted,
                                           int pendingSeek, boolean seekConfirmed,
                                           double previousTime, double newTime) {
        if (advertising) return false;
        if (newTime < 0) return false;
        if (!contentStarted) return false;
        if (pendingSeek >= MIN_RESUME_SEC && !seekConfirmed) {
            // Пока не подтвердили seek — не принимаем «начало ролика».
            if (newTime < pendingSeek - SEEK_SLACK_SEC) return false;
        }
        // Резкий сброс к началу после уже идущего контента (onPause WebView, выход из приложения).
        if (seekConfirmed && isClockReset(true, true, previousTime, newTime)) {
            return false;
        }
        return true;
    }

    /**
     * После скачка часов в начало нужно снова сикнуть на последнюю хорошую позицию.
     */
    public static boolean isClockReset(boolean contentStarted, boolean seekConfirmed,
                                       double previousTime, double newTime) {
        if (!contentStarted) return false;
        if (newTime >= MIN_RESUME_SEC) return false;
        return previousTime >= MIN_RESUME_SEC && previousTime - newTime > MIN_RESUME_SEC;
    }

    public static int pendingAfterReset(int pendingSeek, double lastGoodTime) {
        int fromTime = (int) Math.floor(lastGoodTime);
        return Math.max(pendingSeek, fromTime);
    }

    /** Не пишем 0 и не затираем сохранённое место, пока seek не подтверждён. */
    public static boolean shouldWriteProgress(boolean advertising, boolean contentStarted,
                                              double time, double savedTime, boolean seekOutstanding) {
        if (advertising) return false;
        if (time < 0) return false;
        if (!contentStarted && time < MIN_RESUME_SEC) return false;
        if (seekOutstanding) return false;
        // Не затираем осмысленный прогресс нулём или первыми секундами после срыва.
        if (savedTime >= MIN_RESUME_SEC && time < MIN_RESUME_SEC && savedTime - time > SEEK_SLACK_SEC) {
            return false;
        }
        return true;
    }

    /**
     * durationChange и поле duration в currentTime: не берём длительность рекламы
     * (короткий ролик, короче сохранённого места или сильно короче уже известной серии).
     */
    public static boolean shouldAcceptDuration(boolean advertising, double newDuration,
                                               double knownDuration, int pendingSeek) {
        if (advertising) return false;
        if (newDuration <= 1) return false;
        if (pendingSeek >= MIN_RESUME_SEC && newDuration < pendingSeek + MIN_RESUME_SEC) return false;
        if (knownDuration > 60 && newDuration < 60 && newDuration < knownDuration * 0.5) return false;
        return true;
    }

    public static boolean shouldMarkWatched(boolean advertising, boolean seekOutstanding,
                                            double time, double duration) {
        if (advertising || seekOutstanding) return false;
        if (duration <= 1) return false;
        return time / duration >= 0.90;
    }
}
