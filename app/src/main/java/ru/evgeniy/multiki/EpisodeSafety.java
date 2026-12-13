package ru.evgeniy.multiki;

import android.app.Activity;
import android.content.Context;

import androidx.appcompat.app.AlertDialog;

import java.util.concurrent.atomic.AtomicBoolean;

/** Parent review for catalog episodes whose age suitability is not confirmed. */
public final class EpisodeSafety {
    private EpisodeSafety() {}

    public static boolean requiresParentReview(Episode episode) {
        return episode != null && (episode.age < 0 || episode.age >= 12);
    }

    /**
     * Applies the saved child age band to known ratings while preserving the
     * existing review for unknown ratings and every 12+ episode.
     */
    public static boolean requiresParentReview(Context context, Episode episode) {
        if (requiresParentReview(episode)) return true;
        if (context == null || episode == null || episode.age <= 0) return false;
        return episode.age > maximumRatingForBand(Prefs.childAgeBand(context));
    }

    private static int maximumRatingForBand(String band) {
        if (AgeBand.A02.equals(band)) return 2;
        if (AgeBand.A34.equals(band)) return 4;
        if (AgeBand.A56.equals(band)) return 6;
        if (AgeBand.A712.equals(band)) return 12;
        // Prefs normalizes missing/invalid values to the 3–4 profile.
        return 4;
    }

    public static void askIfNeeded(Activity activity, Episode episode, Runnable approved) {
        askIfNeeded(activity, episode, approved, null);
    }

    public static void askIfNeeded(Activity activity, Episode episode, Runnable approved, Runnable cancelled) {
        if (activity == null || approved == null || activity.isFinishing() || activity.isDestroyed()) return;
        if (!requiresParentReview(activity, episode)) {
            approved.run();
            return;
        }
        ParentGate.ask(activity, () -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            AtomicBoolean resolved = new AtomicBoolean(false);
            Runnable cancel = () -> {
                if (resolved.compareAndSet(false, true) && cancelled != null) cancelled.run();
            };
            AlertDialog dialog = new AlertDialog.Builder(activity)
                    .setTitle(reviewTitle(episode))
                    .setMessage(reviewMessage(episode))
                    .setNegativeButton("Отмена", (prompt, which) -> cancel.run())
                    .setPositiveButton("Продолжить", (prompt, which) -> {
                        if (resolved.compareAndSet(false, true)) approved.run();
                    })
                    .create();
            dialog.setOnCancelListener(ignored -> cancel.run());
            dialog.setOnDismissListener(ignored -> cancel.run());
            dialog.show();
        }, cancelled);
    }

    static String reviewTitle(Episode episode) {
        return episode != null && episode.age >= 0
                ? "Возрастная отметка " + episode.age + "+" : "Возраст не указан";
    }

    static String reviewMessage(Episode episode) {
        boolean unknown = episode == null || episode.age < 0;
        String message = unknown
                ? "Для этого видео не удалось подтвердить возрастную маркировку. Родитель, проверьте выпуск перед просмотром."
                : "Этот выпуск отмечен как " + episode.age + "+. Родитель, пожалуйста, проверьте, подходит ли он ребёнку.";
        if (episode != null && episode.parentNotice != null && !episode.parentNotice.trim().isEmpty()) {
            message += "\n\n" + episode.parentNotice.trim();
        }
        return message;
    }
}
