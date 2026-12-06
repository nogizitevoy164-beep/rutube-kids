package ru.evgeniy.multiki;

import android.view.View;
import android.widget.GridLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class PianoActivityTest {
    @Test public void screenHasTwoModesAndEightKeysEach() {
        PianoActivity activity = Robolectric.buildActivity(PianoActivity.class).setup().get();
        GridLayout piano = activity.findViewById(R.id.piano_keys);
        GridLayout effects = activity.findViewById(R.id.child_keys);
        assertNotNull(piano);
        assertNotNull(effects);
        assertEquals(12, piano.getChildCount());
        assertEquals(12, effects.getChildCount());
        assertEquals(View.VISIBLE, piano.getVisibility());
        assertEquals(View.GONE, effects.getVisibility());

        activity.findViewById(R.id.mode_children).performClick();
        assertEquals(View.GONE, piano.getVisibility());
        assertEquals(View.VISIBLE, effects.getVisibility());
        assertEquals(activity.getString(R.string.piano_children_hint),
                ((TextView) activity.findViewById(R.id.piano_status)).getText().toString());
        activity.finish();
    }
}
