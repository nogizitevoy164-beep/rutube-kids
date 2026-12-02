package ru.evgeniy.multiki;

import android.view.View;

/** Мгновенная видимая реакция на тап. */
public final class TapFeedback {
    private TapFeedback() {}
    public static void bounce(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(140).start())
                .start();
    }
}
