package ru.evgeniy.multiki;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class XttsProtocolTest {
    @Test public void xttsApiServerReceivesRequiredJsonFields() throws Exception {
        XttsClient.RequestSpec request = XttsClient.requestSpec(
                "http://192.168.1.10:8020/tts_to_audio/", "child_voice.wav", "Привет!");
        JSONObject body = new JSONObject(request.body);
        assertEquals("application/json; charset=utf-8", request.contentType);
        assertEquals("Привет!", body.getString("text"));
        assertEquals("child_voice.wav", body.getString("speaker_wav"));
        assertEquals("ru", body.getString("language"));
    }

    @Test public void coquiApiUsesFormEncodedLanguageAndVoice() throws Exception {
        XttsClient.RequestSpec request = XttsClient.requestSpec(
                "http://192.168.1.10:5002/api/tts", "Anna", "Привет мир");
        String form = URLDecoder.decode(request.body, StandardCharsets.UTF_8.name());
        assertEquals("application/x-www-form-urlencoded; charset=utf-8", request.contentType);
        assertTrue(form.contains("text=Привет мир"));
        assertTrue(form.contains("language_id=ru"));
        assertTrue(form.contains("speaker_id=Anna"));
    }

    @Test public void speakerNamesAcceptListAndObjectResponses() throws Exception {
        assertEquals(Arrays.asList("Anna", "child_voice.wav"), XttsClient.parseSpeakers(
                "[\"Anna\",{\"speaker_name\":\"child_voice.wav\"}]".getBytes(StandardCharsets.UTF_8)));
        assertEquals(Arrays.asList("Anna"), XttsClient.parseSpeakers(
                "{\"voices\":[{\"name\":\"Anna\"}]}".getBytes(StandardCharsets.UTF_8)));
    }
}
