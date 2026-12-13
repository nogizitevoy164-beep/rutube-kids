package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PianoModelTest {
    @Test public void twelveVisibleNotesAreInAscendingOrder() {
        assertEquals(12, PianoModel.NOTE_NAMES.length);
        assertEquals(12, PianoModel.NOTE_FREQUENCIES.length);
        for (int i = 1; i < PianoModel.NOTE_FREQUENCIES.length; i++) {
            assertTrue(PianoModel.NOTE_FREQUENCIES[i] > PianoModel.NOTE_FREQUENCIES[i - 1]);
        }
        assertEquals("До · C", PianoModel.noteLabel(0));
        assertEquals("Си · B", PianoModel.noteLabel(11));
    }

    @Test public void childSoundsHaveShortDisplayAndDescriptiveAccessibleLabels() {
        assertEquals(12, PianoModel.CHILD_SOUND_NAMES.length);
        assertEquals(12, PianoModel.CHILD_SOUND_EMOJI.length);
        for (int i = 0; i < PianoModel.CHILD_SOUND_NAMES.length; i++) {
            String display = PianoModel.childDisplayLabel(i);
            assertEquals(display, PianoModel.soundLabel(i));
            assertTrue("short button label: " + display, display.length() <= 7);
            assertTrue(PianoModel.soundAccessibleLabel(i).startsWith("Детский звук."));
            assertTrue(PianoModel.soundAccessibleLabel(i).length() > display.length());
        }
    }

    @Test public void noteKeysHaveClearAccessibleLabels() {
        assertEquals("Нота До, C", PianoModel.noteAccessibleLabel(0));
        assertEquals("Нота Си, B", PianoModel.noteAccessibleLabel(11));
    }
}
