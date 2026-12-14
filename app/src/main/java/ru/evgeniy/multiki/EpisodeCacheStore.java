package ru.evgeniy.multiki;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

/** Durable, atomic JSON snapshots stored separately for each show. */
final class EpisodeCacheStore {
    private static final String DIRECTORY = "episode-cache-v1";
    private static final int SCHEMA = 1;
    private static final Object STORE_LOCK = new Object();

    private EpisodeCacheStore() {}

    static JSONArray read(Context context, String showId) {
        if (context == null || showId == null || showId.isEmpty()) return null;
        File file = fileFor(context, showId);
        synchronized (STORE_LOCK) {
            recover(file);
            if (!file.exists()) return null;
            try (InputStream input = new FileInputStream(file)) {
                JSONObject root = new JSONObject(readUtf8(input));
                if (root.optInt("schema", -1) != SCHEMA || !showId.equals(root.optString("showId"))) {
                    return null;
                }
                JSONArray episodes = root.optJSONArray("episodes");
                return episodes == null ? null : episodes;
            } catch (Exception ignored) {
                // A damaged cache entry is a miss. The legacy SharedPreferences snapshot
                // remains available as a migration fallback.
                return null;
            }
        }
    }

    /** Returns the freshness marker committed in the same atomic file as its episode list. */
    static long readSyncedAt(Context context, String showId) {
        if (context == null || showId == null || showId.isEmpty()) return 0L;
        File file = fileFor(context, showId);
        synchronized (STORE_LOCK) {
            recover(file);
            if (!file.exists()) return 0L;
            try (InputStream input = new FileInputStream(file)) {
                JSONObject root = new JSONObject(readUtf8(input));
                if (root.optInt("schema", -1) != SCHEMA || !showId.equals(root.optString("showId"))) {
                    return 0L;
                }
                if (root.optJSONArray("episodes") == null) return 0L;
                return Math.max(0L, root.optLong("syncedAt", 0L));
            } catch (Exception ignored) {
                return 0L;
            }
        }
    }

    static Map<String, JSONArray> readAll(Context context) {
        Map<String, JSONArray> result = new LinkedHashMap<>();
        if (context == null) return result;
        File directory = directoryFor(context);
        synchronized (STORE_LOCK) {
            File[] files = directory.listFiles((dir, name) -> name.endsWith(".json"));
            if (files == null) return result;
            for (File file : files) {
                recover(file);
                try (InputStream input = new FileInputStream(file)) {
                    JSONObject root = new JSONObject(readUtf8(input));
                    String showId = root.optString("showId", "");
                    JSONArray episodes = root.optJSONArray("episodes");
                    if (root.optInt("schema", -1) == SCHEMA && !showId.isEmpty() && episodes != null
                            && file.equals(fileFor(context, showId))) {
                        result.put(showId, episodes);
                    }
                } catch (Exception ignored) {
                    // Ignore only this damaged file; other shows remain available.
                }
            }
        }
        return result;
    }

    static void write(Context context, String showId, JSONArray episodes) throws Exception {
        write(context, showId, episodes, 0L);
    }

    static void write(Context context, String showId, JSONArray episodes, long syncedAt) throws Exception {
        if (context == null || showId == null || showId.isEmpty() || episodes == null) return;
        File directory = directoryFor(context);
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new java.io.IOException("Cannot create episode cache directory");
        }
        JSONObject root = new JSONObject();
        root.put("schema", SCHEMA);
        root.put("showId", showId);
        root.put("episodes", episodes);
        root.put("syncedAt", Math.max(0L, syncedAt));
        byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);

        File base = fileFor(context, showId);
        File temp = new File(base.getPath() + ".new");
        File backup = new File(base.getPath() + ".bak");
        synchronized (STORE_LOCK) {
            recover(base);
            boolean movedBaseToBackup = false;
            boolean committed = false;
            try {
                try (FileOutputStream output = new FileOutputStream(temp)) {
                    output.write(bytes);
                    output.getFD().sync();
                }
                if (base.exists()) {
                    if (!base.renameTo(backup)) throw new java.io.IOException("Cannot back up episode cache");
                    movedBaseToBackup = true;
                }
                if (!temp.renameTo(base)) throw new java.io.IOException("Cannot commit episode cache");
                committed = true;
            } finally {
                if (!committed) {
                    temp.delete();
                    if (movedBaseToBackup && backup.exists() && !base.exists()) backup.renameTo(base);
                } else {
                    backup.delete();
                }
            }
        }
    }

    static File fileFor(Context context, String showId) {
        return new File(directoryFor(context), sha256(showId) + ".json");
    }

    static void clearForTests(Context context) {
        synchronized (STORE_LOCK) {
            File directory = directoryFor(context);
            File[] files = directory.listFiles();
            if (files != null) for (File file : files) file.delete();
            directory.delete();
        }
    }

    /** Restores the last committed file after a crash between the backup and rename steps. */
    private static void recover(File base) {
        File temp = new File(base.getPath() + ".new");
        File backup = new File(base.getPath() + ".bak");
        if (base.exists()) {
            backup.delete();
            temp.delete();
        } else if (backup.exists()) {
            if (backup.renameTo(base)) temp.delete();
        } else {
            temp.delete();
        }
    }

    private static File directoryFor(Context context) {
        return new File(context.getApplicationContext().getFilesDir(), DIRECTORY);
    }

    private static String readUtf8(InputStream input) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        return output.toString(StandardCharsets.UTF_8.name());
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            char[] hex = new char[digest.length * 2];
            final char[] alphabet = "0123456789abcdef".toCharArray();
            for (int i = 0; i < digest.length; i++) {
                int b = digest[i] & 0xff;
                hex[i * 2] = alphabet[b >>> 4];
                hex[i * 2 + 1] = alphabet[b & 0x0f];
            }
            return new String(hex);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
