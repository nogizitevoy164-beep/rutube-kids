package ru.evgeniy.multiki.adlog;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

/**
 * Экспорт журнала через системный share (FileProvider). Никуда само не отправляет,
 * в том числе не в ФАС: родитель сам выбирает приложение-получатель.
 */
public final class AdLogShare {
    private AdLogShare() {}

    public static File exportZip(Context ctx) throws Exception {
        Path dir = AndroidAdLog.exportDir(ctx);
        Files.createDirectories(dir);
        String name = "adlog_" + MoscowTime.now().toLocalDate() + ".zip";
        Path zip = dir.resolve(name);
        new AdLogExporter(new AdLogStore(AndroidAdLog.storeRoot(ctx))).writeZip(zip);
        return zip.toFile();
    }

    public static File exportReports(Context ctx) throws Exception {
        Path dir = AndroidAdLog.exportDir(ctx);
        Files.createDirectories(dir);
        AdLogStore store = new AdLogStore(AndroidAdLog.storeRoot(ctx));
        AdLogExporter ex = new AdLogExporter(store);
        FasReportBuilder fas = new FasReportBuilder();
        ex.writeJson(dir.resolve("impressions.json"));
        ex.writeCsv(dir.resolve("impressions.csv"));
        Path zip = dir.resolve("adlog_" + MoscowTime.now().toLocalDate() + ".zip");
        ex.writeZip(zip);
        fas.writeMarkdown(dir.resolve("ЖАЛОБА_ФАС_черновик.md"), store.readAll(), store.vastDir());
        fas.writeDocx(dir.resolve("ЖАЛОБА_ФАС_черновик.docx"), store.readAll());
        return zip.toFile();
    }

    public static Intent shareFile(Context ctx, File file, String mime) {
        Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".files", file);
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_STREAM, uri);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Intent.createChooser(i, file.getName());
    }

    public static Intent shareReports(Context ctx, File zip, File md, File docx) {
        ArrayList<Uri> uris = new ArrayList<>();
        String auth = ctx.getPackageName() + ".files";
        if (zip != null && zip.exists()) uris.add(FileProvider.getUriForFile(ctx, auth, zip));
        if (md != null && md.exists()) uris.add(FileProvider.getUriForFile(ctx, auth, md));
        if (docx != null && docx.exists()) uris.add(FileProvider.getUriForFile(ctx, auth, docx));
        Intent i = new Intent(Intent.ACTION_SEND_MULTIPLE);
        i.setType("*/*");
        i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Intent.createChooser(i, "Журнал рекламы");
    }
}
