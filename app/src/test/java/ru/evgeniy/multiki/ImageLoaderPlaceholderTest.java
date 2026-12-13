package ru.evgeniy.multiki;

import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class ImageLoaderPlaceholderTest {
    public static class Host extends AppCompatActivity {}

    @Test public void missingUrlLeavesVisiblePlaceholder() {
        Host activity = Robolectric.buildActivity(Host.class).setup().get();
        ImageView image = new ImageView(activity);

        ImageLoader.get().load(image, "");
        assertNotNull("modern image path should not leave a blank tile", image.getDrawable());

        ImageLoader.get().loadLegacy(image, null);
        assertNotNull("legacy image path should not leave a blank tile", image.getDrawable());
        activity.finish();
    }
}
