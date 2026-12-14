package ru.evgeniy.multiki;

import android.os.Looper;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertArrayEquals;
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

    @Test public void diagnosticsReturnTheSameAudioForPreviewWithoutSecondSynthesis() throws Exception {
        byte[] expectedAudio = new byte[40];
        byte[] riff = "RIFF".getBytes(StandardCharsets.US_ASCII);
        byte[] wave = "WAVE".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(riff, 0, expectedAudio, 0, riff.length);
        System.arraycopy(wave, 0, expectedAudio, 8, wave.length);
        AtomicInteger requests = new AtomicInteger();
        AtomicReference<String> requestBody = new AtomicReference<>();
        ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        Thread serverThread = new Thread(() -> {
            try (Socket socket = server.accept()) {
                socket.setSoTimeout(3000);
                InputStream input = socket.getInputStream();
                ByteArrayOutputStream headerBytes = new ByteArrayOutputStream();
                int matched = 0;
                while (matched < 4) {
                    int next = input.read();
                    if (next < 0) throw new IllegalStateException("Client closed before HTTP headers");
                    headerBytes.write(next);
                    if ((matched == 0 || matched == 2) && next == '\r') matched++;
                    else if ((matched == 1 || matched == 3) && next == '\n') matched++;
                    else matched = next == '\r' ? 1 : 0;
                }
                String headers = headerBytes.toString(StandardCharsets.ISO_8859_1.name());
                java.util.regex.Matcher length = java.util.regex.Pattern
                        .compile("(?im)^Content-Length:\\s*(\\d+)").matcher(headers);
                int contentLength = length.find() ? Integer.parseInt(length.group(1)) : 0;
                byte[] body = new byte[contentLength];
                new java.io.DataInputStream(input).readFully(body);
                requestBody.set(new String(body, StandardCharsets.UTF_8));
                requests.incrementAndGet();

                byte[] response = ("{\"audio\":\"" + Base64.getEncoder().encodeToString(expectedAudio) + "\"}")
                        .getBytes(StandardCharsets.UTF_8);
                OutputStream output = socket.getOutputStream();
                output.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                        + response.length + "\r\nConnection: close\r\n\r\n")
                        .getBytes(StandardCharsets.ISO_8859_1));
                output.write(response);
                output.flush();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, "xtts-test-server");
        serverThread.setDaemon(true);
        serverThread.start();

        XttsClient client = new XttsClient();
        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<byte[]> preview = new AtomicReference<>();
        AtomicReference<Boolean> success = new AtomicReference<>(false);
        String endpoint = "http://127.0.0.1:" + server.getLocalPort() + "/tts_to_audio/";
        try {
            client.diagnose(endpoint, "child.wav", (ok, message, audio, contentType) -> {
                success.set(ok);
                preview.set(audio);
                completed.countDown();
            });
            long deadline = System.currentTimeMillis() + 5000;
            while (completed.getCount() > 0 && System.currentTimeMillis() < deadline) {
                Thread.sleep(20);
                Shadows.shadowOf(Looper.getMainLooper()).idle();
            }
            assertTrue("XTTS diagnostic callback should complete", completed.await(1, TimeUnit.SECONDS));
            assertTrue(Boolean.TRUE.equals(success.get()));
            assertArrayEquals(expectedAudio, preview.get());
            assertEquals(1, requests.get());
            JSONObject sent = new JSONObject(requestBody.get());
            assertEquals("child.wav", sent.getString("speaker_wav"));
            assertEquals("Проверка голоса", sent.getString("text"));
        } finally {
            client.close();
            server.close();
            serverThread.join(1000);
        }
    }

    @Test public void newSpeechCancelsAStalledRequestAndUsesTheCurrentPhrase() throws Exception {
        byte[] expectedAudio = new byte[40];
        AtomicInteger requests = new AtomicInteger();
        CountDownLatch firstRequest = new CountDownLatch(1);
        CountDownLatch secondRequest = new CountDownLatch(1);
        ServerSocket server = new ServerSocket(0, 2, InetAddress.getByName("127.0.0.1"));
        Thread serverThread = new Thread(() -> {
            try (ServerSocket listening = server) {
                Socket stalled = listening.accept();
                readHttpRequest(stalled);
                requests.incrementAndGet();
                firstRequest.countDown();

                try (Socket current = listening.accept()) {
                    readHttpRequest(current);
                    requests.incrementAndGet();
                    byte[] response = ("{\"audio\":\"" + Base64.getEncoder()
                            .encodeToString(expectedAudio) + "\"}").getBytes(StandardCharsets.UTF_8);
                    OutputStream output = current.getOutputStream();
                    output.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                            + response.length + "\r\nConnection: close\r\n\r\n")
                            .getBytes(StandardCharsets.ISO_8859_1));
                    output.write(response);
                    output.flush();
                    secondRequest.countDown();
                } finally {
                    stalled.close();
                }
            } catch (Exception e) {
                if (!server.isClosed()) throw new RuntimeException(e);
            }
        }, "xtts-cancel-test-server");
        serverThread.setDaemon(true);
        serverThread.start();

        XttsClient client = new XttsClient();
        CountDownLatch completed = new CountDownLatch(1);
        AtomicInteger audioCallbacks = new AtomicInteger();
        AtomicInteger errorCallbacks = new AtomicInteger();
        AtomicReference<byte[]> currentAudio = new AtomicReference<>();
        String endpoint = "http://127.0.0.1:" + server.getLocalPort() + "/tts_to_audio/";
        try {
            client.synthesize(endpoint, "child.wav", "Устаревшая фраза", new XttsClient.Callback() {
                @Override public void onAudio(byte[] audio, String contentType) {
                    audioCallbacks.incrementAndGet();
                }
                @Override public void onError(String message) { errorCallbacks.incrementAndGet(); }
            });
            assertTrue("first XTTS request should reach the local service",
                    firstRequest.await(2, TimeUnit.SECONDS));
            client.synthesize(endpoint, "child.wav", "Новая фраза", new XttsClient.Callback() {
                @Override public void onAudio(byte[] audio, String contentType) {
                    currentAudio.set(audio);
                    audioCallbacks.incrementAndGet();
                    completed.countDown();
                }
                @Override public void onError(String message) {
                    errorCallbacks.incrementAndGet();
                    completed.countDown();
                }
            });

            long deadline = System.currentTimeMillis() + 5000;
            while (completed.getCount() > 0 && System.currentTimeMillis() < deadline) {
                Thread.sleep(20);
                Shadows.shadowOf(Looper.getMainLooper()).idle();
            }
            assertTrue("replacement XTTS request should not wait for the stalled one",
                    secondRequest.await(1, TimeUnit.SECONDS));
            assertTrue("replacement XTTS callback should complete", completed.await(1, TimeUnit.SECONDS));
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            assertEquals(2, requests.get());
            assertEquals(1, audioCallbacks.get());
            assertEquals(0, errorCallbacks.get());
            assertArrayEquals(expectedAudio, currentAudio.get());
        } finally {
            client.close();
            server.close();
            serverThread.join(1000);
        }
    }

    private static void readHttpRequest(Socket socket) throws Exception {
        InputStream input = socket.getInputStream();
        ByteArrayOutputStream headerBytes = new ByteArrayOutputStream();
        int matched = 0;
        while (matched < 4) {
            int next = input.read();
            if (next < 0) throw new IllegalStateException("Client closed before HTTP headers");
            headerBytes.write(next);
            if ((matched == 0 || matched == 2) && next == '\r') matched++;
            else if ((matched == 1 || matched == 3) && next == '\n') matched++;
            else matched = next == '\r' ? 1 : 0;
        }
        String headers = headerBytes.toString(StandardCharsets.ISO_8859_1.name());
        java.util.regex.Matcher length = java.util.regex.Pattern
                .compile("(?im)^Content-Length:\\s*(\\d+)").matcher(headers);
        int contentLength = length.find() ? Integer.parseInt(length.group(1)) : 0;
        byte[] body = new byte[contentLength];
        new java.io.DataInputStream(input).readFully(body);
    }
}
