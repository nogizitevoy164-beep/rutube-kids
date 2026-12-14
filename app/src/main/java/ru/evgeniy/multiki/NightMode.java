package ru.evgeniy.multiki;

import android.app.Activity;
import android.content.Context;
import android.view.WindowManager;

import java.util.Calendar;

/** Вечернее затемнение окна плеера; системная яркость и громкость телефона не меняются. */
public class NightMode {
    public static boolean isBedtime(Context c) {
        Calendar now = Calendar.getInstance();
        int minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int starts = Prefs.bedtimeHour(c) * 60 + Prefs.bedtimeMinute(c);
        int ends = Prefs.bedtimeEndHour(c) * 60 + Prefs.bedtimeEndMinute(c);
        return isWithinWindow(minute, starts, ends);
    }

    public static void apply(Activity a) {
        if (a == null || a.getWindow() == null) return;
        // Главная, сад и настройки не должны неожиданно темнеть.
        // Мягкое затемнение нужно только во время просмотра и спокойных пауз.
        boolean mediaScreen = a instanceof PlayerActivity
                || a instanceof LocalPlayerActivity
                || a instanceof EyeBreakActivity
                || a instanceof CareActivity
                || a instanceof MoveBreakActivity;
        WindowManager.LayoutParams lp = a.getWindow().getAttributes();
        float target = targetBrightness(mediaScreen,
                Prefs.nightPalette(a) && isBedtime(a));
        if (Float.compare(lp.screenBrightness, target) != 0) {
            lp.screenBrightness = target;
            a.getWindow().setAttributes(lp);
        }
    }

    static float targetBrightness(boolean mediaScreen, boolean nightModeActive) {
        if (!mediaScreen || !nightModeActive) {
            return WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        }
        return 0.18f;
    }

    static boolean isWithinWindow(int minute, int startMinute, int endMinute) {
        if (minute < 0 || minute >= 1440 || startMinute < 0 || startMinute >= 1440
                || endMinute < 0 || endMinute >= 1440 || startMinute == endMinute) return false;
        if (startMinute < endMinute) return minute >= startMinute && minute < endMinute;
        return minute >= startMinute || minute < endMinute;
    }

}
