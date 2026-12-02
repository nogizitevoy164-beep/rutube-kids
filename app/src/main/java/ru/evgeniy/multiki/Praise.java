package ru.evgeniy.multiki;

import java.util.Random;

/** Похвала за старание и действие, не за «ум» или личность. */
public class Praise {
    private static final String[] AFTER_WATCH = {
            "Ты внимательно смотрел. Это большое старание.",
            "Ты досмотрел до конца. Ты постарался.",
            "Ты сидел и смотрел до конца. Так тоже учишься быть внимательным."
    };
    private static final String[] AFTER_MAKE = {
            "Ты сделал это своими руками. Ты постарался.",
            "Ты пробовал и делал. Это важное старание.",
            "Ты трудился над поделкой. Я вижу твоё старание."
    };
    private static final String[] AFTER_MOVE = {
            "Ты двигался и повторял. Ты постарался.",
            "Ты топал и поднимал ручки. Это хорошее старание.",
            "Ты пробовал движения. Так тело учится."
    };
    private static final String[] AFTER_CHOICE = {
            "Ты выбрал сам. Это тоже решение.",
            "Ты подумал и выбрал. Так тоже учишься."
    };
    private static final String[] EVENING = {
            "Сегодня ты старался. Это важно.",
            "Сегодня у тебя получилось попробовать. Ты потрудился."
    };

    private static String pick(String[] a) {
        return a[new Random().nextInt(a.length)];
    }

    public static String afterWatch() { return pick(AFTER_WATCH); }
    public static String afterMake() { return pick(AFTER_MAKE); }
    public static String afterMove() { return pick(AFTER_MOVE); }
    public static String afterChoice() { return pick(AFTER_CHOICE); }
    public static String evening() { return pick(EVENING); }
}
