package ru.evgeniy.multiki;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.FrameLayout;

import androidx.media3.exoplayer.ExoPlayer;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Прогрев WebView и ExoPlayer и предзагрузка обложек первой рекомендации. Не трогает поток RUTUBE. */
public class Warmup {
    private static final AtomicBoolean started = new AtomicBoolean(false);
    private static WebView web;
    private static ExoPlayer exo;

    public static void start(Context c) {
        if (!started.compareAndSet(false, true)) return;
        Context app = c.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        // Не создаём и не destroy() отдельный WebView: это ломает следующий экземпляр в плеере.
        main.post(() -> {
            try {
                android.webkit.CookieManager.getInstance();
                android.webkit.WebSettings.getDefaultUserAgent(app);
            } catch (Exception ignored) {}
            try {
                exo = new ExoPlayer.Builder(app).build();
            } catch (Exception ignored) {}
            main.postDelayed(Warmup::releaseHeavy, 8000);
        });
        prefetch(c);
    }

    public static void prefetch(Context c) {
        new Thread(() -> prefetchMeta(c), "multiki-warm").start();
        try {
            List<Episode> cont = Prefs.continueWatching(c);
            if (!cont.isEmpty()) {
                Episode e = cont.get(0);
                ImageLoader.get().prefetch(e.thumbnail);
                if (e.showId != null && !e.showId.isEmpty()) {
                    List<Episode> lib = Recommend.Library.of(c, e.showId);
                    int n = Math.min(4, lib.size());
                    for (int i = 0; i < n; i++) ImageLoader.get().prefetch(lib.get(i).thumbnail);
                }
            }
            Catalog cat = Catalog.load(c);
            List<ShowItem> ranked = Recommend.sortForYou(c, cat.shows);
            int n = Math.min(6, ranked.size());
            for (int i = 0; i < n; i++) ImageLoader.get().prefetch(ranked.get(i).poster);
        } catch (Exception ignored) {}
    }

    /** Метаданные первой рекомендованной серии: прогрев DNS/TLS к rutube.ru. Видео/HLS не трогаем. */
    private static void prefetchMeta(Context c) {
        try {
            String id = null;
            List<Episode> cont = Prefs.continueWatching(c);
            if (!cont.isEmpty()) id = cont.get(0).id;
            if (id == null) {
                List<Episode> rec = Recommend.pick(c, null, null, 1);
                if (!rec.isEmpty()) id = rec.get(0).id;
            }
            if (id != null) RutubeApi.getJson("https://rutube.ru/api/video/" + id + "/?format=json");
        } catch (Exception ignored) {}
    }

    private static void releaseHeavy() {
        try { if (web != null) { web.stopLoading(); web.destroy(); } } catch (Exception ignored) {}
        web = null;
        try { if (exo != null) exo.release(); } catch (Exception ignored) {}
        exo = null;
    }
}
