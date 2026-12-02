package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlayerOverlayPolicyTest {
    @Test public void tapLockOffByDefault() {
        assertFalse(PlayerOverlayPolicy.TAP_LOCK_DEFAULT);
    }

    @Test public void noOverlaysDuringAdOrCustomView() {
        assertFalse(PlayerOverlayPolicy.allowOurOverlays(true, false));
        assertFalse(PlayerOverlayPolicy.allowOurOverlays(false, true));
        assertFalse(PlayerOverlayPolicy.allowOurOverlays(true, true));
        assertTrue(PlayerOverlayPolicy.allowOurOverlays(false, false));
    }

    @Test public void nextHiddenAtStartAndDuringAd() {
        // Как при loadCurrent: контент ещё не шёл — кнопки нет, реклама пре-ролла не перекрыта.
        assertFalse(PlayerOverlayPolicy.showNext(false, false, false, true, false, false, false, 0));
        assertFalse(PlayerOverlayPolicy.showNext(true, false, false, true, false, false, true, 0.5));
        assertFalse(PlayerOverlayPolicy.showNext(false, true, false, true, false, false, true, 0.95));
        assertFalse(PlayerOverlayPolicy.showNext(false, false, true, true, true, false, true, 1));
        assertFalse(PlayerOverlayPolicy.showNext(false, false, false, false, true, false, true, 1));
    }

    @Test public void nextShownWhenEndedPausedOrAlmostDone() {
        assertTrue(PlayerOverlayPolicy.showNext(false, false, false, true, true, false, true, 1));
        assertTrue(PlayerOverlayPolicy.showNext(false, false, false, true, false, true, true, 0.4));
        assertTrue(PlayerOverlayPolicy.showNext(false, false, false, true, false, false, true, 0.90));
        assertFalse(PlayerOverlayPolicy.showNext(false, false, false, true, false, false, true, 0.5));
        // На паузе, но это рекламный custom view — всё равно нельзя
        assertFalse(PlayerOverlayPolicy.showNext(false, true, false, true, false, true, true, 0.4));
    }
}
