package ru.evgeniy.multiki;

import android.app.Activity;
import android.content.Context;
import android.media.AudioManager;
import android.view.WindowManager;

import java.util.Calendar;

/** Вечерний спокойный режим: не перекрывает рекламу, только яркость и громкость этого приложения. */
public class NightMode {
    public static boolean isEvening(Context c) {
        if (!Prefs.nightMode(c)) return false;
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h >= Prefs.nightFromHour(c);
    }

    public static boolean isBedtime(Context c) {
        if (!Prefs.nightMode(c)) return false;
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int m = Calendar.getInstance().get(Calendar.MINUTE);
        int bed = Prefs.bedtimeHour(c) * 60 + Prefs.bedtimeMinute(c);
        return h * 60 + m >= bed;
    }

    public static void apply(Activity a) {
        if (a == null || a.getWindow() == null) return;
        if (!isEvening(a)) return;
        // Главная, сад и настройки не должны неожиданно темнеть.
        // Мягкое затемнение нужно только во время просмотра и спокойных пауз.
        boolean mediaScreen = a instanceof PlayerActivity
                || a instanceof LocalPlayerActivity
                || a instanceof EyeBreakActivity
                || a instanceof CareActivity
                || a instanceof MoveBreakActivity;
        if (!mediaScreen) return;
        WindowManager.LayoutParams lp = a.getWindow().getAttributes();
        float target = isBedtime(a) ? 0.18f : 0.45f;
        if (lp.screenBrightness <= 0 || lp.screenBrightness > target) {
            lp.screenBrightness = target;
            a.getWindow().setAttributes(lp);
        }
        try {
            AudioManager am = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                int want = Math.max(1, (int) (max * (isBedtime(a) ? 0.25f : 0.55f)));
                if (cur > want) am.setStreamVolume(AudioManager.STREAM_MUSIC, want, 0);
            }
        } catch (Exception ignored) {}
    }
}
