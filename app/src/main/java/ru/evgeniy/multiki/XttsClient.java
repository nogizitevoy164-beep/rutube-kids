package ru.evgeniy.multiki;

import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Local XTTS HTTP client. Supports the common 8020 XTTS API server and Coqui TTS. */
public final class XttsClient {
    private static final int CONNECT_TIMEOUT_MS = 2500;
    private static final int READ_TIMEOUT_MS = 45000;

    public interface Callback {
        void onAudio(byte[] audio, String contentType);
        void onError(String message);
    }

    public interface DiagnosticCallback {
        void onResult(boolean ok, String message, byte[] audio, String contentType);
    }

    public interface SpeakersCallback {
        void onResult(boolean ok, List<String> speakers, String message);
    }

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public void synthesize(String endpoint, String speaker, String text, Callback callback) {
        if (callback == null) return;
        final RequestSpec request;
        try {
            request = requestSpec(endpoint, speaker, text);
        } catch (Exception e) {
            main.post(() -> callback.onError(friendlyError(e)));
            return;
        }
        io.execute(() -> {
            try {
                AudioResponse response = post(request);
                byte[] audio = decodeAudio(response.body, response.contentType);
                if (audio.length < 16) throw new IllegalStateException("Сервис XTTS вернул пустой звук");
                main.post(() -> callback.onAudio(audio, response.contentType));
            } catch (Exception e) {
                String message = friendlyError(e);
                main.post(() -> callback.onError(message));
            }
        });
    }

    public void diagnose(String endpoint, String speaker, DiagnosticCallback callback) {
        if (callback == null) return;
        final RequestSpec request;
        try {
            request = requestSpec(endpoint, speaker, "Проверка голоса");
        } catch (Exception e) {
            main.post(() -> callback.onResult(false, friendlyError(e), null, null));
            return;
        }
        io.execute(() -> {
            try {
                AudioResponse response = post(request);
                byte[] audio = decodeAudio(response.body, response.contentType);
                boolean ok = audio.length > 16;
                String message = ok
                        ? "XTTS ответил: " + audio.length + " байт аудио"
                        : "XTTS не вернул звук";
                main.post(() -> callback.onResult(ok, message, ok ? audio : null,
                        ok ? response.contentType : null));
            } catch (Exception e) {
                String message = friendlyError(e);
                main.post(() -> callback.onResult(false, message, null, null));
            }
        });
    }

    /** Loads the configured voice names from xtts-api-server's /speakers_list route. */
    public void loadSpeakers(String endpoint, SpeakersCallback callback) {
        if (callback == null) return;
        final String url;
        try {
            if (!XttsConfig.isXttsApiServer(endpoint)) {
                throw new IllegalArgumentException("Список голосов доступен для XTTS API Server на /tts_to_audio/");
            }
            url = XttsConfig.speakersEndpoint(endpoint);
        } catch (Exception e) {
            main.post(() -> callback.onResult(false, Collections.emptyList(), friendlyError(e)));
            return;
        }
        io.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
                connection.setReadTimeout(READ_TIMEOUT_MS);
                int code = connection.getResponseCode();
                byte[] body = read(code >= 200 && code < 300
                        ? connection.getInputStream() : connection.getErrorStream());
                if (code < 200 || code >= 300) throw httpError(code, body);
                List<String> speakers = parseSpeakers(body);
                if (speakers.isEmpty()) throw new IllegalStateException("Сервер не нашёл WAV-голоса в папке speakers");
                main.post(() -> callback.onResult(true, speakers, "Найдено голосов: " + speakers.size()));
            } catch (Exception e) {
                String message = friendlyError(e);
                main.post(() -> callback.onResult(false, Collections.emptyList(), message));
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    public void close() { io.shutdownNow(); }

    /** Creates the exact wire request for tests and the configured server. */
    static RequestSpec requestSpec(String endpoint, String speaker, String text) throws Exception {
        String url = XttsConfig.normalize(endpoint);
        if (!XttsConfig.isValid(url)) throw new IllegalArgumentException("Неверный адрес XTTS");
        String safeText = text == null ? "" : text;
        String voice = speaker == null ? "" : speaker.trim();
        if (XttsConfig.isXttsApiServer(url)) {
            if (voice.isEmpty()) throw new IllegalArgumentException("Сначала выберите голос XTTS");
            JSONObject json = new JSONObject();
            json.put("text", safeText);
            json.put("speaker_wav", voice);
            json.put("language", "ru");
            return new RequestSpec(url, "application/json; charset=utf-8", json.toString());
        }
        String path = new URL(url).getPath();
        if (path != null && path.toLowerCase(java.util.Locale.ROOT).endsWith("/api/tts")) {
            StringBuilder form = new StringBuilder();
            appendForm(form, "text", safeText);
            appendForm(form, "language_id", "ru");
            if (!voice.isEmpty()) {
                if (voice.toLowerCase(java.util.Locale.ROOT).endsWith(".wav")) appendForm(form, "speaker_wav", voice);
                else appendForm(form, "speaker_id", voice);
            }
            return new RequestSpec(url, "application/x-www-form-urlencoded; charset=utf-8", form.toString());
        }
        JSONObject json = new JSONObject();
        json.put("text", safeText);
        json.put("language", "ru");
        json.put("format", "wav");
        if (!voice.isEmpty()) json.put("speaker", voice);
        return new RequestSpec(url, "application/json; charset=utf-8", json.toString());
    }

    static List<String> parseSpeakers(byte[] body) throws Exception {
        if (body == null || body.length == 0) return Collections.emptyList();
        String json = new String(body, StandardCharsets.UTF_8).trim();
        JSONArray array;
        if (json.startsWith("[")) {
            array = new JSONArray(json);
        } else {
            JSONObject root = new JSONObject(json);
            array = root.optJSONArray("speakers");
            if (array == null) array = root.optJSONArray("voices");
        }
        if (array == null) return Collections.emptyList();
        List<String> speakers = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            Object item = array.get(i);
            String name = item instanceof JSONObject
                    ? ((JSONObject) item).optString("speaker_name",
                    ((JSONObject) item).optString("name", ((JSONObject) item).optString("voice_id", "")))
                    : String.valueOf(item);
            name = name.trim();
            if (!name.isEmpty() && !speakers.contains(name)) speakers.add(name);
        }
        return speakers;
    }

    static byte[] decodeAudio(byte[] body, String contentType) throws Exception {
        if (body == null || body.length == 0) return new byte[0];
        String text = new String(body, StandardCharsets.UTF_8).trim();
        boolean json = contentType != null && contentType.toLowerCase(java.util.Locale.ROOT).contains("json")
                || text.startsWith("{");
        if (!json) return body;
        JSONObject object = new JSONObject(text);
        String encoded = object.optString("audio", "");
        if (encoded.isEmpty()) encoded = object.optString("audio_base64", "");
        if (encoded.isEmpty()) encoded = object.optString("data", "");
        if (encoded.isEmpty()) throw new IllegalStateException(responseDetail(body, "JSON XTTS не содержит audio"));
        return Base64.decode(encoded, Base64.DEFAULT);
    }

    static String friendlyError(Exception e) {
        if (e instanceof SocketTimeoutException) {
            return "XTTS долго формирует голос. Проверьте, что модель загружена и сервер отвечает.";
        }
        if (e instanceof ConnectException) {
            return "XTTS недоступен. Запустите сервис и укажите IP компьютера в этой Wi‑Fi сети.";
        }
        String message = e == null ? "" : e.getMessage();
        if (message == null || message.trim().isEmpty()) return "XTTS недоступен.";
        return message.startsWith("XTTS") || message.startsWith("Сначала") || message.startsWith("Неверный")
                ? message : "Ошибка XTTS: " + message;
    }

    private static AudioResponse post(RequestSpec request) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(request.url).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", request.contentType);
            byte[] payload = request.body.getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(payload.length);
            try (OutputStream out = connection.getOutputStream()) { out.write(payload); }
            int code = connection.getResponseCode();
            String contentType = connection.getContentType();
            byte[] response = read(code >= 200 && code < 300
                    ? connection.getInputStream() : connection.getErrorStream());
            if (code < 200 || code >= 300) throw httpError(code, response);
            return new AudioResponse(response, contentType);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static IllegalStateException httpError(int code, byte[] body) {
        return new IllegalStateException("XTTS HTTP " + code + ": " + responseDetail(body, "сервер отклонил запрос"));
    }

    private static String responseDetail(byte[] body, String fallback) {
        if (body == null || body.length == 0) return fallback;
        String text = new String(body, StandardCharsets.UTF_8).trim();
        try {
            JSONObject object = new JSONObject(text);
            String detail = object.optString("detail", object.optString("error", object.optString("message", "")));
            if (!detail.isEmpty()) return detail;
        } catch (Exception ignored) {
        }
        if (text.startsWith("{")) return fallback;
        return text.length() > 240 ? text.substring(0, 240) : text;
    }

    private static void appendForm(StringBuilder form, String name, String value) throws Exception {
        if (form.length() > 0) form.append('&');
        form.append(URLEncoder.encode(name, "UTF-8"))
                .append('=')
                .append(URLEncoder.encode(value, "UTF-8"));
    }

    private static byte[] read(InputStream in) throws Exception {
        if (in == null) return new byte[0];
        try (InputStream source = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = source.read(buffer)) >= 0) out.write(buffer, 0, count);
            return out.toByteArray();
        }
    }

    static final class RequestSpec {
        final String url;
        final String contentType;
        final String body;

        RequestSpec(String url, String contentType, String body) {
            this.url = url;
            this.contentType = contentType;
            this.body = body;
        }
    }

    private static final class AudioResponse {
        final byte[] body;
        final String contentType;
        AudioResponse(byte[] body, String contentType) {
            this.body = body;
            this.contentType = contentType;
        }
    }
}
