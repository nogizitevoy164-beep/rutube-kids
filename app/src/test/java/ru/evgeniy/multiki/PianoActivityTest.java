package ru.evgeniy.multiki;

import android.view.View;
import android.view.ViewGroup;
import android.text.Layout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
    @Test public void screenHasTwoModesAndGroupsAnimalsApartFromSoundEffects() {
        PianoActivity activity = Robolectric.buildActivity(PianoActivity.class).setup().get();
        GridLayout piano = activity.findViewById(R.id.piano_keys);
        LinearLayout effects = activity.findViewById(R.id.child_keys);
        GridLayout animals = activity.findViewById(R.id.child_animal_keys);
        GridLayout soundEffects = activity.findViewById(R.id.child_effect_keys);
        MaterialButton notesMode = activity.findViewById(R.id.mode_piano);
        MaterialButton soundsMode = activity.findViewById(R.id.mode_children);
        assertNotNull(piano);
        assertNotNull(effects);
        assertNotNull(notesMode.getIcon());
        assertNotNull(soundsMode.getIcon());
        assertEquals("Режим музыкальных нот", notesMode.getContentDescription());
        assertEquals("Режим детских звуков: животные и эффекты", soundsMode.getContentDescription());
        assertEquals(12, piano.getChildCount());
        assertEquals(8, animals.getChildCount());
        assertEquals(4, soundEffects.getChildCount());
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
    public void compactPhoneUsesFourColumnsAndKeepsEveryLabelAndIconVisible() {
        verifyResponsiveLayout(360, 800, 4);
    }

    @Test
    @Config(qualifiers = "w340dp-h800dp-xhdpi")
    public void extraNarrowPhoneUsesFourColumnsWithoutClipping() {
        verifyResponsiveLayout(340, 800, 4);
    }

    @Test
    @Config(qualifiers = "w411dp-h914dp-xxhdpi")
    public void standardPhoneUsesFourColumnsAndKeepsEveryLabelAndIconVisible() {
        verifyResponsiveLayout(411, 914, 4);
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    public void landscapeUsesWideGridAndKeepsKeysVisible() {
        verifyResponsiveLayout(800, 360, 6);
    }

    @Test
    @Config(qualifiers = "w440dp-h360dp-land-xhdpi")
    public void narrowLandscapeKeepsTouchTargetsAndLabelsUsable() {
        verifyResponsiveLayout(440, 360, 4);
    }

    private void verifyResponsiveLayout(int widthDp, int heightDp, int columns) {
        PianoActivity activity = Robolectric.buildActivity(PianoActivity.class).setup().get();
        float density = activity.getResources().getDisplayMetrics().density;
        int widthPx = Math.round(widthDp * density);
        int heightPx = Math.round(heightDp * density);
        layoutActivity(activity, widthPx, heightPx);

        GridLayout notes = activity.findViewById(R.id.piano_keys);
        LinearLayout sounds = activity.findViewById(R.id.child_keys);
        GridLayout animals = activity.findViewById(R.id.child_animal_keys);
        GridLayout effects = activity.findViewById(R.id.child_effect_keys);
        assertEquals(columns, notes.getColumnCount());
        assertEquals(columns, animals.getColumnCount());
        assertEquals(Math.min(columns, 4), effects.getColumnCount());
        assertGridKeysFit(activity, notes, false, 0, 12, widthPx, heightPx);
        assertNoClippedText((TextView) activity.findViewById(R.id.mode_piano));
        assertNoClippedText((TextView) activity.findViewById(R.id.mode_children));

        activity.findViewById(R.id.mode_children).performClick();
        layoutActivity(activity, widthPx, heightPx);
        assertEquals(View.VISIBLE, sounds.getVisibility());
        assertGridKeysFit(activity, animals, true, 0, 8, widthPx, heightPx);
        assertGridKeysFit(activity, effects, true, 8, 4, widthPx, heightPx);

        View bottomNav = activity.findViewById(R.id.bottom_nav);
        assertNotNull(bottomNav);
        if (heightDp <= 480) {
            assertEquals("short landscape gives its space to the instrument", View.GONE,
                    bottomNav.getVisibility());
        } else {
            assertEquals(View.VISIBLE, bottomNav.getVisibility());
            assertTrue("bottom navigation should remain inside the screen",
                    bottomNav.getBottom() <= heightPx && bottomNav.getBottom() > bottomNav.getTop());
            assertNoClippedText((TextView) activity.findViewById(R.id.nav_home_label));
            assertNoClippedText((TextView) activity.findViewById(R.id.nav_tree_label));
            assertNoClippedText((TextView) activity.findViewById(R.id.nav_make_label));
        }
        activity.finish();
    }

    private void assertGridKeysFit(PianoActivity activity, GridLayout grid, boolean effects,
                                   int offset, int expectedCount, int widthPx, int heightPx) {
        assertEquals(View.VISIBLE, grid.getVisibility());
        assertEquals(expectedCount, grid.getChildCount());
        for (int i = 0; i < grid.getChildCount(); i++) {
            LinearLayout key = (LinearLayout) grid.getChildAt(i);
            assertTrue("key has a usable measured width", key.getMeasuredWidth() > 0);
            boolean compactLandscape = activity.getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    && activity.getResources().getConfiguration().screenHeightDp <= 480;
            assertTrue("key retains a comfortable tap height",
                    key.getMeasuredHeight() >= dp(activity, compactLandscape ? 48 : 80));
            assertNotNull("key exposes a screen-reader label", key.getContentDescription());
            assertFalse(key.getContentDescription().toString().trim().isEmpty());
            assertEquals("tile keeps its responsive illustration and labels",
                    3, key.getChildCount());
            assertTrue("tile icon is visible", key.getChildAt(0) instanceof ImageView);
            assertTrue("tile title is visible", key.getChildAt(1) instanceof TextView);
            assertNoClippedText((TextView) key.getChildAt(1));
            assertTrue("tile detail is visible", key.getChildAt(2) instanceof TextView);
            assertNoClippedText((TextView) key.getChildAt(2));
            if (effects) {
                ImageView icon = (ImageView) key.getChildAt(0);
                assertNotNull("animal/effect icon is present", icon.getDrawable());
                assertTrue(icon.getDrawable().getIntrinsicWidth() > 0);
                assertTrue(icon.getDrawable().getIntrinsicHeight() > 0);
                int[] animalIcons = {R.drawable.ic_animal_cat, R.drawable.ic_animal_dog,
                        R.drawable.ic_animal_frog, R.drawable.ic_animal_bird,
                        R.drawable.ic_animal_cow, R.drawable.ic_animal_pig,
                        R.drawable.ic_animal_lion, R.drawable.ic_animal_elephant,
                        R.drawable.ic_sound_bell, R.drawable.ic_sound_drum,
                        R.drawable.ic_sound_bubbles, R.drawable.ic_sound_rocket};
                int soundIndex = offset + i;
                assertEquals("icon belongs to the shown animal/effect", animalIcons[soundIndex], icon.getTag());
                assertEquals(PianoModel.childDisplayLabel(soundIndex), ((TextView) key.getChildAt(1))
                        .getText().toString());
                assertEquals(PianoModel.childSoundHint(soundIndex), ((TextView) key.getChildAt(2))
                        .getText().toString());
            } else {
                assertEquals(PianoModel.NOTE_SHORT[offset + i], ((TextView) key.getChildAt(1))
                        .getText().toString());
                assertEquals(PianoModel.NOTE_LATIN[offset + i], ((TextView) key.getChildAt(2))
                        .getText().toString());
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
