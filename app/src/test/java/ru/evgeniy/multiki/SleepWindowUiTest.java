package ru.evgeniy.multiki;

import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import android.app.AlertDialog;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class SleepWindowUiTest {
    @Before public void reset() {
        Prefs.get(RuntimeEnvironment.getApplication()).edit()
                .remove("bed_hour").remove("bed_min")
                .remove("bed_end_hour").remove("bed_end_min").commit();
        ShadowDialog.reset();
    }

    @Test public void sleepWindowDialogShowsBothTimesAndCancelKeepsSavedSchedule() {
        ParentHubActivity activity = Robolectric.buildActivity(ParentHubActivity.class).setup().get();
        LinearLayout rows = activity.findViewById(R.id.rows);
        View sleepRow = null;
        for (int i = 0; i < rows.getChildCount(); i++) {
            View candidate = rows.getChildAt(i);
            TextView title = candidate.findViewById(R.id.row_title);
            if (title != null && activity.getString(R.string.sleep_window_title).contentEquals(title.getText())) {
                sleepRow = candidate;
                break;
            }
        }
        assertNotNull("sleep window should be visible in the parent cabinet", sleepRow);
        sleepRow.performClick();

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        assertEquals(true, dialog.isShowing());
        View content = ((AlertDialog) dialog).getWindow().getDecorView();
        assertNotNull(findText(content, "Отбой"));
        assertNotNull(findText(content, "Подъём"));
        assertNotNull(findText(content, "20:30"));
        assertNotNull(findText(content, "07:00"));

        ((AlertDialog) dialog).getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        assertEquals(20, Prefs.bedtimeHour(activity));
        assertEquals(30, Prefs.bedtimeMinute(activity));
        assertEquals(7, Prefs.bedtimeEndHour(activity));
        activity.finish();
    }

    private static TextView findText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findText(group.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }
}
