package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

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

    @Test public void xttsFailureUsesOnlyVerifiedBundledPhraseFallback() {
        assertEquals(Speaker.Route.WAV, Speaker.routeAfterXttsFailure(true));
        assertEquals(Speaker.Route.NONE, Speaker.routeAfterXttsFailure(false));
    }

    @Test public void playbackDiagnosticReportsOneFinalResult() {
        AtomicBoolean reported = new AtomicBoolean(false);
        AtomicInteger calls = new AtomicInteger(0);
        Speaker.TestPlaybackCallback callback = (ok, message) -> calls.incrementAndGet();

        assertEquals(true, Speaker.reportTestPlayback(reported, callback, true, "started"));
        assertEquals(false, Speaker.reportTestPlayback(reported, callback, false, "failed later"));
        assertEquals(1, calls.get());
    }
}
