package ru.evgeniy.multiki;

/** Recognizes five consecutive taps, allowing a short pause between taps. */
final class FiveTapDetector {
    private final long maxPauseMs;
    private int taps;
    private long lastTapAt;
    private boolean hasLastTap;

    FiveTapDetector(long maxPauseMs) {
        this.maxPauseMs = maxPauseMs;
    }

    boolean tap(long nowMs) {
        if (!hasLastTap || nowMs - lastTapAt > maxPauseMs || nowMs < lastTapAt) taps = 0;
        lastTapAt = nowMs;
        hasLastTap = true;
        if (++taps < 5) return false;
        taps = 0;
        hasLastTap = false;
        return true;
    }
}
