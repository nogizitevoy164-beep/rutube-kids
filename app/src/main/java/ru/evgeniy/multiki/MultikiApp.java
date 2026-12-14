package ru.evgeniy.multiki;

import android.app.Application;

public class MultikiApp extends Application {
    private static volatile MultikiApp instance;

    static MultikiApp getInstance() { return instance; }

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        Prefs.clearLegacyHlsPlaybackDefault(this);
        SunTheme.sync(this);
        WatchTimer.get(this);
    }
}
