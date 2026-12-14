package ru.evgeniy.multiki;

/** Keeps episode tiles wide enough for a legible 16:9 poster and two-line title. */
final class EpisodeGridPolicy {
    private EpisodeGridPolicy() {}

    static int columns(int widthDp) {
        if (widthDp < 420) return 2;
        if (widthDp < 600) return 3;
        return 4;
    }
}
