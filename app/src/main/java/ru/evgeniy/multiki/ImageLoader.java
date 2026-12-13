package ru.evgeniy.multiki;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Обложки декодируются под размер плитки, кэш ограничен. */
public class ImageLoader {
    private static final ImageLoader I = new ImageLoader();
    private static final int MAX_EDGE = 512;
    private static final long DISK_CAP = 40L * 1024 * 1024;
    private final LruCache<String, Bitmap> mem;
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final Handler main = new Handler(Looper.getMainLooper());
    private File cacheDir;

    private ImageLoader() {
        int kb = (int) (Runtime.getRuntime().maxMemory() / 1024 / 12);
        mem = new LruCache<String, Bitmap>(Math.max(kb, 2048)) {
            @Override protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
    }

    public static ImageLoader get() { return I; }

    public void init(File dir) {
        this.cacheDir = new File(dir, "posters");
        this.cacheDir.mkdirs();
        pool.execute(this::trimDisk);
    }

    public void trimMemory() {
        mem.evictAll();
        if (appCtx != null) try { com.bumptech.glide.Glide.get(appCtx).clearMemory(); } catch (Exception ignored) {}
    }

    public interface BitmapReady { void onBitmap(Bitmap bitmap); }

    public void loadBitmap(String url, BitmapReady cb) {
        if (cb == null) return;
        if (url == null || url.isEmpty()) { cb.onBitmap(null); return; }
        int req = 160;
        String key = url + "@" + req;
        Bitmap hit = mem.get(key);
        if (hit != null && !hit.isRecycled()) { cb.onBitmap(hit); return; }
        pool.execute(() -> {
            Bitmap b = decodeFile(url, req);
            if (b == null) b = download(url, req);
            if (b != null) mem.put(key, b);
            final Bitmap ready = b;
            main.post(() -> cb.onBitmap(ready));
        });
    }

    /** 1.2: обложки через Glide (диск + память, размер под вью, RGB_565). */
    public void load(ImageView view, String url) {
        if (url == null || url.isEmpty()) {
            com.bumptech.glide.Glide.with(view).clear(view);
            view.setImageResource(R.drawable.ic_local);
            return;
        }
        int req = requestSize(view);
        com.bumptech.glide.RequestBuilder<android.graphics.drawable.Drawable> request =
                com.bumptech.glide.Glide.with(view)
                        .load(url.startsWith("file:///android_asset/")
                                ? android.net.Uri.parse(url) : glideUrl(url));
        request
                .override(req)
                .format(com.bumptech.glide.load.DecodeFormat.PREFER_RGB_565)
                .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                // Не оставляем пустую цветную карточку при 404/офлайн-режиме:
                // у ребёнка всегда должен быть понятный визуальный результат.
                .placeholder(R.drawable.ic_local)
                .error(R.drawable.ic_local)
                .dontAnimate()
                .into(view);
    }

    private android.content.Context appCtx;
    public void setContext(android.content.Context c) { appCtx = c.getApplicationContext(); }

    public void prefetch(String url) {
        if (appCtx == null || url == null || url.isEmpty()) return;
        try {
            com.bumptech.glide.Glide.with(appCtx).load(glideUrl(url))
                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                    .preload(MAX_EDGE, MAX_EDGE);
        } catch (Exception ignored) {}
    }

    private static com.bumptech.glide.load.model.GlideUrl glideUrl(String url) {
        return new com.bumptech.glide.load.model.GlideUrl(url,
                new com.bumptech.glide.load.model.LazyHeaders.Builder()
                        .addHeader("User-Agent", RutubeApi.UA)
                        .addHeader("Referer", "https://rutube.ru/")
                        .build());
    }

    public void loadLegacy(ImageView view, String url) {
        view.setTag(url);
        // Keep the reused tile understandable while a disk/network image is loading,
        // and leave a visible fallback if the URL is missing or the request fails.
        view.setImageResource(R.drawable.ic_local);
        if (url == null || url.isEmpty()) {
            return;
        }
        int req = requestSize(view);
        String key = url + "@" + req;
        Bitmap hit = mem.get(key);
        if (hit != null && !hit.isRecycled()) {
            view.setImageBitmap(hit);
            return;
        }
        pool.execute(() -> {
            Bitmap b = decodeFile(url, req);
            if (b == null) b = download(url, req);
            if (b != null) mem.put(key, b);
            final Bitmap ready = b;
            main.post(() -> {
                if (url.equals(view.getTag()) && ready != null && !ready.isRecycled()) {
                    view.setImageBitmap(ready);
                }
            });
        });
    }

    private int requestSize(ImageView view) {
        int w = view.getWidth();
        int h = view.getHeight();
        if (w <= 0 || h <= 0) {
            float d = view.getResources().getDisplayMetrics().density;
            w = (int) (168 * d);
            h = (int) (200 * d);
        }
        int edge = Math.max(w, h);
        return Math.min(MAX_EDGE, Math.max(96, edge));
    }

    private Bitmap decodeFile(String url, int req) {
        File f = fileFor(url);
        if (f == null || !f.exists()) return null;
        try {
            return decodeSampled(f.getAbsolutePath(), req);
        } catch (Exception e) {
            return null;
        }
    }

    private Bitmap download(String url, int req) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", RutubeApi.UA);
            c.setRequestProperty("Referer", "https://rutube.ru/");
            InputStream in = c.getInputStream();
            Bitmap raw = BitmapFactory.decodeStream(in);
            in.close();
            if (raw == null) return null;
            Bitmap scaled = scaleTo(raw, req);
            if (scaled != raw && !raw.isRecycled()) raw.recycle();
            File f = fileFor(url);
            if (f != null && scaled != null && writeBitmapAtomically(f, scaled)) {
                trimDisk();
            }
            return scaled;
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Writes a complete poster before atomically replacing its cached copy. */
    static boolean writeBitmapAtomically(File target, Bitmap bitmap) {
        if (target == null || bitmap == null) return false;
        File parent = target.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) return false;
        File temporary = null;
        try {
            temporary = File.createTempFile(target.getName() + ".", ".tmp", parent);
            try (FileOutputStream out = new FileOutputStream(temporary)) {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)) return false;
                out.getFD().sync();
            }
            // API 26+ exposes atomic NIO replacement. Older supported Android versions
            // use the same-directory rename syscall, which is atomic on the target filesystem.
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } else {
                android.system.Os.rename(temporary.getAbsolutePath(), target.getAbsolutePath());
            }
            return true;
        } catch (Exception ignored) {
            return false;
        } finally {
            if (temporary != null && temporary.exists()) temporary.delete();
        }
    }

    private static Bitmap decodeSampled(String path, int req) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample(bounds.outWidth, bounds.outHeight, req);
        opts.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap b = BitmapFactory.decodeFile(path, opts);
        if (b == null) return null;
        Bitmap scaled = scaleTo(b, req);
        if (scaled != b && !b.isRecycled()) b.recycle();
        return scaled;
    }

    private static int sample(int w, int h, int req) {
        int s = 1;
        int edge = Math.max(w, h);
        while (edge / (s * 2) >= req) s *= 2;
        return Math.max(1, s);
    }

    private static Bitmap scaleTo(Bitmap src, int req) {
        if (src == null) return null;
        int edge = Math.max(src.getWidth(), src.getHeight());
        if (edge <= req) {
            if (src.getConfig() == Bitmap.Config.RGB_565) return src;
            Bitmap c = src.copy(Bitmap.Config.RGB_565, false);
            return c != null ? c : src;
        }
        float k = req / (float) edge;
        int w = Math.max(1, Math.round(src.getWidth() * k));
        int h = Math.max(1, Math.round(src.getHeight() * k));
        Bitmap out = Bitmap.createScaledBitmap(src, w, h, true);
        if (out != src && out.getConfig() != Bitmap.Config.RGB_565) {
            Bitmap c = out.copy(Bitmap.Config.RGB_565, false);
            if (c != null) {
                if (!out.isRecycled()) out.recycle();
                out = c;
            }
        }
        return out;
    }

    private void trimDisk() {
        if (cacheDir == null || !cacheDir.isDirectory()) return;
        File[] files = cacheDir.listFiles();
        if (files == null || files.length == 0) return;
        long total = 0;
        for (File f : files) total += f.length();
        if (total <= DISK_CAP) return;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        for (File f : files) {
            if (total <= DISK_CAP) break;
            long n = f.length();
            if (f.delete()) total -= n;
        }
    }

    private File fileFor(String url) {
        if (cacheDir == null) return null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(url.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format("%02x", x));
            return new File(cacheDir, sb + ".jpg");
        } catch (Exception e) {
            return null;
        }
    }
}
