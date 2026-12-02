package ru.evgeniy.multiki.adlog;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Автосборка черновика жалобы по шаблону ЖАЛОБА_ФАС.md.
 * Никуда не отправляет. Поля [ФИО]/[адрес]/[email] остаются плейсхолдерами.
 */
public final class FasReportBuilder {
    public static final String TEMPLATE_NOTE =
            "Черновик сформирован локально модулем AdLog. В ФАС, на Госуслуги и в почту ничего не отправлено.";

    public Path writeMarkdown(Path dest, List<AdImpression> impressions, Path vastRoot) throws IOException {
        if (dest.getParent() != null) Files.createDirectories(dest.getParent());
        Files.write(dest, markdown(impressions).getBytes(StandardCharsets.UTF_8));
        return dest;
    }

    public Path writeDocx(Path dest, List<AdImpression> impressions) throws IOException {
        if (dest.getParent() != null) Files.createDirectories(dest.getParent());
        Files.write(dest, MinimalDocx.ofParagraphs(docxParagraphs(impressions)));
        return dest;
    }

    public String markdown(List<AdImpression> impressions) {
        ZonedDateTime now = MoscowTime.now();
        StringBuilder sb = new StringBuilder();
        sb.append("# Жалоба в ФАС России (черновик, автосборка журнала рекламы)\n\n");
        sb.append("_").append(TEMPLATE_NOTE).append("_\n\n");
        sb.append("Составлено: ").append(MoscowTime.format(now)).append("\n\n");
        sb.append("## Заявитель\n\n");
        sb.append("- ФИО: [ФИО]\n");
        sb.append("- Адрес: [адрес]\n");
        sb.append("- Электронная почта: [email]\n\n");
        sb.append("## Кому\n\n");
        sb.append("Федеральная антимонопольная служба / территориальный орган по месту заявителя ")
          .append("или по месту предполагаемого нарушителя. ")
          .append("Форма: https://fas.gov.ru/approaches/new (виджет POS https://pos.gosuslugi.ru/form/?opaId=359628). ")
          .append("Страница /approaches/send_to_fas на дату исследования (30.11.2026) отвечала HTTP 404.\n\n");
        sb.append("## Предмет\n\n");
        sb.append("Прошу проверить соответствие рекламы, показанной в детском контенте на платформе RUTUBE ")
          .append("(официальный встраиваемый плеер), требованиям Федерального закона от 13.03.2006 № 38-ФЗ «О рекламе».\n\n");
        sb.append("## Нормы, на которые опирается черновик\n\n");
        sb.append("- ст. 27 ч. 1 п. 1 38-ФЗ: реклама основанных на риске игр и пари не должна обращаться ")
          .append("к несовершеннолетним;\n");
        sb.append("- ст. 27 ч. 4 38-ФЗ (в ред. от 20.02.2026 № 41-ФЗ): для рекламы лотерей сделано исключение ")
          .append("только из п. 8 ч. 1, ч. 1.1 и ч. 2 ст. 27, **но не из п. 1 ч. 1 ст. 27**;\n");
        sb.append("- ст. 6 38-ФЗ (защита несовершеннолетних) — применять с оговоркой, если креатив не просматривался;\n");
        sb.append("- ст. 5 38-ФЗ (недобросовестная / недостоверная реклама) — только при наличии содержания креатива;\n");
        sb.append("- ст. 14 ч. 7 38-ФЗ (прерывание детских телепередач рекламой) — с оговоркой: VOD на RUTUBE ")
          .append("может не являться «телепередачей» в смысле этой нормы;\n");
        sb.append("- возрастные отметки и практика: см. ВОЗРАСТНАЯ_МАРКИРОВКА.md и ТРЕБОВАНИЯ_И_ПРАКТИКА.md ")
          .append("в комплекте docs/fas/.\n\n");
        sb.append("## Зафиксированные показы\n\n");
        if (impressions == null || impressions.isEmpty()) {
            sb.append("В журнале пока нет записей. Черновик можно собрать повторно после просмотров.\n\n");
        } else {
            sb.append("Всего записей: ").append(impressions.size()).append(".\n\n");
            int n = 1;
            for (AdImpression im : impressions) {
                sb.append("### ").append(n++).append(". ");
                sb.append(im.startedAt == null ? "время неизвестно" : MoscowTime.format(im.startedAt));
                sb.append(" — ").append(im.position.wireName()).append("\n\n");
                sb.append("| Поле | Значение |\n|---|---|\n");
                row(sb, "Шоу", im.show == null ? "" : im.show.showTitle);
                row(sb, "id шоу", im.show == null ? "" : im.show.showId);
                row(sb, "Серия", im.show == null ? "" : im.show.episodeTitle);
                row(sb, "id серии", im.show == null ? "" : im.show.episodeId);
                row(sb, "Rutube video id", im.show == null ? "" : im.show.rutubeVideoId);
                row(sb, "Позиция", im.position.wireName() + (im.aformat == null ? "" : " (aformat=" + im.aformat + ")"));
                row(sb, "Рекламодатель (из VAST Advertiser)", blank(im.advertiser));
                row(sb, "Бренд (только если явно следует из title/посадки)", blank(im.brand));
                row(sb, "erid", im.erids.isEmpty() ? "не найден в сохранённом XML" : String.join(", ", im.erids));
                row(sb, "Площадка", blank(im.platform));
                row(sb, "Длительность", blank(im.duration));
                row(sb, "Creative id", blank(im.creativeId));
                row(sb, "ClickThrough", blank(im.clickThrough));
                row(sb, "Посадки в XML", im.landingUrls.isEmpty() ? "нет" : String.join(" ", im.landingUrls));
                row(sb, "VAST файл", blank(im.vastFileName));
                row(sb, "SHA-256 VAST", blank(im.vastSha256));
                row(sb, "Источник", blank(im.source));
                row(sb, "Ошибка получения описания", blank(im.fetchError));
                sb.append("\n");
                if (im.fetchError != null || im.vastFileName == null) {
                    sb.append("Оговорка: полный креатив / VPAID в этом модуле не проигрывается, поэтому ")
                      .append("содержание ролика (обращение к детям, визуал) этим журналом не доказано.\n\n");
                }
            }
        }
        sb.append("## Что журнал не доказывает\n\n");
        sb.append("- факт просмотра видеокреатива ребёнком, если сохранён только VAST/VPAID-описание;\n");
        sb.append("- официальную запись в ЕРИР (erir.grfc.ru), если проверка не делалась через Госуслуги;\n");
        sb.append("- что VOD на RUTUBE является телепередачей в смысле ст. 14 ч. 7 38-ФЗ.\n\n");
        sb.append("## Просьба\n\n");
        sb.append("Проверить указанные размещения и при наличии нарушения принять меры в пределах компетенции ФАС.\n\n");
        sb.append("Приложение: экспорт журнала (JSON/CSV) и сохранённые файлы VAST (если есть).\n");
        return sb.toString();
    }

    private List<String> docxParagraphs(List<AdImpression> impressions) {
        List<String> p = new ArrayList<>();
        for (String line : markdown(impressions).split("\n")) {
            String t = line.replaceAll("^#+\\s*", "").replace("|", " ").trim();
            p.add(t);
        }
        return p;
    }

    private static void row(StringBuilder sb, String k, String v) {
        sb.append("| ").append(k).append(" | ").append(v == null || v.isEmpty() ? "—" : escapeMd(v)).append(" |\n");
    }

    private static String blank(String s) {
        return (s == null || s.isEmpty()) ? "—" : s;
    }

    private static String escapeMd(String s) {
        return s.replace("|", "\\|");
    }

    /** Минимальный OOXML без Apache POI — чтобы модуль собирался на Java 11 без Android-зависимостей. */
    public static final class MinimalDocx {
        public static byte[] ofParagraphs(List<String> paragraphs) throws IOException {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (ZipOutputStream z = new ZipOutputStream(bos)) {
                put(z, "[Content_Types].xml", CONTENT_TYPES);
                put(z, "_rels/.rels", RELS);
                put(z, "word/_rels/document.xml.rels", DOC_RELS);
                put(z, "word/document.xml", documentXml(paragraphs));
                put(z, "word/styles.xml", STYLES);
            }
            return bos.toByteArray();
        }

        private static void put(ZipOutputStream z, String name, String xml) throws IOException {
            z.putNextEntry(new ZipEntry(name));
            z.write(xml.getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
        }

        private static String documentXml(List<String> paragraphs) {
            StringBuilder sb = new StringBuilder();
            sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
            sb.append("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">");
            sb.append("<w:body>");
            for (String p : paragraphs) {
                sb.append("<w:p><w:r><w:t xml:space=\"preserve\">")
                  .append(esc(p)).append("</w:t></w:r></w:p>");
            }
            sb.append("<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/></w:sectPr>");
            sb.append("</w:body></w:document>");
            return sb.toString();
        }

        private static String esc(String s) {
            if (s == null) return "";
            return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
        }

        private static final String CONTENT_TYPES =
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                        + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                        + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                        + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                        + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
                        + "<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>"
                        + "</Types>";
        private static final String RELS =
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                        + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                        + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>"
                        + "</Relationships>";
        private static final String DOC_RELS =
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                        + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                        + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
                        + "</Relationships>";
        private static final String STYLES =
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                        + "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                        + "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/></w:style>"
                        + "</w:styles>";
    }
}
