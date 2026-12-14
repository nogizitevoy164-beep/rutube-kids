package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ConnectivityTest {
    @Test public void internetWithoutValidationIsOffline() {
        assertFalse(Connectivity.isUsableNetwork(true, true, false));
    }

    @Test public void validatedUnrestrictedInternetIsOnline() {
        assertTrue(Connectivity.isUsableNetwork(true, true, true));
    }

    @Test public void absentInternetAndRestrictedNetworksAreOffline() {
        assertFalse(Connectivity.isUsableNetwork(false, true, true));
        assertFalse(Connectivity.isUsableNetwork(true, false, true));
        assertFalse(Connectivity.isUsableNetwork(true, true, false));
    }
}
