package ru.evgeniy.multiki;

import android.app.Application;

public class MultikiApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        SunTheme.sync(this);
        ImageLoader.get().init(getCacheDir());
        ImageLoader.get().setContext(this);
        WatchTimer.get(this);
    }
}
