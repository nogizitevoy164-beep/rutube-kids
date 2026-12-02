package ru.evgeniy.multiki.adlog;

import android.content.Context;

import java.nio.file.Path;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Сборка контроллера на устройстве. Копировать в app при встройке
 * (этот каталог src/android не входит в автономный Gradle-модуль).
 */
public final class AndroidAdLog {
    private AndroidAdLog() {}

    public static Path storeRoot(Context ctx) {
        return ctx.getFilesDir().toPath().resolve("adlog");
    }

    public static Path exportDir(Context ctx) {
        return storeRoot(ctx).resolve("exports");
    }

    public static AdLogController create(Context ctx) {
        Executor io = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "adlog-io");
            t.setDaemon(true);
            return t;
        });
        return new AdLogController(new AdLogStore(storeRoot(ctx)), new UrlVastDownloader(), io);
    }
}
