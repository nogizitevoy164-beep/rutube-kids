package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EpisodesNetworkPolicyTest {
    @Test public void retriesWhenConnectionReturnsFromOfflineMode() {
        assertTrue(EpisodesNetworkPolicy.shouldRetry(true, true, false, false));
    }

    @Test public void retriesARequestThatFailedBeforeTheNetworkCallbackArrived() {
        assertTrue(EpisodesNetworkPolicy.shouldRetry(true, false, false, true));
    }

    @Test public void doesNotStartDuplicateOrOfflineRequests() {
        assertFalse(EpisodesNetworkPolicy.shouldRetry(false, true, false, true));
        assertFalse(EpisodesNetworkPolicy.shouldRetry(true, true, true, false));
        assertFalse(EpisodesNetworkPolicy.shouldRetry(true, false, false, false));
    }
}
