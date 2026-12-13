package ru.evgeniy.multiki;

import android.app.Activity;

import androidx.appcompat.app.AlertDialog;

import java.util.concurrent.atomic.AtomicBoolean;

/** Parent review for catalog episodes whose age suitability is not confirmed. */
public final class EpisodeSafety {
    private EpisodeSafety() {}

    public static boolean requiresParentReview(Episode episode) {
        return episode != null && (episode.age < 0 || episode.age >= 12);
    }

    public static void askIfNeeded(Activity activity, Episode episode, Runnable approved) {
        askIfNeeded(activity, episode, approved, null);
    }

    public static void askIfNeeded(Activity activity, Episode episode, Runnable approved, Runnable cancelled) {
        if (activity == null || approved == null || activity.isFinishing() || activity.isDestroyed()) return;
        if (!requiresParentReview(episode)) {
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
        return episode != null && episode.age >= 12
                ? "Возрастная отметка 12+" : "Возраст не указан";
    }

    static String reviewMessage(Episode episode) {
        boolean unknown = episode == null || episode.age < 0;
        String message = unknown
                ? "Для этого видео не удалось подтвердить возрастную маркировку. Родитель, проверьте выпуск перед просмотром."
                : "Этот выпуск отмечен как 12+. Родитель, пожалуйста, проверьте, подходит ли он ребёнку.";
        if (episode != null && episode.parentNotice != null && !episode.parentNotice.trim().isEmpty()) {
            message += "\n\n" + episode.parentNotice.trim();
        }
        return message;
    }
}
