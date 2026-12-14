package ru.evgeniy.multiki;

import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.DocumentsContract;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class LocalFilesTest {
    @Test public void makesTechnicalFilenameReadable() {
        assertEquals("Смешарики серия 120", LocalFiles.titleOf("Smeshariki_2D_ep120_cinema.mxf"));
        assertEquals("Фиксики серия 5", LocalFiles.titleOf("fixiki_ep5.mp4"));
    }

    @Test public void keepsHumanTitleAndRemovesExtension() {
        assertEquals("Маша и Медведь серия 7", LocalFiles.titleOf("masha_episode7.web.mkv"));
    }

    @Test public void selectedFolderAndAppDownloadsMergeWithoutDuplicateFiles() {
        String relative = "Movies/Мультики/Glass_Half.mp4";
        File downloaded = new File(Environment.getExternalStorageDirectory(), relative);
        Uri fileUri = Uri.fromFile(downloaded);
        Uri documentUri = DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents", "primary:" + relative);
        Episode selected = episode(documentUri.toString(), "Выбранная папка");
        Episode appDownload = episode(fileUri.toString(), "Загрузка приложения");
        Episode anotherDownload = episode(Uri.fromFile(new File(downloaded.getParentFile(),
                "Daily_Dweebs.mp4")).toString(), "Другой фильм");

        List<Episode> merged = LocalFiles.mergeSources(Arrays.asList(selected),
                Arrays.asList(appDownload, anotherDownload));

        assertEquals(2, merged.size());
        assertEquals("Выбранная папка", merged.get(0).title);
        assertEquals("Другой фильм", merged.get(1).title);
    }

    @Test public void noLocalSourcesProducesAnEmptyListInsteadOfOldItems() {
        assertEquals(Collections.emptyList(), LocalFiles.mergeSources(
                Collections.emptyList(), Collections.emptyList()));
    }

    @Test public void localVideosWithoutVerifiedRatingsRequireParentReview() {
        Episode local = new Episode("file:///Movies/Мультики/cartoon.mp4", "Мультфильм",
                "", 0, -1, 0, 0, "local");
        assertTrue(EpisodeSafety.requiresParentReview(RuntimeEnvironment.getApplication(), local));
    }

    @Test public void selectedFolderIsValidOnlyWithItsPersistedReadGrant() {
        Uri selected = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3AMovies%2FCartoons");
        Uri sameGrant = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3AMovies%2FCartoons");
        Uri otherGrant = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADownloads");
        assertTrue(LocalFiles.hasPersistedReadGrant(selected, Arrays.asList(sameGrant)));
        assertFalse(LocalFiles.hasPersistedReadGrant(selected, Arrays.asList(otherGrant)));
        assertFalse(LocalFiles.hasPersistedReadGrant(selected, Collections.emptyList()));
    }

    @Test public void revokedFolderGrantClearsTheStaleSavedLocation() {
        Context context = RuntimeEnvironment.getApplication();
        String revoked = "content://com.android.externalstorage.documents/tree/primary%3AMovies%2FRevoked";
        Prefs.setFolderUri(context, revoked);

        assertFalse(LocalFiles.hasTree(context));
        assertEquals("", Prefs.folderUri(context));
    }

    private static Episode episode(String uri, String title) {
        return new Episode(uri, title, "", 0, 0, 0, 0, "local");
    }
}
