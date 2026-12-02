package ru.evgeniy.multiki.adlog;

import java.util.ArrayList;
import java.util.List;

/** Поля, которые реально удаётся вынуть из VAST XML. Пустые — не выдуманы, а отсутствуют в файле. */
public final class VastFields {
    public String adId;
    public String adSystem;
    public String adTitle;
    public String advertiser;
    public String duration;          // как в XML, например 00:00:12
    public Double durationSeconds;
    public String creativeId;
    public String mediaUrl;
    public String clickThrough;
    public String mediaType;         // например application/javascript + VPAID
    public String mediaApiFramework; // VPAID и т.п.
    public String brandGuess;        // только если явно следует из title/посадки, иначе null
    public final List<String> erids = new ArrayList<>();
    public final List<String> landingUrls = new ArrayList<>();
    public final List<String> hosts = new ArrayList<>();
    public int impressionUrlCount;   // счётчик, сами URL показа не сохраняем для повторного вызова
    public boolean vastPresent;
    public String parseError;
}
