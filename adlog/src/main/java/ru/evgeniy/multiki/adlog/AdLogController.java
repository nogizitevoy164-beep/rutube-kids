package ru.evgeniy.multiki.adlog;

import java.util.concurrent.Executor;

/**
 * Точка входа модуля. Вызывать из JsBridge.onPlayerEvent и, если есть,
 * из player:playOptionsLoaded.
 *
 * Журнал не скрывает и не меняет рекламу: только пишет события и (опционально)
 * отдельно качает XML-описание по уже разрешённому axurl.
 */
public final class AdLogController {
    private final AdLogStore store;
    private final VastDownloader downloader;
    private final Executor io;
    private volatile ShowContext show;
    private AdImpression open;

    public AdLogController(AdLogStore store, VastDownloader downloader, Executor io) {
        this.store = store;
        this.downloader = downloader;
        this.io = io == null ? Runnable::run : io;
    }

    public void setShow(ShowContext show) {
        this.show = show;
    }

    public ShowContext show() {
        return show;
    }

    /** События плеера: player:adRequest / adStart / adEnd / adError / adSkippableStateChange / rollState / noad / playOptionsLoaded. */
    public void onPlayerEvent(String type, String dataJson) {
        if (type == null) return;
        if ("player:playOptionsLoaded".equals(type) || "player:playOptionLoaded".equals(type)) {
            onPlayOptionsLoaded(dataJson);
            return;
        }
        PlayerAdEvent ev = PlayerAdEvent.parse(type, dataJson);
        if (!ev.isAdRelated()) return;
        if (ev.adPlaybackStart || "player:adRequest".equals(type)) {
            startOrUpdate(ev);
        } else if (open != null) {
            appendEvent(open, ev);
            if (ev.adPlaybackEnd) {
                open.endedAt = MoscowTime.now();
                open.completed = "player:adEnd".equals(type) || "complete".equals(ev.state);
                open.error = "player:adError".equals(type);
                finish(open);
                open = null;
            } else if ("player:adSkippableStateChange".equals(type) && ev.rawData != null
                    && ev.rawData.contains("skip")) {
                open.skipped = ev.rawData.contains("true") || ev.rawData.contains("skipped");
            }
        }
    }

    public void onPlayOptionsJson(String videoId, String json) {
        PlayOptionsAdvert advert = PlayOptionsAdvert.parse(json);
        io.execute(() -> {
            try { store.appendSlots(videoId, advert); } catch (Exception ignored) {}
        });
    }

    private void onPlayOptionsLoaded(String dataJson) {
        if (dataJson == null) return;
        String vid = show == null ? null : show.rutubeVideoId;
        onPlayOptionsJson(vid, dataJson);
    }

    private synchronized void startOrUpdate(PlayerAdEvent ev) {
        if (open != null && sameBreak(open, ev)) {
            appendEvent(open, ev);
            if (open.axurl == null && ev.axurl != null) {
                open.axurl = ev.axurl;
                maybeFetch(open);
            }
            return;
        }
        if (open != null) {
            open.notes = appendNote(open.notes, "новый ролик начался до adEnd предыдущего");
            finish(open);
        }
        AdImpression im = new AdImpression();
        im.show = show;
        im.position = ev.position;
        im.aformat = ev.aformat;
        im.axurl = ev.axurl;
        im.playerVideoId = ev.videoId;
        im.did = ev.did;
        im.pgRatingAge = show == null ? null : show.pgRatingAge;
        im.source = ev.axurl != null ? "player_event+axurl" : "player_event";
        appendEvent(im, ev);
        open = im;
        persist(im);
        maybeFetch(im);
    }

    private static boolean sameBreak(AdImpression im, PlayerAdEvent ev) {
        if (ev.aformat != null && im.aformat != null) return ev.aformat.equals(im.aformat);
        return ev.position == im.position && ev.position != AdPosition.UNKNOWN;
    }

    private void maybeFetch(AdImpression im) {
        if (im.axurl == null || downloader == null) return;
        String denied = VastFetchPolicy.reasonDenied(im.axurl);
        if (denied != null) {
            im.fetchError = denied;
            persist(im);
            return;
        }
        final AdImpression target = im;
        final String url = im.axurl;
        io.execute(() -> {
            try {
                String xml = downloader.getDescription(url);
                if (xml == null || xml.trim().isEmpty()) {
                    target.fetchError = "пустой ответ VAST";
                } else {
                    store.saveVast(target, xml);
                    target.applyVast(VastParser.parse(xml));
                    target.source = "player_event+vast_fetch";
                }
            } catch (Exception e) {
                target.fetchError = e.getMessage();
            }
            persist(target);
        });
    }

    public void ingestKnownVast(AdImpression im, String xml) {
        try {
            store.saveVast(im, xml);
            im.applyVast(VastParser.parse(xml));
            im.source = appendNote(im.source, "vast_file");
            persist(im);
        } catch (Exception e) {
            im.fetchError = e.getMessage();
            persist(im);
        }
    }

    private void appendEvent(AdImpression im, PlayerAdEvent ev) {
        String line = MoscowTime.format(MoscowTime.now()) + " " + ev.type
                + (ev.state == null ? "" : " state=" + ev.state)
                + (ev.aformat == null ? "" : " aformat=" + ev.aformat)
                + (ev.e == null ? "" : " e=" + ev.e);
        im.eventLog.add(line);
    }

    private void finish(AdImpression im) {
        persist(im);
    }

    private void persist(AdImpression im) {
        io.execute(() -> {
            try { store.upsert(im); } catch (Exception ignored) {}
        });
    }

    private static String appendNote(String prev, String add) {
        if (prev == null || prev.isEmpty()) return add;
        return prev + "; " + add;
    }
}
