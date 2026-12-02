package ru.evgeniy.multiki;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;
import android.widget.Toast;

import java.io.File;

/** Системная камера через intent, без разрешения CAMERA. Фото пишется сразу в частную папку приложения. */
public class CameraHelper {
    public static final int REQ_PHOTO = 4711;
    private File pending;

    /** 1.4: одна большая кнопка — без родительской задачки. Фото только в частную папку. */
    public void shoot(Activity a) {
        {
            try {
                pending = Creations.newJpg(a);
                Uri uri = Creations.uriFor(a, pending);
                Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                i.putExtra(MediaStore.EXTRA_OUTPUT, uri);
                i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                a.startActivityForResult(i, REQ_PHOTO);
            } catch (Exception e) {
                pending = null;
                Toast.makeText(a, "Камера не открылась", Toast.LENGTH_LONG).show();
            }
        }
    }

    /** @return true если фото сохранено */
    public boolean onResult(Activity a, int req, int res) {
        if (req != REQ_PHOTO) return false;
        File f = pending;
        pending = null;
        if (f == null) return false;
        if (res == Activity.RESULT_OK && f.exists() && f.length() > 0) {
            Creations.noteSaved(a);
            return true;
        }
        if (f.exists()) f.delete();
        return false;
    }
}
