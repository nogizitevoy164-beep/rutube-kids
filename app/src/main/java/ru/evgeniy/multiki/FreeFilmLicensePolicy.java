package ru.evgeniy.multiki;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Fail-closed checks for files offered by the built-in free-film catalog. */
final class FreeFilmLicensePolicy {
    private static final Set<String> LICENSES = new HashSet<>(Arrays.asList(
            "cc by 3.0", "cc by 4.0", "cc by-sa", "cc by (attribution)"));

    private FreeFilmLicensePolicy() {}

    static boolean canDownload(FreeFilm film) {
        if (film == null || blank(film.id) || !film.id.matches("[a-z0-9_]{1,48}")) return false;
        if (blank(film.title) || blank(film.licensor) || blank(film.attribution)) return false;
        if (film.durationSec <= 0 || film.bytes <= 0 || !isSafeFilename(film.filename)) return false;
        if (!LICENSES.contains(film.license.trim().toLowerCase(Locale.ROOT))) return false;

        URI download = httpsUri(film.downloadUrl);
        URI source = httpsUri(film.sourcePage);
        URI license = httpsUri(film.licenseUrl);
        URI official = httpsUri(film.officialPage);
        if (download == null || source == null || license == null || official == null) return false;
        if (download.getPath() == null || !download.getPath().toLowerCase(Locale.ROOT).endsWith(".mp4"))
            return false;
        String sourceName = film.sourceName == null ? "" : film.sourceName.trim();
        if ("Internet Archive".equals(sourceName)) {
            if (!under(download.getHost(), "archive.org") || !under(source.getHost(), "archive.org"))
                return false;
        } else if ("Blender Video".equals(sourceName)) {
            if (!"video.blender.org".equalsIgnoreCase(download.getHost())
                    || !"video.blender.org".equalsIgnoreCase(source.getHost())) return false;
        } else {
            return false;
        }
        String licenseHost = license.getHost().toLowerCase(Locale.ROOT);
        return under(licenseHost, "creativecommons.org")
                || "studio.blender.org".equals(licenseHost)
                || "video.blender.org".equals(licenseHost);
    }

    static boolean isSafeFilename(String filename) {
        return filename != null && filename.matches("(?i)[a-z0-9][a-z0-9._-]{0,99}\\.mp4");
    }

    private static URI httpsUri(String raw) {
        if (blank(raw)) return null;
        try {
            URI uri = URI.create(raw.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) return null;
            return uri;
        } catch (RuntimeException invalid) {
            return null;
        }
    }

    private static boolean under(String host, String domain) {
        String normalized = host == null ? "" : host.toLowerCase(Locale.ROOT);
        return normalized.equals(domain) || normalized.endsWith("." + domain);
    }

    private static boolean blank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
