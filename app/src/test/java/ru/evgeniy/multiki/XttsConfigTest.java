package ru.evgeniy.multiki;

import org.junit.Test;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class XttsConfigTest {
    @Test public void defaultEndpointIsLocal() {
        assertEquals("http://127.0.0.1:8020/tts_to_audio/", XttsConfig.normalize(""));
        assertTrue(XttsConfig.isValid(XttsConfig.DEFAULT_ENDPOINT));
    }

    @Test public void trimsTrailingSlash() {
        assertEquals("https://voice.example/tts", XttsConfig.normalize(" https://voice.example/tts/// "));
    }

    @Test public void rejectsUnknownOrMalformedSchemes() {
        assertFalse(XttsConfig.isValid("ftp://voice.example/tts"));
        assertFalse(XttsConfig.isValid("voice.example:8020/tts"));
    }

    @Test public void diagnosticExplainsUnavailableService() {
        assertTrue(XttsClient.friendlyError(new ConnectException()).contains("Запустите сервис"));
        assertTrue(XttsClient.friendlyError(new SocketTimeoutException()).contains("долго формирует голос"));
    }

    @Test public void migratesOldDefaultServerRoute() {
        assertEquals("http://127.0.0.1:8020/tts_to_audio/",
                XttsConfig.migrateLegacyEndpoint("http://127.0.0.1:8020/tts"));
        assertEquals("https://voice.example/tts",
                XttsConfig.migrateLegacyEndpoint("https://voice.example/tts"));
    }

    @Test public void identifiesApiServerAndBuildsSpeakerListUrl() throws Exception {
        assertTrue(XttsConfig.isXttsApiServer("http://192.168.1.10:8020/tts_to_audio/"));
        assertEquals("http://192.168.1.10:8020/speakers_list",
                XttsConfig.speakersEndpoint("http://192.168.1.10:8020/tts_to_audio/"));
    }
}
