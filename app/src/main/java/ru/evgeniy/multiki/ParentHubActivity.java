package ru.evgeniy.multiki;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import java.io.File;

import ru.evgeniy.multiki.adlog.AdLogShare;

/** Кабинет родителя: спокойный тон, без детской сетки. */
public class ParentHubActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        boolean nightPalette = Prefs.nightPalette(this);
        setTheme(nightPalette ? R.style.Theme_Multiki_Night : R.style.Theme_Multiki);
        getDelegate().setLocalNightMode(nightPalette
                ? androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                : androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);
        SunTheme.sync(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parent_hub);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        refreshUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi();
    }

    private void refreshUi() {
        int minutes = Prefs.timerMinutes(this);
        int eye = Prefs.eyeBreakMinutes(this);
        TextView summary = findViewById(R.id.summary_body);
        if (summary != null) {
            summary.setText(
                    "Таймер: " + minutes + " мин"
                            + "  •  Глаза: " + (eye <= 0 ? "выкл" : eye + " мин")
                            + "  •  Дистанция: " + (Prefs.distanceEnabled(this) ? "вкл" : "выкл")
                            + "\nПаузы заботы: " + (Prefs.careBreaksEnabled(this) ? "вкл" : "выкл")
                            + "  •  1 серия: " + (Prefs.oneEpisode(this) ? "вкл" : "выкл")
                            + "\nВидео: " + (Prefs.adsFreeOnly(this) ? "только свободные и локальные" : "каталог RUTUBE")
                            + "\nСон: " + timeLabel(Prefs.bedtimeHour(this), Prefs.bedtimeMinute(this))
                            + "–" + timeLabel(Prefs.bedtimeEndHour(this), Prefs.bedtimeEndMinute(this))
                            + " · блокировка " + (Prefs.blockAtBedtime(this) ? "вкл" : "выкл")
            );
        }

        LinearLayout rows = findViewById(R.id.rows);
        rows.removeAllViews();

        View adFree = inflateRow(rows, R.string.sym_movie, R.string.ads_free_title,
                R.string.ads_free_hint, true, false);
        SwitchCompat adFreeSw = adFree.findViewById(R.id.row_switch);
        adFreeSw.setChecked(Prefs.adsFreeOnly(this));
        adFreeSw.setOnClickListener(v -> {
            boolean enabled = !Prefs.adsFreeOnly(this);
            Prefs.setAdsFreeOnly(this, enabled);
            android.widget.Toast.makeText(this,
                    enabled ? "Показываем только свободные и локальные видео" : "Каталог RUTUBE снова доступен",
                    android.widget.Toast.LENGTH_SHORT).show();
            refreshUi();
        });

        addChevron(rows, R.string.sym_timer, R.string.timer_row,
                getString(R.string.timer_row_watch, minutes),
                v -> pickTimer());

        View night = inflateRow(rows, R.string.sym_night, R.string.night_title, R.string.night_explain, true, false);
        SwitchCompat nightSw = night.findViewById(R.id.row_switch);
        nightSw.setChecked(Prefs.nightPalette(this));
        // Не используем OnCheckedChangeListener: AppCompat может вызвать его
        // повторно во время пересоздания темы. Источник истины — Prefs, а
        // одно нажатие делает ровно одно переключение.
        nightSw.setOnClickListener(v -> {
            boolean on = !Prefs.nightPalette(this);
            Prefs.setNightPalette(this, on);
            android.widget.Toast.makeText(this,
                    on ? "Спокойная тема включена" : "Спокойная тема выключена",
                    android.widget.Toast.LENGTH_SHORT).show();
            recreate();
        });

        View sleepBlock = inflateRow(rows, R.string.sym_night, R.string.sleep_block_title,
                R.string.sleep_block_explain, true, false);
        SwitchCompat sleepBlockSw = sleepBlock.findViewById(R.id.row_switch);
        sleepBlockSw.setChecked(Prefs.blockAtBedtime(this));
        sleepBlockSw.setOnClickListener(v -> {
            Prefs.setBlockAtBedtime(this, !Prefs.blockAtBedtime(this));
            refreshUi();
        });
        addChevron(rows, R.string.sym_timer, R.string.sleep_window_title,
                getString(R.string.sleep_window_summary, timeLabel(Prefs.bedtimeHour(this), Prefs.bedtimeMinute(this)),
                        timeLabel(Prefs.bedtimeEndHour(this), Prefs.bedtimeEndMinute(this))),
                v -> pickSleepWindow());

        View care = inflateRow(rows, R.string.sym_extension, R.string.care_breaks_title, R.string.care_breaks_explain, true, false);
        SwitchCompat careSw = care.findViewById(R.id.row_switch);
        careSw.setChecked(Prefs.careBreaksEnabled(this));
        careSw.setOnCheckedChangeListener((b, on) -> Prefs.setCareBreaksEnabled(this, on));

        String eyeSub = eye <= 0 ? getString(R.string.eye_row_off) : getString(R.string.eye_20).replace("20", String.valueOf(eye));
        addChevron(rows, R.string.sym_eye, R.string.eye_row, eyeSub, v -> pickEye());


        View one = inflateRow(rows, R.string.sym_timer, R.string.session_one, R.string.session_soft, true, false);
        SwitchCompat oneSw = one.findViewById(R.id.row_switch);
        oneSw.setChecked(Prefs.oneEpisode(this));
        oneSw.setOnCheckedChangeListener((b, on) -> Prefs.setOneEpisode(this, on));

        addChevron(rows, R.string.sym_eye, R.string.distance_row,
                Prefs.distanceEnabled(this) ? getString(R.string.distance_row_on) : getString(R.string.distance_row_off),
                v -> startActivity(new Intent(this, DistanceSettingsActivity.class)));

        addChevron(rows, R.string.sym_info, R.string.adlog_row, getString(R.string.adlog_row_sub),
                v -> startActivity(new Intent(this, AdLogActivity.class)));

        addChevron(rows, R.string.sym_list, R.string.whitelist_row, getString(R.string.whitelist_row_sub),
                v -> startActivity(new Intent(this, ParentCatalogActivity.class)));

        View about = addChevron(rows, R.string.sym_info, R.string.about_row, aboutVersion(),
                v -> startActivity(new Intent(this, SettingsActivity.class)));
        // The version is the five-tap entry point. Keep taps on the version
        // subtitle separate from the row's normal single-tap navigation.
        HiddenSettings.bind(this, about.findViewById(R.id.row_sub));
    }

    private String aboutVersion() {
        try {
            return "Мультики · версия " + getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            return getString(R.string.about_row_sub);
        }
    }

    private View inflateRow(LinearLayout rows, int icon, int title, int sub, boolean sw, boolean chev) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_parent_row, rows, false);
        ((ImageView) row.findViewById(R.id.icon)).setImageResource(parentIcon(icon));
        ((TextView) row.findViewById(R.id.row_title)).setText(title);
        ((TextView) row.findViewById(R.id.row_sub)).setText(sub);
        row.findViewById(R.id.row_switch).setVisibility(sw ? View.VISIBLE : View.GONE);
        row.findViewById(R.id.row_chevron).setVisibility(chev ? View.VISIBLE : View.GONE);
        rows.addView(row);
        return row;
    }

    private View addChevron(LinearLayout rows, int icon, int title, String sub, View.OnClickListener go) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_parent_row, rows, false);
        ((ImageView) row.findViewById(R.id.icon)).setImageResource(parentIcon(icon));
        ((TextView) row.findViewById(R.id.row_title)).setText(title);
        ((TextView) row.findViewById(R.id.row_sub)).setText(sub);
        row.findViewById(R.id.row_switch).setVisibility(View.GONE);
        row.findViewById(R.id.row_chevron).setVisibility(View.VISIBLE);
        row.setOnClickListener(v -> { TapFeedback.bounce(v); go.onClick(v); });
        rows.addView(row);
        return row;
    }

    private int parentIcon(int symbol) {
        if (symbol == R.string.sym_timer) return R.drawable.ic_timer;
        if (symbol == R.string.sym_night) return R.drawable.ic_moon;
        if (symbol == R.string.sym_extension) return R.drawable.ic_puzzle;
        if (symbol == R.string.sym_eye) return R.drawable.ic_eye;
        if (symbol == R.string.sym_list) return R.drawable.ic_list;
        if (symbol == R.string.sym_movie) return R.drawable.ic_free_catalog;
        return R.drawable.ic_info;
    }

    private void pickTimer() {
        final int[] opts = {20, 30, 45};
        String[] labels = {
                getString(R.string.timer_row_watch, 20),
                getString(R.string.timer_row_watch, 30),
                getString(R.string.timer_row_watch, 45)
        };
        int cur = Prefs.timerMinutes(this);
        int checked = cur == 30 ? 1 : cur == 45 ? 2 : 0;
        new AlertDialog.Builder(this)
                .setTitle(R.string.timer_row)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    WatchTimer.get(this).setLimitMinutes(this, opts[which]);
                    d.dismiss();
                    recreate();
                })
                .show();
    }

    private void pickEye() {
        final int[] opts = {0, 15, 20};
        String[] labels = {
                getString(R.string.eye_row_off),
                getString(R.string.eye_15),
                getString(R.string.eye_20)
        };
        int cur = Prefs.eyeBreakMinutes(this);
        int checked = cur == 15 ? 1 : cur == 20 ? 2 : 0;
        new AlertDialog.Builder(this)
                .setTitle(R.string.eye_row)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    Prefs.setEyeBreakMinutes(this, opts[which]);
                    d.dismiss();
                    recreate();
                })
                .show();
    }

    private void pickSleepWindow() {
        int[] start = {Prefs.bedtimeHour(this) * 60 + Prefs.bedtimeMinute(this)};
        int[] end = {Prefs.bedtimeEndHour(this) * 60 + Prefs.bedtimeEndMinute(this)};
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int side = dp(20);
        content.setPadding(side, dp(8), side, dp(4));

        TextView hint = new TextView(this);
        hint.setText(R.string.sleep_window_hint);
        hint.setTextColor(getColor(R.color.muted));
        hint.setTextSize(14);
        content.addView(hint, new LinearLayout.LayoutParams(-1, -2));

        com.google.android.material.button.MaterialButton startButton = addSleepTimeRow(
                content, R.string.sleep_window_start_label, start[0]);
        com.google.android.material.button.MaterialButton endButton = addSleepTimeRow(
                content, R.string.sleep_window_end_label, end[0]);
        startButton.setOnClickListener(v -> chooseSleepTime(R.string.sleep_window_start_prompt,
                start[0], selected -> {
                    start[0] = selected;
                    startButton.setText(timeLabel(selected / 60, selected % 60));
                }));
        endButton.setOnClickListener(v -> chooseSleepTime(R.string.sleep_window_end_prompt,
                end[0], selected -> {
                    end[0] = selected;
                    endButton.setText(timeLabel(selected / 60, selected % 60));
                }));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.sleep_window_title)
                .setView(content)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    if (start[0] == end[0]) {
                        android.widget.Toast.makeText(this, R.string.sleep_window_invalid,
                                android.widget.Toast.LENGTH_LONG).show();
                        return;
                    }
                    Prefs.setBedtimeWindow(this, start[0], end[0]);
                    android.widget.Toast.makeText(this, R.string.sleep_window_saved,
                            android.widget.Toast.LENGTH_SHORT).show();
                    refreshUi();
                    dialog.dismiss();
                }));
        dialog.show();
    }

    private com.google.android.material.button.MaterialButton addSleepTimeRow(
            LinearLayout parent, int labelResource, int minuteOfDay) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = dp(10);
        parent.addView(row, rowParams);

        TextView label = new TextView(this);
        label.setText(labelResource);
        label.setTextColor(getColor(R.color.text));
        label.setTextSize(16);
        row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));

        com.google.android.material.button.MaterialButton time =
                new com.google.android.material.button.MaterialButton(this);
        time.setText(timeLabel(minuteOfDay / 60, minuteOfDay % 60));
        time.setMinWidth(dp(92));
        time.setMinHeight(dp(44));
        time.setTextSize(16);
        row.addView(time, new LinearLayout.LayoutParams(-2, dp(44)));
        return time;
    }

    private void chooseSleepTime(int title, int current, OnSleepTimeSelected selected) {
        TimePickerDialog picker = new TimePickerDialog(this,
                (view, hour, minute) -> selected.onSelected(hour * 60 + minute),
                current / 60, current % 60, true);
        picker.setTitle(title);
        picker.show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String timeLabel(int hour, int minute) {
        return String.format(java.util.Locale.getDefault(), "%02d:%02d", hour, minute);
    }

    private interface OnSleepTimeSelected {
        void onSelected(int minuteOfDay);
    }

    private void exportAdLog() {
        new Thread(() -> {
            try {
                java.io.File zip = AdLogShare.exportReports(this);
                java.io.File dir = zip.getParentFile();
                java.io.File md = new java.io.File(dir, "ЖАЛОБА_ФАС_черновик.md");
                java.io.File docx = new java.io.File(dir, "ЖАЛОБА_ФАС_черновик.docx");
                runOnUiThread(() -> {
                    startActivity(AdLogShare.shareReports(this, zip, md, docx));
                    android.widget.Toast.makeText(this, R.string.adlog_done, android.widget.Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> android.widget.Toast.makeText(this, R.string.adlog_fail, android.widget.Toast.LENGTH_LONG).show());
            }
        }, "adlog-export").start();
    }
}
