package ru.evgeniy.multiki;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.load.DecodeFormat;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Shared poster loader. Glide owns both the bounded memory and disk caches. */
public final class ImageLoader {
    private static final ImageLoader INSTANCE = new ImageLoader();
    private static final int MAX_EDGE = 512;

    private ImageLoader() {}

    public static ImageLoader get() { return INSTANCE; }

    /** Clear only the in-memory layer; the Glide disk cache remains available. */
    public void trimMemory() {
        Context context = MultikiApp.getInstance();
        if (context != null) Glide.get(context).clearMemory();
    }

    public void load(ImageView view, String url) {
        if (view == null) return;
        int placeholder = view instanceof AspectRatioImageView
                ? R.drawable.ic_episode_placeholder : R.drawable.ic_video_placeholder;
        if (url == null || url.isEmpty()) {
            Glide.with(view).clear(view);
            view.setImageResource(placeholder);
            return;
        }

        int size = requestSize(view);
        request(Glide.with(view), url)
                .override(size)
                .format(DecodeFormat.PREFER_RGB_565)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .placeholder(placeholder)
                .error(placeholder)
                .dontAnimate()
                .into(view);
    }

    public void prefetch(String url) {
        Context context = MultikiApp.getInstance();
        if (context == null || url == null || url.isEmpty()) return;
        request(Glide.with(context), url)
                .override(MAX_EDGE, MAX_EDGE)
                .format(DecodeFormat.PREFER_RGB_565)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .preload(MAX_EDGE, MAX_EDGE);
    }

    static GlideUrl glideUrl(String url) {
        String userAgent = RutubeApi.UA;
        String referer = isRutubeHost(Uri.parse(url).getHost()) ? "https://rutube.ru/" : "";
        LazyHeaders.Builder headers = new LazyHeaders.Builder().addHeader("User-Agent", userAgent);
        if (!referer.isEmpty()) headers.addHeader("Referer", referer);
        return new GlideUrl(url, headers.build()) {
            @Override public void updateDiskCacheKey(MessageDigest messageDigest) {
                super.updateDiskCacheKey(messageDigest);
                messageDigest.update((byte) 0);
                messageDigest.update(userAgent.getBytes(StandardCharsets.UTF_8));
                if (!referer.isEmpty()) {
                    messageDigest.update((byte) 0);
                    messageDigest.update(referer.getBytes(StandardCharsets.UTF_8));
                }
            }
        };
    }

    private static boolean isRutubeHost(String host) {
        if (host == null) return false;
        String normalized = host.toLowerCase(java.util.Locale.ROOT);
        return normalized.equals("rutube.ru") || normalized.endsWith(".rutube.ru")
                || normalized.equals("rtbcdn.ru") || normalized.endsWith(".rtbcdn.ru")
                || normalized.equals("rutubelist.ru") || normalized.endsWith(".rutubelist.ru");
    }

    private static RequestBuilder<Drawable> request(
            com.bumptech.glide.RequestManager manager, String url) {
        return manager.load(url.startsWith("file:///android_asset/")
                ? Uri.parse(url) : glideUrl(url));
    }

    private static int requestSize(ImageView view) {
        int width = view.getWidth();
        int height = view.getHeight();
        if (width <= 0 || height <= 0) {
            float density = view.getResources().getDisplayMetrics().density;
            width = (int) (168 * density);
            height = (int) (200 * density);
        }
        return Math.min(MAX_EDGE, Math.max(96, Math.max(width, height)));
    }
}
