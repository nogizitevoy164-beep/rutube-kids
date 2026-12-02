package ru.evgeniy.multiki.adlog;

/** Контекст серии, который знает приложение, а не плеер. */
public final class ShowContext {
    public final String showId;
    public final String showTitle;
    public final String episodeId;
    public final String episodeTitle;
    public final String rutubeVideoId;
    public final Integer pgRatingAge;

    public ShowContext(String showId, String showTitle, String episodeId, String episodeTitle,
                       String rutubeVideoId, Integer pgRatingAge) {
        this.showId = showId;
        this.showTitle = showTitle;
        this.episodeId = episodeId;
        this.episodeTitle = episodeTitle;
        this.rutubeVideoId = rutubeVideoId;
        this.pgRatingAge = pgRatingAge;
    }
}
