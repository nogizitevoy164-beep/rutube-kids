package ru.evgeniy.multiki;

import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Минимальный HTTP-клиент для локального XTTS/Piper-совместимого сервиса.
 * Сервис возвращает WAV/MP3 байты на POST /tts; данные не уходят в облако без
 * явно заданного пользователем endpoint-а.
 */
public final class XttsClient {
    public interface Callback {
        void onAudio(byte[] audio, String contentType);
        void onError(String message);
    }

    public interface DiagnosticCallback {
        void onResult(boolean ok, String message);
    }

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public void synthesize(String endpoint, String text, Callback callback) {
        final String url = XttsConfig.normalize(endpoint);
        if (!XttsConfig.isValid(url)) {
            if (callback != null) main.post(() -> callback.onError("Неверный адрес XTTS"));
            return;
        }
        io.execute(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestMethod("POST");
                c.setConnectTimeout(1200);
                c.setReadTimeout(8000);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                JSONObject body = new JSONObject();
                body.put("text", text == null ? "" : text);
                body.put("language", "ru");
                body.put("format", "wav");
                byte[] request = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream out = c.getOutputStream()) { out.write(request); }
                int code = c.getResponseCode();
                if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code);
                String type = c.getContentType();
                byte[] audio = decodeAudio(read(c.getInputStream()), type);
                main.post(() -> callback.onAudio(audio, type == null ? "audio/wav" : type));
            } catch (Exception e) {
                String message = friendlyError(e);
                main.post(() -> callback.onError(message));
            } finally {
                if (c != null) c.disconnect();
            }
        });
    }

    public void diagnose(String endpoint, DiagnosticCallback callback) {
        final String url = XttsConfig.normalize(endpoint);
        if (!XttsConfig.isValid(url)) {
            if (callback != null) main.post(() -> callback.onResult(false, "Неверный адрес XTTS"));
            return;
        }
        io.execute(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestMethod("POST");
                c.setConnectTimeout(1200);
                c.setReadTimeout(8000);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                JSONObject body = new JSONObject();
                body.put("text", "Проверка голоса");
                body.put("language", "ru");
                body.put("format", "wav");
                try (OutputStream out = c.getOutputStream()) {
                    out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = c.getResponseCode();
                String type = c.getContentType();
                byte[] audio = code >= 200 && code < 300
                        ? decodeAudio(read(c.getInputStream()), type) : new byte[0];
                boolean ok = code >= 200 && code < 300 && audio.length > 16;
                String message = ok
                        ? "XTTS готов: " + audio.length + " байт, " + (type == null ? "audio" : type)
                        : "XTTS не вернул звук: HTTP " + code;
                main.post(() -> callback.onResult(ok, message));
            } catch (Exception e) {
                main.post(() -> callback.onResult(false, friendlyError(e)));
            } finally {
                if (c != null) c.disconnect();
            }
        });
    }

    public void close() { io.shutdownNow(); }

    static String friendlyError(Exception e) {
        if (e instanceof SocketTimeoutException) {
            return "XTTS не ответил вовремя. Проверьте, что сервис запущен.";
        }
        if (e instanceof ConnectException) {
            return "XTTS недоступен. Запустите сервис или укажите его адрес в настройках.";
        }
        String message = e == null ? "" : e.getMessage();
        if (message == null || message.trim().isEmpty()) return "XTTS недоступен.";
        return "Ошибка XTTS: " + message;
    }

    /** Поддерживает raw audio и JSON-ответы современных XTTS-шлюзов. */
    static byte[] decodeAudio(byte[] body, String contentType) throws Exception {
        if (body == null || body.length == 0) return new byte[0];
        String text = new String(body, StandardCharsets.UTF_8).trim();
        boolean json = contentType != null && contentType.toLowerCase().contains("json")
                || text.startsWith("{");
        if (!json) return body;
        JSONObject o = new JSONObject(text);
        String encoded = o.optString("audio", "");
        if (encoded.isEmpty()) encoded = o.optString("audio_base64", "");
        if (encoded.isEmpty()) encoded = o.optString("data", "");
        if (encoded.isEmpty()) throw new IllegalStateException("JSON XTTS не содержит audio");
        return Base64.decode(encoded, Base64.DEFAULT);
    }

    private static byte[] read(InputStream in) throws Exception {
        try (InputStream source = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = source.read(buf)) >= 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
}
