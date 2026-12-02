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
        int now = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) * 60
                + Calendar.getInstance().get(Calendar.MINUTE);
        int a = Prefs.scheduleStartMin(c);
        int b = Prefs.scheduleEndMin(c);
        if (a == b) return false;
        if (a < b) return now < a || now >= b;
        return now < a && now >= b;
    }
}
