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
        boolean[] selected = {
                Prefs.hlsByDefault(activity),
                Prefs.adsFreeOnly(activity)
        };
        new AlertDialog.Builder(activity)
                .setTitle("Скрытые настройки плеера")
                .setMultiChoiceItems(
                        new String[]{
                                "Открывать серии через Media3 (HLS) по умолчанию",
                                "Показывать только локальные и свободные видео"
                        },
                        selected,
                        (dialog, which, checked) -> {
                            if (which == 0) Prefs.setHlsByDefault(activity, checked);
                            else if (which == 1) Prefs.setAdsFreeOnly(activity, checked);
                        })
                .setMessage("HLS — экспериментальный режим. Если прямой поток не ответит, приложение вернётся к официальному плееру RUTUBE. Отдельно можно включить каталог только локальных и свободных видео.")
                .setPositiveButton("Готово", null)
                .show();
    }
}
