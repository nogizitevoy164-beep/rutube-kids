package ru.evgeniy.multiki;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Origin and message allowlist for the official Rutube iframe bridge. */
final class PlayerBridgePolicy {
    private static final Set<String> PLAYER_EVENTS = new HashSet<>(Arrays.asList(
            "player:ready",
            "player:init",
            "player:playOptionsLoaded",
            "player:playOptionLoaded",
            "player:adStart",
            "player:adEnd",
            "player:adError",
            "player:rollState",
            "player:durationChange",
            "player:buffering",
            "player:volumeChange",
            "player:changeFullscreen",
            "player:error",
            "player:qualityList",
            "player:currentQuality",
            "player:currentTime",
            "player:playComplete",
            "player:changeState",
            "player:bitrateSwitched",
            "player:controlsVisibilityChanged"
    ));

    private PlayerBridgePolicy() {}

    static boolean isTrustedSource(String origin, boolean mainFrame) {
        if (!mainFrame || origin == null || origin.length() > 256) return false;
        try {
            URI uri = URI.create(origin);
            String scheme = uri.getScheme();
            String path = uri.getRawPath();
            return scheme != null && "https".equalsIgnoreCase(scheme)
                    && "rutube.ru".equalsIgnoreCase(uri.getHost())
                    && (uri.getPort() == -1 || uri.getPort() == 443)
                    && uri.getRawUserInfo() == null
                    && (path == null || path.isEmpty() || "/".equals(path))
                    && uri.getRawQuery() == null && uri.getRawFragment() == null;
        } catch (IllegalArgumentException invalidOrigin) {
            return false;
        }
    }

    static boolean isAllowedEvent(String type) {
        return type != null && PLAYER_EVENTS.contains(type);
    }
}
