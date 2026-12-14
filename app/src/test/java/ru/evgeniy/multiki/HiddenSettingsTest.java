package ru.evgeniy.multiki;

import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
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

    @Test public void fiveTapsOnParentVersionShowTheUsefulCatalogFilter() {
        ParentHubActivity activity = Robolectric.buildActivity(ParentHubActivity.class).setup().get();
        Prefs.setAdsFreeOnly(activity, false);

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
        View decor = ((AlertDialog) dialog).getWindow().getDecorView();
        CheckBox filter = findCheckBox(decor, "Показывать только локальные и свободные видео");
        assertNotNull("hidden menu should explain and expose the local/free catalog filter", filter);
        filter.performClick();
        assertTrue("catalog filter selection should be saved", Prefs.adsFreeOnly(activity));
        CheckBox hls = findCheckBox(decor, "HLS-плеер по умолчанию для серий RUTUBE");
        assertNotNull("hidden menu should expose the parent-controlled HLS preference", hls);
        hls.performClick();
        assertTrue("HLS preference should be saved", Prefs.hlsByDefault(activity));
        activity.finish();
    }

    @Test public void fiveTapsOnSettingsVersionAlsoShowTheCatalogFilter() {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        Prefs.setAdsFreeOnly(activity, false);

        TextView version = findVersionText(activity.getWindow().getDecorView());
        assertNotNull("settings should expose its version label", version);
        for (int i = 0; i < 5; i++) version.performClick();

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("five taps on the settings version should open the hidden menu", dialog);
        CheckBox filter = findCheckBox(((AlertDialog) dialog).getWindow().getDecorView(),
                "Показывать только локальные и свободные видео");
        assertNotNull("hidden menu should expose the local/free catalog filter", filter);
        assertNotNull("settings version menu should expose HLS preference", findCheckBox(
                ((AlertDialog) dialog).getWindow().getDecorView(),
                "HLS-плеер по умолчанию для серий RUTUBE"));
        activity.finish();
    }

    @Test public void hiddenMenuExposesHlsControl() {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        TextView version = findVersionText(activity.getWindow().getDecorView());
        for (int i = 0; i < 5; i++) version.performClick();
        View decor = ((AlertDialog) ShadowDialog.getLatestDialog()).getWindow().getDecorView();
        assertNotNull(findCheckBox(decor, "HLS-плеер по умолчанию для серий RUTUBE"));
        activity.finish();
    }

    private static CheckBox findCheckBox(View view, String text) {
        if (view instanceof CheckBox && text.contentEquals(((CheckBox) view).getText())) {
            return (CheckBox) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                CheckBox found = findCheckBox(group.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static TextView findVersionText(View view) {
        if (view instanceof TextView) {
            CharSequence text = ((TextView) view).getText();
            if (text != null && text.toString().startsWith("Версия ")) return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findVersionText(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }
}
