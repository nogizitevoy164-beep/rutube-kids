package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PianoModelTest {
    @Test public void hasEightVisibleNotesInAscendingOrder() {
        assertEquals(12, PianoModel.NOTE_NAMES.length);
        assertEquals(12, PianoModel.NOTE_FREQUENCIES.length);
        for (int i = 1; i < PianoModel.NOTE_FREQUENCIES.length; i++) {
            assertTrue(PianoModel.NOTE_FREQUENCIES[i] > PianoModel.NOTE_FREQUENCIES[i - 1]);
        }
        assertEquals("До · C", PianoModel.noteLabel(0));
        assertEquals("Си · B", PianoModel.noteLabel(11));
    }

    @Test public void hasEightChildSoundsWithAccessibleLabels() {
        assertEquals(12, PianoModel.CHILD_SOUND_NAMES.length);
        assertEquals(12, PianoModel.CHILD_SOUND_EMOJI.length);
        for (int i = 0; i < PianoModel.CHILD_SOUND_NAMES.length; i++) {
            assertTrue(PianoModel.soundLabel(i).contains(PianoModel.CHILD_SOUND_NAMES[i]));
        }
    }
}
