package ru.evgeniy.multiki;

/**
 * Мягкое окончание сеанса: предупредить за ~5 минут, не резать серию,
 * не вмешиваться во время рекламы, после серии — сад / глаза / играть.
 */
public final class SessionEndPolicy {
    public static final long WARN_BEFORE_MS = 5 * 60 * 1000L;

    public enum Action { NONE, WARN, MARK_LAST, HOLD }

    public static Action onTick(long remainingMs, boolean advertising, boolean alreadyWarned, boolean alreadyLast) {
        if (advertising) return Action.HOLD;
        if (remainingMs <= 0) {
            return alreadyLast ? Action.HOLD : Action.MARK_LAST;
        }
        if (!alreadyWarned && remainingMs <= WARN_BEFORE_MS) return Action.WARN;
        return Action.NONE;
    }

    public static boolean shouldEndNow(boolean finishAfterEpisode, boolean contentEnded, boolean advertising) {
        return finishAfterEpisode && contentEnded && !advertising;
    }

    public static boolean allowMidEpisodeCut() {
        return false;
    }
}
