package ru.evgeniy.multiki;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Pure policy for the parent allow-list; empty means the feature is not configured. */
public final class WhitelistPolicy {
    private WhitelistPolicy() {}

    public static boolean configured(Set<String> ids) {
        return ids != null && !ids.isEmpty();
    }

    public static boolean configured(Set<String> ids, boolean explicitlyConfigured) {
        return explicitlyConfigured || configured(ids);
    }

    public static boolean allowed(Set<String> ids, String id) {
        return !configured(ids) || (id != null && ids.contains(id));
    }

    public static boolean allowed(Set<String> ids, String id, boolean explicitlyConfigured) {
        return !configured(ids, explicitlyConfigured) || (id != null && ids.contains(id));
    }

    public static Set<String> copy(Set<String> ids) {
        return ids == null ? new HashSet<>() : new HashSet<>(ids);
    }

    /** При первом запрете сохраняем остальные пункты разрешёнными. */
    public static Set<String> configureByDenying(Set<String> allIds, String deniedId) {
        Set<String> out = copy(allIds);
        if (deniedId != null) out.remove(deniedId);
        return out;
    }
}
