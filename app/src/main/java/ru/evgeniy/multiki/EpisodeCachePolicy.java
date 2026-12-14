package ru.evgeniy.multiki;

/** Freshness policy for a complete episode-list snapshot; video itself is not cached here. */
public final class EpisodeCachePolicy {
    public static final long FULL_SNAPSHOT_TTL_MS = 6L * 60L * 60L * 1000L;

    private EpisodeCachePolicy() {}

    public static boolean isFresh(long syncedAt, long now) {
        return syncedAt > 0L && now >= syncedAt && now - syncedAt < FULL_SNAPSHOT_TTL_MS;
    }

    public static boolean isCompleteSnapshot(boolean hasNext, boolean responseValid,
                                             boolean probeComplete) {
        return !hasNext && responseValid && probeComplete;
    }
}
