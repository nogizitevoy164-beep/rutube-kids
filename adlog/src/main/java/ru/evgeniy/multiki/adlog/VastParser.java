package ru.evgeniy.multiki.adlog;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Разбор описания VAST. Не ходит в сеть и не вызывает Impression/Tracking/MediaFile.
 */
public final class VastParser {
    /** Токены вида 2SDnj…, как в полученных ответах Столото. */
    private static final Pattern ERID = Pattern.compile("(?:erid=)?(2SD[A-Za-z0-9]{6,})");
    private static final Pattern URL = Pattern.compile("https?://[^\\s\"'<>]+");

    private VastParser() {}

    public static VastFields parse(String xml) {
        VastFields f = new VastFields();
        if (xml == null || xml.trim().isEmpty()) {
            f.parseError = "пустой XML";
            return f;
        }
        f.vastPresent = true;
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setNamespaceAware(true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setExpandEntityReferences(false);
            Document doc = dbf.newDocumentBuilder()
                    .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            Element root = doc.getDocumentElement();
            if (root == null) {
                f.parseError = "нет корневого элемента";
                return f;
            }
            Element ad = first(root, "Ad");
            if (ad != null) f.adId = emptyToNull(ad.getAttribute("id"));
            f.adSystem = text(root, "AdSystem");
            f.adTitle = text(root, "AdTitle");
            f.advertiser = text(root, "Advertiser");
            f.duration = text(root, "Duration");
            f.durationSeconds = parseDuration(f.duration);
            Element creative = first(root, "Creative");
            if (creative != null) f.creativeId = emptyToNull(creative.getAttribute("id"));
            f.clickThrough = text(root, "ClickThrough");
            Element media = first(root, "MediaFile");
            if (media != null) {
                f.mediaType = emptyToNull(media.getAttribute("type"));
                f.mediaApiFramework = emptyToNull(media.getAttribute("apiFramework"));
                String mediaUrl = media.getTextContent();
                f.mediaUrl = emptyToNull(mediaUrl == null ? null : mediaUrl.trim());
            }
            f.impressionUrlCount = countTags(root, "Impression") + countTags(root, "Tracking")
                    + countTags(root, "ClickTracking");
        } catch (Exception e) {
            f.parseError = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        collectEridsAndLandings(xml, f);
        f.brandGuess = guessBrand(f);
        return f;
    }

    static Double parseDuration(String d) {
        if (d == null || d.isEmpty()) return null;
        String[] p = d.trim().split(":");
        try {
            if (p.length == 3) {
                return Integer.parseInt(p[0]) * 3600 + Integer.parseInt(p[1]) * 60 + Double.parseDouble(p[2]);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static void collectEridsAndLandings(String xml, VastFields f) {
        Set<String> erids = new LinkedHashSet<>();
        Matcher em = ERID.matcher(xml);
        while (em.find()) erids.add(em.group(1));
        f.erids.addAll(erids);
        Set<String> landings = new LinkedHashSet<>();
        Set<String> hosts = new LinkedHashSet<>();
        Matcher um = URL.matcher(xml);
        while (um.find()) {
            String u = um.group();
            String host = hostOf(u);
            if (host != null) hosts.add(host);
            if (isLanding(u, host)) landings.add(u);
        }
        f.landingUrls.addAll(landings);
        f.hosts.addAll(hosts);
        if ((f.clickThrough == null || f.clickThrough.isEmpty()) && !landings.isEmpty()) {
            // ClickThrough в Столото был пуст; посадка была в теле XML.
        }
    }

    static boolean isLanding(String url, String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        String u = url.toLowerCase(Locale.ROOT);
        if (h.contains("stoloto") || h.contains("milliard")) return true;
        if (u.contains("impression") || u.contains("track") || u.contains("pixel")) return false;
        return false;
    }

    static String hostOf(String url) {
        try {
            int s = url.indexOf("://");
            if (s < 0) return null;
            String rest = url.substring(s + 3);
            int sl = rest.indexOf('/');
            return sl < 0 ? rest : rest.substring(0, sl);
        } catch (Exception e) {
            return null;
        }
    }

    static String guessBrand(VastFields f) {
        String blob = ((f.adTitle == null ? "" : f.adTitle) + " " + (f.advertiser == null ? "" : f.advertiser)).toLowerCase(Locale.ROOT);
        if (blob.contains("столото") || blob.contains("stoloto")) return "Столото";
        for (String u : f.landingUrls) {
            if (u.contains("stoloto") || u.contains("milliard")) return "Столото";
        }
        return null;
    }

    private static String text(Element root, String local) {
        Element e = first(root, local);
        if (e == null) return null;
        String t = e.getTextContent();
        return t == null ? null : emptyToNull(t.trim());
    }

    private static Element first(Element root, String local) {
        NodeList all = root.getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Node n = all.item(i);
            if (n instanceof Element) {
                Element e = (Element) n;
                String name = e.getLocalName() != null ? e.getLocalName() : e.getTagName();
                if (name.contains(":")) name = name.substring(name.indexOf(':') + 1);
                if (local.equals(name)) return e;
            }
        }
        return null;
    }

    private static int countTags(Element root, String local) {
        int c = 0;
        NodeList all = root.getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Node n = all.item(i);
            if (n instanceof Element) {
                Element e = (Element) n;
                String name = e.getLocalName() != null ? e.getLocalName() : e.getTagName();
                if (name.contains(":")) name = name.substring(name.indexOf(':') + 1);
                if (local.equals(name)) c++;
            }
        }
        return c;
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isEmpty()) ? null : s;
    }
}
