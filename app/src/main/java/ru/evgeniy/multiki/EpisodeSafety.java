package ru.evgeniy.multiki;

import android.app.Activity;
import android.content.Context;

import androidx.appcompat.app.AlertDialog;

import java.util.concurrent.atomic.AtomicBoolean;

/** Parent review for catalog episodes whose age suitability is not confirmed. */
public final class EpisodeSafety {
    public static final String EXTRA_REVIEWED_EPISODE = "age_reviewed_id";
    public static final String EXTRA_REVIEWED_SHOW = "age_reviewed_show_id";
    public static final String EXTRA_PARENT_BROWSE = "parent_browse";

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
        return ChildAgePolicy.maximumRating(band);
    }

    public static boolean requiresParentReview(Context context, ShowItem show, Episode episode) {
        return requiresParentReview(context, episode) || ChildAgePolicy.showNeedsParentReview(context, show);
    }

    public static void askIfNeeded(Activity activity, Episode episode, Runnable approved) {
        askIfNeeded(activity, episode, approved, null);
    }

    public static void askIfNeeded(Activity activity, Episode episode, Runnable approved, Runnable cancelled) {
        askIfNeeded(activity, null, episode, approved, cancelled);
    }

    public static void askIfNeeded(Activity activity, ShowItem show, Episode episode,
                                   Runnable approved) {
        askIfNeeded(activity, show, episode, approved, null);
    }

    public static void askIfNeeded(Activity activity, ShowItem show, Episode episode,
                                   Runnable approved, Runnable cancelled) {
        if (activity == null || approved == null || activity.isFinishing() || activity.isDestroyed()) return;
        boolean showAgeNeedsReview = ChildAgePolicy.showNeedsParentReview(activity, show);
        if (!requiresParentReview(activity, show, episode)) {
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
                    .setTitle(reviewTitle(showAgeNeedsReview, show, episode))
                    .setMessage(reviewMessage(activity, showAgeNeedsReview, show, episode))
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

    private static String reviewTitle(boolean showAgeNeedsReview, ShowItem show, Episode episode) {
        if (showAgeNeedsReview && show != null) return "Мультфильм для старшего возраста";
        return reviewTitle(episode);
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

    private static String reviewMessage(Context context, boolean showAgeNeedsReview,
                                        ShowItem show, Episode episode) {
        String message = reviewMessage(episode);
        if (showAgeNeedsReview && show != null) {
            message = "Этот мультфильм отмечен как «" + AgeBand.shortLabel(show.ageBand)
                    + "», а в настройках выбран возраст ребёнка «"
                    + AgeBand.shortLabel(Prefs.childAgeBand(context))
                    + "». Родитель, проверьте, подходит ли он ребёнку.";
            if (episode != null && episode.age >= 0) {
                message += "\n\nОтметка выпуска: " + episode.age + "+.";
            }
            if (episode != null && episode.parentNotice != null
                    && !episode.parentNotice.trim().isEmpty()) {
                message += "\n\n" + episode.parentNotice.trim();
            }
        }
        return message;
    }
}
