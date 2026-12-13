package ru.evgeniy.multiki;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LegalDownloadsTest {
    @Rule public final TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test public void partialDownloadIsNeverMarkedReadyOrMoved() throws Exception {
        File part = new File(temporaryFolder.getRoot(), "film.mp4.download-part");
        File target = new File(temporaryFolder.getRoot(), "film.mp4");
        writeBytes(part, 4096);

        assertFalse(LegalDownloads.isComplete(part, 4096, 10_000));
        assertFalse(LegalDownloads.finalizeCompletedFile(part, target, 4096, 10_000));
        assertTrue("partial download must remain outside the playable filename", part.exists());
        assertFalse(target.exists());
    }

    @Test public void successfulPayloadIsAtomicallyPromotedToFinalFilename() throws Exception {
        File part = new File(temporaryFolder.getRoot(), "film.mp4.download-part");
        File target = new File(temporaryFolder.getRoot(), "film.mp4");
        writeBytes(part, 8192);

        assertTrue(LegalDownloads.finalizeCompletedFile(part, target, 8192, 8192));
        assertFalse(part.exists());
        assertTrue(target.isFile());
        assertTrue(LegalDownloads.isComplete(target, 8192, 8192));
    }

    @Test public void incompletePayloadDoesNotReplacePreviousCompletedFile() throws Exception {
        File part = new File(temporaryFolder.getRoot(), "film.mp4.download-part");
        File target = new File(temporaryFolder.getRoot(), "film.mp4");
        writeBytes(part, 4096);
        writeBytes(target, 8192);

        assertFalse(LegalDownloads.finalizeCompletedFile(part, target, 4096, 10_000));
        assertTrue("previous completed file should remain intact", target.length() == 8192);
    }

    private static void writeBytes(File file, int count) throws Exception {
        byte[] bytes = new byte[count];
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(bytes);
        }
    }
}
