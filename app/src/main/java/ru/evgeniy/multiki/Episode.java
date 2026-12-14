package ru.evgeniy.multiki;

import java.io.Serializable;

public class Episode implements Serializable {
    public final String id;
    public final String title;
    public final String thumbnail;
    public final int duration;
    public final int age;
    public final int season;
    public final int episode;
    public final String showId;
    /** Extra content warning shown to a parent when this episode needs review. */
    public final String parentNotice;

    public Episode(String id, String title, String thumbnail, int duration, int age, int season, int episode) {
        this(id, title, thumbnail, duration, age, season, episode, "");
    }

    public Episode(String id, String title, String thumbnail, int duration, int age, int season, int episode, String showId) {
        this(id, title, thumbnail, duration, age, season, episode, showId, "");
    }

    public Episode(String id, String title, String thumbnail, int duration, int age,
                   int season, int episode, String showId, String parentNotice) {
        this.id = id;
        this.title = title;
        this.thumbnail = thumbnail;
        this.duration = duration;
        this.age = age;
        this.season = season;
        this.episode = episode;
        this.showId = showId == null ? "" : showId;
        this.parentNotice = parentNotice == null ? "" : parentNotice.trim();
    }

    public Episode withShow(String sid) {
        return new Episode(id, title, thumbnail, duration, age, season, episode, sid, parentNotice);
    }

    public boolean isLocal() {
        return id != null && (id.startsWith("content:") || id.startsWith("file:") || "local".equals(showId));
    }
}
