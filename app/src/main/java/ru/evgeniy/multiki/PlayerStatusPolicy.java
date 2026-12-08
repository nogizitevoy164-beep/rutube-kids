package ru.evgeniy.multiki;

/** Правила для технической плашки поверх официального плеера. */
public final class PlayerStatusPolicy {
    private PlayerStatusPolicy() {}

    /** Движение времени означает, что буферизация закончилась. Рекламу не маскируем. */
    public static boolean clearBufferingOnProgress(boolean advertising, boolean hasTime) {
        return !advertising && hasTime;
    }
}
