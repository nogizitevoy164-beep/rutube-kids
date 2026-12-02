package ru.evgeniy.multiki;

import android.content.Context;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/** Локальный журнал просмотра для дневного лимита и недельного отчёта родителю. */
public class WatchLog {
    private static String todayKey() {
        Calendar c = Calendar.getInstance();
        return String.format(Locale.US, "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    public static void addSeconds(Context ctx, int seconds) {
        if (seconds <= 0) return;
        try {
            JSONObject o = Prefs.watchLog(ctx);
            String k = todayKey();
            o.put(k, o.optInt(k, 0) + seconds);
            Prefs.setWatchLog(ctx, o);
        } catch (Exception ignored) {}
    }

    public static int todayMinutes(Context ctx) {
        return Prefs.watchLog(ctx).optInt(todayKey(), 0) / 60;
    }

    public static String weekReport(Context ctx) {
        Calendar c = Calendar.getInstance();
        JSONObject o = Prefs.watchLog(ctx);
        StringBuilder sb = new StringBuilder();
        int total = 0;
        for (int i = 6; i >= 0; i--) {
            Calendar d = (Calendar) c.clone();
            d.add(Calendar.DAY_OF_YEAR, -i);
            String k = String.format(Locale.US, "%04d-%02d-%02d",
                    d.get(Calendar.YEAR), d.get(Calendar.MONTH) + 1, d.get(Calendar.DAY_OF_MONTH));
            int sec = o.optInt(k, 0);
            total += sec;
            sb.append(k).append(": ").append(sec / 60).append(" мин\n");
        }
        sb.append("Итого за 7 дней: ").append(total / 60).append(" мин");
        return sb.toString();
    }
}
