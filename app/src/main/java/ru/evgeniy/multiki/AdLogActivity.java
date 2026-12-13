package ru.evgeniy.multiki;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.VideoView;
import android.widget.Toast;
import android.net.Uri;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ru.evgeniy.multiki.adlog.AdImpression;
import ru.evgeniy.multiki.adlog.AdAnalytics;
import ru.evgeniy.multiki.adlog.AdLogShare;
import ru.evgeniy.multiki.adlog.AdLogStore;
import ru.evgeniy.multiki.adlog.AndroidAdLog;
import com.bumptech.glide.Glide;
import java.time.format.DateTimeFormatter;

/** Локальный просмотр журнала: аналитика и подробности остаются на устройстве. */
public class AdLogActivity extends AppCompatActivity {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
    private LinearLayout list;
    private List<AdImpression> data = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SunTheme.sync(this);
        buildUi();
        load();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(20, 16, 20, 24);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = text(getString(R.string.sym_back), 30, true);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription(getString(R.string.back));
        back.setBackgroundResource(R.drawable.bg_icon_btn);
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView title = text("Журнал рекламы", 26, true);
        title.setPadding(14, 0, 0, 0);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(header);
        TextView intro = text("Локальная аналитика показов. Ничего не отправляется автоматически.", 14, false);
        intro.setTextColor(getColor(R.color.muted));
        root.addView(intro);
        list = root;
        TextView loading = text("Загружаем локальный журнал…", 15, false);
        loading.setPadding(0, 24, 0, 24);
        root.addView(loading);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void load() {
        new Thread(() -> {
            List<AdImpression> read = new ArrayList<>();
            boolean failed = false;
            try {
                read = new AdLogStore(AndroidAdLog.storeRoot(this)).readAll();
            } catch (Exception e) {
                failed = true;
                android.util.Log.e("MultikiAdLog", "Не удалось прочитать журнал", e);
            }
            List<AdImpression> result = read;
            boolean loadFailed = failed;
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) render(result, loadFailed);
            });
        }, "adlog-read").start();
    }

    private void render(List<AdImpression> rows, boolean loadFailed) {
        data = rows == null ? new ArrayList<>() : rows;
        while (list.getChildCount() > 2) list.removeViewAt(2);
        if (loadFailed) {
            TextView error = text("Не удалось прочитать журнал рекламы. Ваши записи не удалены.", 16, true);
            error.setPadding(0, 24, 0, 12);
            list.addView(error);
            Button retry = new Button(this);
            retry.setText("Повторить загрузку");
            retry.setOnClickListener(v -> load());
            list.addView(retry);
            return;
        }
        if (data.isEmpty()) {
            TextView empty = text("Показов пока нет. Журнал появится после рекламного события официального плеера.", 17, false);
            empty.setPadding(0, 24, 0, 24);
            list.addView(empty);
            return;
        }
        AdAnalytics.Summary summary = AdAnalytics.summarize(data);
        TextView analytics = text("Всего показов: " + data.size()
                + "\nУникальных объявлений: " + summary.uniqueCreatives
                + "\nЗавершено: " + summary.completed + " (" + summary.completionPercent() + "%)"
                + "  •  Пропущено: " + summary.skipped
                + "  •  Ошибок: " + summary.errors
                + "\nРекламное время: " + formatSeconds(summary.durationSeconds)
                + "\nПлатформы: " + join(summary.platforms)
                + "\nБренды: " + join(summary.brands), 16, true);
        analytics.setBackgroundResource(R.drawable.bg_chip);
        analytics.setPadding(16, 14, 16, 14);
        list.addView(analytics);

        Button export = new Button(this);
        export.setText("Экспортировать подробный отчёт");
        export.setOnClickListener(v -> export());
        list.addView(export);
        list.addView(text("Последние события", 20, true));
        for (int n = data.size() - 1; n >= 0; n--) addRow(data.get(n));
    }

    private void addRow(AdImpression i) {
        String show = displayShow(i);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(12, 10, 12, 10);
        row.setBackgroundResource(R.drawable.bg_parent_row);
        ImageView preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setImageResource(R.drawable.ic_video_placeholder);
        row.addView(preview, new LinearLayout.LayoutParams(dp(82), dp(54)));
        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(12, 0, 0, 0);
        TextView title = text(show, 15, true);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        copy.addView(title);
        TextView meta = text(formatDate(i) + "  •  " + status(i)
                + "\n" + safe(i.brand, safe(i.advertiser, "Рекламодатель не определён"))
                + "  •  " + safe(i.duration, "длительность неизвестна"), 12, false);
        meta.setTextColor(getColor(R.color.muted));
        copy.addView(meta);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        if (i.mediaUrl != null && !i.mediaUrl.trim().isEmpty()
                && i.mediaType != null && i.mediaType.toLowerCase().startsWith("image")) {
            Glide.with(this).load(i.mediaUrl).placeholder(R.drawable.ic_video_placeholder).error(R.drawable.ic_video_placeholder).into(preview);
        }
        row.setOnClickListener(v -> details(i));
        list.addView(row);
    }

    private static String status(AdImpression i) {
        if (i == null) return "неизвестно";
        if (i.error) return "ошибка";
        if (i.skipped) return "пропущено";
        if (i.completed) return "завершено";
        return "незавершённо";
    }

    private static String displayShow(AdImpression i) {
        if (i == null || i.show == null) return "Видео без названия";
        String title = safe(i.show.episodeTitle, safe(i.show.showTitle, "Видео"));
        if (LocalFiles.isVideoName(title)) return LocalFiles.titleOf(title);
        return title;
    }

    private void details(AdImpression i) {
        StringBuilder b = new StringBuilder();
        b.append("Что записано\n\n");
        b.append("Бренд: ").append(safe(i.brand, "не определён"));
        b.append("\nПлатформа: ").append(safe(i.platform, "не определена"));
        b.append("\nФормат: ").append(safe(i.aformat, "не определён"));
        b.append("\nПозиция: ").append(i.position == null ? "неизвестно" : i.position.wireName());
        b.append("\nСтатус: ").append(i.error ? "ошибка" : i.skipped ? "пропущено" : i.completed ? "завершено" : "незавершённо");
        if (i.creativeId != null) b.append("\nCreative ID: ").append(i.creativeId);
        if (!i.erids.isEmpty()) b.append("\nERID: ").append(String.join(", ", i.erids));
        if (i.fetchError != null) b.append("\nОшибка описания: ").append(i.fetchError);
        b.append("\nСобытий: ").append(i.eventLog.size());
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(text(b.toString(), 15, false));
        if (i.mediaUrl != null && !i.mediaUrl.isEmpty()) {
            TextView label = text("Визуальное содержимое объявления", 16, true);
            label.setPadding(0, 18, 0, 8);
            box.addView(label);
            if (i.mediaType != null && i.mediaType.toLowerCase().startsWith("image")) {
                ImageView image = new ImageView(this);
                image.setAdjustViewBounds(true);
                image.setMaxHeight(360);
                box.addView(image, new LinearLayout.LayoutParams(-1, -2));
                Glide.with(this).load(i.mediaUrl).into(image);
            } else {
                Button play = new Button(this);
                play.setText("Открыть рекламное видео");
                play.setOnClickListener(v -> {
                    VideoView video = new VideoView(this);
                    video.setVideoURI(Uri.parse(i.mediaUrl));
                    video.setOnPreparedListener(mp -> mp.setLooping(false));
                    new AlertDialog.Builder(this).setTitle("Предпросмотр видео").setView(video)
                            .setPositiveButton("Закрыть", null).show();
                    video.start();
                });
                box.addView(play);
            }
        }
        new AlertDialog.Builder(this).setTitle("Подробности показа").setView(box).setPositiveButton("Закрыть", null).show();
    }

    private void export() {
        new Thread(() -> {
            try {
                java.io.File zip = AdLogShare.exportReports(this);
                runOnUiThread(() -> startActivity(AdLogShare.shareReports(this, zip,
                        new java.io.File(zip.getParentFile(), "ЖАЛОБА_ФАС_черновик.md"),
                        new java.io.File(zip.getParentFile(), "ЖАЛОБА_ФАС_черновик.docx"))));
            } catch (Exception e) {
                android.util.Log.e("MultikiAdLog", "Не удалось экспортировать отчёт", e);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, "Не удалось экспортировать отчёт. Попробуйте ещё раз.",
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }, "adlog-export").start();
    }

    private TextView text(String s, int size, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(size); v.setTextColor(getColor(R.color.text));
        if (bold) v.setTypeface(v.getTypeface(), android.graphics.Typeface.BOLD);
        v.setGravity(Gravity.START);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return v;
    }
    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
    private static String safe(String a, String b) { return a == null || a.trim().isEmpty() ? b : a; }
    private static String formatDate(AdImpression i) { return i.startedAt == null ? "Время неизвестно" : i.startedAt.format(DATE); }
    private static String formatSeconds(double s) { return s <= 0 ? "не определено" : Math.round(s) + " с"; }
    private static String join(Map<String,Integer> m) { StringBuilder b = new StringBuilder(); for (Map.Entry<String,Integer> e:m.entrySet()) { if (b.length()>0)b.append(", "); b.append(e.getKey()).append(" (" ).append(e.getValue()).append(")"); } return b.toString(); }
}
