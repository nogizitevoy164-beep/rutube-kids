package ru.evgeniy.multiki.adlog;

import java.util.ArrayList;
import java.util.List;

/** Слот из поля advert ответа play/options. Это план рекламы, не факт показа. */
public final class AdBreakSlot {
    public String name;
    public AdPosition position = AdPosition.UNKNOWN;
    public Double start;
    public Double delay;
    public Integer count;
    public final List<String> urlTemplates = new ArrayList<>();
    public final List<String> hosts = new ArrayList<>();
    public String schema; // array_v1 | object_v2
}
