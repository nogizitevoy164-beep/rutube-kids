package ru.evgeniy.multiki;

import android.app.Activity;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Контракт экрана бесплатного каталога: фильтры и легальные карточки не исчезают при рефакторинге. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class FreeCatalogLayoutTest {
    @Test public void exposesCompactFormatFilters() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        a.setContentView(R.layout.activity_free);
        assertNotNull(a.findViewById(R.id.format_group));
        assertNotNull(a.findViewById(R.id.format_all));
        assertNotNull(a.findViewById(R.id.format_short));
        assertNotNull(a.findViewById(R.id.format_classic));
        assertNotNull(a.findViewById(R.id.format_silent));
        assertNotNull(a.findViewById(R.id.free_search));
        assertTrue(a.findViewById(R.id.format_all).getMinimumWidth() == 0);
        a.finish();
    }

    @Test public void legalCatalogHasPlayableAttributedEntries() {
        java.util.List<FreeFilm> films = FreeFilm.all(RuntimeEnvironment.getApplication());
        assertFalse(films.isEmpty());
        for (FreeFilm f : films) {
            assertFalse(f.id.trim().isEmpty());
            assertFalse(f.title.trim().isEmpty());
            assertFalse(f.license.trim().isEmpty());
            assertFalse(f.sourcePage.trim().isEmpty());
            assertFalse(f.downloadUrl.trim().isEmpty());
            assertTrue(f.durationSec > 0);
        }
    }

    @Test public void freeCardKeepsActionBesidePoster() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        a.setContentView(R.layout.item_free);
        LinearLayout row = (LinearLayout) a.findViewById(R.id.poster).getParent();
        assertEquals(LinearLayout.HORIZONTAL, row.getOrientation());
        assertNotNull(a.findViewById(R.id.btn_download));
        assertTrue(a.findViewById(R.id.btn_download).getLayoutParams().height > 0);
        a.finish();
    }
}
