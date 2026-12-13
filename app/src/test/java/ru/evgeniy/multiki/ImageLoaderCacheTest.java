package ru.evgeniy.multiki;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.rules.TemporaryFolder;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ImageLoaderCacheTest {
    @Rule public final TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test public void replacesPosterOnlyAfterCompleteJpegIsWritten() throws Exception {
        File cachedPoster = new File(temporaryFolder.getRoot(), "poster.jpg");
        Bitmap oldPoster = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        oldPoster.eraseColor(0xffff0000);
        assertTrue(ImageLoader.writeBitmapAtomically(cachedPoster, oldPoster));
        byte[] oldBytes = Files.readAllBytes(cachedPoster.toPath());

        Bitmap newPoster = Bitmap.createBitmap(28, 20, Bitmap.Config.ARGB_8888);
        newPoster.eraseColor(0xff00ff00);
        assertTrue(ImageLoader.writeBitmapAtomically(cachedPoster, newPoster));

        byte[] replacement = Files.readAllBytes(cachedPoster.toPath());
        assertTrue("replacement must not be empty", replacement.length > 0);
        assertFalse("cache entry must be replaced", Arrays.equals(oldBytes, replacement));
        File[] remaining = temporaryFolder.getRoot().listFiles(
                (dir, name) -> name.endsWith(".tmp"));
        assertTrue("temporary cache file must be renamed or cleaned up",
                remaining == null || remaining.length == 0);

        oldPoster.recycle();
        newPoster.recycle();
    }

    @Test public void failedMovePreservesExistingCachePathAndCleansTemporaryFile() throws Exception {
        File targetDirectory = new File(temporaryFolder.getRoot(), "poster.jpg");
        assertTrue(targetDirectory.mkdir());
        File marker = new File(targetDirectory, "keep");
        assertTrue(marker.createNewFile());
        Bitmap poster = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);

        assertFalse(ImageLoader.writeBitmapAtomically(targetDirectory, poster));
        assertTrue("failed replacement must preserve the existing cache entry",
                marker.exists());
        File[] remaining = temporaryFolder.getRoot().listFiles(
                (dir, name) -> name.endsWith(".tmp"));
        assertTrue("failed write must clean up temporary files",
                remaining == null || remaining.length == 0);
        poster.recycle();
    }
}
