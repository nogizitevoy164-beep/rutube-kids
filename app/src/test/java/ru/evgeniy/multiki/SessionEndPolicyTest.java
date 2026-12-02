package ru.evgeniy.multiki;

import org.junit.Test;
import static org.junit.Assert.*;

public class SessionEndPolicyTest {
    @Test public void warnFiveMinutesBeforeEnd() {
        assertEquals(SessionEndPolicy.Action.WARN,
                SessionEndPolicy.onTick(5 * 60 * 1000L, false, false, false));
        assertEquals(SessionEndPolicy.Action.NONE,
                SessionEndPolicy.onTick(6 * 60 * 1000L, false, false, false));
        assertEquals(SessionEndPolicy.Action.NONE,
                SessionEndPolicy.onTick(4 * 60 * 1000L, false, true, false));
    }

    @Test public void neverCutDuringAds() {
        assertEquals(SessionEndPolicy.Action.HOLD,
                SessionEndPolicy.onTick(0, true, true, false));
        assertEquals(SessionEndPolicy.Action.HOLD,
                SessionEndPolicy.onTick(4 * 60 * 1000L, true, false, false));
        assertFalse(SessionEndPolicy.shouldEndNow(true, true, true));
    }

    @Test public void endOnlyAfterEpisode() {
        assertFalse(SessionEndPolicy.allowMidEpisodeCut());
        assertFalse(SessionEndPolicy.shouldEndNow(true, false, false));
        assertTrue(SessionEndPolicy.shouldEndNow(true, true, false));
        assertEquals(SessionEndPolicy.Action.MARK_LAST,
                SessionEndPolicy.onTick(0, false, true, false));
    }
}
