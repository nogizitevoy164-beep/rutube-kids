package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class XttsConfigTest {
    @Test public void defaultEndpointIsLocal() {
        assertEquals("http://127.0.0.1:8020/tts", XttsConfig.normalize(""));
        assertTrue(XttsConfig.isValid(XttsConfig.DEFAULT_ENDPOINT));
    }

    @Test public void trimsTrailingSlash() {
        assertEquals("https://voice.example/tts", XttsConfig.normalize(" https://voice.example/tts/// "));
    }

    @Test public void rejectsUnknownOrMalformedSchemes() {
        assertFalse(XttsConfig.isValid("ftp://voice.example/tts"));
        assertFalse(XttsConfig.isValid("voice.example:8020/tts"));
    }
}
