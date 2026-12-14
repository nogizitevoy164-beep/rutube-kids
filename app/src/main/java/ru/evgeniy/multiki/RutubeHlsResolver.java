package ru.evgeniy.multiki;

import android.net.Uri;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Resolves the public playback manifest. It never rewrites or filters playlist segments. */
final class RutubeHlsResolver {
    private RutubeHlsResolver() {}

    static Uri resolve(String episodeId) throws Exception {
        if (episodeId == null || !episodeId.matches("(?i)[a-f0-9]{32}")) {
            throw new IllegalArgumentException("Invalid RUTUBE episode id");
        }
        URL endpoint = new URL("https://rutube.ru/api/play/options/" + episodeId + "/?format=json");
        HttpURLConnection connection = (HttpURLConnection) endpoint.openConnection();
        try {
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestMethod("GET");
            connection.setRequestProperty("User-Agent", RutubeApi.UA);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Referer", "https://rutube.ru/");
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw new IllegalStateException("Playback API HTTP " + status);
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > 4 * 1024 * 1024)
                        throw new IllegalStateException("Playback options response is too large");
                    output.write(buffer, 0, count);
                }
                return manifestUri(new JSONObject(output.toString(StandardCharsets.UTF_8.name())));
            }
        } finally {
            connection.disconnect();
        }
    }

    static Uri manifestUri(JSONObject options) {
        JSONObject balancer = options == null ? null : options.optJSONObject("video_balancer");
        String raw = balancer == null ? "" : balancer.optString("m3u8", "").trim();
        try {
            URI parsed = URI.create(raw);
            if (!"https".equalsIgnoreCase(parsed.getScheme()) || parsed.getHost() == null
                    || raw.length() > 4096 || !isRutubeCdn(parsed.getHost())) {
                throw new IllegalArgumentException("No secure HLS manifest");
            }
            return Uri.parse(parsed.toString());
        } catch (RuntimeException invalid) {
            throw new IllegalArgumentException("No secure HLS manifest", invalid);
        }
    }

    private static boolean isRutubeCdn(String host) {
        String normalized = host.toLowerCase(java.util.Locale.ROOT);
        return normalized.equals("rutube.ru") || normalized.endsWith(".rutube.ru")
                || normalized.equals("rtbcdn.ru") || normalized.endsWith(".rtbcdn.ru");
    }
}
