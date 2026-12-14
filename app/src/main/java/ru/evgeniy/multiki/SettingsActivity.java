package ru.evgeniy.multiki;

import android.net.Uri;
import android.os.Bundle;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

public class SettingsActivity extends AppCompatActivity {
    private TextView folderNow;
    private XttsClient xttsClient;
    private boolean destroyed;
    private final ActivityResultLauncher<Uri> pickTree =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), uri -> {
                if (uri == null) return;
                if (!LocalFiles.persistTree(this, uri))
                    Toast.makeText(this, R.string.folder_permission_failed, Toast.LENGTH_LONG).show();
                updateFolderLabel();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        xttsClient = new XttsClient();
        setContentView(R.layout.activity_settings);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        RadioGroup g = findViewById(R.id.timer_group);
        int m = Prefs.timerMinutes(this);
        if (m == 30) g.check(R.id.t30);
        else if (m == 45) g.check(R.id.t45);
        else g.check(R.id.t20);
        g.setOnCheckedChangeListener((group, id) -> {
            int minutes = 20;
            if (id == R.id.t30) minutes = 30;
            else if (id == R.id.t45) minutes = 45;
            WatchTimer.get(this).setLimitMinutes(this, minutes);
        });
        SwitchCompat hide = findViewById(R.id.hide_watched);
        hide.setChecked(Prefs.hideWatched(this));
        hide.setOnCheckedChangeListener((v, on) -> Prefs.setHideWatched(this, on));
        findViewById(R.id.btn_reset_watched).setOnClickListener(v -> {
            Prefs.clearWatched(this);
            Toast.makeText(this, R.string.watched_reset, Toast.LENGTH_SHORT).show();
        });
        RadioGroup ages = findViewById(R.id.age_group);
        String band = Prefs.childAgeBand(this);
        if (AgeBand.A02.equals(band)) ages.check(R.id.age_02);
        else if (AgeBand.A56.equals(band)) ages.check(R.id.age_56);
        else if (AgeBand.A712.equals(band)) ages.check(R.id.age_712);
        else ages.check(R.id.age_34);
        ages.setOnCheckedChangeListener((group, id) -> {
            String b = AgeBand.A34;
            if (id == R.id.age_02) b = AgeBand.A02;
            else if (id == R.id.age_56) b = AgeBand.A56;
            else if (id == R.id.age_712) b = AgeBand.A712;
            Prefs.setChildAgeBand(this, b);
        });
        SwitchCompat ads = findViewById(R.id.ads_free_only);
        ads.setChecked(Prefs.adsFreeOnly(this));
        ads.setOnCheckedChangeListener((v, on) -> Prefs.setAdsFreeOnly(this, on));
        folderNow = findViewById(R.id.folder_now);
        findViewById(R.id.btn_pick_folder).setOnClickListener(v -> pickTree.launch(null));
        updateFolderLabel();
        RadioGroup eyes = findViewById(R.id.eye_group);
        int em = Prefs.eyeBreakMinutes(this);
        if (em == 0) eyes.check(R.id.eye_off);
        else if (em == 15) eyes.check(R.id.eye_15);
        else eyes.check(R.id.eye_20);
        eyes.setOnCheckedChangeListener((group, id) -> {
            int v = 20;
            if (id == R.id.eye_off) v = 0;
            else if (id == R.id.eye_15) v = 15;
            Prefs.setEyeBreakMinutes(this, v);
        });
        SwitchCompat between = findViewById(R.id.eye_between);
        between.setChecked(Prefs.eyeBreakBetween(this));
        between.setOnCheckedChangeListener((v, on) -> Prefs.setEyeBreakBetween(this, on));
        SwitchCompat tts = findViewById(R.id.tts_enabled);
        tts.setChecked(Prefs.ttsEnabled(this));
        tts.setOnCheckedChangeListener((v, on) -> Prefs.setTtsEnabled(this, on));
        SwitchCompat xtts = findViewById(R.id.xtts_enabled);
        EditText xttsEndpoint = findViewById(R.id.xtts_endpoint);
        EditText xttsSpeaker = findViewById(R.id.xtts_speaker);
        TextView xttsStatus = findViewById(R.id.xtts_status);
        xtts.setChecked(Prefs.xttsEnabled(this));
        xttsEndpoint.setText(Prefs.xttsEndpoint(this));
        xttsSpeaker.setText(Prefs.xttsSpeaker(this));
        xtts.setOnCheckedChangeListener((v, on) -> Prefs.setXttsEnabled(this, on));
        xttsEndpoint.setOnFocusChangeListener((v, focused) -> {
            if (!focused) Prefs.setXttsEndpoint(this, xttsEndpoint.getText().toString());
        });
        xttsSpeaker.setOnFocusChangeListener((v, focused) -> {
            if (!focused) Prefs.setXttsSpeaker(this, xttsSpeaker.getText().toString());
        });
        findViewById(R.id.btn_xtts_speakers).setOnClickListener(v -> {
            Prefs.setXttsEndpoint(this, xttsEndpoint.getText().toString());
            xttsStatus.setText(R.string.xtts_voice_loading);
            xttsClient.loadSpeakers(Prefs.xttsEndpoint(this), (ok, speakers, message) -> {
                if (destroyed || isFinishing()) return;
                xttsStatus.setText(message);
                xttsStatus.setTextColor(getColor(ok ? R.color.accent : R.color.muted));
                if (!ok) return;
                String[] choices = speakers.toArray(new String[0]);
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle(R.string.xtts_voice_title)
                        .setItems(choices, (dialog, which) -> {
                            String speaker = choices[which];
                            xttsSpeaker.setText(speaker);
                            Prefs.setXttsSpeaker(this, speaker);
                        })
                        .setNegativeButton(R.string.parent_gate_cancel, null)
                        .show();
            });
        });
        android.view.View testXtts = findViewById(R.id.btn_test_xtts);
        testXtts.setOnClickListener(v -> {
            Prefs.setXttsEndpoint(this, xttsEndpoint.getText().toString());
            Prefs.setXttsSpeaker(this, xttsSpeaker.getText().toString());
            testXtts.setEnabled(false);
            xttsStatus.setText("Проверяем…");
            xttsClient.diagnose(Prefs.xttsEndpoint(this), Prefs.xttsSpeaker(this),
                    (ok, message, audio, contentType) -> {
                if (destroyed || isFinishing()) return;
                if (!ok) {
                    testXtts.setEnabled(true);
                    xttsStatus.setText(message);
                    xttsStatus.setTextColor(getColor(R.color.muted));
                    return;
                }
                xttsStatus.setText(message + ". Проверяем воспроизведение…");
                Speaker.get(this).playTestAudio(audio, contentType, (playable, playbackMessage) -> {
                    if (destroyed || isFinishing()) return;
                    testXtts.setEnabled(true);
                    xttsStatus.setText(playable
                            ? "Голос проверен и воспроизведён. XTTS включён."
                            : playbackMessage);
                    xttsStatus.setTextColor(getColor(playable ? R.color.accent : R.color.muted));
                    if (playable) xtts.setChecked(true);
                });
            });
        });
        RadioGroup ap = findViewById(R.id.autoplay_group);
        int max = Prefs.autoplayMax(this);
        if (max == 1) ap.check(R.id.autoplay_1);
        else if (max == 3) ap.check(R.id.autoplay_3);
        else ap.check(R.id.autoplay_2);
        ap.setOnCheckedChangeListener((group, id) -> Prefs.setAutoplayMax(this,
                id == R.id.autoplay_1 ? 1 : id == R.id.autoplay_3 ? 3 : 2));
        SwitchCompat tap = findViewById(R.id.tap_lock);
        tap.setChecked(Prefs.tapLockEnabled(this));
        tap.setOnCheckedChangeListener((v, on) -> Prefs.setTapLockEnabled(this, on));
        SwitchCompat care = new SwitchCompat(this);
        care.setText(R.string.care_breaks_title);
        care.setTextSize(18);
        care.setMinHeight((int) (56 * getResources().getDisplayMetrics().density));
        care.setChecked(Prefs.careBreaksEnabled(this));
        care.setOnCheckedChangeListener((v, on) -> Prefs.setCareBreaksEnabled(this, on));
        TextView careHint = new TextView(this);
        careHint.setText(R.string.care_breaks_explain);
        careHint.setTextColor(getColor(R.color.muted));
        android.view.ViewGroup parentGroup = (android.view.ViewGroup) tap.getParent();
        TextView version = new TextView(this);
        String versionName;
        try { versionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception ignored) { versionName = ""; }
        version.setText("Версия " + versionName);
        version.setTextSize(16);
        version.setPadding(16, 24, 16, 24);
        parentGroup.addView(version);
        HiddenSettings.bind(this, version);
        int at = parentGroup.indexOfChild(tap);
        parentGroup.addView(care, at);
        parentGroup.addView(careHint, at + 1);
        TextView week = findViewById(R.id.week_report);
        week.setText(WatchLog.weekReport(this));
        bindProfiles();
        findViewById(R.id.btn_add_profile).setOnClickListener(v -> {
            int[] colors = {0xFFFF7A18, 0xFF43A047, 0xFF1E88E5, 0xFF8E24AA, 0xFFD81B60};
            int n = Prefs.profiles(this).length();
            String id = Prefs.addProfile(this, "Ребёнок " + (n + 1), colors[n % colors.length]);
            Prefs.setProfileId(this, id);
            bindProfiles();
        });
    }

    @Override protected void onDestroy() {
        destroyed = true;
        if (xttsClient != null) xttsClient.close();
        super.onDestroy();
    }

    private void bindProfiles() {
        android.widget.LinearLayout row = findViewById(R.id.profile_row);
        row.removeAllViews();
        org.json.JSONArray a = Prefs.profiles(this);
        String cur = Prefs.profileId(this);
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < a.length(); i++) {
            org.json.JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id", "1");
            android.widget.Button b = new android.widget.Button(this);
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams((int)(72*d), (int)(72*d));
            lp.setMargins((int)(6*d), 0, (int)(6*d), 0);
            b.setLayoutParams(lp);
            b.setText(o.optString("name", "Я"));
            b.setTextSize(12f);
            int col = o.optInt("color", 0xFFFF7A18);
            b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(col));
            b.setTextColor(0xFFFFFFFF);
            if (id.equals(cur)) b.setAlpha(1f); else b.setAlpha(0.55f);
            b.setOnClickListener(v -> {
                Prefs.setProfileId(this, id);
                bindProfiles();
            });
            row.addView(b);
        }
    }

    private void updateFolderLabel() {
        if (LocalFiles.hasTree(this)) folderNow.setText(R.string.folder_chosen);
        else folderNow.setText(getString(R.string.folder_default, LocalFiles.defaultPathLabel()));
    }
}
