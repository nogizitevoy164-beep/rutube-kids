package ru.evgeniy.multiki;

/** Данные детского инструмента: короткая гамма и безопасные звуковые эффекты. */
public final class PianoModel {
    public static final String[] NOTE_NAMES = {
            "До", "До-диез", "Ре", "Ре-диез", "Ми", "Фа",
            "Фа-диез", "Соль", "Соль-диез", "Ля", "Ля-диез", "Си"
    };
    public static final String[] NOTE_SHORT = {"До", "До#", "Ре", "Ре#", "Ми", "Фа",
            "Фа#", "Соль", "Соль#", "Ля", "Ля#", "Си"};
    public static final String[] NOTE_LATIN = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
    public static final double[] NOTE_FREQUENCIES = {
            261.63, 277.18, 293.66, 311.13, 329.63, 349.23,
            369.99, 392.00, 415.30, 440.00, 466.16, 493.88
    };

    public static final String[] CHILD_SOUND_NAMES = {
            "Кот", "Пёс", "Лягушка", "Птичка", "Корова", "Поросёнок",
            "Лев", "Слон", "Колокольчик", "Барабан", "Пузырьки", "Ракета"
    };
    public static final String[] CHILD_SOUND_EMOJI = {
            "🐱", "🐶", "🐸", "🐦", "🐮", "🐷", "🦁", "🐘", "🔔", "🥁", "🫧", "🚀"
    };

    private PianoModel() {}

    public static String noteLabel(int index) {
        if (index < 0 || index >= NOTE_NAMES.length) throw new IllegalArgumentException("note index");
        return NOTE_NAMES[index] + " · " + NOTE_LATIN[index];
    }

    public static double noteFrequency(int index) {
        if (index < 0 || index >= NOTE_FREQUENCIES.length) throw new IllegalArgumentException("note index");
        return NOTE_FREQUENCIES[index];
    }

    public static String soundLabel(int index) {
        if (index < 0 || index >= CHILD_SOUND_NAMES.length) throw new IllegalArgumentException("sound index");
        return CHILD_SOUND_EMOJI[index] + "  " + CHILD_SOUND_NAMES[index];
    }
}
