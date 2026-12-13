package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlayerBridgePolicyTest {
    @Test public void acceptsOnlyExactSecureRutubeMainFrameOrigin() {
        assertTrue(PlayerBridgePolicy.isTrustedSource("https://rutube.ru", true));
        assertTrue(PlayerBridgePolicy.isTrustedSource("https://rutube.ru:443/", true));
        assertFalse(PlayerBridgePolicy.isTrustedSource("http://rutube.ru", true));
        assertFalse(PlayerBridgePolicy.isTrustedSource("https://evilrutube.ru", true));
        assertFalse(PlayerBridgePolicy.isTrustedSource("https://rutube.ru.evil.test", true));
        assertFalse(PlayerBridgePolicy.isTrustedSource("https://rutube.ru:444", true));
        assertFalse(PlayerBridgePolicy.isTrustedSource("https://user@rutube.ru", true));
        assertFalse(PlayerBridgePolicy.isTrustedSource("https://rutube.ru/path", true));
        assertFalse(PlayerBridgePolicy.isTrustedSource("not a url", true));
        assertFalse(PlayerBridgePolicy.isTrustedSource(null, true));
    }

    @Test public void rejectsTrustedOriginFromNestedFrame() {
        assertFalse(PlayerBridgePolicy.isTrustedSource("https://rutube.ru", false));
    }

    @Test public void acceptsOnlyPlayerEventsThatAffectTheApp() {
        assertTrue(PlayerBridgePolicy.isAllowedEvent("player:currentTime"));
        assertTrue(PlayerBridgePolicy.isAllowedEvent("player:adStart"));
        assertTrue(PlayerBridgePolicy.isAllowedEvent("player:playComplete"));
        assertFalse(PlayerBridgePolicy.isAllowedEvent("complete"));
        assertFalse(PlayerBridgePolicy.isAllowedEvent("player:customNativeCommand"));
        assertFalse(PlayerBridgePolicy.isAllowedEvent(null));
    }
}
