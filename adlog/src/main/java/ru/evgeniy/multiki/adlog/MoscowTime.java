package ru.evgeniy.multiki.adlog;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/** Все метки журнала — в Europe/Moscow (UTC+3), как просит пользователь. */
public final class MoscowTime {
    public static final ZoneId ZONE = ZoneId.of("Europe/Moscow");
    public static final DateTimeFormatter CLOCK =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'Europe/Moscow (UTC+3)'");
    public static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private MoscowTime() {}

    public static ZonedDateTime now() {
        return ZonedDateTime.now(ZONE);
    }

    public static ZonedDateTime ofInstant(Instant instant) {
        return instant.atZone(ZONE);
    }

    public static String format(ZonedDateTime t) {
        return t.format(CLOCK);
    }
}
