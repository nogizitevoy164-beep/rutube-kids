package ru.evgeniy.multiki;

public class ShowItem {
    public final String id;
    public final String title;
    public final String type; // "tv", "channel", "local", "free", "collection"
    public final String rutubeId;
    public final String channelId;
    public final String channelName;
    public final int age;
    public final boolean official;
    public final String titleFilter;
    public final String poster;
    public final String ageBand;
    public final boolean calm;
    public final String topics;

    public ShowItem(String id, String title, String type, String rutubeId, String channelId,
                    String channelName, int age, boolean official, String titleFilter, String poster) {
        this(id, title, type, rutubeId, channelId, channelName, age, official, titleFilter, poster, "", false, "");
    }

    public ShowItem(String id, String title, String type, String rutubeId, String channelId,
                    String channelName, int age, boolean official, String titleFilter, String poster,
                    String ageBand) {
        this(id, title, type, rutubeId, channelId, channelName, age, official, titleFilter, poster, ageBand, false, "");
    }

    public ShowItem(String id, String title, String type, String rutubeId, String channelId,
                    String channelName, int age, boolean official, String titleFilter, String poster,
                    String ageBand, boolean calm, String topics) {
        this.id = id;
        this.title = title;
        this.type = type;
        this.rutubeId = rutubeId;
        this.channelId = channelId;
        this.channelName = channelName;
        this.age = age;
        this.official = official;
        this.titleFilter = titleFilter;
        this.poster = poster;
        this.ageBand = AgeBand.normalize(ageBand, age);
        this.calm = calm;
        this.topics = topics == null ? "" : topics;
    }

    public boolean hasTopic(String topic) {
        if (topic == null || topics.isEmpty()) return false;
        for (String t : topics.split(",")) if (topic.equals(t.trim())) return true;
        return false;
    }
}
