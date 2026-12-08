package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WhitelistPolicyTest {
    @Test public void emptyListKeepsExistingCatalogAvailable() {
        assertFalse(WhitelistPolicy.configured(Collections.emptySet()));
        assertTrue(WhitelistPolicy.allowed(Collections.emptySet(), "show-a"));
    }

    @Test public void configuredListAllowsOnlySelectedShows() {
        Set<String> ids = new HashSet<>(Collections.singleton("show-a"));
        assertTrue(WhitelistPolicy.configured(ids));
        assertTrue(WhitelistPolicy.allowed(ids, "show-a"));
        assertFalse(WhitelistPolicy.allowed(ids, "show-b"));
        assertFalse(WhitelistPolicy.allowed(ids, null));
    }

    @Test public void copyDoesNotMutateStoredSet() {
        Set<String> original = new HashSet<>(Collections.singleton("show-a"));
        Set<String> copy = WhitelistPolicy.copy(original);
        copy.add("show-b");
        assertFalse(original.contains("show-b"));
    }
}
