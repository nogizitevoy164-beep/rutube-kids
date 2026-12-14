package ru.evgeniy.multiki;

/** Shared decision for lifecycle returns; a user pause must never become autoplay. */
final class PlaybackLifecyclePolicy {
    private PlaybackLifecyclePolicy() {}

    static boolean shouldResume(boolean hasLifecycleSnapshot, boolean wasPlaying) {
        return !hasLifecycleSnapshot || wasPlaying;
    }

    /** Back first closes the embedded player's fullscreen surface, preserving the episode. */
    static boolean shouldConsumeBack(boolean customViewVisible) {
        return customViewVisible;
    }
}
