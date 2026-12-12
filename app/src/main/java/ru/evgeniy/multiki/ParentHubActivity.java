package ru.evgeniy.multiki;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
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
            );
        }

        LinearLayout rows = findViewById(R.id.rows);
        rows.removeAllViews();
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
            Prefs.setNightMode(this, on);
            android.widget.Toast.makeText(this,
                    on ? "Спокойная тема включена" : "Спокойная тема выключена",
                    android.widget.Toast.LENGTH_SHORT).show();
            recreate();
        });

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
        ((TextView) row.findViewById(R.id.icon)).setText(icon);
        ((TextView) row.findViewById(R.id.row_title)).setText(title);
        ((TextView) row.findViewById(R.id.row_sub)).setText(sub);
        row.findViewById(R.id.row_switch).setVisibility(sw ? View.VISIBLE : View.GONE);
        row.findViewById(R.id.row_chevron).setVisibility(chev ? View.VISIBLE : View.GONE);
        rows.addView(row);
        return row;
    }

    private View addChevron(LinearLayout rows, int icon, int title, String sub, View.OnClickListener go) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_parent_row, rows, false);
        ((TextView) row.findViewById(R.id.icon)).setText(icon);
        ((TextView) row.findViewById(R.id.row_title)).setText(title);
        ((TextView) row.findViewById(R.id.row_sub)).setText(sub);
        row.findViewById(R.id.row_switch).setVisibility(View.GONE);
        row.findViewById(R.id.row_chevron).setVisibility(View.VISIBLE);
        row.setOnClickListener(v -> { TapFeedback.bounce(v); go.onClick(v); });
        rows.addView(row);
        return row;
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
