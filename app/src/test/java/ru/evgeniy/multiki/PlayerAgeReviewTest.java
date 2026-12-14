package ru.evgeniy.multiki;

import android.app.Dialog;
import android.content.Intent;

import androidx.appcompat.app.AlertDialog;

import org.junit.Test;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.util.ArrayList;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class PlayerAgeReviewTest {
    @Before public void resetPlaybackPolicies() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Prefs.setAdsFreeOnly(context, false);
        Prefs.setHlsByDefault(context, false);
        Prefs.clearAllowedShows(context);
    }

    @Test public void adFreeModeBlocksRutubeBeforeDefaultHlsCanLaunch() {
        RuntimeEnvironment.getApplication().getSharedPreferences("parent_gate", 0).edit()
                .putLong("last_ok_ms", System.currentTimeMillis()).commit();
        Prefs.setAdsFreeOnly(RuntimeEnvironment.getApplication(), true);
        Prefs.setHlsByDefault(RuntimeEnvironment.getApplication(), true);
        Episode episode = new Episode("0123456789abcdef0123456789abcdef", "Серия", "", 0, 0, 0, 0, "show");
        ArrayList<Episode> episodes = new ArrayList<>();
        episodes.add(episode);
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), PlayerActivity.class)
                .putExtra("episodes", episodes)
                .putExtra("index", 0)
                .putExtra("show_id", "show");
        PlayerActivity activity = Robolectric.buildActivity(PlayerActivity.class, intent).setup().get();

        assertTrue("ad-free child mode should close a direct RUTUBE playback entry", activity.isFinishing());
        assertNull("HLS must not bypass the ad-free catalog policy",
                Shadows.shadowOf(activity).getNextStartedActivity());
    }

    @Test public void unratedVideoStopsAtParentGateBeforePlayerStarts() {
        launchAndAssertParentGate(-1);
    }

    @Test public void twelvePlusVideoStopsAtParentGateBeforePlayerStarts() {
        launchAndAssertParentGate(12);
    }

    private static void launchAndAssertParentGate(int age) {
        ShadowDialog.reset();
        RuntimeEnvironment.getApplication().getSharedPreferences("parent_gate", 0).edit()
                .putLong("last_ok_ms", System.currentTimeMillis()).commit();
        Episode episode = new Episode("0123456789abcdef0123456789abcdef", "Серия", "", 0, age, 0, 0, "show");
        ArrayList<Episode> episodes = new ArrayList<>();
        episodes.add(episode);
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), PlayerActivity.class)
                .putExtra("episodes", episodes)
                .putExtra("index", 0)
                .putExtra("show_id", "show");
        PlayerActivity activity = Robolectric.buildActivity(PlayerActivity.class, intent).setup().get();

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("parent gate should appear before any player is started", dialog);
        assertTrue(dialog.isShowing());
        assertNull("player launch must wait until parent review completes",
                Shadows.shadowOf(activity).getNextStartedActivity());
        dialog.cancel();
        assertFalse("cancelling the review prompt should dismiss it", dialog.isShowing());
    }
}
