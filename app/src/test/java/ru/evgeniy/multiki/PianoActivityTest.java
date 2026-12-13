package ru.evgeniy.multiki;

import android.view.View;
import android.view.ViewGroup;
import android.text.Layout;
import android.widget.GridLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class PianoActivityTest {
    @Test public void screenHasTwoModesAndTwelveKeysEach() {
        PianoActivity activity = Robolectric.buildActivity(PianoActivity.class).setup().get();
        GridLayout piano = activity.findViewById(R.id.piano_keys);
        GridLayout effects = activity.findViewById(R.id.child_keys);
        MaterialButton notesMode = activity.findViewById(R.id.mode_piano);
        MaterialButton soundsMode = activity.findViewById(R.id.mode_children);
        assertNotNull(piano);
        assertNotNull(effects);
        assertNotNull(notesMode.getIcon());
        assertNotNull(soundsMode.getIcon());
        assertEquals("Режим музыкальных нот", notesMode.getContentDescription());
        assertEquals("Режим детских звуков: животные и эффекты", soundsMode.getContentDescription());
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

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    public void compactPhoneUsesThreeColumnsAndKeepsEveryLabelAndIconVisible() {
        verifyResponsiveLayout(360, 800, 3);
    }

    @Test
    @Config(qualifiers = "w340dp-h800dp-xhdpi")
    public void extraNarrowPhoneUsesThreeColumnsWithoutClipping() {
        verifyResponsiveLayout(340, 800, 3);
    }

    @Test
    @Config(qualifiers = "w411dp-h914dp-xxhdpi")
    public void standardPhoneUsesFourColumnsAndKeepsEveryLabelAndIconVisible() {
        verifyResponsiveLayout(411, 914, 4);
    }

    private void verifyResponsiveLayout(int widthDp, int heightDp, int columns) {
        PianoActivity activity = Robolectric.buildActivity(PianoActivity.class).setup().get();
        float density = activity.getResources().getDisplayMetrics().density;
        int widthPx = Math.round(widthDp * density);
        int heightPx = Math.round(heightDp * density);
        layoutActivity(activity, widthPx, heightPx);

        GridLayout notes = activity.findViewById(R.id.piano_keys);
        GridLayout sounds = activity.findViewById(R.id.child_keys);
        assertEquals(columns, notes.getColumnCount());
        assertEquals(columns, sounds.getColumnCount());
        assertGridKeysFit(activity, notes, false, widthPx, heightPx);
        assertNoClippedText((TextView) activity.findViewById(R.id.mode_piano));
        assertNoClippedText((TextView) activity.findViewById(R.id.mode_children));

        activity.findViewById(R.id.mode_children).performClick();
        layoutActivity(activity, widthPx, heightPx);
        assertGridKeysFit(activity, sounds, true, widthPx, heightPx);

        View bottomNav = activity.findViewById(R.id.bottom_nav);
        assertNotNull(bottomNav);
        assertEquals(View.VISIBLE, bottomNav.getVisibility());
        assertTrue("bottom navigation should remain inside the screen",
                bottomNav.getBottom() <= heightPx && bottomNav.getBottom() > bottomNav.getTop());
        assertNoClippedText((TextView) activity.findViewById(R.id.nav_home_label));
        assertNoClippedText((TextView) activity.findViewById(R.id.nav_tree_label));
        assertNoClippedText((TextView) activity.findViewById(R.id.nav_make_label));
        activity.finish();
    }

    private void assertGridKeysFit(PianoActivity activity, GridLayout grid, boolean effects,
                                   int widthPx, int heightPx) {
        assertEquals(View.VISIBLE, grid.getVisibility());
        assertEquals(12, grid.getChildCount());
        for (int i = 0; i < grid.getChildCount(); i++) {
            MaterialButton key = (MaterialButton) grid.getChildAt(i);
            assertTrue("key has a usable measured width", key.getMeasuredWidth() > 0);
            assertTrue("key retains a comfortable tap height", key.getMeasuredHeight() >= dp(activity, 80));
            assertNotNull("key exposes a screen-reader label", key.getContentDescription());
            assertFalse(key.getContentDescription().toString().trim().isEmpty());
            assertNoClippedText(key);
            if (effects) {
                assertNotNull("animal/effect icon is present", key.getIcon());
                assertTrue(key.getIcon().getIntrinsicWidth() > 0);
                assertTrue(key.getIcon().getIntrinsicHeight() > 0);
            }
        }
        // The layout is measured in the requested screen bucket, not just inflated.
        assertTrue(grid.getMeasuredWidth() <= widthPx);
        assertTrue(grid.getMeasuredHeight() > 0 && grid.getMeasuredHeight() <= heightPx);
    }

    private void assertNoClippedText(TextView view) {
        assertNotNull(view);
        Layout textLayout = view.getLayout();
        assertNotNull("text must be laid out before checking clipping: " + view.getText(), textLayout);
        assertTrue("label should use at most two lines: " + view.getText(),
                textLayout.getLineCount() <= 2);
        int lastLine = textLayout.getLineCount() - 1;
        for (int line = 0; line < textLayout.getLineCount(); line++) {
            assertEquals("label has no ellipsis: " + view.getText(), 0,
                    textLayout.getEllipsisCount(line));
            assertTrue("text fits its measured width: " + view.getText(),
                    textLayout.getLineWidth(line) <= textLayout.getWidth() + 1f);
        }
        assertEquals("whole label is visible: " + view.getText(), view.getText().length(),
                textLayout.getLineEnd(lastLine));
    }

    private void layoutActivity(PianoActivity activity, int widthPx, int heightPx) {
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, widthPx, heightPx);
        layoutChildren(decor);
        decor.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, widthPx, heightPx);
        layoutChildren(decor);
    }

    private void layoutChildren(View view) {
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() == View.GONE) continue;
            layoutChildren(child);
            int width = Math.max(1, child.getMeasuredWidth());
            int height = Math.max(1, child.getMeasuredHeight());
            child.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            child.layout(child.getLeft(), child.getTop(), child.getLeft() + width, child.getTop() + height);
        }
    }

    private int dp(PianoActivity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
