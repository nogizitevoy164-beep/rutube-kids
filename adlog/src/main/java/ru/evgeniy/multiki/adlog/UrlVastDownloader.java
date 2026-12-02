package ru.evgeniy.multiki.adlog;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** GET описания с жёстким лимитом размера. Не использует shouldInterceptRequest. */
public final class UrlVastDownloader implements VastDownloader {
    public static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36";

    @Override
    public String getDescription(String url) throws Exception {
        String denied = VastFetchPolicy.reasonDenied(url);
        if (denied != null) throw new IllegalArgumentException(denied);
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestMethod("GET");
            c.setRequestProperty("User-Agent", USER_AGENT);
            c.setRequestProperty("Accept", "application/xml,text/xml,application/json,*/*");
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in == null) throw new IllegalStateException("HTTP " + code + " без тела");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n, total = 0;
            while ((n = in.read(buf)) >= 0) {
                total += n;
                if (total > VastFetchPolicy.MAX_BYTES) {
                    throw new IllegalStateException("ответ больше " + VastFetchPolicy.MAX_BYTES + " байт, обрезка");
                }
                bos.write(buf, 0, n);
            }
            String body = bos.toString(StandardCharsets.UTF_8.name());
            if (code >= 400) throw new IllegalStateException("HTTP " + code + ": " + preview(body));
            String contentType = c.getContentType() == null ? "" : c.getContentType().toLowerCase();
            if (contentType.contains("mpegurl") || contentType.contains("mp4") || contentType.contains("video/")) {
                throw new IllegalStateException("сервер отдал видеопоток, тело отброшено");
            }
            return body;
        } finally {
            c.disconnect();
        }
    }

    private static String preview(String s) {
        if (s == null) return "";
        return s.length() > 200 ? s.substring(0, 200) : s;
    }
}
