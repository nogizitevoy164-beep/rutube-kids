package ru.evgeniy.multiki;

import android.content.Context;
import android.net.Uri;

import androidx.media3.database.StandaloneDatabaseProvider;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;

import java.io.File;

/** Small reusable cache for the explicitly licensed Blender open-movie files only. */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public final class FreeMovieMediaCache {
    private static final long MAX_CACHE_BYTES = 64L * 1024L * 1024L;
    private static volatile SimpleCache cache;

    private FreeMovieMediaCache() {}

    static boolean shouldCache(Uri uri) {
        return uri != null
                && "https".equalsIgnoreCase(uri.getScheme())
                && "video.blender.org".equalsIgnoreCase(uri.getHost())
                && uri.getPath() != null
                && uri.getPath().startsWith("/object-storage/web_videos/");
    }

    static DataSource.Factory dataSource(Context context) {
        DefaultHttpDataSource.Factory upstream = new DefaultHttpDataSource.Factory()
                .setUserAgent(RutubeApi.UA)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(30_000);
        return new CacheDataSource.Factory()
                .setCache(cache(context))
                .setUpstreamDataSourceFactory(upstream)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR);
    }

    private static SimpleCache cache(Context context) {
        SimpleCache current = cache;
        if (current != null) return current;
        synchronized (FreeMovieMediaCache.class) {
            if (cache == null) {
                Context app = context.getApplicationContext();
                File directory = new File(app.getCacheDir(), "licensed-open-movies");
                cache = new SimpleCache(directory, new LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
                        new StandaloneDatabaseProvider(app));
            }
            return cache;
        }
    }
}
