package ru.evgeniy.multiki;

import android.app.Dialog;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class HiddenSettingsTest {
    public static class Host extends AppCompatActivity {}

    @Before public void resetDialogs() {
        ShadowDialog.reset();
    }

    @Test public void fiveTapsOnParentVersionShowAndPersistHlsDefault() {
        ParentHubActivity activity = Robolectric.buildActivity(ParentHubActivity.class).setup().get();
        Prefs.get(activity).edit().remove("hls_by_default").apply();

        LinearLayout rows = activity.findViewById(R.id.rows);
        assertNotNull(rows);
        TextView version = rows.getChildAt(rows.getChildCount() - 1).findViewById(R.id.row_sub);
        assertNotNull(version);
        for (int i = 0; i < 4; i++) {
            assertTrue(version.performClick());
            assertFalse(activity.isFinishing());
        }
        assertNull(ShadowDialog.getLatestDialog());

        assertTrue(version.performClick());
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("five taps on the visible parent version should open the hidden menu", dialog);
        assertTrue(dialog.isShowing());
        ListView options = ((AlertDialog) dialog).getListView();
        assertNotNull("hidden menu should display its checkable options", options);
        assertEquals("Открывать серии через Media3 (HLS) по умолчанию",
                String.valueOf(options.getAdapter().getItem(0)));

        options.performItemClick(options.getChildAt(0), 0, options.getAdapter().getItemId(0));
        assertTrue("choosing HLS should persist the default", Prefs.hlsByDefault(activity));
        activity.finish();
    }
}
