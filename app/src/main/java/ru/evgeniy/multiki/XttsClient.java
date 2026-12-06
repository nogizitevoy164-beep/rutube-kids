package ru.evgeniy.multiki;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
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
                byte[] audio = read(c.getInputStream());
                String type = c.getContentType();
                main.post(() -> callback.onAudio(audio, type == null ? "audio/wav" : type));
            } catch (Exception e) {
                String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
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
                byte[] audio = code >= 200 && code < 300 ? read(c.getInputStream()) : new byte[0];
                boolean ok = code >= 200 && code < 300 && audio.length > 16;
                String message = ok
                        ? "XTTS готов: " + audio.length + " байт, " + (c.getContentType() == null ? "audio" : c.getContentType())
                        : "XTTS не вернул звук: HTTP " + code;
                main.post(() -> callback.onResult(ok, message));
            } catch (Exception e) {
                String message = e.getMessage() == null ? "Нет соединения" : e.getMessage();
                main.post(() -> callback.onResult(false, "Нет соединения: " + message));
            } finally {
                if (c != null) c.disconnect();
            }
        });
    }

    public void close() { io.shutdownNow(); }

    private static byte[] read(InputStream in) throws Exception {
        try (InputStream source = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = source.read(buf)) >= 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
}
