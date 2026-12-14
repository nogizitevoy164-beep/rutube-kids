package ru.evgeniy.multiki;

import android.app.Dialog;
import android.content.Intent;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class EpisodesActivityAgeReviewTest {
    @Test public void olderSeriesCannotLoadItsEpisodesBeforeParentReview() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit().clear().commit();
        Prefs.setChildAgeBand(context, AgeBand.A34);
        context.getSharedPreferences("parent_gate", 0).edit()
                .putLong("last_ok_ms", System.currentTimeMillis()).commit();
        ShadowDialog.reset();

        Intent intent = new Intent(context, EpisodesActivity.class).putExtra("show_id", "masha");
        EpisodesActivity activity = Robolectric.buildActivity(EpisodesActivity.class, intent)
                .setup().get();

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("parent age confirmation should appear before the episode list", dialog);
        assertTrue(dialog.isShowing());
        AlertDialog review = (AlertDialog) dialog;
        TextView title = review.findViewById(androidx.appcompat.R.id.alertTitle);
        TextView message = review.findViewById(android.R.id.message);
        assertNotNull(title);
        assertNotNull(message);
        assertEquals("Мультфильм для старшего возраста", title.getText().toString());
        assertTrue(message.getText().toString().contains("5–6 лет"));
        dialog.cancel();
        activity.finish();
    }
}
