package ru.evgeniy.multiki;

import android.app.Dialog;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.Shadows;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class ParentCatalogAccessTest {
    @Before public void clearState() {
        Prefs.get(RuntimeEnvironment.getApplication()).edit().clear().commit();
        ShadowDialog.reset();
    }

    @Test public void resetActionExplainsAndRestoresUnrestrictedCatalog() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        ShowItem first = Catalog.load(context).shows.get(0);
        Prefs.setAllowedShows(context, Collections.singleton(first.id));

        ParentCatalogActivity activity = Robolectric.buildActivity(ParentCatalogActivity.class)
                .setup().get();
        TextView subtitle = activity.findViewById(R.id.subtitle);
        TextView help = activity.findViewById(R.id.access_summary_body);
        View reset = activity.findViewById(R.id.btn_whitelist_reset);
        assertEquals("Разрешено мультфильмов: 1", subtitle.getText().toString());
        assertEquals(activity.getString(R.string.parent_catalog_limited_help), help.getText().toString());
        assertEquals(View.VISIBLE, reset.getVisibility());

        reset.performClick();
        Dialog confirm = ShadowDialog.getLatestDialog();
        assertNotNull("reset must ask before removing all restrictions", confirm);
        ((AlertDialog) confirm).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();

        assertTrue(Prefs.allowedShows(activity).isEmpty());
        assertFalse(Prefs.whitelistConfigured(activity));
        assertEquals(activity.getString(R.string.parent_catalog_unrestricted), subtitle.getText().toString());
        assertEquals(activity.getString(R.string.parent_catalog_all_help), help.getText().toString());
        assertEquals(View.GONE, reset.getVisibility());
        activity.finish();
    }
}
