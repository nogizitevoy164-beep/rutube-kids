package ru.evgeniy.multiki;

import android.app.Activity;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

/** Тема «Солнышко» и переключение «Спокойной ночи». */
public final class SunTheme {
    private SunTheme() {}

    public static boolean nightPalette(Context c) {
        return c != null && Prefs.nightPalette(c);
    }

    /** Цветовая тема ночи только по явному тогглу, не по расписанию яркости Prefs.nightMode. */
    public static boolean paletteOn(boolean nightPalettePref, boolean nightModeSchedule) {
        return nightPalettePref;
    }

    public static void sync(Context c) {
        int want = nightPalette(c)
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO;
        if (AppCompatDelegate.getDefaultNightMode() != want) {
            AppCompatDelegate.setDefaultNightMode(want);
        }
    }

    public static void apply(Activity a) {
        if (a == null) return;
        boolean night = nightPalette(a);
        int want = night
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO;
        sync(a);
        // Глобального режима недостаточно для Activity, уже созданной до
        // переключателя. Локальный делегат гарантирует обновление окна после
        // возврата из кабинета родителя.
        if (a instanceof androidx.appcompat.app.AppCompatActivity) {
            ((androidx.appcompat.app.AppCompatActivity) a).getDelegate().setLocalNightMode(want);
        }
        NightMode.apply(a);
    }
}
