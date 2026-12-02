package ru.evgeniy.multiki.adlog;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Экспорт журнала: JSON, CSV и ZIP со всеми сохранёнными VAST. В ФАС ничего не отправляет. */
public final class AdLogExporter {
    private final AdLogStore store;

    public AdLogExporter(AdLogStore store) {
        this.store = store;
    }

    public Path writeJson(Path dest) throws IOException {
        List<AdImpression> all = store.readAll();
        JSONObject root = new JSONObject();
        root.put("exportedAtMoscow", MoscowTime.format(MoscowTime.now()));
        root.put("count", all.size());
        JSONArray arr = new JSONArray();
        for (AdImpression im : all) arr.put(im.toJson());
        root.put("impressions", arr);
        Files.createDirectories(dest.getParent() == null ? dest.toAbsolutePath().getParent() : dest.getParent());
        Files.write(dest, root.toString(2).getBytes(StandardCharsets.UTF_8));
        return dest;
    }

    public Path writeCsv(Path dest) throws IOException {
        List<AdImpression> all = store.readAll();
        StringBuilder sb = new StringBuilder();
        sb.append(AdImpression.CSV_HEADER).append('\n');
        for (AdImpression im : all) sb.append(im.csvRow()).append('\n');
        if (dest.getParent() != null) Files.createDirectories(dest.getParent());
        Files.write(dest, sb.toString().getBytes(StandardCharsets.UTF_8));
        return dest;
    }

    public Path writeZip(Path dest) throws IOException {
        if (dest.getParent() != null) Files.createDirectories(dest.getParent());
        List<AdImpression> all = store.readAll();
        try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(dest)))) {
            put(z, "impressions.json", jsonBytes(all));
            put(z, "impressions.csv", csvBytes(all));
            for (AdImpression im : all) {
                Path vast = store.resolveVast(im);
                if (vast != null && Files.exists(vast)) {
                    put(z, "vast/" + vast.getFileName().toString(), Files.readAllBytes(vast));
                }
            }
        }
        return dest;
    }

    private static byte[] jsonBytes(List<AdImpression> all) {
        JSONObject root = new JSONObject();
        root.put("exportedAtMoscow", MoscowTime.format(MoscowTime.now()));
        root.put("count", all.size());
        JSONArray arr = new JSONArray();
        for (AdImpression im : all) arr.put(im.toJson());
        root.put("impressions", arr);
        return root.toString(2).getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] csvBytes(List<AdImpression> all) {
        StringBuilder sb = new StringBuilder();
        sb.append(AdImpression.CSV_HEADER).append('\n');
        for (AdImpression im : all) sb.append(im.csvRow()).append('\n');
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void put(ZipOutputStream z, String name, byte[] data) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(data);
        z.closeEntry();
    }
}
