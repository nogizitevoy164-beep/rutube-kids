package ru.evgeniy.multiki;

import android.view.View;
import android.view.ViewGroup;
import android.view.View.MeasureSpec;
import android.widget.ImageButton;

import androidx.appcompat.app.AppCompatActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class, qualifiers = "w360dp-h800dp-xhdpi")
public class EpisodeGridPresentationTest {
    public static class Host extends AppCompatActivity {
        @Override protected void onCreate(android.os.Bundle state) {
            setTheme(R.style.Theme_Multiki);
            super.onCreate(state);
        }
    }

    @Test public void episodeGridGivesPhonePostersEnoughWidth() {
        assertEquals(2, EpisodeGridPolicy.columns(320));
        assertEquals(2, EpisodeGridPolicy.columns(360));
        assertEquals(2, EpisodeGridPolicy.columns(411));
        assertEquals(3, EpisodeGridPolicy.columns(540));
        assertEquals(4, EpisodeGridPolicy.columns(720));
    }

    @Test public void episodeThumbnailUsesLandscapeAspectRatio() {
        Host activity = Robolectric.buildActivity(Host.class).setup().get();
        AspectRatioImageView image = new AspectRatioImageView(activity);
        int width = Math.round(160 * activity.getResources().getDisplayMetrics().density);
        image.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        assertEquals(Math.round(width * 9f / 16f), image.getMeasuredHeight());
        activity.finish();
    }

    @Test public void addToCollectionButtonIsVisibleSizedAndAccessible() {
        Host activity = Robolectric.buildActivity(Host.class).setup().get();
        View card = activity.getLayoutInflater().inflate(R.layout.item_episode, null, false);
        ImageButton button = card.findViewById(R.id.btn_fav);
        assertNotNull(button);
        float density = activity.getResources().getDisplayMetrics().density;
        ViewGroup.LayoutParams lp = button.getLayoutParams();
        assertTrue("collection action must have a usable touch target", lp.width >= 48 * density);
        assertTrue("collection action must have a usable touch target", lp.height >= 48 * density);
        assertEquals(activity.getString(R.string.add_to_collection), button.getContentDescription());
        activity.finish();
    }
}
