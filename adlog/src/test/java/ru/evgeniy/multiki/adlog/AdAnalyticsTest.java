package ru.evgeniy.multiki.adlog;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;

public class AdAnalyticsTest {
    @Test public void summarizesStatusTimeAndDimensions() {
        AdImpression a = new AdImpression();
        a.completed = true; a.durationSeconds = 12.5; a.platform = "AdFox"; a.brand = "A"; a.creativeId = "one";
        AdImpression b = new AdImpression();
        b.skipped = true; b.error = true; b.durationSeconds = 7.5; b.platform = "AdFox"; b.advertiser = "B"; b.creativeId = "two";
        AdAnalytics.Summary s = AdAnalytics.summarize(Arrays.asList(a, b));
        assertEquals(2, s.total);
        assertEquals(2, s.uniqueCreatives);
        assertEquals(1, s.completed);
        assertEquals(1, s.skipped);
        assertEquals(1, s.errors);
        assertEquals(20.0, s.durationSeconds, 0.001);
        assertEquals(50, s.completionPercent());
        assertEquals(Integer.valueOf(2), s.platforms.get("AdFox"));
        assertEquals(Integer.valueOf(1), s.brands.get("A"));
        assertEquals(Integer.valueOf(1), s.brands.get("B"));
    }
}
