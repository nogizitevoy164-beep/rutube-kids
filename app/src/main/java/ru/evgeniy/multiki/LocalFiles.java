package ru.evgeniy.multiki;

import android.content.Context;
import android.content.Intent;
import android.content.UriPermission;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Локальные ролики из выбранной папки или Movies/Мультики. Сами ничего не скачиваем. */
public class LocalFiles {
    public static final String DEFAULT_FOLDER_NAME = "Мультики";
    private static final int MAX = 500;

    public static File defaultDir() {
        File movies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES);
        return new File(movies, DEFAULT_FOLDER_NAME);
    }

    public static String defaultPathLabel() {
        return "Movies/" + DEFAULT_FOLDER_NAME;
    }

    public static boolean hasTree(Context c) {
        String saved = Prefs.folderUri(c);
        if (saved == null || saved.isEmpty()) return false;
        Uri selected;
        try { selected = Uri.parse(saved); }
        catch (RuntimeException ignored) {
            Prefs.setFolderUri(c, "");
            return false;
        }
        if (hasPersistedReadGrant(selected, readablePersistedGrants(c))) return true;
        // Android may revoke a SAF grant after the user removes it in system settings.
        Prefs.setFolderUri(c, "");
        return false;
    }

    static boolean hasPersistedReadGrant(Uri selected, List<Uri> readableGrants) {
        if (selected == null || readableGrants == null) return false;
        for (Uri granted : readableGrants) if (selected.equals(granted)) return true;
        return false;
    }

    public static boolean persistTree(Context c, Uri uri) {
        if (uri == null) return false;
        final int flags = Intent.FLAG_GRANT_READ_URI_PERMISSION;
        try {
            c.getContentResolver().takePersistableUriPermission(uri, flags);
        } catch (SecurityException ignored) {
            return false;
        }
        if (!hasPersistedReadGrant(uri, readablePersistedGrants(c))) return false;
        Prefs.setFolderUri(c, uri.toString());
        return true;
    }

    private static List<Uri> readablePersistedGrants(Context c) {
        List<Uri> readable = new ArrayList<>();
        try {
            for (UriPermission permission : c.getContentResolver().getPersistedUriPermissions()) {
                if (permission != null && permission.isReadPermission()) readable.add(permission.getUri());
            }
        } catch (RuntimeException ignored) {}
        return readable;
    }

    public static List<Episode> list(Context c) {
        List<Episode> selectedFolder = new ArrayList<>();
        String saved = hasTree(c) ? Prefs.folderUri(c) : "";
        if (saved != null && !saved.isEmpty()) {
            try {
                listTree(c, Uri.parse(saved), selectedFolder);
            } catch (Exception ignored) {}
        }
        // Legal downloads always use Movies/Мультики. Keep finding them when a
        // parent also selected a separate folder for videos already on device.
        List<Episode> appDownloads = new ArrayList<>();
        listDir(defaultDir(), appDownloads);
        List<Episode> out = mergeSources(selectedFolder, appDownloads);
        Collections.sort(out, new Comparator<Episode>() {
            @Override public int compare(Episode a, Episode b) {
                return a.title.compareToIgnoreCase(b.title);
            }
        });
        Recommend.Library.put(c, "local", out);
        return out;
    }

    static List<Episode> mergeSources(List<Episode> selectedFolder, List<Episode> appDownloads) {
        Map<String, Episode> unique = new LinkedHashMap<>();
        addSource(unique, selectedFolder);
        addSource(unique, appDownloads);
        List<Episode> result = new ArrayList<>();
        for (Episode episode : unique.values()) {
            if (result.size() >= MAX) break;
            result.add(episode);
        }
        return result;
    }

    private static void addSource(Map<String, Episode> unique, List<Episode> source) {
        if (source == null) return;
        for (Episode episode : source) {
            if (episode == null || episode.id == null || episode.id.isEmpty()) continue;
            unique.putIfAbsent(sourceKey(episode.id), episode);
            if (unique.size() >= MAX) return;
        }
    }

    private static String sourceKey(String value) {
        Uri uri = Uri.parse(value);
        if ("file".equalsIgnoreCase(uri.getScheme()) && uri.getPath() != null)
            return fileKey(new File(uri.getPath()));
        if ("com.android.externalstorage.documents".equals(uri.getAuthority())) {
            try {
                String documentId = DocumentsContract.getDocumentId(uri);
                if (documentId.startsWith("primary:")) {
                    return fileKey(new File(Environment.getExternalStorageDirectory(),
                            documentId.substring("primary:".length())));
                }
                if (documentId.startsWith("raw:"))
                    return fileKey(new File(documentId.substring("raw:".length())));
            } catch (IllegalArgumentException ignored) {}
        }
        return uri.normalizeScheme().toString();
    }

    private static String fileKey(File file) {
        try { return "file:" + file.getCanonicalPath(); }
        catch (Exception ignored) { return "file:" + file.getAbsolutePath(); }
    }

    private static void listDir(File dir, List<Episode> out) {
        if (dir == null || !dir.isDirectory()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (out.size() >= MAX) return;
            if (f == null || f.getName().startsWith(".")) continue;
            if (f.isDirectory()) {
                listDir(f, out);
                continue;
            }
            if (!isVideoName(f.getName())) continue;
            Uri uri = Uri.fromFile(f);
            out.add(new Episode(uri.toString(), titleOf(f.getName()), "", 0, -1, 0, 0, "local"));
        }
    }

    private static void listTree(Context c, Uri tree, List<Episode> out) {
        String docId = DocumentsContract.getTreeDocumentId(tree);
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
        walkTree(c, tree, children, out, 0);
    }

    private static void walkTree(Context c, Uri tree, Uri children, List<Episode> out, int depth) {
        if (out.size() >= MAX || depth > 6 || children == null) return;
        String[] cols = new String[] {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
        };
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(children, cols, null, null, null);
            if (cur == null) return;
            while (cur.moveToNext()) {
                if (out.size() >= MAX) return;
                String id = cur.getString(0);
                String name = cur.getString(1);
                String mime = cur.getString(2);
                if (name != null && name.startsWith(".")) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    Uri sub = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id);
                    walkTree(c, tree, sub, out, depth + 1);
                } else if (isVideo(mime, name)) {
                    Uri uri = DocumentsContract.buildDocumentUriUsingTree(tree, id);
                    out.add(new Episode(uri.toString(), titleOf(name), "", 0, -1, 0, 0, "local"));
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cur != null) cur.close();
        }
    }

    public static String displayName(Context c, Uri uri) {
        if (uri == null) return "";
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cur != null && cur.moveToFirst()) return cur.getString(0);
        } catch (Exception ignored) {
        } finally {
            if (cur != null) cur.close();
        }
        String last = uri.getLastPathSegment();
        return last == null ? uri.toString() : last;
    }

    public static boolean isVideo(String mime, String name) {
        if (mime != null && mime.startsWith("video/")) return true;
        return isVideoName(name);
    }

    public static boolean isVideoName(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".mp4") || n.endsWith(".mkv") || n.endsWith(".webm")
                || n.endsWith(".3gp") || n.endsWith(".mov") || n.endsWith(".avi")
                || n.endsWith(".m4v") || n.endsWith(".ogv") || n.endsWith(".ts")
                || n.endsWith(".mxf");
    }

    public static String titleOf(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        String title = dot > 0 ? name.substring(0, dot) : name;
        title = title.replace('_', ' ').replaceAll("\\s+", " ").trim();
        title = title.replaceAll("(?i)\\bep(?:isode)?\\s*(\\d+)\\b", "серия $1");
        title = title.replaceAll("(?i)\\bseason\\s*(\\d+)\\b", "сезон $1");
        title = title.replaceAll("(?i)\\b(?:2d|3d|cinema|web|hd|full|official)\\b", " ");
        title = title.replaceAll("\\s+", " ").replaceAll("[\\s._-]+$", "").trim();
        // Частые названия из папки «Мультики» приводим к русскому виду,
        // чтобы техническое имя файла не попадало на детскую главную.
        String lower = title.toLowerCase(Locale.ROOT);
        if (lower.startsWith("smeshariki")) title = "Смешарики" + title.substring("smeshariki".length());
        else if (lower.startsWith("fixiki")) title = "Фиксики" + title.substring("fixiki".length());
        else if (lower.startsWith("masha")) title = "Маша и Медведь" + title.substring("masha".length());
        return title.isEmpty() ? "Мультфильм" : Character.toUpperCase(title.charAt(0)) + title.substring(1);
    }

    public static String guessMime(String name) {
        String ext = MimeTypeMap.getFileExtensionFromUrl(name);
        if (ext == null) return "video/*";
        String m = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase(Locale.ROOT));
        return m == null ? "video/*" : m;
    }

    public static String permission() {
        if (Build.VERSION.SDK_INT >= 33) return android.Manifest.permission.READ_MEDIA_VIDEO;
        return android.Manifest.permission.READ_EXTERNAL_STORAGE;
    }
}
