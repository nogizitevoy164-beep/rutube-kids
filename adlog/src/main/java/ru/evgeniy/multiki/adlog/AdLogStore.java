package ru.evgeniy.multiki.adlog;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Локальный журнал: JSONL + каталог vast/. На Android корень — filesDir/adlog/.
 */
public final class AdLogStore {
    private final Path root;
    private final Object lock = new Object();

    public AdLogStore(Path root) {
        this.root = root;
    }

    public Path root() { return root; }
    public Path journalFile() { return root.resolve("impressions.jsonl"); }
    public Path vastDir() { return root.resolve("vast"); }
    public Path slotsFile() { return root.resolve("play_options_slots.jsonl"); }

    public void ensureLayout() throws IOException {
        Files.createDirectories(vastDir());
    }

    public String saveVast(AdImpression impression, String xml) throws IOException {
        ensureLayout();
        String hash = Sha256.ofUtf8(xml);
        impression.vastSha256 = hash;
        impression.vastBytes = xml.getBytes(StandardCharsets.UTF_8).length;
        String name = (impression.id + "_" + hash.substring(0, 12) + ".xml").replaceAll("[^A-Za-z0-9._-]", "_");
        Path f = vastDir().resolve(name);
        if (!Files.exists(f)) {
            Files.write(f, xml.getBytes(StandardCharsets.UTF_8));
        }
        impression.vastFileName = "vast/" + name;
        return name;
    }

    public void append(AdImpression impression) throws IOException {
        ensureLayout();
        synchronized (lock) {
            try (BufferedWriter w = Files.newBufferedWriter(journalFile(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                w.write(impression.toJson().toString());
                w.newLine();
            }
        }
    }

    /** Перезаписывает последнюю запись с тем же id (обновление по adEnd). */
    public void upsert(AdImpression impression) throws IOException {
        ensureLayout();
        synchronized (lock) {
            List<AdImpression> all = readAll();
            boolean found = false;
            for (int i = 0; i < all.size(); i++) {
                if (impression.id.equals(all.get(i).id)) {
                    all.set(i, impression);
                    found = true;
                    break;
                }
            }
            if (!found) all.add(impression);
            Path tmp = journalFile().resolveSibling("impressions.jsonl.tmp");
            try (BufferedWriter w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
                for (AdImpression im : all) {
                    w.write(im.toJson().toString());
                    w.newLine();
                }
            }
            Files.deleteIfExists(journalFile());
            Files.move(tmp, journalFile());
        }
    }

    public List<AdImpression> readAll() throws IOException {
        List<AdImpression> out = new ArrayList<>();
        Path f = journalFile();
        if (!Files.exists(f)) return out;
        try (BufferedReader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                out.add(AdImpression.fromJson(new JSONObject(line)));
            }
        }
        return out;
    }

    public void appendSlots(String videoId, PlayOptionsAdvert advert) throws IOException {
        ensureLayout();
        JSONObject o = new JSONObject();
        o.put("timeMoscow", MoscowTime.format(MoscowTime.now()));
        o.put("videoId", videoId == null ? JSONObject.NULL : videoId);
        o.put("schema", advert.schema == null ? JSONObject.NULL : advert.schema);
        o.put("title", advert.title == null ? JSONObject.NULL : advert.title);
        o.put("pgRatingAge", advert.pgRatingAge == null ? JSONObject.NULL : advert.pgRatingAge);
        o.put("advertRuleId", advert.advertRuleId == null ? JSONObject.NULL : advert.advertRuleId);
        o.put("blocked", advert.blocked);
        o.put("blockingRule", advert.blockingRule == null ? JSONObject.NULL : advert.blockingRule);
        o.put("slotCount", advert.breaks.size());
        org.json.JSONArray arr = new org.json.JSONArray();
        for (AdBreakSlot s : advert.breaks) {
            JSONObject b = new JSONObject();
            b.put("name", s.name);
            b.put("position", s.position.wireName());
            b.put("start", s.start == null ? JSONObject.NULL : s.start);
            b.put("hosts", new org.json.JSONArray(s.hosts));
            arr.put(b);
        }
        o.put("slots", arr);
        synchronized (lock) {
            try (BufferedWriter w = Files.newBufferedWriter(slotsFile(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                w.write(o.toString());
                w.newLine();
            }
        }
    }

    public Path resolveVast(AdImpression impression) {
        if (impression.vastFileName == null) return null;
        return root.resolve(impression.vastFileName);
    }
}
