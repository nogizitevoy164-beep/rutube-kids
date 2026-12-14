package ru.evgeniy.multiki;

import android.app.Activity;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

/** Shared five-tap entry point for the version labels in parent screens. */
final class HiddenSettings {
    private HiddenSettings() {}

    static void bind(Activity activity, View versionLabel) {
        // Give a parent enough time to make five deliberate taps without making
        // the hidden entry point feel unresponsive on slower devices.
        FiveTapDetector detector = new FiveTapDetector(5000L);
        versionLabel.setOnClickListener(v -> {
            if (detector.tap(SystemClock.elapsedRealtime())) show(activity);
        });
    }

    private static void show(Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        int side = dp(activity, 24);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(side, dp(activity, 8), side, dp(activity, 8));

        addOption(activity, content,
                "HLS-плеер по умолчанию для серий RUTUBE",
                "Экспериментальный Media3-плеер: поток воспроизводится как получен, приложение не вырезает сегменты. При сбое в детском режиме официальный плеер не откроется автоматически; он может показывать рекламу.",
                Prefs.hlsByDefault(activity), enabled -> Prefs.setHlsByDefault(activity, enabled));

        addOption(activity, content,
                "Показывать только локальные и свободные видео",
                "Скроет каталог RUTUBE и оставит файлы на устройстве и ролики со свободной лицензией.",
                Prefs.adsFreeOnly(activity), enabled -> Prefs.setAdsFreeOnly(activity, enabled));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.addView(content);
        new AlertDialog.Builder(activity)
                .setTitle("Скрытые настройки плеера")
                .setView(scroll)
                .setPositiveButton("Готово", null)
                .show();
    }

    private static void addOption(Activity activity, LinearLayout parent, String label,
                                  String explanation, boolean checked,
                                  OnCheckedChange listener) {
        LinearLayout option = new LinearLayout(activity);
        option.setOrientation(LinearLayout.VERTICAL);
        option.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams optionParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        optionParams.bottomMargin = dp(activity, 16);
        parent.addView(option, optionParams);

        CheckBox checkBox = new CheckBox(activity);
        checkBox.setText(label);
        checkBox.setTextColor(activity.getColor(R.color.text));
        checkBox.setTextSize(16);
        checkBox.setMinHeight(dp(activity, 48));
        checkBox.setGravity(Gravity.CENTER_VERTICAL);
        checkBox.setChecked(checked);
        option.addView(checkBox, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView hint = new TextView(activity);
        hint.setText(explanation);
        hint.setTextColor(activity.getColor(R.color.muted));
        hint.setTextSize(14);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintParams.leftMargin = dp(activity, 48);
        option.addView(hint, hintParams);

        checkBox.setOnCheckedChangeListener((button, enabled) -> listener.onChanged(enabled));
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private interface OnCheckedChange {
        void onChanged(boolean enabled);
    }
}
