package ru.evgeniy.multiki;

import android.content.Context;

import java.util.Calendar;

/** Расписание, дневной лимит и «Пора спать». Родитель после задачки может открыть на эту сессию. */
public class AccessGuard {
    private static boolean sessionOverride;

    public static void grantOverride() {
        sessionOverride = true;
    }

    public static void clearOverride() {
        sessionOverride = false;
    }

    public static boolean canWatch(Context c) {
        if (sessionOverride) return true;
        if (scheduleBlocks(c)) return false;
        int daily = Prefs.dailyLimitMin(c);
        if (daily > 0 && WatchLog.todayMinutes(c) >= daily) return false;
        if (NightMode.isBedtime(c) && Prefs.blockAtBedtime(c)) return false;
        return true;
    }

    public static boolean scheduleBlocks(Context c) {
        if (!Prefs.scheduleEnabled(c)) return false;
        Calendar currentTime = Calendar.getInstance();
        int now = currentTime.get(Calendar.HOUR_OF_DAY) * 60
                + currentTime.get(Calendar.MINUTE);
        int a = Prefs.scheduleStartMin(c);
        int b = Prefs.scheduleEndMin(c);
        return scheduleBlocks(now, a, b);
    }

    /** Returns whether a minute-of-day is outside the allowed [start, end) interval. */
    static boolean scheduleBlocks(int now, int a, int b) {
        if (a == b) return false;
        if (a < b) return now < a || now >= b;
        // The allowed window crosses midnight: [a, 24:00) ∪ [00:00, b).
        return now >= b && now < a;
    }
}
