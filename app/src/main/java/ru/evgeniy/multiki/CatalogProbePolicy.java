package ru.evgeniy.multiki;

/** Decides when a catalog response is reliable enough to update cached availability. */
public final class CatalogProbePolicy {
    private CatalogProbePolicy() {}

    /**
     * Returns a cacheable count, or null when the response cannot prove
     * availability. Raw results count even when every item was filtered out.
     */
    public static Integer cacheVideoCount(RutubeApi.Page page) {
        if (page == null) return null;
        if (page.rawCount > 0) return page.responseValid ? page.rawCount : null;
        if (page.page != 1 || page.hasNext || !page.responseValid || !page.probeComplete) return null;
        return 0;
    }
}
