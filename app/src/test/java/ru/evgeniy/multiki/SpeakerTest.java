package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SpeakerTest {
    @Test public void selectedXttsAlwaysWinsOverBundledWav() {
        assertEquals(Speaker.Route.XTTS, Speaker.route(true, true));
        assertEquals(Speaker.Route.XTTS, Speaker.route(true, false));
    }

    @Test public void wavAndSystemRemainFallbacksWhenXttsOff() {
        assertEquals(Speaker.Route.WAV, Speaker.route(false, true));
        assertEquals(Speaker.Route.SYSTEM, Speaker.route(false, false));
    }
}
