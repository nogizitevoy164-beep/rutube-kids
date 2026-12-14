package ru.evgeniy.multiki;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Быстрый UI-контракт для телефона: компактные реакции и метаданные не закрывают видео. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, application = MultikiApp.class, qualifiers = "w360dp-h800dp-xhdpi")
public class PlayerLayoutTest {
    public static class Host extends Activity {}

    @Test public void rutubePlayerControlsStayCompact() {
        Host a = Robolectric.buildActivity(Host.class).setup().get();
        a.setContentView(R.layout.activity_player);
        assertCompact(a);
        ViewGroup panel = a.findViewById(R.id.side_panel);
        View ratingPrompt = a.findViewById(R.id.rate_hint);
        assertNotNull(panel);
        assertNotNull(ratingPrompt);
        assertTrue("player panel should start with its actual controls", panel.indexOfChild(ratingPrompt) == 0);
        a.finish();
    }

    @Test public void localPlayerControlsStayCompact() {
        Host a = Robolectric.buildActivity(Host.class).setup().get();
        a.setContentView(R.layout.activity_local_player);
        assertCompact(a);
        a.finish();
    }

    private static void assertCompact(Host a) {
        View like = a.findViewById(R.id.btn_like);
        View bar = a.findViewById(R.id.btn_like_bar);
        assertNotNull(a.findViewById(R.id.player_meta));
        assertTrue("like button must not be huge", like.getLayoutParams().width <= 80 * density(a));
        assertTrue("bottom reaction must not be huge", bar.getLayoutParams().height <= 56 * density(a));
    }

    private static float density(Host a) { return a.getResources().getDisplayMetrics().density; }
}
