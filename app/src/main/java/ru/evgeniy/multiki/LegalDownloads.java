package ru.evgeniy.multiki;

import android.app.DownloadManager;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public class LegalDownloads {
    private static final String PREFS = "legal_downloads";
    private static final String PART_SUFFIX = ".download-part";

    public static File targetFile(FreeFilm film) {
        if (film == null || !FreeFilmLicensePolicy.isSafeFilename(film.filename))
            throw new IllegalArgumentException("Некорректное имя файла мультфильма");
        return new File(LocalFiles.defaultDir(), film.filename);
    }

    static File partialFile(FreeFilm film) {
        if (film == null || !FreeFilmLicensePolicy.isSafeFilename(film.filename))
            throw new IllegalArgumentException("Некорректное имя файла мультфильма");
        return new File(LocalFiles.defaultDir(), film.filename + PART_SUFFIX);
    }

    static long partialFileBytes(File partial) {
        return partial != null && partial.isFile() ? partial.length() : 0;
    }

    public static boolean isDownloaded(Context c, FreeFilm film) {
        if (!FreeFilmLicensePolicy.canDownload(film)) return false;
        long id = savedJob(c, film);
        DownloadState state = query(c, id);
        if (state == null || state.status != DownloadManager.STATUS_SUCCESSFUL) return false;
        return finalizeCompletedFile(partialFile(film), targetFile(film), state.received, state.total);
    }

    public static long enqueue(Context c, FreeFilm film) {
        if (!FreeFilmLicensePolicy.canDownload(film))
            throw new IllegalStateException("Не подтверждены лицензия или официальный источник файла");
        File dir = LocalFiles.defaultDir();
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("не удалось создать папку загрузок");
        DownloadManager dm = (DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) throw new IllegalStateException("нет DownloadManager");
        long previousId = savedJob(c, film);
        DownloadState previous = query(c, previousId);
        if (previous != null && isAutomaticallyResumable(previous)) {
            // A second tap must not enqueue a duplicate while Android is already
            // downloading or waiting for the network/retry window.
            return previousId;
        }
        if (previousId > 0) dm.remove(previousId);
        File partial = partialFile(film);
        if (partial.exists() && !partial.delete()) throw new IllegalStateException("не удалось очистить неполный файл");
        DownloadManager.Request req = new DownloadManager.Request(Uri.parse(film.downloadUrl));
        req.setTitle(film.title);
        req.setDescription(film.license + " · " + film.sourceName);
        req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        req.setAllowedOverMetered(true);
        req.setAllowedOverRoaming(false);
        req.setMimeType("video/mp4");
        req.addRequestHeader("User-Agent", RutubeApi.UA);
        req.setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES,
                LocalFiles.DEFAULT_FOLDER_NAME + "/" + film.filename + PART_SUFFIX);
        long id = dm.enqueue(req);
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(film.id, id).apply();
        return id;
    }

    public static long savedJob(Context c, FreeFilm film) {
        return film == null ? 0 : c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getLong(film.id, 0);
    }

    public static String statusText(Context c, FreeFilm film, long id) {
        if (!FreeFilmLicensePolicy.canDownload(film)) return "";
        DownloadState state = query(c, id);
        if (state == null) return "";
        if (state.status == DownloadManager.STATUS_SUCCESSFUL) {
            return film != null && finalizeCompletedFile(partialFile(film), targetFile(film),
                    state.received, state.total) ? "Скачано" : "Загрузка не завершена";
        }
        if (state.status == DownloadManager.STATUS_FAILED) return "Не получилось скачать";
        if (state.status == DownloadManager.STATUS_PAUSED) {
            return pausedStatus(state.reason);
        }
        if (state.status == DownloadManager.STATUS_PENDING) return "Скачиваем… ожидает";
        if (state.status == DownloadManager.STATUS_RUNNING) {
            if (state.total > 0) {
                return "Скачиваем… " + (state.received / (1024 * 1024)) + " из "
                        + (state.total / (1024 * 1024)) + " МБ";
            }
            return "Скачиваем…";
        }
        return "";
    }

    static boolean isActive(Context c, long id) {
        DownloadState state = query(c, id);
        return state != null && isAutomaticallyResumable(state);
    }

    static String pausedStatus(int reason) {
        if (reason == DownloadManager.PAUSED_WAITING_TO_RETRY)
            return "Пауза · система повторит попытку";
        if (reason == DownloadManager.PAUSED_WAITING_FOR_NETWORK)
            return "Пауза · ждёт подключения";
        if (reason == DownloadManager.PAUSED_QUEUED_FOR_WIFI)
            return "Пауза · ждёт Wi-Fi";
        // STATUS_PAUSED with PAUSED_UNKNOWN can stay stuck indefinitely.
        // Adapter treats this as a failed job, so the card offers Retry.
        return "Не получилось скачать · загрузку остановила система";
    }

    private static boolean isAutomaticallyResumable(DownloadState state) {
        return state != null && isAutomaticallyResumable(state.status, state.reason);
    }

    static boolean isAutomaticallyResumable(int status, int reason) {
        if (status == DownloadManager.STATUS_PENDING || status == DownloadManager.STATUS_RUNNING)
            return true;
        return status == DownloadManager.STATUS_PAUSED
                && (reason == DownloadManager.PAUSED_WAITING_TO_RETRY
                || reason == DownloadManager.PAUSED_WAITING_FOR_NETWORK
                || reason == DownloadManager.PAUSED_QUEUED_FOR_WIFI);
    }

    static boolean finalizeCompletedFile(File partial, File target, long received, long total) {
        if (isComplete(target, received, total)) return true;
        if (!isComplete(partial, received, total)) return false;
        try {
            // Same-directory atomic replacement keeps any previous complete file intact.
            if (Build.VERSION.SDK_INT >= 26) {
                Files.move(partial.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } else {
                android.system.Os.rename(partial.getAbsolutePath(), target.getAbsolutePath());
            }
            return isComplete(target, received, total);
        } catch (Exception ignored) {
            return false;
        }
    }

    static boolean isComplete(File file, long received, long total) {
        return file != null && file.isFile() && received > 1024
                && (total <= 0 || received == total) && file.length() == received;
    }

    private static DownloadState query(Context c, long id) {
        if (id <= 0) return null;
        DownloadManager dm = (DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return null;
        DownloadManager.Query q = new DownloadManager.Query();
        q.setFilterById(id);
        Cursor cur = null;
        try {
            cur = dm.query(q);
            if (cur == null || !cur.moveToFirst()) return null;
            int status = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            long received = cur.getLong(cur.getColumnIndexOrThrow(
                    DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            long total = cur.getLong(cur.getColumnIndexOrThrow(
                    DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
            int reason = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
            return new DownloadState(status, received, total, reason);
        } catch (Exception ignored) {
            return null;
        } finally {
            if (cur != null) cur.close();
        }
    }

    private static final class DownloadState {
        final int status;
        final long received;
        final long total;
        final int reason;

        DownloadState(int status, long received, long total, int reason) {
            this.status = status;
            this.received = received;
            this.total = total;
            this.reason = reason;
        }
    }
}
