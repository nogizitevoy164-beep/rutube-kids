package ru.evgeniy.multiki.adlog;

/**
 * Загрузка только описания VAST. Реализация на Android — отдельный класс в src/android.
 * Не должна ходить за MediaFile, HLS и пикселями Impression.
 */
public interface VastDownloader {
    /**
     * @return тело ответа (XML/текст) или null, если отказ
     */
    String getDescription(String url) throws Exception;
}
