package ru.evgeniy.multiki;

/** Данные детского инструмента: короткая гамма и безопасные звуковые эффекты. */
public final class PianoModel {
    public static final String[] NOTE_NAMES = {"До", "Ре", "Ми", "Фа", "Соль", "Ля", "Си", "До"};
    public static final String[] NOTE_LATIN = {"C", "D", "E", "F", "G", "A", "B", "C"};
    public static final double[] NOTE_FREQUENCIES = {
            261.63, 293.66, 329.63, 349.23, 392.00, 440.00, 493.88, 523.25
    };

    public static final String[] CHILD_SOUND_NAMES = {
            "Котик", "Пёсик", "Лягушка", "Птичка",
            "Корова", "Поросёнок", "Лев", "Слон"
    };
    public static final String[] CHILD_SOUND_EMOJI = {"🐱", "🐶", "🐸", "🐦", "🐮", "🐷", "🦁", "🐘"};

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
