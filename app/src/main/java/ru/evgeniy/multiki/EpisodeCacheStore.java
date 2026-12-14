package ru.evgeniy.multiki;

import android.content.Context;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

/** Durable, atomic JSON snapshots stored separately for each show. */
final class EpisodeCacheStore {
    private static final String DIRECTORY = "episode-cache-v1";
    private static final int SCHEMA = 1;

    private EpisodeCacheStore() {}

    static JSONArray read(Context context, String showId) {
        if (context == null || showId == null || showId.isEmpty()) return null;
        File file = fileFor(context, showId);
        if (!file.exists()) return null;
        try (InputStream input = new AtomicFile(file).openRead()) {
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

    static Map<String, JSONArray> readAll(Context context) {
        Map<String, JSONArray> result = new LinkedHashMap<>();
        if (context == null) return result;
        File directory = directoryFor(context);
        File[] files = directory.listFiles((dir, name) -> name.endsWith(".json"));
        if (files == null) return result;
        for (File file : files) {
            try (InputStream input = new AtomicFile(file).openRead()) {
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
        return result;
    }

    static void write(Context context, String showId, JSONArray episodes) throws Exception {
        if (context == null || showId == null || showId.isEmpty() || episodes == null) return;
        File directory = directoryFor(context);
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new java.io.IOException("Cannot create episode cache directory");
        }
        JSONObject root = new JSONObject();
        root.put("schema", SCHEMA);
        root.put("showId", showId);
        root.put("episodes", episodes);
        byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);

        AtomicFile atomic = new AtomicFile(fileFor(context, showId));
        FileOutputStream output = null;
        try {
            output = atomic.startWrite();
            output.write(bytes);
            output.flush();
            atomic.finishWrite(output);
        } catch (Exception e) {
            if (output != null) atomic.failWrite(output);
            throw e;
        }
    }

    static File fileFor(Context context, String showId) {
        return new File(directoryFor(context), sha256(showId) + ".json");
    }

    static void clearForTests(Context context) {
        File directory = directoryFor(context);
        File[] files = directory.listFiles();
        if (files != null) for (File file : files) file.delete();
        directory.delete();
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
