package ru.evgeniy.multiki;

import android.app.DownloadManager;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;

import java.io.File;

public class LegalDownloads {
    private static final String PREFS = "legal_downloads";
    public static File targetFile(FreeFilm film) {
        return new File(LocalFiles.defaultDir(), film.filename);
    }

    public static boolean isDownloaded(FreeFilm film) {
        File f = targetFile(film);
        return f.isFile() && f.length() > 1024;
    }

    public static long enqueue(Context c, FreeFilm film) {
        File dir = LocalFiles.defaultDir();
        if (!dir.exists()) dir.mkdirs();
        DownloadManager dm = (DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) throw new IllegalStateException("нет DownloadManager");
        DownloadManager.Request req = new DownloadManager.Request(Uri.parse(film.downloadUrl));
        req.setTitle(film.title);
        req.setDescription(film.license + " · " + film.sourceName);
        req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        req.setAllowedOverMetered(true);
        req.setAllowedOverRoaming(false);
        req.setMimeType("video/mp4");
        req.addRequestHeader("User-Agent", RutubeApi.UA);
        req.setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES,
                LocalFiles.DEFAULT_FOLDER_NAME + "/" + film.filename);
        long id = dm.enqueue(req);
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(film.id, id).apply();
        return id;
    }

    public static long savedJob(Context c, FreeFilm film) {
        return film == null ? 0 : c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getLong(film.id, 0);
    }

    public static String statusText(Context c, long id) {
        if (id <= 0) return "";
        DownloadManager dm = (DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return "";
        DownloadManager.Query q = new DownloadManager.Query();
        q.setFilterById(id);
        Cursor cur = null;
        try {
            cur = dm.query(q);
            if (cur == null || !cur.moveToFirst()) return "";
            int st = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            int got = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            int total = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
            if (st == DownloadManager.STATUS_SUCCESSFUL) return "Скачано";
            if (st == DownloadManager.STATUS_FAILED) return "Не получилось скачать";
            if (st == DownloadManager.STATUS_PAUSED) return "Пауза";
            if (total > 0) return "Скачиваем… " + (got / (1024 * 1024)) + " из " + (total / (1024 * 1024)) + " МБ";
            return "Скачиваем…";
        } catch (Exception e) {
            return "";
        } finally {
            if (cur != null) cur.close();
        }
    }
}
