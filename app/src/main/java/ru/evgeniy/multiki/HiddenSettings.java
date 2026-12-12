package ru.evgeniy.multiki;

import android.app.Activity;
import android.os.SystemClock;
import android.view.View;

import androidx.appcompat.app.AlertDialog;

/** Shared five-tap entry point for the version labels in parent screens. */
final class HiddenSettings {
    private HiddenSettings() {}

    static void bind(Activity activity, View versionLabel) {
        FiveTapDetector detector = new FiveTapDetector(2500L);
        versionLabel.setOnClickListener(v -> {
            if (detector.tap(SystemClock.elapsedRealtime())) show(activity);
        });
    }

    private static void show(Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        boolean adsFree = Prefs.adsFreeOnly(activity);
        new AlertDialog.Builder(activity)
                .setTitle("Скрытые настройки плеера")
                .setMultiChoiceItems(
                        new String[]{"По умолчанию только локальные и свободные видео"},
                        new boolean[]{adsFree},
                        (dialog, which, checked) -> Prefs.setAdsFreeOnly(activity, checked))
                .setMessage("Rutube-выпуски открываются через официальный плеер. Приложение не скрывает и не обходит рекламные вставки; режим без рекламы использует только источники без рекламы.")
                .setPositiveButton("Готово", null)
                .show();
    }
}
