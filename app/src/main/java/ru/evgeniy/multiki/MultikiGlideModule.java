package ru.evgeniy.multiki;

import android.content.Context;

import com.bumptech.glide.GlideBuilder;
import com.bumptech.glide.annotation.GlideModule;
import com.bumptech.glide.load.DecodeFormat;
import com.bumptech.glide.load.engine.cache.InternalCacheDiskCacheFactory;
import com.bumptech.glide.module.AppGlideModule;
import com.bumptech.glide.request.RequestOptions;

/** Single poster cache: Glide memory cache plus a bounded 64 MiB disk cache. */
@GlideModule
public final class MultikiGlideModule extends AppGlideModule {
    static final long DISK_CACHE_BYTES = 64L * 1024 * 1024;

    @Override
    public void applyOptions(Context context, GlideBuilder builder) {
        builder.setDiskCache(new InternalCacheDiskCacheFactory(
                context, "covers", DISK_CACHE_BYTES));
        builder.setDefaultRequestOptions(new RequestOptions().format(DecodeFormat.PREFER_RGB_565));
    }
    @Override public boolean isManifestParsingEnabled() { return false; }
}
