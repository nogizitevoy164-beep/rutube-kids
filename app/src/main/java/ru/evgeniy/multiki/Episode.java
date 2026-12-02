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

    public Episode(String id, String title, String thumbnail, int duration, int age, int season, int episode) {
        this(id, title, thumbnail, duration, age, season, episode, "");
    }

    public Episode(String id, String title, String thumbnail, int duration, int age, int season, int episode, String showId) {
        this.id = id;
        this.title = title;
        this.thumbnail = thumbnail;
        this.duration = duration;
        this.age = age;
        this.season = season;
        this.episode = episode;
        this.showId = showId == null ? "" : showId;
    }

    public Episode withShow(String sid) {
        return new Episode(id, title, thumbnail, duration, age, season, episode, sid);
    }

    public boolean isLocal() {
        return id != null && (id.startsWith("content:") || id.startsWith("file:") || "local".equals(showId));
    }
}
