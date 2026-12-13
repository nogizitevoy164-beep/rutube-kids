package ru.evgeniy.multiki;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class KidSoundAssetTest {
    @Test public void animalNamesMatchTheirLocalRecordingOrder() {
        String[] animalNames = {"Кот", "Пёс", "Лягушка", "Птичка", "Корова", "Поросёнок",
                "Лев", "Слон"};
        String[] assetNames = {"piano_cat", "piano_dog", "piano_frog", "piano_bird",
                "piano_cow", "piano_pig", "piano_lion", "piano_elephant"};
        int[] sounds = {
                R.raw.piano_cat, R.raw.piano_dog, R.raw.piano_frog, R.raw.piano_bird,
                R.raw.piano_cow, R.raw.piano_pig, R.raw.piano_lion, R.raw.piano_elephant
        };
        assertEquals("only the first eight buttons claim animal recordings",
                PianoModel.ANIMAL_RECORDING_COUNT, animalNames.length);
        assertEquals(animalNames.length, sounds.length);
        for (int i = 0; i < animalNames.length; i++) {
            assertEquals("animal label order must match the sound engine at index " + i,
                    animalNames[i], PianoModel.CHILD_SOUND_NAMES[i]);
            assertEquals("animal recording filename matches its label", assetNames[i],
                    RuntimeEnvironment.getApplication().getResources().getResourceEntryName(sounds[i]));
            assertTrue("local recording exists for " + animalNames[i], sounds[i] != 0);
        }
    }

    @Test public void eightAnimalRecordingsAreBundledAsPlayableOggFiles() throws Exception {
        int[] sounds = {
                R.raw.piano_cat, R.raw.piano_dog, R.raw.piano_frog, R.raw.piano_bird,
                R.raw.piano_cow, R.raw.piano_pig, R.raw.piano_lion, R.raw.piano_elephant
        };
        for (int sound : sounds) {
            try (InputStream input = RuntimeEnvironment.getApplication().getResources()
                    .openRawResource(sound)) {
                byte[] header = new byte[4];
                assertEquals(4, input.read(header));
                assertEquals('O', header[0]);
                assertEquals('g', header[1]);
                assertEquals('g', header[2]);
                assertEquals('S', header[3]);
                assertTrue("animal sample should be a short preloaded clip", input.available() < 64_000);
            }
        }
    }
    @Test public void animalRecordingsAreNotAccidentalCopies() throws Exception {
        int[] sounds = {
                R.raw.piano_cat, R.raw.piano_dog, R.raw.piano_frog, R.raw.piano_bird,
                R.raw.piano_cow, R.raw.piano_pig, R.raw.piano_lion, R.raw.piano_elephant
        };
        Set<String> digests = new HashSet<>();
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (int sound : sounds) {
            try (InputStream input = RuntimeEnvironment.getApplication().getResources()
                    .openRawResource(sound)) {
                digests.add(toHex(digest.digest(input.readAllBytes())));
            }
        }
        assertEquals("each animal label must have its own offline recording", sounds.length,
                digests.size());
    }

    private String toHex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) out.append(String.format("%02x", value & 0xff));
        return out.toString();
    }
}
