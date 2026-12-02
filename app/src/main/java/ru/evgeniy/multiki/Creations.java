package ru.evgeniy.multiki;

import android.content.Context;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Фото творений только в частной папке приложения, не в общей галерее. */
public class Creations {
    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "creations");
        if (!d.isDirectory()) d.mkdirs();
        return d;
    }

    public static File newJpg(Context c) {
        String name = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".jpg";
        return new File(dir(c), name);
    }

    public static Uri uriFor(Context c, File f) {
        return FileProvider.getUriForFile(c, c.getPackageName() + ".files", f);
    }

    public static List<File> list(Context c) {
        File[] files = dir(c).listFiles((d, n) -> n.toLowerCase(Locale.US).endsWith(".jpg"));
        List<File> out = new ArrayList<>();
        if (files == null) return out;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        out.addAll(Arrays.asList(files));
        return out;
    }

    public static int todayCount(Context c) {
        String day = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        int n = 0;
        for (File f : list(c)) if (f.getName().startsWith(day)) n++;
        return n;
    }

    public static boolean addFromUri(Context c, Uri src) {
        if (src == null) return false;
        File dest = newJpg(c);
        try (InputStream in = c.getContentResolver().openInputStream(src);
             FileOutputStream out = new FileOutputStream(dest)) {
            if (in == null) return false;
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            if (dest.length() > 0) { Favorites.recordCreation(c); return true; }
            dest.delete();
            return false;
        } catch (Exception e) {
            if (dest.exists()) dest.delete();
            return false;
        }
    }

    public static void noteSaved(Context c) {
        Favorites.recordCreation(c);
    }
}
