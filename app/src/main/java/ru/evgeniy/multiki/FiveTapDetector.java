package ru.evgeniy.multiki;

/** Recognizes five consecutive taps, allowing a short pause between taps. */
final class FiveTapDetector {
    private final long maxPauseMs;
    private int taps;
    private long lastTapAt;

    FiveTapDetector(long maxPauseMs) {
        this.maxPauseMs = maxPauseMs;
    }

    boolean tap(long nowMs) {
        if (lastTapAt == 0L || nowMs - lastTapAt > maxPauseMs || nowMs < lastTapAt) taps = 0;
        lastTapAt = nowMs;
        if (++taps < 5) return false;
        taps = 0;
        lastTapAt = 0L;
        return true;
    }
}
