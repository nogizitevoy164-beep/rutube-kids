package ru.evgeniy.multiki;

/** Decides when a series list can safely resume after connectivity recovers. */
final class EpisodesNetworkPolicy {
    private EpisodesNetworkPolicy() {}

    static boolean shouldRetry(boolean online, boolean offlineOnly, boolean loading,
                               boolean previousLoadFailed) {
        return online && !loading && (offlineOnly || previousLoadFailed);
    }
}
